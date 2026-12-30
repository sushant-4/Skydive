# JARVIS X

**Intelligence. Automation. Control.**

A Kotlin + Jetpack Compose Android AI companion foundation.

## Included

- Premium dark Compose UI with animated AI core.
- Home, Assistant, Automation, Apps, and Settings destinations.
- Initial OpenAI-compatible AI backend client.
- Compose chat UI with asynchronous request, loading, and error states.
- No provider API key stored in the Android application.

## Requirements

- Android Studio with Android Gradle Plugin 8.7.3 support.
- JDK 17.
- Android SDK Platform 35.
- Android 10 (API 29) or newer device/emulator.

## Configure AI backend

Set `JARVIS_BACKEND_URL` in `gradle.properties` to your HTTPS backend origin. The app sends chat-completions requests to `/v1/chat/completions`. See `PHASE_2_AI_BACKEND.md` for the request/response contract and security requirements.

No backend is bundled and no API key is provided. The chat screen will show an explicit configuration/network error until a compatible backend is available.

## Build and run

1. Open this directory in Android Studio.
2. Sync Gradle.
3. Configure `JARVIS_BACKEND_URL` if a backend is available.
4. Run the `app` configuration on an Android 10+ device/emulator.

## Important status

The source files are prepared, but this environment did not have Gradle installed. Compilation, instrumentation, and device behavior remain unverified. Do not treat this as a signed production release APK.

## Multi-provider AI gateway

The `backend/` directory contains a Node.js 20+ gateway supporting Gemini, OpenAI, and Claude, plus automatic fallback. See `PHASE_2_AI_BACKEND.md` and `backend/README.md`. Configure `JARVIS_BACKEND_URL` and `JARVIS_BACKEND_TOKEN` in `gradle.properties` for local development. The token is packaged in the APK and is not production-grade authentication; use short-lived per-user auth before release.
