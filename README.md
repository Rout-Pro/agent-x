# AGENT X — Phase 2: Room database + Agent Builder

Native Android app (Kotlin + Jetpack Compose, Material 3). **Not a website, not a WebView.**

- Package: `com.gyan.agentx`, version 1.1.0 (code 2), minSdk 26, targetSdk 34.
- Stack: MVVM + Clean Architecture, Hilt 2.51.1 (kapt), Navigation Compose,
  DataStore Preferences, Room 2.6.1 (live — agents + chat history),
  Retrofit/OkHttp, WorkManager, Coroutines + Flow.
- Design: pure dark, liquid-glass surfaces, neon violet `#8B5CF6` + electric
  blue `#38BDF8`, Material vector icons only (no unicode glyph icons).

## Build (GitHub Actions — same route as Rout/Max)

This project ships WITHOUT `gradlew` / `gradle-wrapper.jar`. The workflow
`.github/workflows/build-apk.yml` installs Gradle 8.7 on the runner via
`gradle/actions/setup-gradle` and runs `gradle assembleDebug`. Upload this
folder to a repo, then Actions → "Build Agent X APK" → Run workflow.
The APK appears as artifact `AgentX-v1.1.0-phase2-apk`.

To build locally with Gradle installed instead, run
`gradle wrapper --gradle-version 8.7` once, then `./gradlew assembleDebug`.

## The 15 screens (Phase 2 changes)

1. **Splash** — animated AGENT X logo, routes by real state (onboarding → auth → dashboard).
2. **Onboarding** — 3 pages; Get Started persists onboarding-done in DataStore.
3. **Authentication** — sign-in/sign-up validate the form; cloud auth arrives in
   Phase 8 (Supabase), so "Continue as guest" works today. No login is faked.
4. **Main Dashboard** — greeting, real counts (agent count is now real from
   Room), quick actions to every screen, recent activity from the real log.
5. **My Agents** — the real agent list from Room. Tap opens configuration;
   the overflow menu offers Edit / Duplicate / Delete (delete asks first).
6. **Create Agent** — full form (name, role, instructions, model picker, 4 tool
   toggles, knowledge-access chips from the real Knowledge Base). Save really
   persists the agent to Room and returns to My Agents.
7. **Agent Configuration** — edits a real saved agent (all fields) and saves
   the changes to Room; shows a real error for an unknown agent id.
8. **Agent Chat Playground** — composer disabled with an honest "connect a provider
   in Phase 3" state. No fake AI replies.
9. **Task Center** — task lifecycle explainer + validated new-task dialog;
   execution arrives in Phase 5.
10. **Workflow Builder** — canvas shell; add/remove/reorder nodes in memory for
    real. Execution arrives in Phase 6.
11. **AI Model Settings** — Gemini / OpenAI-compatible / Local models with honest
    "Not connected — Phase 3" states; model choice persists in DataStore;
    connection test reports the honest state. Free-tier flags are accurate.
12. **Knowledge Base** — document names stored for real in DataStore; content
    indexing arrives in a later phase.
13. **Integrations** — toggles persist in DataStore; connection flows arrive in
    Phase 8 (Supabase) and later phases.
14. **Activity Logs** — real in-app events (navigation, settings, form actions)
    persisted locally and listed with timestamps; Clear works.
15. **App Settings** — theme (Pure Black / Midnight Dark, actually applied),
    notifications toggle, clear-all-data (really clears DataStore + logs), About.

## Honesty rules enforced in Phases 1–2

- Every visible button does something real (navigate, toggle a persisted setting,
  validate, or show an honest pending-state message).
- No fake API responses, no hardcoded simulated agent success.
- No API keys anywhere in source, config or logs. Phase 1 makes no network calls
  (INTERNET is declared in the manifest only for Phases 3/8).

## Phase 2: what is new

- Room database `agentx.db`: `agents` table (id, name, role, instructions,
  modelId, toolPermissions as a Set<String>, knowledgeAccess, createdAt,
  updatedAt) and `chat_messages` table (foreign key to agents, cascade delete)
  for the Phase 4 Playground's history storage.
- `AgentRepository` (domain interface) + Room implementation: live agent list
  and count, get by id, create / update / delete / duplicate.
- Agent Builder wired end to end: create, list, edit, duplicate, delete —
  all real, no seeded demo agents.

## What is NOT in Phase 2 (Phases 3–9)

- Phase 3: Gemini cloud integration (secure backend proxy).
- Phase 4: Agent Chat Playground live chat (history storage exists; chat UI
  is still disabled until Phase 3 connects a provider).
- Phase 5: Multi-agent orchestration engine.
- Phase 6: Workflow Builder execution.
- Phase 7: Local AI inference (llama.cpp).
- Phase 8: Supabase sync + security.
- Phase 9: Integration testing + release preparation.
