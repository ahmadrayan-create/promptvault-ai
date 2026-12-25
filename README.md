# PromptVault AI

A native Android (**Kotlin + Jetpack Compose, Material 3**) prompt engineering and evaluation bench built for **CS-281 Mobile Computing (Air University, Islamabad)**. Manage versioned prompt templates per user in Cloud Firestore, run live streaming evaluations through Firebase AI Logic with automatic model failover, and persist atomic latency-stamped output snapshots.

> **Specification reconciliation:** See [`SPEC_ADDENDUM.md`](SPEC_ADDENDUM.md) for the authoritative overrides superseding the original Flutter/REST PDF draft (stack, Google Sign-In, App Check, named Firestore database, Soft Light Bento theme, and locked latency hex palette).

---

## Key Features

- **Auth Gate (`AuthGateScreen`)**: Google Sign-In via Jetpack Credential Manager (`GetSignInWithGoogleOption` + silent `GetGoogleIdOption`), inline error card plus `SnackbarHost`, and an isolated local-only **Guest Mode** (`Room`) that gates live AI runs behind sign-in.
- **Prompt Library (`PromptLibraryScreen`)**: Real-time Firestore snapshot stream (`whereEqualTo("userId", uid)`), circular Google `UserAvatar` (Coil with initial fallback), persistent `OfflineStatusBanner`, search by title/version notes, category filter chips (`All`, `Coding`, `System`, `Marketing`, plus `Uncategorized` fallback for out-of-enum docs), manual rating + compact **AI Judge** badge (when evaluated), edit/test/delete actions with mandatory `AlertDialog` confirmation, and distinct empty states (`"Create your first prompt"` with zero prompts; **only** `"Reset Filter"` on filtered zero matches).
- **Create / Edit Form (`PromptFormScreen`)**: Collapsible **Draft from Idea** synthesizer card (optional persona & output-format chips, `RequestCoalescer`-guarded live Gemini JSON synthesis or local deterministic fallback in Guest Mode), inline **Assumptions made** & live `{{placeholder}}` chips, non-blocking completeness hints, validated trimmed title (`3–80` chars), category selector, multiline prompt body, optional version notes (`<= 500` chars), `1.0–5.0` **Manual Rating** slider (`0.5` steps) with TalkBack `stateDescription`, stale-doc existence guard, **Enhance from Critique** button (when critique exists), and **Save as New Version** draft mode preserving the original template untouched.
- **Evaluation & Test Bench (`TestBenchScreen`)**: Collapsible read-only template preview with quick **New from Idea** action, optional test input, `RequestCoalescer`-guarded streaming Gemini evaluation (`25s` primary / `30s` hard ceiling), monotonic `SystemClock.elapsedRealtime()` latency badge with live color sweep (`Fast` `<1000ms` `#059669`, `Moderate` `1000–2500ms` `#D97706`, `Slow` `>2500ms` `#DC2626`), 3-way error matrix, selectable output viewer, atomic **Save Snapshot**, plus **Rate with AI Judge** (separate nullable `judgeScore`/`judgeVerdict`/`judgeCritique`/`judgeLatencyMs`/`judgeModel`, never overwriting manual `rating`) and **Enhance from Critique** (opens `PromptFormScreen` as a new version).

### Manual Rating vs. AI Judge Score vs. Versioned Enhancement & Idea Synthesizer
- **Manual Rating (`rating`)**: Human-authored template quality score (`1.0–5.0`, step `0.5`) controlled solely on `PromptFormScreen`; AI calls never modify it.
- **AI Judge Score (`judgeScore`, `judgeVerdict`, `judgeCritique`)**: Independent structured-JSON rubric rating over `(promptText, testInput, modelOutput)` written via its own isolated Firestore write path (`isSaveJudgeAction()`) and Room update query.
- **Versioned Enhancement**: Critique-driven rewrite opens `PromptFormScreen` with `editingPromptId = null` (**Save as New Version**), separating reusable template rules from ephemeral `testInput` fixtures (`<<<EPHEMERAL_TEST_FIXTURE_DO_NOT_HARDCODE>>>`), auto-parameterizing leaked fixture entities into `{{placeholders}}` unless **Bind to this test fixture** is checked, auditing `{{variable}}` preservation/renames, and never silently overwriting the original prompt or manual `rating`.
- **Idea-to-Prompt Synthesizer**: Turns rough notes into an editable draft (`editingPromptId = null`) via Firebase AI Logic `Schema.obj` (with deterministic local fallback for Guest Mode or malformed JSON), extracting `{{variables}}` and assumptions without changing `firestore.rules`, Room `MIGRATION_1_2`, or auto-saving.
- **Stale-Judge & Error Hygiene**: Re-running `TestBenchScreen` clears active in-memory judge state (leaving persisted DB history intact until re-judged), changing `testInput` or `promptText` flags critique as stale before enhancement, and HTTP error mapping uses word-boundary regexes so numeric request IDs never trigger false `401`/`403` re-auth prompts.

