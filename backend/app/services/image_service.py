"""Image Generation & Editing service with optional LLM prompt enhancement for Pikaa AI Backend."""

from __future__ import annotations

import base64
import hashlib
import logging
import urllib.parse

import httpx
from fastapi import HTTPException, status

from app.config import settings
from app.schemas import ImageGenerationRequest, ImageGenerationResponse

logger = logging.getLogger("pikaa.image_service")


async def _enhance_prompt(
    http_client: httpx.AsyncClient,
    raw_prompt: str,
    is_edit: bool,
) -> str:
    """Enhances short image prompts using Groq (primary) or Gemini (fallback)."""
    system_msg = (
        "Rewrite the user's image edit instruction into one concise, vivid visual editing prompt "
        "(under 45 words). Return ONLY the improved prompt text."
        if is_edit
        else "Expand the user's image idea into one vivid, detailed, high-aesthetic image prompt "
        "(under 50 words) covering composition, lighting, and atmosphere. Return ONLY the prompt."
    )

    if settings.groq_api_key:
        try:
            resp = await http_client.post(
                f"{settings.groq_base_url}/chat/completions",
                headers={
                    "Authorization": f"Bearer {settings.groq_api_key}",
                    "Content-Type": "application/json",
                },
                json={
                    "model": settings.default_groq_model,
                    "messages": [
                        {"role": "system", "content": system_msg},
                        {"role": "user", "content": raw_prompt},
                    ],
                    "temperature": 0.7,
                    "max_tokens": 140,
                },
                timeout=12.0,
            )
            if resp.status_code == 200:
                text = (
                    resp.json()
                    .get("choices", [{}])[0]
                    .get("message", {})
                    .get("content", "")
                    .strip()
                    .strip("\"'`")
                )
                if len(text) >= max(8, len(raw_prompt) // 2):
                    return text
        except Exception as exc:
            logger.warning("Groq prompt enhancement skipped: %s", exc)

    if settings.gemini_api_key:
        try:
            url = (
                f"{settings.gemini_base_url}/models/{settings.default_gemini_model}:generateContent"
                f"?key={settings.gemini_api_key}"
            )
            resp = await http_client.post(
                url,
                json={
                    "systemInstruction": {"parts": [{"text": system_msg}]},
                    "contents": [{"role": "user", "parts": [{"text": raw_prompt}]}],
                    "generationConfig": {"temperature": 0.7, "maxOutputTokens": 140},
                },
                timeout=12.0,
            )
            if resp.status_code == 200:
                candidates = resp.json().get("candidates", [])
                if candidates:
                    parts = candidates[0].get("content", {}).get("parts", [])
                    text = "".join(p.get("text", "") for p in parts).strip().strip("\"'`")
                    if len(text) >= max(8, len(raw_prompt) // 2):
                        return text
        except Exception as exc:
            logger.warning("Gemini prompt enhancement skipped: %s", exc)

    return raw_prompt


async def _call_gemini_image_edit(
    http_client: httpx.AsyncClient,
    prompt: str,
    image_base64: str | None,
) -> str | None:
    """Uses Gemini multimodal image model when GEMINI_API_KEY is configured."""
    if not settings.gemini_api_key:
        return None

    parts: list[dict] = [{"text": prompt}]
    if image_base64:
        cleaned_b64 = image_base64.split("base64,", 1)[-1].strip()
        parts.append(
            {
                "inlineData": {
                    "mimeType": "image/jpeg",
                    "data": cleaned_b64,
                }
            }
        )

    url = (
        f"{settings.gemini_base_url}/models/gemini-2.0-flash-exp-image-generation:generateContent"
        f"?key={settings.gemini_api_key}"
    )
    try:
        resp = await http_client.post(
            url,
            json={
                "contents": [{"role": "user", "parts": parts}],
                "generationConfig": {"responseModalities": ["TEXT", "IMAGE"]},
            },
            timeout=60.0,
        )
        if resp.status_code != 200:
            logger.warning("Gemini image endpoint returned HTTP %s", resp.status_code)
            return None
        candidates = resp.json().get("candidates", [])
        for cand in candidates:
            for part in cand.get("content", {}).get("parts", []):
                inline = part.get("inlineData") or part.get("inline_data")
                if inline and inline.get("data"):
                    return str(inline["data"])
    except Exception as exc:
        logger.warning("Gemini image request failed: %s", exc)
    return None


async def generate_or_edit_image(
    http_client: httpx.AsyncClient,
    payload: ImageGenerationRequest,
) -> ImageGenerationResponse:
    """Generates or edits an image with optional prompt enhancement."""
    is_edit = bool(payload.image_base64)
    effective_prompt = (
        await _enhance_prompt(http_client, payload.prompt, is_edit=is_edit)
        if payload.enhance_prompt
        else payload.prompt
    )

    if is_edit:
        edited_b64 = await _call_gemini_image_edit(
            http_client=http_client,
            prompt=effective_prompt,
            image_base64=payload.image_base64,
        )
        if edited_b64:
            return ImageGenerationResponse(
                image_base64=edited_b64,
                enhanced_prompt=effective_prompt,
                provider="Pikaa Backend · Gemini Vision Edit",
                is_edit=True,
            )
        raise HTTPException(
            status_code=status.HTTP_503_SERVICE_UNAVAILABLE,
            detail="Image editing requires GEMINI_API_KEY with image output enabled on this backend.",
        )

    # Text-to-image: try free HTTPS Flux endpoint first, then Gemini image fallback
    encoded = urllib.parse.quote(effective_prompt[:480], safe="")
    seed = int(hashlib.sha256(effective_prompt.encode("utf-8")).hexdigest()[:6], 16)
    free_url = (
        f"https://image.pollinations.ai/prompt/{encoded}"
        f"?width={payload.width}&height={payload.height}&nologo=true&seed={seed}&model=flux"
    )
    try:
        resp = await http_client.get(
            free_url,
            headers={"Accept": "image/*", "User-Agent": "PikaaAI-Backend/1.0"},
            follow_redirects=True,
            timeout=60.0,
        )
        if resp.status_code == 200 and len(resp.content) > 256:
            return ImageGenerationResponse(
                image_base64=base64.b64encode(resp.content).decode("ascii"),
                enhanced_prompt=effective_prompt,
                provider="Pikaa Backend · Flux Studio",
                is_edit=False,
            )
    except Exception as exc:
        logger.warning("Primary Flux HTTP image fetch failed: %s", exc)

    gemini_b64 = await _call_gemini_image_edit(
        http_client=http_client,
        prompt=effective_prompt,
        image_base64=None,
    )
    if gemini_b64:
        return ImageGenerationResponse(
            image_base64=gemini_b64,
            enhanced_prompt=effective_prompt,
            provider="Pikaa Backend · Gemini Image",
            is_edit=False,
        )

    raise HTTPException(
        status_code=status.HTTP_502_BAD_GATEWAY,
        detail="Upstream image generation providers are currently unavailable. Please retry shortly.",
    )
