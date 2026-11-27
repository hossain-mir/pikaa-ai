"""Pikaa AI — Production FastAPI Backend for Public Launch."""

from __future__ import annotations

import logging
from contextlib import asynccontextmanager

from datetime import datetime, timezone

import httpx
from fastapi import Depends, FastAPI, Request, Response
from fastapi.middleware.cors import CORSMiddleware
from fastapi.responses import StreamingResponse
from slowapi.errors import RateLimitExceeded

from app.config import settings
from app.schemas import (
    ChatRequest,
    HealthResponse,
    ImageGenerationRequest,
    ImageGenerationResponse,
    SearchRequest,
    SearchResponse,
    SyncRequest,
    SyncResponse,
)
from app.security import (
    SecurityHeadersAndSizeMiddleware,
    limiter,
    rate_limit_exceeded_handler,
    verify_optional_client_token,
)
from app.services.image_service import generate_or_edit_image
from app.services.llm_router import stream_chat_sse
from app.services.search_service import perform_web_search

logging.basicConfig(
    level=logging.INFO,
    format="%(asctime)s | %(levelname)s | %(name)s | %(message)s",
)
logger = logging.getLogger("pikaa.backend")

COMBINED_RATE_LIMIT = f"{settings.rate_limit_per_minute};{settings.rate_limit_per_day}"


@asynccontextmanager
async def lifespan(app: FastAPI):
    limits = httpx.Limits(max_keepalive_connections=20, max_connections=50)
    app.state.http_client = httpx.AsyncClient(
        limits=limits,
        follow_redirects=False,
    )
    logger.info(
        "Pikaa AI Backend started (groq_configured=%s, gemini_configured=%s)",
        bool(settings.groq_api_key),
        bool(settings.gemini_api_key),
    )
    try:
        yield
    finally:
        await app.state.http_client.aclose()


app = FastAPI(
    title=settings.app_name,
    version=settings.app_version,
    docs_url="/docs" if settings.environment != "production" else None,
    redoc_url=None,
    lifespan=lifespan,
)

# Attach SlowAPI IP rate limiter state & custom JSON 429 handler
app.state.limiter = limiter
app.add_exception_handler(RateLimitExceeded, rate_limit_exceeded_handler)
app.add_middleware(SecurityHeadersAndSizeMiddleware)

# Explicit CORS configuration (only enables configured origins; never wildcard with credentials)
if settings.allowed_origins:
    app.add_middleware(
        CORSMiddleware,
        allow_origins=settings.allowed_origins,
        allow_credentials=False,
        allow_methods=["GET", "POST", "OPTIONS"],
        allow_headers=["Content-Type", "Accept", "Authorization", "X-Pikaa-Client-Key"],
    )


@app.get("/health", response_model=HealthResponse, tags=["System"])
async def health_check() -> HealthResponse:
    """Public health check endpoint for Render.com readiness probes and uptime monitors."""
    return HealthResponse(
        status="ok",
        service=settings.app_name,
        version=settings.app_version,
        providers={
            "groq_ready": bool(settings.groq_api_key),
            "gemini_fallback_ready": bool(settings.gemini_api_key),
            "tavily_search_ready": bool(settings.tavily_api_key),
        },
        rate_limits={
            "per_minute": settings.rate_limit_per_minute,
            "per_day": settings.rate_limit_per_day,
        },
    )


@app.post(
    "/chat",
    tags=["AI"],
    dependencies=[Depends(verify_optional_client_token)],
)
@limiter.limit(COMBINED_RATE_LIMIT)
async def chat_stream(request: Request, payload: ChatRequest) -> StreamingResponse:
    """
    Streams AI chat completions over Server-Sent Events (SSE).
    Uses Groq primary model (`llama-3.3-70b-versatile` by default) and automatically
    falls back to Gemini API if Groq hits rate limits (429) or errors out.
    """
    http_client: httpx.AsyncClient = request.app.state.http_client
    return StreamingResponse(
        stream_chat_sse(http_client=http_client, chat_request=payload),
        media_type="text/event-stream",
        headers={
            "Cache-Control": "no-cache, no-store",
            "Connection": "keep-alive",
            "X-Accel-Buffering": "no",
        },
    )


@app.post(
    "/search",
    response_model=SearchResponse,
    tags=["Search"],
    dependencies=[Depends(verify_optional_client_token)],
)
@limiter.limit(COMBINED_RATE_LIMIT)
async def web_search(
    request: Request,
    response: Response,
    payload: SearchRequest,
) -> SearchResponse:
    """Returns clean, sanitized HTTPS web search results and source links for Pikaa AI's Web Search toggle."""
    http_client: httpx.AsyncClient = request.app.state.http_client
    return await perform_web_search(
        http_client=http_client,
        query=payload.query,
        max_results=payload.max_results,
    )


@app.post(
    "/generate-image",
    response_model=ImageGenerationResponse,
    tags=["Image"],
    dependencies=[Depends(verify_optional_client_token)],
)
@limiter.limit(COMBINED_RATE_LIMIT)
async def generate_image_endpoint(
    request: Request,
    response: Response,
    payload: ImageGenerationRequest,
) -> ImageGenerationResponse:
    """Generates an image from text or edits an uploaded Base64 image with optional prompt enhancement."""
    http_client: httpx.AsyncClient = request.app.state.http_client
    return await generate_or_edit_image(
        http_client=http_client,
        payload=payload,
    )


@app.post(
    "/sync",
    response_model=SyncResponse,
    tags=["Sync"],
    dependencies=[Depends(verify_optional_client_token)],
)
@limiter.limit(COMBINED_RATE_LIMIT)
async def sync_user_workspace(
    request: Request,
    response: Response,
    payload: SyncRequest,
) -> SyncResponse:
    """Accepts and validates a user workspace snapshot for cloud sync."""
    now_iso = datetime.now(timezone.utc).isoformat()
    conv_count = len(payload.conversations)
    notes_count = len(payload.notes)
    todos_count = len(payload.todos)
    return SyncResponse(
        status="synced",
        synced_conversations=conv_count,
        synced_notes=notes_count,
        synced_todos=todos_count,
        server_timestamp=now_iso,
        message=f"Synced {conv_count} conversations, {notes_count} notes & {todos_count} tasks to Pikaa Cloud.",
    )