> Deferred enhancements (`#17` prompt wording diff and `#18` rolling latency sparkline) are intentionally excluded pending CS-281 instructor sign-off — see [`SPEC_ADDENDUM.md`](SPEC_ADDENDUM.md#5-deferred-enhancements-requires-cs-281-instructor-approval).

---

## Verified Package Structure (`app/src/main/java` — 26 Kotlin files)

```text
app/src/main/java/com/example/
├── MainActivity.kt
├── data/
│   ├── local/
│   │   └── GuestPromptDatabase.kt
│   ├── model/
│   │   ├── IdeaSynthesisModels.kt
│   │   ├── JudgeModels.kt
│   │   └── PromptModels.kt
│   ├── network/
│   │   ├── AppCheckInitializer.kt
│   │   ├── ConnectivityMonitor.kt
│   │   └── GeminiEvalService.kt
│   └── repository/
│       ├── AuthController.kt
│       ├── FirestoreErrorHandler.kt
│       ├── GuestPromptRepository.kt
│       ├── PromptDataSource.kt
│       ├── PromptRepository.kt
│       └── SessionScopeHolder.kt
└── ui/
    ├── components/
    │   ├── GuestUpgradeDialog.kt
    │   ├── IdeaSynthesizerComponents.kt
    │   ├── JudgeComponents.kt
    │   └── PromptVaultComponents.kt
    ├── screens/
    │   ├── AuthGateScreen.kt
    │   ├── PromptFormScreen.kt
    │   ├── PromptLibraryScreen.kt
    │   └── TestBenchScreen.kt
    └── theme/
        ├── Color.kt
        ├── Shapes.kt
        ├── Theme.kt
        └── Type.kt
```

---

## System & Architecture Diagrams

> **Grounding & Repo Notes:**
> - **Authoritative overrides:** Where diagram labels reference the original CS-281 PDF draft (Flutter/Dart, Email/Password, direct REST + client API key, default Firestore DB), [`SPEC_ADDENDUM.md`](SPEC_ADDENDUM.md) supersedes it (native Kotlin + Jetpack Compose, Google Sign-In via Credential Manager, Firebase AI Logic + App Check, named Firestore database `R.string.firestore_database_id`, Soft Light Bento theme, and locked latency hex palette `#059669` / `#D97706` / `#DC2626`).
> - **Firebase config (`app/google-services.json`):** Present in this workspace for local builds; if missing in a fresh external clone, provision/supply it locally (do not commit API keys, keystore passwords, or signing credentials).
> - **Unverified live checks:** Runtime `gemini-3.5-flash-lite` failover against the active Spark/Blaze console plan badge and the six physical-device checks (Play Integrity release APK, live failover, airplane-mode/401–5xx matrix, `+10 min` clock skew, TalkBack walkthrough, and reduced-motion toggle) remain unverified pending [`MANUAL_VERIFICATION.md`](MANUAL_VERIFICATION.md).
> - **Asset availability:** Diagrams **01–03** are stored as vector PDFs only (`01_dfd-level-0.png`–`03_system-architecture.png` are not present in this repository); diagrams **04–08** are embedded below from `docs/diagrams/png/`.

### Vector PDF Downloads (`docs/diagrams/pdf/`)

| # | Diagram | Vector PDF | Notes |
| :--- | :--- | :--- | :--- |
| **01** | Context Diagram (DFD Level 0) | [`01_dfd-level-0.pdf`](docs/diagrams/pdf/01_dfd-level-0.pdf) | System boundary, external entities, and PDF-vs-repo override callout (PDF only; PNG export absent). |
| **02** | Functional Decomposition & Data Flow (DFD Level 1) | [`02_dfd-level-1.pdf`](docs/diagrams/pdf/02_dfd-level-1.pdf) | Six processes across `D1` Firestore, `D2` Room v2, and `D3` SharedPreferences (PDF only; PNG export absent). |
| **03** | Layered System Architecture & Package Map | [`03_system-architecture.pdf`](docs/diagrams/pdf/03_system-architecture.pdf) | Verified 26-file Kotlin package layout across UI, domain models, repositories, and infra (PDF only; PNG export absent). |
| **04** | Auth, Session Isolation & Firestore Rules v2 | [`04_auth-firestore-isolation.pdf`](docs/diagrams/pdf/04_auth-firestore-isolation.pdf) | Dual `auth:${uid}` / `guest:local` isolation, Guest upgrade flow, and 3 mutually exclusive rule update masks. |

### Architecture & Pipeline Diagrams (`docs/diagrams/png/`)

#### 04 — Auth, Session Isolation & Firestore Rules v2
![Auth, Session Isolation, and Firestore Rules v2 Flow](docs/diagrams/png/04_auth-firestore-isolation.png)
*Figure 4: `SessionCoordinatorViewModel` / `SessionScopeHolder` reset (`key(sessionKey)`), Guest vs. Google Sign-In upgrade gating (`GuestUpgradeDialog`: Cancel / Discard / Import), and server-side `firestore.rules` v2 validation with three mutually exclusive update masks (`isEditPromptAction()`, `isSaveSnapshotAction()`, `isSaveJudgeAction()`). Also available as [`04_auth-firestore-isolation.pdf`](docs/diagrams/pdf/04_auth-firestore-isolation.pdf).*

#### 05 — Streaming Evaluation, Failover & Atomic Snapshot Sequence
![Streaming Evaluation, Model Failover, and Atomic Snapshot Sequence](docs/diagrams/png/05_eval-atomic-snapshot-sequence.png)
*Figure 5: Rapid-tap coalescing (`RequestCoalescer`), `ConnectivityMonitor` pre-flight check, `gemini-4-hydrogen` (`25s`) → `600ms` backoff → `gemini-3.5-flash-lite` (`30s`) failover, fail-fast `400/401/403` handling, and transactional `saveSnapshot()` (`PromptNotFoundException` delete-race guard). Live failover billing remains pending verification in [`MANUAL_VERIFICATION.md`](MANUAL_VERIFICATION.md).*

#### 06 — Four-Screen Navigation & UI State Machine
![Four-Screen Navigation Graph and Guest/Auth UI State Transitions](docs/diagrams/png/06_screen-state-navigation.png)
*Figure 6: Strict four-screen `VaultRoute` graph (`AuthGateScreen`, `PromptLibraryScreen`, `PromptFormScreen`, `TestBenchScreen`) across authenticated (`VaultShell`) and isolated `guest:local` sessions, including loading skeletons, empty-state splits, and `GuestUpgradeDialog` transitions.*

#### 07 — Cloud Firestore vs. Local Room v2 Data Schema
![Cloud Firestore Document Contract vs. Local Room v2 Schema](docs/diagrams/png/07_data-model-schema-isolation.png)
*Figure 7: Side-by-side schema mapping for Cloud Firestore `prompts`, local Room v2 `guest_prompts` (`MIGRATION_1_2`), and `SharedPreferences` (`guest_seeded_v1`). Note: relationship labels in the original exported PNG slightly clip against the table borders; authoritative field rules live in [`SPEC_ADDENDUM.md`](SPEC_ADDENDUM.md) and [`firestore.rules`](firestore.rules).*

#### 08 — Idea-to-Prompt Synthesizer, AI Judge & Anti-Overfit Enhancer Pipelines
![Idea-to-Prompt Synthesizer, AI Judge, and Anti-Overfit Critique Enhancer Pipelines](docs/diagrams/png/08_ai-judge-enhancer-synthesis-pipeline.png)
*Figure 8: Three post-PDF AI workflows — **Lane A:** Idea-to-Prompt Synthesizer (`IdeaSynthesisPolicy`, live JSON or local deterministic fallback), **Lane B:** AI Judge Scoring (`AiJudgePolicy` → isolated `isSaveJudgeAction()`), and **Lane C:** Anti-Overfit Critique Enhancer (`EPHEMERAL_TEST_FIXTURE` sentinel, fixture-binding off by default, always saved as a new draft via `editingPromptId = null`).*

---

## Accessibility & Guarded Motion

- **TalkBack semantics:** Rating slider announces `"${rating} out of 5"` via `stateDescription`; filter chips announce selected state; icon actions and avatars carry explicit content descriptions.
- **Color-independent latency badges:** Every semantic pill pairs hex color (`#059669`, `#D97706`, `#DC2626`) with an icon (`Bolt` / `Schedule` / `WarningAmber`), explicit tier label (`Fast` / `Moderate` / `Slow`), and `{ms} ms`.
- **Reduced-motion guardrails:** Both micro-interactions — `TestBenchScreen` live latency color sweep (`animateColorAsState`) and `PromptLibraryScreen` zero-prompts ambient Create FAB halo (paused on `Lifecycle.Event.ON_STOP`) — detect `Settings.Global.ANIMATOR_DURATION_SCALE == 0f` and snap/stay static without blocking taps, Run, Save, Delete-confirm, or Save Snapshot.

---

## Firebase & App Check Setup

1. **Configuration files** (no API keys committed in source code):
   - `app/google-services.json` supplies Firebase project metadata and `R.string.default_web_client_id`.
   - `app/src/main/res/values/firebase_applet_config.xml` supplies `R.string.firestore_database_id` (named Cloud Firestore database; `(default)` is never used).
2. **App Check split (`AppCheckInitializer.kt`)** invoked in `MainActivity.onCreate()` before `setContent`:
   - **Debug (`BuildConfig.DEBUG == true`)**: reads optional `FIREBASE_APPCHECK_DEBUG_TOKEN` launch intent extra, persists it synchronously via `.commit()`, and installs `DebugAppCheckProviderFactory`.
   - **Release (`BuildConfig.DEBUG == false`)**: installs `PlayIntegrityAppCheckProviderFactory`.
3. **Debug vs. Release APK verification (device required):**
   - **Debug APK:** Install `./gradlew assembleDebug`, launch with your registered App Check debug token (or capture the generated token from Logcat and register it in Firebase Console -> App Check -> Debug tokens), then run one evaluation on `TestBenchScreen`.
   - **Release APK:** Enable **Play Integrity API** in Google Cloud Console, register your release signing SHA-256 fingerprint in Firebase Console, build a signed release APK/AAB, install on a Play-certified physical device, and verify a live Gemini call succeeds without `403` App Check errors.
4. **Security rules (`firestore.rules`)**:
   - Require `request.auth != null`, `userId == request.auth.uid`, and immutable `userId` on update.
   - Validate trimmed `title` (`3..80` chars), `category` in `["Coding", "System", "Marketing"]`, non-empty trimmed `promptText`, `rating` in `1.0..5.0` (`0.5` step), and `updatedAt <= request.time`.
   - Isolate three write paths: edit updates forbid snapshot and judge fields; snapshot updates permit only `lastOutput`, `lastLatencyMs`, and `updatedAt`; judge updates (`isSaveJudgeAction()`) permit only `judgeScore`, `judgeVerdict`, `judgeCritique`, `judgeLatencyMs`, `judgeModel`, and `updatedAt`.

---

## Build & Test Commands

### Android Build & Unit Tests
```bash
./gradlew testDebugUnitTest assembleDebug
```

### Firestore Security Rules Emulator Tests (port `8085`)
```bash
firebase emulators:exec --only firestore --project demo-no-project "node --test firestore.test.js"
```
> Note: `firebase.json` declares **one** named Firestore database matching `R.string.firestore_database_id` on `127.0.0.1:8085` (port `8080` is avoided). Debug logs (`*-debug.log`) are git-ignored.

---

## 2-Minute Viva Demo Checklist

1. **Auth Gate (0:00–0:20):** Sign in with Google via Credential Manager; show circular `UserAvatar` in the Library header.
2. **Library & Filters (0:20–0:45):** Filter by `Coding`, search a term with no matches to show `"Reset Filter"` only (no Create CTA), reset, and create a new prompt (`title`, `category`, `rating` slider).
3. **Live Evaluation & Snapshot (0:45–1:25):** Open `TestBenchScreen`, run a prompt, point out the streaming output and icon+text latency badge (`Fast`/`Moderate`/`Slow` + `ms`), then tap **Save Snapshot**.
4. **Write-Path Isolation & Delete (1:25–1:45):** Edit the prompt's wording/rating and confirm the saved snapshot persists unchanged; delete the test prompt via the mandatory `AlertDialog`.
5. **Sign-Out & Session Hygiene (1:45–2:00):** Sign out and confirm immediate return to `AuthGateScreen` with zero leaked prompts from the previous user.

---

## Model Failover & Billing Constraints

- Primary model: `gemini-4-hydrogen` (`ThinkingLevel.LOW`, `25s` primary timeout).
- Automatic fallback model: `gemini-3.5-flash-lite` (`ThinkingLevel.MINIMAL`, `30s` hard ceiling per request, `600ms` bounded backoff) on timeouts, HTTP `429`/`500`/`502`/`503`/`504`, or overload errors (never on `400`/`401`/`403`/App Check failures).
- **Billing status:** Both `gemini-4-hydrogen` and `gemini-3.5-flash-lite` are listed as requiring **no billing plan** in Firebase AI Logic documentation (image-generation models require Blaze). Because this build environment has no Android emulator/ADB, live device failover execution against the active Firebase project plan has **not** been executed here; use `GeminiEvalService.debugSimulatedPrimaryFault` (`SimulatedPrimaryFault.HTTP_429` / `HTTP_503`, ignored in release builds) on a connected device/emulator to verify runtime failover before demoing.
- **No secrets in repo:** Do not place API keys, keystore passwords, or release signing credentials in `README.md`, `SPEC_ADDENDUM.md`, or Kotlin source files.
