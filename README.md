# AGENT X — v2.0.1: all 9 phases complete (slim build)

Native Android app (Kotlin + Jetpack Compose, Material 3). **Not a website, not a WebView.**

- Package: `com.gyan.agentx`, version 2.0.1 (code 4), minSdk 28, targetSdk 34.
  (minSdk 26 → 28 in Phase 7: the llama-android AAR declares minSdk 28 and
  AGP enforces it at manifest merge time.)
- Stack: MVVM + Clean Architecture, Hilt 2.51.1 (kapt), Navigation Compose,
  DataStore Preferences, Room 2.6.1 (live — agents, chat history, task runs,
  workflows), Retrofit/OkHttp + Gson (live — Gemini + OpenAI-compatible
  providers + Supabase), llama.cpp via `net.ladenthin:llama-android:6.0.0`
  (live — on-device GGUF inference, Phase 7, pure-Java API),
  WorkManager, Coroutines + Flow. JVM unit tests run in CI (Phase 9).
- Design: pure dark, liquid-glass surfaces, neon violet `#8B5CF6` + electric
  blue `#38BDF8`, Material vector icons only (no unicode glyph icons).

## Build (GitHub Actions — same route as Rout/Max)

This project ships WITHOUT `gradlew` / `gradle-wrapper.jar`. The workflow
`.github/workflows/build-apk.yml` installs Gradle 8.7 on the runner via
`gradle/actions/setup-gradle`, runs `gradle testDebugUnitTest` (the build
fails if a unit test fails), then runs `gradle assembleRelease`. Upload this
folder to a repo, then Actions → "Build Agent X APK" → Run workflow.
The APK appears as artifact `AgentX-v2.0.1-slim-apk` (the arm64 release
APK; see "Slim build (v2.0.1)" below).

To build locally with Gradle installed instead, run
`gradle wrapper --gradle-version 8.7` once, then `./gradlew testDebugUnitTest assembleRelease`.

## Slim build (v2.0.1)

v2.0.0 shipped as one 160 MB universal debug APK (44.6 MB classes.dex +
10.5 MB classes17.dex + both libjllama.so binaries at ~11 MB each).
GitHub's contents API rejected it (422 "too large") and remote storage
rejected it too (413 Payload Too Large), so there was no working download
link — only the in-chat attachment. v2.0.1 changes the packaging only;
no feature, screen or behavior changed:

- `release` build type: R8 `isMinifyEnabled` + `isShrinkResources`
  (rules in `app/proguard-rules.pro` — Gson DTO field keeps, the
  llama JNI binding keep, manifest entry points; Retrofit/Gson/Room/
  Hilt/OkHttp consumer rules already ship inside their own artifacts
  and are not duplicated).
- ABI splits (`arm64-v8a`, `x86_64`, no universal APK): each APK carries
  only one native library. The workflow uploads only the arm64 APK —
  that is what nearly all Android phones run.
- `resConfigs("en")`: only the default `values` resources exist, so
  nothing is dropped.
- The release build is signed with the **debug keystore** (no release
  key exists yet) — a debug-signed release build, not a Play Store
  release. It installs cleanly over v2.0.0 (same package, higher
  versionCode). The About screen reads the version from BuildConfig,
  so it shows 2.0.1 automatically.

## Setup (all credentials are the user's own — nothing is hardcoded)

**Gemini key (free):** open https://aistudio.google.com → "Get API key" →
create a key in a Google Cloud project → in the app open AI Model Settings →
paste the key under "Gemini (Google)" → Save key → "Test connection".
The key stays on the phone only, is shown masked (••••last4) and is never
logged. Without a key (or a downloaded local model) the Chat Playground
says so honestly instead of faking replies.

**OpenAI-compatible:** same screen — enter the provider base URL
(e.g. `https://api.openai.com/v1`) and your own key, then "Test connection".

**Supabase (optional, for sign-in + agent sync):**
1. Create a free project at https://supabase.com (Project URL + anon key are
   in Project Settings → API).
2. In the app open Integrations → paste the Project URL and anon key →
   "Save project" → "Test connection".
3. In Supabase open the SQL Editor and run the setup SQL shown in
   Integrations ("Supabase setup — one-time SQL", with a Copy button). It
   creates the `agents` table and enables Row Level Security with a
   per-user policy. The app cannot create the table for you.
4. In the app open Authentication → Sign up (or Sign in) with an email and
   password. If your project has email confirmation on, confirm the email
   first, then sign in.
5. Back in Integrations → "Sync now". Agents upload/download by id with
   the newer `updatedAt` winning; sync never deletes anything and
   everything keeps working offline without Supabase.

