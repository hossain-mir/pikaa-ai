# Pikaa AI — FastAPI Backend

Production-ready Python FastAPI server for the **Pikaa AI** Android application with SSE streaming, automatic Groq-to-Gemini fallback, live web search with sanitized source links, and IP-based free-tier rate limiting.

## Endpoints

- `GET /health` — Service health, provider readiness flags, and active rate-limit policy.
- `POST /chat` — Accepts `{"messages": [...], "model": "llama-3.3-70b-versatile"}` (and Pikaa Android compatibility fields) and streams tokens via SSE (`text/event-stream`), falling back to Gemini automatically if Groq returns HTTP 429 or an upstream error.
- `POST /search` — Accepts `{"query": "..."}` and returns clean, deduplicated HTTPS web search results and source links.

## Local Development

```bash
cd backend
python3 -m venv .venv
source .venv/bin/activate
pip install -r requirements.txt
cp .env.example .env
# Add GROQ_API_KEY and GEMINI_API_KEY in .env
uvicorn main:app --reload --port 8000
```

## Deploy Free on Render.com

1. Push this repository to GitHub.
2. In Render Dashboard, click **New + -> Blueprint** and select the repo (`render.yaml` at the root automatically targets `backend/`).
3. Enter your `GROQ_API_KEY` and `GEMINI_API_KEY` in the Render Environment prompt.
4. Click **Apply** — Render builds and exposes your public HTTPS URL with `/health` monitoring.
