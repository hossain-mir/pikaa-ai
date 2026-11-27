"""Environment configuration for the Pikaa AI FastAPI backend."""

from __future__ import annotations

import os
from dataclasses import dataclass, field
from dotenv import load_dotenv

load_dotenv()

ALLOWED_GROQ_MODELS: frozenset[str] = frozenset(
    {
        "llama-3.3-70b-versatile",
        "llama-3.1-8b-instant",
        "mixtral-8x7b-32768",
        "gemma2-9b-it",
        "meta-llama/llama-4-scout-17b-16e-instruct",
    }
)

ALLOWED_GEMINI_MODELS: frozenset[str] = frozenset(
    {
        "gemini-2.5-flash",
        "gemini-2.5-flash-lite",
        "gemini-2.0-flash",
    }
)


def _parse_csv(raw: str) -> list[str]:
    return [item.strip() for item in raw.split(",") if item.strip()]


@dataclass(frozen=True)
class Settings:
    app_name: str = "Pikaa AI Backend"
    app_version: str = "1.0.0"
    environment: str = os.getenv("ENVIRONMENT", "production")

    # Upstream AI provider keys (strictly from environment variables)
    groq_api_key: str = os.getenv("GROQ_API_KEY", "").strip()
    gemini_api_key: str = os.getenv("GEMINI_API_KEY", "").strip()
    tavily_api_key: str = os.getenv("TAVILY_API_KEY", "").strip()

    # Optional shared mobile app token for extra abuse protection (disabled if blank)
    pikaa_client_token: str = os.getenv("PIKAA_CLIENT_TOKEN", "").strip()

    # Model defaults
    default_groq_model: str = os.getenv("DEFAULT_GROQ_MODEL", "llama-3.3-70b-versatile").strip()
    default_gemini_model: str = os.getenv("DEFAULT_GEMINI_MODEL", "gemini-2.5-flash").strip()

    # Upstream endpoints
    groq_chat_url: str = "https://api.groq.com/openai/v1/chat/completions"
    gemini_base_url: str = "https://generativelanguage.googleapis.com/v1beta/models"

    # Free-tier rate limits
    rate_limit_per_minute: str = os.getenv("RATE_LIMIT_PER_MINUTE", "15/minute").strip()
    rate_limit_per_day: str = os.getenv("RATE_LIMIT_PER_DAY", "100/day").strip()

    # Security & networking limits
    allowed_origins: list[str] = field(
        default_factory=lambda: _parse_csv(os.getenv("ALLOWED_ORIGINS", ""))
    )
    max_request_bytes: int = int(os.getenv("MAX_REQUEST_BYTES", str(256 * 1024)))
    upstream_timeout_seconds: float = float(os.getenv("UPSTREAM_TIMEOUT_SECONDS", "60"))
    search_timeout_seconds: float = float(os.getenv("SEARCH_TIMEOUT_SECONDS", "12"))


settings = Settings()
