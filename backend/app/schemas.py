"""Strict Pydantic v2 request and response schemas for Pikaa AI Backend."""

from __future__ import annotations

from typing import Literal, Optional
from pydantic import BaseModel, Field, field_validator, model_validator

from app.config import ALLOWED_GEMINI_MODELS, ALLOWED_GROQ_MODELS, settings


class ChatMessage(BaseModel):
    role: Literal["system", "user", "assistant"]
    content: str = Field(..., min_length=1, max_length=16_000)

    @field_validator("content")
    @classmethod
    def strip_and_validate_content(cls, value: str) -> str:
        cleaned = value.strip()
        if not cleaned:
            raise ValueError("Message content must not be empty.")
        return cleaned


class ChatRequest(BaseModel):
    """
    Supports both standard OpenAI/Groq payload:
      { "messages": [{"role": "user", "content": "..."}], "model": "llama-3.3-70b-versatile" }
    and Pikaa Android CustomBackendProvider compatibility fields:
      { "prompt": "...", "history": [...], "system_instruction": "..." }
    """

    messages: list[ChatMessage] = Field(default_factory=list, max_length=50)
    model: str = Field(default=settings.default_groq_model, min_length=1, max_length=80)
    temperature: float = Field(default=0.7, ge=0.0, le=2.0)
    max_tokens: int = Field(default=2048, ge=1, le=8192)

    # Optional compatibility fields used by Pikaa Android CustomBackendProvider
    prompt: Optional[str] = Field(default=None, max_length=16_000)
    history: list[ChatMessage] = Field(default_factory=list, max_length=40)
    system_instruction: Optional[str] = Field(default=None, max_length=6_000)

    @field_validator("model")
    @classmethod
    def validate_model(cls, value: str) -> str:
        cleaned = value.strip()
        if cleaned in ALLOWED_GROQ_MODELS or cleaned in ALLOWED_GEMINI_MODELS:
            return cleaned
        # Fallback safely to the default Groq model rather than injecting untrusted model IDs
        return settings.default_groq_model

    @model_validator(mode="after")
    def normalize_messages(self) -> "ChatRequest":
        if not self.messages:
            built: list[ChatMessage] = []
            if self.system_instruction and self.system_instruction.strip():
                built.append(
                    ChatMessage(role="system", content=self.system_instruction.strip())
                )
            built.extend(self.history)
            if self.prompt and self.prompt.strip():
                built.append(ChatMessage(role="user", content=self.prompt.strip()))
            self.messages = built

        if not self.messages:
            raise ValueError("Request must include at least one message in 'messages' (or 'prompt').")

        total_chars = sum(len(m.content) for m in self.messages)
        if total_chars > 64_000:
            raise ValueError("Total conversation payload exceeds the 64,000 character limit.")

        return self


class SearchRequest(BaseModel):
    query: str = Field(..., min_length=1, max_length=300)
    max_results: int = Field(default=5, ge=1, le=10)

    @field_validator("query")
    @classmethod
    def strip_query(cls, value: str) -> str:
        cleaned = " ".join(value.split()).strip()
        if not cleaned:
            raise ValueError("Search query cannot be empty.")
        return cleaned


class SearchResultItem(BaseModel):
    title: str
    snippet: str
    url: str
    domain: str


class SourceLink(BaseModel):
    title: str
    url: str
    domain: str


class SearchResponse(BaseModel):
    query: str
    provider: str
    results: list[SearchResultItem]
    sources: list[SourceLink]


class HealthResponse(BaseModel):
    status: Literal["ok"] = "ok"
    service: str
    version: str
    providers: dict[str, bool]
    rate_limits: dict[str, str]


class ImageGenerationRequest(BaseModel):
    prompt: str = Field(..., min_length=1, max_length=1500)
    original_prompt: Optional[str] = Field(default=None, max_length=1000)
    enhance_prompt: bool = Field(default=True)
    aspect_ratio: Literal["1:1", "3:4", "4:3", "16:9"] = Field(default="1:1")
    width: int = Field(default=1024, ge=256, le=1536)
    height: int = Field(default=1024, ge=256, le=1536)
    image_base64: Optional[str] = Field(default=None, max_length=10_000_000)

    @field_validator("prompt")
    @classmethod
    def clean_prompt(cls, value: str) -> str:
        cleaned = " ".join(value.split()).strip()
        if not cleaned:
            raise ValueError("Image prompt cannot be empty.")
        return cleaned


class ImageGenerationResponse(BaseModel):
    image_base64: str
    enhanced_prompt: str
    provider: str
    is_edit: bool


class SyncRequest(BaseModel):
    app: str = Field(default="Pikaa AI", max_length=64)
    exportVersion: int = Field(default=1, ge=1, le=20)
    exportedAt: Optional[str] = Field(default=None, max_length=64)
    profile: dict = Field(default_factory=dict)
    preferences: dict = Field(default_factory=dict)
    conversations: list[dict] = Field(default_factory=list, max_length=500)
    notes: list[dict] = Field(default_factory=list, max_length=500)
    todos: list[dict] = Field(default_factory=list, max_length=500)


class SyncResponse(BaseModel):
    status: Literal["synced"] = "synced"
    synced_conversations: int
    synced_notes: int
    synced_todos: int
    server_timestamp: str
    message: str


