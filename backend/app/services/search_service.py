"""Live Web Search service for POST /search with strict HTTPS source URL validation."""

from __future__ import annotations

import asyncio
import html
import logging
import re
from urllib.parse import quote

import httpx

from app.config import settings
from app.schemas import SearchResponse, SearchResultItem, SourceLink
from app.security import sanitize_public_https_url

logger = logging.getLogger("pikaa.search_service")

_HTML_TAG_RE = re.compile(r"<[^>]+>")
_USER_AGENT = "PikaaAI-Backend/1.0 (+https://pikaa.ai)"


def _clean_snippet(raw_text: str, max_len: int = 280) -> str:
    stripped = _HTML_TAG_RE.sub("", raw_text or "")
    unescaped = html.unescape(stripped)
    collapsed = " ".join(unescaped.split()).strip()
    return collapsed[:max_len]


async def perform_web_search(
    http_client: httpx.AsyncClient,
    query: str,
    max_results: int = 5,
) -> SearchResponse:
    """
    Queries live web search providers and returns clean, deduplicated HTTPS results + source links.
    Uses Tavily Search API automatically when TAVILY_API_KEY is configured, otherwise runs
    zero-key DuckDuckGo Instant Answer + Wikipedia Search APIs concurrently.
    """
    collected: list[SearchResultItem] = []
    seen_urls: set[str] = set()
    provider_label = "DuckDuckGo + Wikipedia"

    def add_result(title: str, snippet: str, raw_url: str) -> None:
        safe = sanitize_public_https_url(raw_url)
        if not safe:
            return
        clean_url, domain = safe
        if clean_url in seen_urls:
            return
        seen_urls.add(clean_url)
        collected.append(
            SearchResultItem(
                title=_clean_snippet(title, 96) or domain,
                snippet=_clean_snippet(snippet, 280) or f"Reference from {domain}.",
                url=clean_url,
                domain=domain,
            )
        )

    if settings.tavily_api_key:
        tavily_items = await _search_tavily(http_client, query, max_results)
        if tavily_items:
            provider_label = "Tavily Web Search"
            for title, snippet, url in tavily_items:
                add_result(title, snippet, url)

    if len(collected) < max_results:
        ddg_task = _search_duckduckgo(http_client, query)
        wiki_task = _search_wikipedia(http_client, query, max_results)
        ddg_items, wiki_items = await asyncio.gather(ddg_task, wiki_task)
        for title, snippet, url in ddg_items:
            add_result(title, snippet, url)
        for title, snippet, url in wiki_items:
            add_result(title, snippet, url)

    final_results = collected[:max_results]
    sources = [
        SourceLink(title=item.title, url=item.url, domain=item.domain)
        for item in final_results
    ]
    return SearchResponse(
        query=query,
        provider=provider_label,
        results=final_results,
        sources=sources,
    )


async def _search_tavily(
    http_client: httpx.AsyncClient,
    query: str,
    max_results: int,
) -> list[tuple[str, str, str]]:
    try:
        response = await http_client.post(
            "https://api.tavily.com/search",
            json={
                "api_key": settings.tavily_api_key,
                "query": query,
                "search_depth": "basic",
                "max_results": max_results,
            },
            headers={"User-Agent": _USER_AGENT},
            timeout=settings.search_timeout_seconds,
        )
        if response.status_code != 200:
            return []
        data = response.json()
        out: list[tuple[str, str, str]] = []
        for item in data.get("results", []):
            title = str(item.get("title") or "").strip()
            snippet = str(item.get("content") or "").strip()
            url = str(item.get("url") or "").strip()
            if url:
                out.append((title, snippet, url))
        return out
    except Exception:
        logger.warning("Tavily web search skipped due to upstream error.")
        return []


async def _search_duckduckgo(
    http_client: httpx.AsyncClient,
    query: str,
) -> list[tuple[str, str, str]]:
    try:
        response = await http_client.get(
            "https://api.duckduckgo.com/",
            params={
                "q": query,
                "format": "json",
                "no_html": "1",
                "skip_disambig": "1",
            },
            headers={"User-Agent": _USER_AGENT},
            timeout=settings.search_timeout_seconds,
        )
        if response.status_code != 200:
            return []
        data = response.json()
        out: list[tuple[str, str, str]] = []

        abstract_text = str(data.get("AbstractText") or "").strip()
        abstract_url = str(data.get("AbstractURL") or "").strip()
        heading = str(data.get("Heading") or "").strip()
        if abstract_text and abstract_url:
            out.append((heading or query, abstract_text, abstract_url))

        for topic in (data.get("RelatedTopics") or [])[:8]:
            if not isinstance(topic, dict):
                continue
            text = str(topic.get("Text") or "").strip()
            first_url = str(topic.get("FirstURL") or "").strip()
            if text and first_url:
                title = text.split(" - ", 1)[0][:72]
                out.append((title, text, first_url))
        return out
    except Exception:
        logger.warning("DuckDuckGo lookup skipped due to upstream error.")
        return []


async def _search_wikipedia(
    http_client: httpx.AsyncClient,
    query: str,
    limit: int,
) -> list[tuple[str, str, str]]:
    try:
        response = await http_client.get(
            "https://en.wikipedia.org/w/api.php",
            params={
                "action": "query",
                "list": "search",
                "srsearch": query,
                "srlimit": str(limit),
                "format": "json",
                "utf8": "1",
            },
            headers={"User-Agent": _USER_AGENT},
            timeout=settings.search_timeout_seconds,
        )
        if response.status_code != 200:
            return []
        data = response.json()
        items = (data.get("query") or {}).get("search") or []
        out: list[tuple[str, str, str]] = []
        for item in items:
            title = str(item.get("title") or "").strip()
            snippet = str(item.get("snippet") or "").strip()
            if not title:
                continue
            slug = quote(title.replace(" ", "_"), safe="")
            article_url = f"https://en.wikipedia.org/wiki/{slug}"
            out.append((title, snippet, article_url))
        return out
    except Exception:
        logger.warning("Wikipedia lookup skipped due to upstream error.")
        return []