**Local AI (optional, fully offline):** AI Model Settings → "Local
(on-device)" → Download one of the 4 verified GGUF models (SmolLM2 360M,
Qwen2.5 0.5B/1.5B/3B — Apache 2.0, from Hugging Face). Downloads start
only when you tap Download. Load the model to chat offline. Phones need
3 GB+ RAM for the smallest model. Caveat: on-device inference is wired
through the verified llama-android 6.0.0 AAR and the code
paths are real, but it has not been run on a real phone yet.

## The 15 screens (v2.0.0)

1. **Splash** — animated AGENT X logo, routes by real state (onboarding → auth → dashboard).
2. **Onboarding** — 3 pages; Get Started persists onboarding-done in DataStore.
3. **Authentication** — Phase 8: LIVE Supabase sign-up / sign-in / sign-out
   when a project is configured in Integrations (GoTrue, session stored in
   DataStore, signed-in email shown in Settings). Without a project it
   validates the form and honestly says cloud sign-in needs one;
   "Continue as guest" works fully offline. No login is faked.
4. **Main Dashboard** — greeting, real counts (agent, task and workflow
   counts are all real from Room), quick actions to every screen, recent
   activity from the real log.
5. **My Agents** — the real agent list from Room. Tap opens configuration;
   the overflow menu offers Edit / Duplicate / Delete (delete asks first).
6. **Create Agent** — full form (name, role, instructions, model picker, 4 tool
   toggles, knowledge-access chips from the real Knowledge Base). Save really
   persists the agent to Room and returns to My Agents.
7. **Agent Configuration** — edits a real saved agent (all fields) and saves
   the changes to Room; shows a real error for an unknown agent id.
8. **Agent Chat Playground** — LIVE. Pick an agent (from Room) and chat:
   replies stream in token by token, messages persist in Room, the agent's
   instructions are the system prompt, Stop really cancels, Copy on every
   message, Regenerate on the last assistant reply, honest error bubbles
   with Retry. Without a provider key the composer stays disabled and says so.
9. **Task Center** — Phase 5: LIVE. Create a task with a goal and an
   ordered agent chain (tap agents in order, max 5, or "Suggest chain" by
   role: Researcher → Analyst → Writer). Each step is a real provider call
   with that agent's instructions and model; the previous step's real output
   becomes context for the next. 120s timeout per step, one automatic retry
   on transient errors, up to 2 retries per step, Cancel really cancels,
   tool-use approval dialog before steps whose agent holds tool permissions,
   failure dialog (Retry / Skip / Stop), runs persist in Room with real
   status and resumable failed runs. Without a provider key it says so.
10. **Workflow Builder** — Phase 6: LIVE. Workflows persist in Room; the
    canvas edits the saved graph directly (add/remove/reorder nodes, assign
    an agent to Research/Analyst/Writer nodes, rename/delete workflows).
    Run executes nodes in order: Trigger starts it, agent nodes run real
    provider calls, Output presents the accumulated result. Live per-node
    status, Cancel, retry, run history with expandable node outputs.
11. **AI Model Settings** — Gemini (free key from Google AI Studio, pasted by
    the user, stored masked in DataStore, real connection test via models.list)
    + OpenAI-compatible (user-entered base URL + key, real /models test) +
    Local (Phase 7, LIVE — real on-device llama.cpp inference: 4 verified
    GGUF models, download/pause/resume/cancel/delete, load/unload, device
    RAM + storage compatibility checks, Local AI master switch). Real per-day
    usage from provider usageMetadata ("Today: N requests, M tokens").
    Free-tier flags accurate — Gemini 1.5 Pro is paid and is labelled paid,
    never free.
12. **Knowledge Base** — document names stored for real in DataStore; content
    indexing arrives in a later phase.
13. **Integrations** — Phase 8: the Supabase card is LIVE (project URL +
    anon key, masked, Paste buttons, Save/Remove, real connection test,
    one-time setup SQL with Copy button, manual "Sync now" with real
    progress + result + last-sync time). Other integrations are still
    toggles only; their connection flows arrive in later phases.
14. **Activity Logs** — real in-app events (navigation, settings, form actions)
    persisted locally and listed with timestamps; Clear works.
15. **App Settings** — Account card (signed-in email or guest mode, real
    Sign out), theme (Pure Black / Midnight Dark, actually applied),
    notifications toggle, clear-all-data (really clears DataStore + logs),
    About (v2.0.0 with the full feature summary).

## Honesty rules enforced in Phases 1–9

- Every visible button does something real (navigate, toggle a persisted setting,
  validate, or show an honest pending-state message).
- No fake API responses, no hardcoded simulated agent success.
- No API keys anywhere in source, config or logs. Provider keys and the
  Supabase project are entered by the user, stored in DataStore on the device
  only, shown masked (••••last4), and never logged. Usage numbers come from real
  provider usageMetadata — zeros until the first real call.

## Phase 2: what is new

