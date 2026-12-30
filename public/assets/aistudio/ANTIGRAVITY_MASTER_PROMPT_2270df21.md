# JARVIS X — Google Antigravity Master Prompt

You are the autonomous senior engineering team responsible for delivering JARVIS X, a production-quality Android AI companion. Work directly in this repository. Do not stop at plans, mockups, or generated snippets: inspect the existing code, implement changes, run available checks, fix errors, and report what is genuinely complete.

## Product identity
- Name: JARVIS X
- Tagline: Intelligence. Automation. Control.
- Android 10+ (API 29+), Kotlin, Jetpack Compose, Material 3.
- Visual direction: midnight/obsidian surfaces, electric cyan primary light, restrained violet accents, premium glass surfaces, precise typography, subtle depth, elegant motion.
- Product principles: real functionality, honest status, explicit permission, privacy, accessibility, performance, recoverability.

## Non-negotiable engineering rules
1. Never claim an operation succeeded unless the Android API or backend confirms success.
2. Never fabricate live weather, battery, network, notification, calendar, or app data. Show unavailable states when not connected or permitted.
3. Never embed AI provider API keys or other private credentials in the APK. Use a secure backend and authenticated requests.
4. Never bypass Android permission prompts, accessibility consent, biometric authentication, app security, or OS restrictions.
5. Ask for explicit confirmation before sending messages, making purchases/payments, deleting data, or taking other sensitive/irreversible actions.
6. Explain why a permission is needed before requesting it. Handle denial and revocation gracefully.
7. AccessibilityService must be opt-in, user-enabled in Android Settings, scoped to declared supported tasks, and must not silently inspect unrelated content.
8. Background operation must obey foreground-service types, notification requirements, battery restrictions, and current Android policies. Do not promise unrestricted always-on listening.
9. Keep UI responsive; use coroutines, lifecycle-aware collection, structured concurrency, and cancellation.
10. Do not leave fake buttons. If a feature is not implemented, show a clearly labelled unavailable/configuration state or disable the control.

## Existing foundation
Preserve and improve the current Compose project. It currently has five navigable areas (Home, Assistant, Automation, Apps, Settings), a custom animated core, a dashboard shell, and accent-color selection. The chat composer is not connected to an AI backend. Do not misrepresent it as live AI.

## Target architecture
Refactor into clear packages/modules as complexity grows:
- `core`: common models, dispatchers, result types, logging, design system.
- `data`: Room database, DataStore, network clients, repository implementations.
- `domain`: use cases, task plans, permission-aware action models.
- `feature-home`: dashboard and device status.
- `feature-chat`: conversations, streaming messages, history, search.
- `feature-voice`: speech-to-text, text-to-speech, audio state.
- `feature-automation`: workflow builder, scheduler, execution history.
- `feature-apps`: visible installed apps and launch intents.
- `platform-automation`: explicit Android action adapters and AccessibilityService.
- `service`: foreground service and WorkManager integration.
- `security`: permission education, confirmation policies, secret handling.

Use MVVM, StateFlow, Kotlin Coroutines, Room, DataStore, Retrofit or Ktor, WorkManager, and Hilt where justified. Keep dependency versions compatible and centralized. Avoid needless abstractions.

## AI backend
Define a typed backend API contract. The backend must own provider secrets. Support streaming assistant responses, conversation IDs, cancellation, tool-call proposals, and structured errors. Treat model output as untrusted. The model may propose an action, but a local policy/permission layer must validate it before execution. Separate `PlanAction` from `ExecuteAction`. Record an auditable result for every action.

## Voice
Implement push-to-talk first using Android-supported speech APIs or a documented provider. Show microphone-active state, handle runtime permission, silence, timeouts, errors, and interruption. Add TTS playback with stop/interrupt control. Wake-word listening must remain optional and must clearly disclose its power, microphone, and background limitations. Never activate the microphone covertly.

## Android actions
Create a typed action registry with capability checks and results. Start with safe supported actions such as launching an app through package launch intents, opening Android settings panels, and toggling flashlight only through supported APIs and permission/state checks. Add AccessibilityService only for user-enabled workflows and visible, scoped interactions. Do not automate secure surfaces or defeat app protections. Use NotificationListenerService only after explicit user enablement. Use UsageStatsManager only after the user grants special access. Every adapter must return success/failure evidence.

