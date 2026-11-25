# HANIYA AI — Secure Backend Gateway

## Architecture Overview

```
Android App (Firebase Auth Token)
       ↓ (HTTPS with Bearer <id_token>)
Secure Backend Gateway
       ↓ (Verifies Firebase Token & checks quota)
Provider APIs (Groq, ElevenLabs, OpenAI)
```

## Security Guarantees
1. **Zero Provider Secrets in APK**: Neither Groq, OpenAI, nor ElevenLabs keys are ever bundled into the Android APK.
2. **Firebase Token Verification**: Every AI, Voice, and Image request requires a valid Firebase Auth ID Token.
3. **Quota & Rate Limiting**: The backend enforces per-user quotas (Free: 150/day, Pro: 1000/day, Admin: 10000/day).
4. **Credential Redaction**: Error messages and logs are sanitized to prevent secret leaks.

## Deployment Options

### 1. Render.com (Recommended Free Option — No Credit Card Required)
1. Push this `backend` folder to a GitHub repository.
2. In Render dashboard, click **New +** -> **Web Service**.
3. Connect your repository.
4. Set **Build Command**: `npm install`
5. Set **Start Command**: `npm start`
6. Select **Free** instance tier.
7. Under **Environment Variables**, add:
   - `GROQ_API_KEY`: your real Groq API key
   - `ELEVENLABS_API_KEY`: your real ElevenLabs API key
   - `FIREBASE_PROJECT_ID`: `humeira-ai`
8. Click **Deploy**. Render will generate a public HTTPS URL (e.g. `https://haniya-backend.onrender.com`).

### 2. Google Cloud Run
```bash
# Build & Deploy to Google Cloud Run
gcloud run deploy haniya-backend \
  --source . \
  --platform managed \
  --region us-central1 \
  --allow-unauthenticated \
  --set-env-vars GROQ_API_KEY="gsk_...",ELEVENLABS_API_KEY="..."
```

### 2. Docker / Local Testing
```bash
npm install
npm start
```
