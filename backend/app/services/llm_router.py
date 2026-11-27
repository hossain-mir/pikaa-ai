"""Async SSE LLM router: Groq primary with automatic Gemini API fallback on rate limits or outages."""

from __future__ import annotations

import json
import logging
from collections.abc import AsyncIterator

import httpx

from app.config import ALLOWED_GEMINI_MODELS, ALLOWED_GROQ_MODELS, settings
from app.schemas import ChatMessage, ChatRequest

logger = logging.getLogger("pikaa.llm_router")


class UpstreamFallbackRequired(Exception):
    """Raised before emitting tokens when Groq fails or hits rate limits so Gemini can take over."""

    def __init__(self, reason: str, status_code: int | None = None) -> None:
        super().__init__(reason)
        self.reason = reason
        self.status_code = status_code


def _format_sse_delta(delta: str, provider: str, model: str) -> str:
    """
    Emit SSE JSON compatible with both Pikaa Android (`delta`) and OpenAI clients (`choices[0].delta.content`).
    """
    payload = {
        "delta": delta,
        "provider": provider,
        "model": model,
        "choices": [{"index": 0, "delta": {"content": delta}}],
    }
    return f"data: {json.dumps(payload, ensure_ascii=False)}\n\n"


def _format_sse_error(code: str, message: str) -> str:
    payload = {"error": {"code": code, "message": message}}
    return f"event: error\ndata: {json.dumps(payload, ensure_ascii=False)}\n\n"


async def stream_chat_sse(
    http_client: httpx.AsyncClient,
    chat_request: ChatRequest,
) -> AsyncIterator[str]:
    """
    Streams chat tokens as Server-Sent Events (SSE).
    1. Attempts Groq Chat Completions API if GROQ_API_KEY is set and requested model isn't Gemini-only.
    2. If Groq returns 429 (rate limit), 5xx, timeout, or is unconfigured, automatically falls back
       to Google Gemini Streaming API (`streamGenerateContent?alt=sse`).
    3. Always closes the stream cleanly with `data: [DONE]`.
    """
    groq_key = settings.groq_api_key
    gemini_key = settings.gemini_api_key

    if not groq_key and not gemini_key:
        yield _format_sse_error(
            code="missing_api_keys",
            message="Server AI providers are not configured. Set GROQ_API_KEY and/or GEMINI_API_KEY.",
        )
        yield "data: [DONE]\n\n"
        return

    prefer_gemini = chat_request.model in ALLOWED_GEMINI_MODELS and not (
        chat_request.model in ALLOWED_GROQ_MODELS
    )

    if groq_key and not prefer_gemini:
        groq_model = (
            chat_request.model
            if chat_request.model in ALLOWED_GROQ_MODELS
            else settings.default_groq_model
        )
        emitted_any_token = False
        try:
            async for chunk in _stream_groq(http_client, chat_request, groq_model, groq_key):
                emitted_any_token = True
                yield _format_sse_delta(chunk, provider="groq", model=groq_model)
            yield "data: [DONE]\n\n"
            return
        except UpstreamFallbackRequired as exc:
            logger.warning(
                "Groq upstream unavailable (status=%s, reason=%s). Falling back to Gemini.",
                exc.status_code,
                exc.reason,
            )
            if emitted_any_token:
                # Stream already started with Groq tokens; close gracefully without corrupting output
                yield "data: [DONE]\n\n"
                return
            if not gemini_key:
                yield _format_sse_error(
                    code="groq_unavailable",
                    message=f"Groq request failed ({exc.reason}) and GEMINI_API_KEY fallback is not configured.",
                )
                yield "data: [DONE]\n\n"
                return
        except Exception:
            logger.exception("Unexpected error during Groq stream; attempting Gemini fallback.")
            if emitted_any_token or not gemini_key:
                yield _format_sse_error(
                    code="upstream_error",
                    message="AI streaming was interrupted. Please retry.",
                )
                yield "data: [DONE]\n\n"
                return

    # Fallback (or explicit Gemini model selection) -> Google Gemini Streaming API
    if not gemini_key:
        yield _format_sse_error(
            code="gemini_not_configured",
            message="GEMINI_API_KEY is not configured on the server.",
        )
        yield "data: [DONE]\n\n"
        return

    gemini_model = (
        chat_request.model
        if chat_request.model in ALLOWED_GEMINI_MODELS
        else settings.default_gemini_model
    )
    try:
        async for chunk in _stream_gemini(http_client, chat_request, gemini_model, gemini_key):
            yield _format_sse_delta(chunk, provider="gemini", model=gemini_model)
    except Exception:
        logger.exception("Gemini fallback streaming failed.")
        yield _format_sse_error(
            code="all_providers_failed",
            message="Both primary and fallback AI providers are temporarily unavailable. Please retry.",
        )
    finally:
        yield "data: [DONE]\n\n"