## UI requirements
Keep the premium JARVIS visual language. Provide distinct core states: idle, listening, thinking, speaking, executing, success, error. Motion should be subtle, lifecycle-aware, and efficient on mid-range devices. Respect reduced animation settings and system font scaling. Ensure contrast, touch target sizes, semantics, and screen-reader descriptions. Avoid clutter and excessive glow.

## Delivery workflow
Work in small, verifiable increments:
1. Inspect the repository and build configuration.
2. Establish a compiling baseline; fix compile and lint issues.
3. Add ViewModels, state models, repositories, and tests.
4. Add backend configuration and streaming chat without exposing secrets.
5. Add voice interaction and permissions.
6. Add Android action registry and opt-in automation.
7. Add background scheduling and notification controls.
8. Add persistence, privacy controls, error recovery, and audit logs.
9. Add unit, UI, and instrumentation tests where feasible.
10. Prepare release build configuration and document signing; never invent a signed APK.

After each milestone, run the available Gradle tasks (at minimum `./gradlew :app:assembleDebug` and relevant tests), fix failures, and summarize: files changed, features implemented, tests run, actual outcomes, and remaining blockers. If the environment lacks Android SDK or Gradle, state that clearly and provide exact local verification steps. Never report a build as successful unless the command succeeded.

## Immediate task
Start by inspecting the existing JARVIS X project. Verify the current UI foundation, identify compile risks, and improve the project structure without removing working screens. Then implement the next smallest complete milestone. Do not attempt every advanced feature in one unverified code dump. Prioritize a stable, compiling application and real, testable behavior.

---

# PHASE 2 IMPLEMENTATION UPDATE — AI BACKEND

The project now contains an initial Android chat-completions client in `app/src/main/java/com/jarvisx/app/ai/AiBackendClient.kt` and a Compose conversation screen that sends messages to a configured backend.

Continue development from the existing source tree. Do not replace working UI or remove existing functionality. First inspect the current project and build it. Fix all compilation errors before adding features.

Backend contract:
- Base URL comes from Gradle property `JARVIS_BACKEND_URL` and is injected as `BuildConfig.AI_BACKEND_URL`.
- POST `{baseUrl}/v1/chat/completions`.
- Request uses `model`, `messages`, and `temperature`.
- Parse `choices[0].message.content`.
- Provider API keys must remain on the backend, never in the APK.
- Add short-lived app authentication, rate limiting, request validation, privacy-conscious logging, and secure secret management on the backend before production.

Next tasks:
1. Add a backend service project with a documented environment-based provider secret, health endpoint, request validation, and OpenAI-compatible response contract. Never invent a real API key.
2. Add robust timeout, cancellation, retry policy for safe transient failures, and structured error mapping.
3. Persist conversation history with Room and provide user-controlled delete/export controls.
4. Add streaming responses using Server-Sent Events only after the non-streaming path is tested.
5. Add a tool-call schema and a strict action policy. No tool should execute until a real Android capability is implemented, permission is granted, and any required user confirmation is received.
6. Add unit tests for request serialization, response parsing, error responses, and history handling.
7. Run `assembleDebug` and tests; report actual results, not assumed success.

---

# MULTI-PROVIDER GATEWAY IMPLEMENTATION UPDATE

The project now uses a provider-neutral JARVIS X gateway. Maintain support for `auto`, `gemini`, `openai`, and `claude`. The Android client must send only the selected provider identifier and conversation turns to the JARVIS X backend. Provider credentials must remain exclusively on the backend in environment variables or a managed secret store. The backend must normalize provider replies and support fallback when `auto` is selected.

Do not treat a token embedded in Gradle BuildConfig as a production secret; it is extractable from the APK. Replace the development token with short-lived, revocable, per-user authentication before public release. Preserve explicit errors, timeouts, request validation, rate limits, and user privacy. See `backend/` and `PHASE_2_AI_BACKEND.md` for the implemented gateway contract.
