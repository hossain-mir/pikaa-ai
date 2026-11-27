"""Security helpers: IP rate-limiting, headers, payload guard, URL sanitization, and optional token auth."""

from __future__ import annotations

import hmac
import ipaddress
from urllib.parse import urlparse

from fastapi import HTTPException, Request, status
from fastapi.responses import JSONResponse
from slowapi import Limiter
from slowapi.errors import RateLimitExceeded
from slowapi.util import get_remote_address
from starlette.middleware.base import BaseHTTPMiddleware

from app.config import settings


def get_client_ip(request: Request) -> str:
    """
    Extract client IP safely behind Render.com's reverse proxy without allowing header spoofing.
    Uvicorn runs with `--proxy-headers`, which resolves `request.client.host` from the trusted proxy.
    Only if the direct peer is a private/loopback proxy address do we inspect the rightmost
    (proxy-appended) hop in X-Forwarded-For rather than client-spoofable leftmost headers.
    """
    direct_ip = (request.client.host if request.client else "").strip()
    if direct_ip and _is_valid_ip(direct_ip):
        parsed = ipaddress.ip_address(direct_ip)
        if not (parsed.is_private or parsed.is_loopback or parsed.is_link_local):
            return direct_ip

    xff = request.headers.get("x-forwarded-for", "").strip()
    if xff:
        hops = [hop.strip() for hop in xff.split(",") if hop.strip()]
        for candidate in reversed(hops):
            if _is_valid_ip(candidate):
                parsed = ipaddress.ip_address(candidate)
                if not (parsed.is_private or parsed.is_loopback or parsed.is_link_local):
                    return candidate

    return get_remote_address(request)


def _is_valid_ip(raw_ip: str) -> bool:
    try:
        ipaddress.ip_address(raw_ip)
        return True
    except ValueError:
        return False


# Global SlowAPI Limiter configured with IP-based key extraction
limiter = Limiter(
    key_func=get_client_ip,
    headers_enabled=True,
)


async def rate_limit_exceeded_handler(request: Request, exc: RateLimitExceeded) -> JSONResponse:
    """Return a clean JSON 429 response when a caller exceeds free-tier rate limits."""
    return JSONResponse(
        status_code=status.HTTP_429_TOO_MANY_REQUESTS,
        content={
            "error": "rate_limit_exceeded",
            "message": "Too many requests. Please slow down and try again shortly.",
            "limit": str(exc.detail),
        },
        headers={"Retry-After": "60"},
    )


def verify_optional_client_token(request: Request) -> None:
    """
    If PIKAA_CLIENT_TOKEN is configured in the server environment, require a matching
    X-Pikaa-Client-Key or Authorization: Bearer <token> header using constant-time comparison.
    """
    expected = settings.pikaa_client_token
    if not expected:
        return

    provided = request.headers.get("x-pikaa-client-key", "").strip()
    if not provided:
        auth_header = request.headers.get("authorization", "").strip()
        if auth_header.lower().startswith("bearer "):
            provided = auth_header[7:].strip()

    if not provided or not hmac.compare_digest(provided.encode("utf-8"), expected.encode("utf-8")):
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail="Invalid or missing client authentication token.",
        )


def sanitize_public_https_url(raw_url: str) -> tuple[str, str] | None:
    """
    Validate that an external source URL is strictly HTTPS and points to a public host
    (blocking javascript:, data:, loopback, link-local, or private network hosts).
    Returns (clean_url, clean_domain) or None if rejected.
    """
    candidate = raw_url.strip()
    if not candidate:
        return None
    parsed = urlparse(candidate)
    if parsed.scheme != "https" or not parsed.netloc or not parsed.hostname:
        return None

    host = parsed.hostname.lower()
    if host in {"localhost", "127.0.0.1", "::1"} or host.endswith(".local") or host.endswith(".internal"):
        return None

    try:
        ip = ipaddress.ip_address(host)
        if ip.is_private or ip.is_loopback or ip.is_link_local or ip.is_reserved or ip.is_multicast:
            return None
    except ValueError:
        # Hostname is a domain name, not a raw IP address
        pass

    domain = host.removeprefix("www.")
    return candidate, domain


class SecurityHeadersAndSizeMiddleware(BaseHTTPMiddleware):
    """Applies defensive HTTP security headers and enforces a maximum request body size."""

    async def dispatch(self, request: Request, call_next):
        content_length = request.headers.get("content-length")
        if content_length:
            try:
                if int(content_length) > settings.max_request_bytes:
                    return JSONResponse(
                        status_code=status.HTTP_413_REQUEST_ENTITY_TOO_LARGE,
                        content={
                            "error": "payload_too_large",
                            "message": f"Request exceeds maximum allowed size of {settings.max_request_bytes} bytes.",
                        },
                    )
            except ValueError:
                return JSONResponse(
                    status_code=status.HTTP_400_BAD_REQUEST,
                    content={"error": "invalid_content_length", "message": "Invalid Content-Length header."},
                )

        response = await call_next(request)
        response.headers["X-Content-Type-Options"] = "nosniff"
        response.headers["X-Frame-Options"] = "DENY"
        response.headers["Referrer-Policy"] = "no-referrer"
        response.headers["Permissions-Policy"] = "geolocation=(), microphone=(), camera=()"
        if request.url.path.startswith("/chat") or request.url.path.startswith("/search"):
            response.headers["Cache-Control"] = "no-store"
        return response