async def _stream_groq(
    http_client: httpx.AsyncClient,
    chat_request: ChatRequest,
    model: str,
    api_key: str,
) -> AsyncIterator[str]:
    payload = {
        "model": model,
        "messages": [{"role": m.role, "content": m.content} for m in chat_request.messages],
        "temperature": chat_request.temperature,
        "max_tokens": chat_request.max_tokens,
        "stream": True,
    }
    headers = {
        "Authorization": f"Bearer {api_key}",
        "Content-Type": "application/json",
        "Accept": "text/event-stream",
    }

    try:
        async with http_client.stream(
            "POST",
            settings.groq_chat_url,
            json=payload,
            headers=headers,
            timeout=settings.upstream_timeout_seconds,
        ) as response:
            if response.status_code == 429:
                raise UpstreamFallbackRequired("Groq rate limit reached", status_code=429)
            if response.status_code >= 500 or response.status_code in {401, 403, 408}:
                raise UpstreamFallbackRequired(
                    f"Groq HTTP {response.status_code}",
                    status_code=response.status_code,
                )
            if response.status_code >= 400:
                raise UpstreamFallbackRequired(
                    f"Groq client error HTTP {response.status_code}",
                    status_code=response.status_code,
                )

            async for line in response.aiter_lines():
                if not line or line.startswith(":"):
                    continue
                if not line.startswith("data:"):
                    continue
                raw_data = line[5:].strip()
                if not raw_data or raw_data == "[DONE]":
                    break
                try:
                    event = json.loads(raw_data)
                except json.JSONDecodeError:
                    continue

                choices = event.get("choices") or []
                if not choices:
                    continue
                delta = (choices[0].get("delta") or {}).get("content")
                if isinstance(delta, str) and delta:
                    yield delta
    except httpx.TimeoutException as exc:
        raise UpstreamFallbackRequired("Groq request timed out") from exc
    except httpx.HTTPError as exc:
        raise UpstreamFallbackRequired(f"Groq network error: {type(exc).__name__}") from exc


def _build_gemini_payload(messages: list[ChatMessage], chat_request: ChatRequest) -> dict:
    system_parts: list[str] = []
    contents: list[dict] = []

    for msg in messages:
        if msg.role == "system":
            system_parts.append(msg.content)
        else:
            gemini_role = "model" if msg.role == "assistant" else "user"
            contents.append({"role": gemini_role, "parts": [{"text": msg.content}]})

    if not contents:
        contents.append({"role": "user", "parts": [{"text": "Hello"}]})

    body: dict = {
        "contents": contents,
        "generationConfig": {
            "temperature": chat_request.temperature,
            "maxOutputTokens": chat_request.max_tokens,
        },
    }
    if system_parts:
        body["systemInstruction"] = {
            "parts": [{"text": "\n\n".join(system_parts)}]
        }
    return body


async def _stream_gemini(
    http_client: httpx.AsyncClient,
    chat_request: ChatRequest,
    model: str,
    api_key: str,
) -> AsyncIterator[str]:
    url = f"{settings.gemini_base_url}/{model}:streamGenerateContent"
    payload = _build_gemini_payload(chat_request.messages, chat_request)
    headers = {
        "Content-Type": "application/json",
        "Accept": "text/event-stream",
        "x-goog-api-key": api_key,
    }

    async with http_client.stream(
        "POST",
        url,
        params={"alt": "sse"},
        json=payload,
        headers=headers,
        timeout=settings.upstream_timeout_seconds,
    ) as response:
        if response.status_code >= 400:
            raise RuntimeError(f"Gemini upstream returned HTTP {response.status_code}")

        async for line in response.aiter_lines():
            if not line or line.startswith(":"):
                continue
            if not line.startswith("data:"):
                continue
            raw_data = line[5:].strip()
            if not raw_data or raw_data == "[DONE]":
                break
            try:
                event = json.loads(raw_data)
            except json.JSONDecodeError:
                continue

            candidates = event.get("candidates") or []
            if not candidates:
                continue
            parts = ((candidates[0].get("content") or {}).get("parts")) or []
            for part in parts:
                text = part.get("text")
                if isinstance(text, str) and text:
                    yield text