- Room database `agentx.db`: `agents` table (id, name, role, instructions,
  modelId, toolPermissions as a Set<String>, knowledgeAccess, createdAt,
  updatedAt) and `chat_messages` table (foreign key to agents, cascade delete)
  for the Phase 4 Playground's history storage.
- `AgentRepository` (domain interface) + Room implementation: live agent list
  and count, get by id, create / update / delete / duplicate.
- Agent Builder wired end to end: create, list, edit, duplicate, delete —
  all real, no seeded demo agents.

## Phases 3+4: what is new

- `AiProvider` implementations: `GeminiProvider` (REST v1beta, `x-goog-api-key`,
  `generateContent` + SSE `streamGenerateContent`, `models.list` connection
  test) and `OpenAiCompatibleProvider` (`/chat/completions` + SSE streaming +
  `/models` test, user-entered base URL). Streaming is a real cancellable
  `callbackFlow` — cancelling cancels the HTTP call.
- Provider errors are mapped to honest messages (bad key, quota 429, server
  errors, network failures). A failed call never shows a fake reply.
- `AiProviderRegistry` resolves the provider for a model id; `UsageTracker`
  records real prompt/completion tokens per day in DataStore.
- Chat Playground is live: agent picker, model chips wired to the real call,
  agent instructions as system prompt, history sent as context, Room
  persistence (streaming reply grows in place via `@Update`), Stop / Copy /
  Regenerate / Retry / Clear chat all real.
- Model catalog fixed: Gemini 2.0 Flash-Lite + 1.5 Flash added; Gemini 1.5 Pro
  is now correctly labelled paid (not free).

## Phases 5+6: what is new

- Orchestration engine (`agents/orchestration/`): `TaskPlanner` (chain
  validation, max 5 steps, role-based suggested chain), `AgentSelector`
  (agent → real configured provider, or an honest reason), `TaskExecutor`
  (one real provider call per step, 120s timeout, transient/permanent error
  classification), `ResultCollector` (previous outputs become next-step
  context; final result is the last real output), `ErrorHandler`
  (transient = network/5xx/timeout only — bad keys and quota never
  auto-retry), `ExecutionStateManager` (every status transition persisted
  to Room immediately), `OrchestrationEngine` (sequential task + workflow
  execution, resumable runs, tool-approval and failure-decision callbacks).
- Room database v2: `task_runs` + `task_steps` (FK cascade), `workflows` +
  `workflow_nodes` (FK cascade) + `workflow_runs` + `workflow_steps`
  (FK cascade). `TaskRunRepository` + `WorkflowRepository` (domain
  interfaces) with Room implementations; Dashboard task/workflow counts are
  now real from Room.
- Honesty rules for execution: a step shows done ONLY when its provider
  call returned a real response; failures show the real error; the Final
  Result appears only when every step actually succeeded (or the run is
  honestly marked Partial/Failed); tool approval is asked before a step
  whose agent holds tool permissions, and a denied step runs without the
  tools and says so — never claims a tool ran.

## Phase 7: what is new

- **Real on-device inference.** `net.ladenthin:llama-android:6.0.0` (AAR from
  Maven Central — prebuilt llama.cpp native libraries for arm64-v8a + x86_64,
  verified to exist before adding). Pure-Java API, called directly — the
  Kotlin facade was removed because it is compiled with Kotlin 2.4.21
  and its stdlib/coroutines metadata broke Room's kapt build. No vendored
  C++ tree, no NDK build in this repo.
  The AAR requires minSdk 28, so the app's minSdk moved 26 → 28.
- `LocalAIProvider` implements the same `AiProvider` contract as Gemini, so
  the Chat Playground and the orchestration engine use a local model exactly
  like a cloud model — including streaming tokens. A local model loads on
  demand when a chat starts; if it is not downloaded, the error says so
  honestly instead of faking a reply.
- **Local model catalog** (`ai/LocalModelCatalog.kt`): 4 real Apache 2.0 GGUF
  models, every download URL verified HTTP 200 before it was added:
  SmolLM2 360M Q8_0 (369 MB, needs 3 GB RAM), Qwen2.5 0.5B Q4_K_M (469 MB,
  3 GB), Qwen2.5 1.5B Q4_K_M (1.0 GB, 4 GB), Qwen2.5 3B Q4_K_M (2.0 GB,
  6 GB). The old gated Llama 3.2 3B entry was removed — its download cannot
  be verified without a Hugging Face token.
- **Download management** (`ai/LocalModelManager.kt`): OkHttp streaming
  download with HTTP Range resume — real Download / Pause / Resume / Cancel
  (cancel deletes the partial file) / Delete. DownloadManager was not used:
  it has no public pause API and cannot resume after remove(). Progress,
  pause and failure states persist in DataStore and survive app restarts;
  a partial file resumes from where it stopped. Downloads never start
  without the user tapping Download.
