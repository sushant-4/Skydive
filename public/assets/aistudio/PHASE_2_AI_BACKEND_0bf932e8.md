# JARVIS X — Phase 2: Multi-provider AI gateway

## Implemented

- Android chat client sends conversation turns and provider choice (`auto`, `gemini`, `openai`, `claude`).
- Compose provider selector in the Assistant screen.
- Backend gateway implemented with Node.js 20+ and built-in `fetch`.
- Gemini, OpenAI, and Anthropic adapters normalize responses to `{ "reply": "...", "provider": "..." }`.
- Automatic fallback order: Gemini → OpenAI → Claude (edit `answer()` in `backend/server.mjs` to change it).
- Gateway bearer-token authentication, request-size/message validation, no-store response headers, timeouts, and a basic in-memory per-IP rate limiter.
- Provider API keys are read only from backend environment variables.

## Run the gateway

Use Node.js 20 or newer. In a secure deployment environment, set variables shown in `backend/.env.example`, then run:

```bash
cd backend
node server.mjs
```

Configure at least one provider key. Set a random `JARVIS_CLIENT_TOKEN` of at least 24 characters. Deploy behind HTTPS; do not expose the gateway over plain HTTP on the public internet.

## Connect Android

Set in `gradle.properties` for local development:

```properties
JARVIS_BACKEND_URL=https://your-gateway.example
JARVIS_BACKEND_TOKEN=your-development-client-token
```

The app posts to `/v1/chat/completions`. The request includes `provider` and `messages`; the gateway returns `reply` and the provider that answered.

**Security warning:** Gradle BuildConfig values are packaged in the APK and can be extracted. The token property is only a convenient local-development placeholder, not a production authentication solution. Before public release, replace it with user sign-in and short-lived, revocable per-user access tokens (or a platform-supported secure session flow). Never put OpenAI, Gemini, or Anthropic provider keys in the Android project. Keep secrets in a backend secret manager.

## Production hardening still required

- Replace in-memory rate limiting with a shared store and edge/API gateway limits.
- Add user accounts, per-user quotas, token rotation/revocation, and abuse monitoring.
- Add TLS termination, request tracing, operational metrics, and redacted audit logs.
- Consider provider-specific data-retention settings and disclose data processing to users.
- Add tests for provider failures, malformed responses, timeouts, auth, and rate limiting.
- Add SSE streaming, Room-backed chat history, and structured tool calling in later milestones.

## Current status and limitations

This milestone is source implementation, not a verified production deployment. No provider credentials or hosted backend have been supplied, so live provider calls cannot be exercised from this project yet. The environment used to prepare the project does not include Gradle/Android SDK, so Android compilation and device testing remain unverified. The chat screen is not yet persisted, and the assistant does not execute Android device actions.