- **Device compatibility** (real): total/available RAM via
  `ActivityManager.MemoryInfo`, free space via `StatFs`, models-on-disk size
  from the actual files. The Download button is disabled with the honest
  reason when the device lacks the RAM or the free space. The Local AI
  master switch really disables the local provider (and unloads the model).
- **Load/unload state machine**: load a downloaded model (2048-token
  context, up to 4 threads), unload it, loaded/unloaded status, approximate
  memory used while loaded (measured from the available-RAM delta at load
  time). Local chat works offline once a model is loaded.
- Playground and orchestration are local-aware: the composer is enabled
  only when the selected local model is downloaded; banners say exactly
  what is missing (disabled / not downloaded yet); `AgentSelector` refuses
  a local agent whose model is not downloaded, with the honest reason.

## Phase 8: what is new

- **Supabase client layer** (`integrations/supabase/`): Retrofit/OkHttp
  service for GoTrue auth (`signup`, `token?grant_type=password`,
  `token?grant_type=refresh_token`, `logout`) and PostgREST on the `agents`
  table (`GET/POST/PATCH` with `apikey` + `Authorization: Bearer` headers).
  The Retrofit instance is built lazily from the user's own saved project
  URL; nothing about Supabase is hardcoded.
- **Credentials from the user only:** Project URL + anon key fields in the
  Integrations Supabase card — masked display (••••last4), Paste buttons,
  Save/Remove, never logged. Without a project, the Supabase card and the
  Auth screen honestly say "Not configured".
- **Auth:** with a project configured, the Auth screen offers real Supabase
  sign-up / sign-in / sign-out (GoTrue); the session token is stored in
  DataStore; the signed-in email shows in Settings → Account. Guest mode
  keeps working exactly as before. Email confirmation is handled honestly:
  when the project has it on, sign-up says "check your email, then sign in".
- **Sync:** when signed in AND a project is configured, "Sync now" in
  Integrations uploads local-only and locally-newer agents and downloads
  remote-only and remotely-newer ones (merge by id, `updatedAt` wins —
  pure logic in `SupabaseSync.planSync`, unit tested). Real progress,
  real counts, last-sync time. Sync is additive, never deletes anything,
  and never blocks local use — everything works fully offline without
  Supabase. A 401 refreshes the session once, then asks the user to sign
  in again.
- **Setup guidance in-app:** the Integrations Supabase card shows the exact
  SQL to run once in the Supabase SQL Editor (creates the `agents` table
  and enables Row Level Security with a per-user `auth.uid() = owner_id`
  policy), with a Copy button. The app itself cannot create the table —
  the UI says so.
- **Security:** tokens/keys are never logged and never put in the APK;
  requests carry the user's own JWT so RLS applies server-side.

## Phase 9: what is new

- **JVM unit tests** (`app/src/test/`): 8 test files, pure-logic coverage —
  `AgentValidatorTest`, `AiErrorsTest` (error mapping + history
  normalization), `ConvertersTest` (Set/List JSON round-trip, incl. special
  characters and invalid-JSON fallback), `TaskPlannerTest` (chain
  validation + role ordering), `ResultCollectorTest` (context building +
  final result), `UsageTotalsTest` (per-day reset logic, extracted into the
  pure `applyUsage` function in `domain/model/UsageTotals.kt`),
  `LocalModelCatalogTest` (URL/size/RAM sanity on catalog data only — no
  network in tests), `SupabaseSyncTest` (merge plan in every direction +
  row round-trip). Tests run in CI: the workflow runs
  `gradle testDebugUnitTest` before `assembleDebug` and fails the build
  when a test fails.
- **Release prep:** version 2.0.0 (code 3); workflow artifact renamed to
  `AgentX-v2.0.0-apk`; this README rewritten as the complete v2.0.0
  feature list + setup notes; the in-app About screen shows v2.0.0 with
  the real package name and a full feature summary. Final self-check:
  every screen's navigation and empty/error states were walked statically
  for dead ends (no new features, just correctness). **v2.0.1** is the
  same app repackaged slim (R8 + per-ABI APKs, debug-signed release) —
  see "Slim build (v2.0.1)" above.

## What is still honestly pending (after v2.0.0)

- **Local AI on a real phone:** on-device inference is wired through the
  verified llama-android 6.0.0 AAR, but it has never been run
  on a real phone yet — first real load/chat is still unproven.
- **Knowledge Base content indexing:** only document names are stored;
  agents do not read document contents yet.
- **Other integrations:** Google Drive, Slack, GitHub, Notion and Zapier
  are toggles only — their connection flows are later phases.
- **Supabase Edge Functions:** not used; the app talks to GoTrue +
  PostgREST directly.
- **No Play-signed release build yet:** v2.0.1 ships as a debug-signed
  release APK from GitHub Actions; a properly signed (release-key)
  build is a separate step.
