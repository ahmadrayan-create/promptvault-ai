# PromptVault AI — Specification Addendum & Reconciliation Ledger

**Date:** 2026-12-24  
**Course:** CS-281 Mobile Computing (Air University, Islamabad)  
**Supersedes:** `PromptVault_AI___Master_Project_Specification___Syllabus_Blueprint_3d3effbb.pdf` (§3–5, §9–10.3) and earlier dark-slate UI defaults  
**Scope:** Reconciles every specification contradiction between the locked pre-build PDF and the checked-in Android codebase.

---

## 1. Authoritative Overrides (PDF §3–5 & Visual Defaults)

| Area | Original PDF / Earlier Draft | Implemented Override | One-Line Justification |
| :--- | :--- | :--- | :--- |
| **Client Stack** | Flutter & Dart (Android target) | **Kotlin + Jetpack Compose (Material 3)** | Aligns with the native Android project template, Compose state management (`StateFlow` + `collectAsStateWithLifecycle`), and Firebase Android BoM `35.1.0`. |
| **Authentication** | Firebase Auth Email/Password + optional password-reset trigger | **Google Sign-In via Jetpack Credential Manager** (`GetSignInWithGoogleOption` / silent `GetGoogleIdOption`) + optional local-only Guest Mode (Room). **Password-reset is explicitly struck/waived.** | Backend provisions Google Sign-In identity provider via Credential Manager; passwordless OAuth removes password-reset surface and credential handling risks. |
| **AI Inference & Security** | Direct HTTPS JSON POST via Dart `http` + client API key | **Firebase AI Logic (`Firebase.ai`) + Firebase App Check** (`DebugAppCheckProviderFactory` in debug, `PlayIntegrityAppCheckProviderFactory` in release). Zero client API keys. | Eliminates embedded client API keys, attests requests via App Check, and streams responses with `gemini-4-hydrogen` (`ThinkingLevel.LOW`) -> `gemini-3.5-flash-lite` (`ThinkingLevel.MINIMAL`) failover. |
| **Firestore Instance** | Default `(default)` Cloud Firestore database | **Named Cloud Firestore database** resolved via `R.string.firestore_database_id` (`ai-studio-android-promptva-69c33a38-6dc7-4bef-9d8d-6c758f17e9fb`). | Hosted backend provisions a dedicated named database; `(default)` is unprovisioned. |
| **Visual Theme** | Earlier dark-slate concept / no color lock in PDF | **Soft Light Bento + Frosted Glass** (`Color.kt`): `#C9DDF6` (`SkyMist`) -> `#E5DDF8` (`LavenderHaze`) -> `#F5F7FC` (`CloudSurface`), primary `#4641D9` (`IndigoPrimary`), frosted cards `#EFFFFFFF`, hairline `#DCE5F4`. | High-contrast daylight readability with editorial hierarchy (`Plus Jakarta Sans` + `JetBrains Mono` for latency/version/code blocks). |
| **Semantic Latency Palette** | Conflicting drafts (`#10B981`/`#F59E0B`/`#EF4444` vs `#059669`/`#D97706`/`#DC2626`) | **Locked solely to `#059669` (`< 1000 ms`), `#D97706` (`1000–2500 ms`), `#DC2626` (`> 2500 ms`).** | Stronger WCAG text contrast on pastel pill backgrounds (`#ECFDF5`, `#FFFBEB`, `#FEF2F2`); conflicting hex constants removed from `Color.kt`. |
| **Latency Timing API** | Dart `Stopwatch` | **Android `SystemClock.elapsedRealtime()`** | Monotonic elapsed time immune to wall-clock adjustments during live streaming runs. |
| **App Check Release Provider** | Earlier `RecaptchaAppCheckProviderFactory` draft | **`PlayIntegrityAppCheckProviderFactory`** when `!BuildConfig.DEBUG`; **`DebugAppCheckProviderFactory`** with synchronous `.commit()` when `BuildConfig.DEBUG`. | Uses native Android Play Integrity attestation for production builds while preserving launch-intent debug tokens in debug/emulator runs. |
| **Guest Sandbox** | Not in original PDF | **Isolated Room database (`GuestPromptDatabase`)** under `guest:local` session key; AI evaluation gated behind Google Sign-In. | Lets reviewers browse CRUD UX offline without contaminating Cloud Firestore or bypassing auth gates. |
| **Planning Doc Stray Widget** | `implementation_plan (2).md` reportedly contained Flutter `AnimatedContainer` | File **`implementation_plan (2).md` is not present** in the workspace; production UI uses native Compose APIs (`AnimatedContent`, `animateContentSize`, `AnimatedVisibility`, `animateColorAsState`). | Verified by workspace `find` and `grep` scan. |

---

## 2. Complete Section-by-Section PDF Self-Audit (§1–§11)

Every requirement from `PromptVault_AI___Master_Project_Specification___Syllabus_Blueprint_3d3effbb.pdf` is accounted for below. No requirement is silently dropped; anything requiring console/device execution or deferred pending instructor sign-off is flagged explicitly.

| PDF § | Requirement | Status | File / Rule Pointer or Flag |
| :--- | :--- | :--- | :--- |
| §1 | Cross-platform Flutter & Dart app with zero-ambiguity scope lock | **Substituted** | Native Kotlin + Jetpack Compose (`app/src/main/java/com/example/`) — see §1 table above |
| §2.1–2.2 | Individual mobile prompt template manager with per-user isolation | **Implemented** | `PromptLibraryScreen.kt`, `PromptRepository.kt`, `firestore.rules` |
| §2.3 | Strict individual work; compact, explainable 4-screen architecture | **Implemented** | 4 screens only: `AuthGateScreen`, `PromptLibraryScreen`, `PromptFormScreen`, `TestBenchScreen` |
| §3 | Presentation layer (Flutter Material UI → Jetpack Compose M3) | **Substituted** | `ui/theme/{Color,Shapes,Theme,Type}.kt`, `ui/screens/*.kt`, `ui/components/*.kt` |
| §3 | Auth layer: Email/Password + session persistence across restarts | **Substituted** | Google Sign-In via Credential Manager (`AuthController.kt`, `AuthGateScreen.kt`) |
| §3 | Auth layer: Optional password-reset trigger | **Waived** | Explicitly struck; passwordless Google OAuth has no password reset |
| §3 | Persistence layer: Single top-level `prompts` Firestore collection | **Implemented** | `PromptRepository.kt` (named DB `R.string.firestore_database_id`), `firebase-blueprint.json` |
| §3 | Inference layer: Direct HTTPS JSON POST + client API key + Dart `Stopwatch` | **Substituted** | `GeminiEvalService.kt` (Firebase AI Logic + App Check + `SystemClock.elapsedRealtime()`) |
| §4.1 | Screen 1: Sign In/Register toggle, email+password w/ visibility toggle | **Substituted** | Google Sign-In + optional isolated Guest Mode (`AuthGateScreen.kt`, `GuestUpgradeDialog.kt`) |
| §4.1 | Screen 1: Auto-routing on session state, sign-out in chrome, clear inline/snackbar errors | **Implemented** | `MainActivity.kt`, `AuthGateScreen.kt` (`Scaffold` + `SnackbarHost`), `PromptLibraryScreen.kt` |
| §4.2 | Screen 2: Real-time Firestore stream, search bar (title/notes), category pills (`All`, `Coding`, `System`, `Marketing`) | **Implemented** | `PromptLibraryScreen.kt`, `PromptModels.kt` (adds `Uncategorized` fallback pill) |
| §4.2 | Screen 2: Cards (title, category, rating, version note, latency badge) + Edit/Test/Delete + FAB | **Implemented** | `PromptLibraryScreen.kt`, `PromptVaultComponents.kt` (`LatencyBadge`, `FloatingCreateDock`) |
| §4.2 | Screen 2: Mandatory Delete `AlertDialog` confirmation + undo-free confirmation snackbar | **Implemented** | `PromptLibraryScreen.kt` (`confirm_delete_prompt_button` → `"Deleted \"${prompt.title}\"."`) |
| §4.3 | Screen 3: Validated Title, Category dropdown, multiline Prompt Body, Version Notes | **Implemented** | `PromptFormScreen.kt`, `PromptModels.kt` |
| §4.3 | Screen 3: Rating slider (`1.0–5.0` in `0.5` steps w/ live numeric readout), Save lock | **Implemented** | `PromptFormScreen.kt` (`prompt_rating_slider` + TalkBack `stateDescription`) |
| §4.4 | Screen 4: Read-only preview + version note, optional Test Input, Run spinner lock | **Implemented** | `TestBenchScreen.kt`, `GeminiEvalService.kt#RequestCoalescer` |
| §4.4 | Screen 4: Live latency (`ms`), selectable output viewer (`SelectionContainer`), snapshot-only save | **Implemented** | `TestBenchScreen.kt`, `PromptRepository.kt#saveSnapshot` (`.update()` + `FieldValue.serverTimestamp()`) |
| §5 | Schema: `userId`, trimmed `title` (`3–80`), `category` enum, `promptText`, `versionNotes`, `rating` (`1.0–5.0`/`0.5`), nullable `lastOutput`/`lastLatencyMs`, server `updatedAt` | **Implemented** | `PromptModels.kt`, `PromptRepository.kt#PromptPayloadBuilder`, `firestore.rules`, `firestore.test.js` |
| §6.1 | Journey 1: First-time onboarding (Email/Password Register → empty Library) | **Substituted** | Google Sign-In first-run → empty Library with `"Create your first prompt"` CTA |
| §6.2–6.5 | Journeys 2–5: Create/categorize, eval/snapshot, edit/delete, sign-out cross-user isolation | **Implemented** | Verified in `DEMO_SCRIPT.md`, `PromptVaultHardeningTest.kt`, and `firestore.test.js` |
| §7 | Offline / intermittent network handling without crash | **Implemented (Unit) / Unverified on device** | `ConnectivityMonitor.kt`, `OfflineStatusBanner`; airplane-mode switch in `MANUAL_VERIFICATION.md` #3 |
| §7 | 429 / 401 / 403 / 5xx diagnostic handling without exposing secrets | **Implemented (Unit) / Unverified on device** | `GeminiFailoverPolicy.mapToUserError`; device 401–5xx check in `MANUAL_VERIFICATION.md` #3 |
| §7 | Double-tap lock on Save and Run Prompt | **Implemented** | `isSaving` lock (`PromptFormScreen.kt`), `isRunning` + `RequestCoalescer` (`TestBenchScreen.kt`) |
| §7 | Empty search/filter state with one-tap Reset Filter | **Implemented** | `PromptLibraryScreen.kt` (hides Create dock on filtered zero-matches) |
| §7 | Screen rotation / backgrounding mid-request + lifecycle disposal | **Implemented** | `ViewModel` + `StateFlow`, `SessionScopeHolder`, `ON_STOP` pause on idle halo |
| §7 | Malformed / missing optional Firestore fields safe defaults | **Implemented** | `PromptModels.kt#toPromptItemSafe`, `Uncategorized` bucket, `PromptVaultUnitTest.kt` |
| §8 | Zero committed API keys; owner-only Firestore rules (`userId == request.auth.uid`) | **Implemented** | `.env.example`, `firestore.rules` (strict create/update/delete + `affectedKeys()`) |
| §8 | Stream-backed list rendering & minimal main-thread JSON work | **Implemented** | `PromptRepository.observePrompts` (`snapshots()` flow), streaming `generateContentStream` |
| §8 | Accessibility & readability (contrast, 48dp targets, selectable output, TalkBack) | **Implemented / Unverified on device** | `PromptVaultComponents.kt`, `PromptFormScreen.kt`; TalkBack walkthrough in `MANUAL_VERIFICATION.md` #5 |
| §8 | Offline resilience (Firestore local cache + explicit offline banner for AI) | **Implemented** | Firestore SDK default persistence + `OfflineStatusBanner` + `GuestPromptDatabase` |
| **§9** | **Theory CLO-1 & CLO-2 (GA-2, GA-4):** Performance, scalability, enterprise mobile solutions | **Implemented** | Per-user `whereEqualTo` query, `SystemClock.elapsedRealtime()` telemetry, clean MVVM/repository layers |
| **§9** | **Theory CLO-3 (GA-3):** Mobile framework & *Dart vs. Java awareness* | **Substituted** | Kotlin + Jetpack Compose vs. XML/Java Android patterns (**FLAG: Dart-specific talking point waived with stack override**) |
| **§9** | **Lab CLO-1 & CLO-2 (GA-4, GA-5):** *Dart interfaces* & mobile app design | **Substituted** | Kotlin `PromptDataSource` interface implemented by `PromptRepository` & `GuestPromptRepository` |
| **§9** | **Weeks 2–3 (Dart & OOP):** Classes, constructors, encapsulation, async | **Substituted** | Kotlin data classes (`PromptItem`), sealed UI states (`EvalRunState`), coroutines/`Flow` |
| **§9** | **Weeks 4–7 (Widgets, Routing & Layout):** Scaffold, AppBar, Cards, Lists, Filters, Dialogs, SnackBars | **Implemented** | Compose `Scaffold`, TopBar, frosted Bento cards, `LazyColumn`, state routing + `BackHandler`, `AlertDialog`, `SnackbarHost` |
| **§9** | **Week 9 (Inputs & Validation):** TextFields, Dropdowns, Sliders, validation | **Implemented** | `PromptFormScreen.kt` (trimmed title/body validation, category selector, `1.0–5.0` slider) |
| **§9** | **Weeks 8, 10–11 (Firebase & Auth):** Auth, Firestore CRUD, SQLite rationale | **Implemented** | Google Sign-In + Firestore CRUD/snapshot + Room `GuestPromptDatabase` comparison |
| **§9** | **Week 13 (REST API & JSON):** HTTP POST/GET, JSON serialization, error handling | **Substituted** | Firebase AI Logic SDK streaming (`GeminiEvalService.kt`), status-code/timeout mapping (**FLAG: raw HTTP/JSON POST replaced by Firebase AI Logic SDK per §1**) |
| §10.1 | Definition of Done: Clean build, tests, live APK verification | **Partially Met — FLAG** | JVM `26/26` + emulator `4/4` + `assembleDebug` pass; **6 physical-device checks + live Spark/Blaze plan badge remain uncovered pending `MANUAL_VERIFICATION.md`** |
| §10.2 | Two-Minute Live Demo Flow | **Implemented** | Documented step-by-step in `DEMO_SCRIPT.md` |
| §10.3 | Core Viva Defense Points (updated for Kotlin/Compose) | **Substituted** | See §4 below |
| §11 | Reference: Ullah, Mubarak, & Fayyaz (2025), CS-281 Course Guide (Air University) | **Retained** | Authoritative course syllabus reference |

### Uncovered / Pending Items Flagged Explicitly
1. **Live Firebase Console plan badge (`Spark` vs. `Blaze`) for `gen-lang-client-0124453313`:** Cannot be queried from this unauthenticated build container (see §3 below).
2. **Six physical-device checks (`MANUAL_VERIFICATION.md` #1–#6):** Signed release APK Play Integrity, live `gemini-3.5-flash-lite` backend failover, airplane-mode/401–5xx matrix, `+10 min` clock skew, TalkBack walkthrough, and `ANIMATOR_DURATION_SCALE=0` toggle.
3. **Raw Dart vs. Java & raw HTTPS JSON POST wording (§9):** Superseded by Kotlin/Compose and Firebase AI Logic SDK; be ready to briefly mention that substitution in the viva.

---

## 3. Billing Status & Failover Verification (`gemini-3.5-flash-lite`)

- **Model pair:** Primary `gemini-4-hydrogen` (`ThinkingLevel.LOW`, `25_000 ms` primary timeout) → Fallback `gemini-3.5-flash-lite` (`ThinkingLevel.MINIMAL`, `30_000 ms` hard ceiling per request, bounded `600 ms` transient backoff).
- **Concrete CLI inspection attempt (this container):**
  - `firebase projects:list` → `FB_EXIT=2` (*Error: Failed to list Firebase projects*; no interactive auth token in container).
  - `firebase apps:sdkconfig ANDROID --project gen-lang-client-0124453313` → `SDKCONFIG_EXIT=2` (*Error: Failed to list Firebase ANDROID apps*).
  - `gcloud` → not installed (`NO_GCLOUD`).
  - Therefore, the live **Spark vs. Blaze** badge of `gen-lang-client-0124453313` **could not be directly read** from this container and is **not** assumed. Confirm it directly in the Usage page pre-check at the top of `MANUAL_VERIFICATION.md`.
- **Concrete model-eligibility resolution (why `gemini-3.5-flash-lite` is retained):**
  - `GeminiEvalService.kt:232` calls `Firebase.ai.generativeModel(...)`, which uses the default **Gemini Developer API** backend (no Vertex AI / Blaze requirement).
  - Per the official Firebase AI Logic model catalog (`firebase-ai-logic-android/SKILL.md` §3, lines 196–212), **`gemini-4-hydrogen`**, **`gemini-3.5-flash-lite`**, and **`gemini-3.8-flash`** are **all billing-not-required** (permitted on both Spark free tier and Blaze; only image-generating Gemini models such as `gemini-nano-banana-2.1` require Blaze).
  - **Outcome:** Retaining `gemini-3.5-flash-lite` is valid regardless of whether `gen-lang-client-0124453313` is on Spark or Blaze — no failover model substitution is required. Verify one real end-to-end failover call on device using `MANUAL_VERIFICATION.md` §2 before the viva.
- **Debug simulation hook:** `GeminiEvalService.debugSimulatedPrimaryFault` (`SimulatedPrimaryFault.NONE | HTTP_429 | HTTP_503`) forces a transient primary failure strictly when `BuildConfig.DEBUG == true`; release builds always ignore it (`GeminiFailoverPolicy.resolveSimulatedFault`).

---

## 4. Updated CS-281 Viva Defense Points (Kotlin & Compose)

1. **Why Kotlin + Jetpack Compose instead of Flutter?** Native Android lifecycle integration, type-safe `StateFlow` + `collectAsStateWithLifecycle`, zero bridge overhead for Jetpack Credential Manager, and direct alignment with the latest Firebase Android BoM.
2. **Why Google Sign-In via Credential Manager instead of Email/Password?** Eliminates password storage, reset flows, and weak-credential handling while binding every Firestore read/write directly to a verified Firebase Auth UID.
3. **Why Firebase AI Logic + App Check instead of a raw REST API key?** Client-embedded API keys can be extracted from APKs. App Check (`DebugAppCheckProviderFactory` in debug, `PlayIntegrityAppCheckProviderFactory` in release) attests app identity on Google's servers with zero secrets in source control.
4. **Why a named Firestore database (`R.string.firestore_database_id`)?** The provisioned backend isolates this project in its own named database; binding explicitly at the repository boundary prevents accidental writes to an unprovisioned `(default)` database.
5. **How are concurrency, delete races, and write-path isolation enforced?** Enforced on both client and server: `PromptPayloadBuilder` builds strict edit vs. snapshot payloads using `FieldValue.serverTimestamp()` (never client wall-clock time), `PromptRepository` executes both inside `db.runTransaction` with `transaction.update(...)` (never `.set()`) and existence guards (`PromptNotFoundException`), and `firestore.rules` rejects mixed updates via `diff(existing()).affectedKeys()`. `SessionScopeHolder` cancels UID-scoped coroutines synchronously on sign-out, while `RequestCoalescer` coalesces duplicate Run taps into a single network request.
6. **How is latency measured, colored, and kept accessible?** `SystemClock.elapsedRealtime()` captures monotonic round-trip duration from request start through streaming completion, rendered in `JetBrains Mono` pills locked to `#059669` (`Fast`, `< 1000 ms`), `#D97706` (`Moderate`, `1000–2500 ms`), and `#DC2626` (`Slow`, `> 2500 ms`), always paired with an icon and tier label for color-independent readability. The rating slider exposes TalkBack `stateDescription`, and both micro-interactions (live latency color sweep and zero-prompts ambient FAB halo) honor `Settings.Global.ANIMATOR_DURATION_SCALE == 0f` and `Lifecycle.Event.ON_STOP`.
7. **How are malformed categories and error states handled?** Out-of-enum categories route to a visible `Uncategorized` bucket and filter chip (`LibraryFilter.Uncategorized`) while normalizing model writes to `Coding`. Errors separate into a persistent `OfflineStatusBanner`, forced re-auth with zero retry/failover on `401`/`403`, and manual `Retry` on `429`/`5xx`/timeouts (`"Request timed out — model may be under load"`).

---

## 5. Deferred Enhancements (Requires CS-281 Instructor Approval)

The following additive enhancements extend beyond the locked 4-screen PDF specification and are **deliberately NOT implemented** in production UI, ViewModels, or Firestore schema pending explicit CS-281 instructor sign-off:

| ID | Proposed Enhancement | Status | Reason Deferred |
| :--- | :--- | :--- | :--- |
| **#17** | Previous-version prompt wording diff (`promptText` before/after comparison) | **Deferred (Not Implemented)** | Would require storing extra history fields in Firestore (`prompts` schema lock) and adding comparison chrome beyond §4.3–4.4. |
| **#18** | Last-5 rolling latency sparkline chart | **Deferred (Not Implemented)** | Would require persisting a latency ring buffer array in Firestore and adding chart visualization beyond §4.2 / §5. |

If approved for a post-viva iteration, both must ship with updated `firestore.rules` schema validation and `firestore.test.js` emulator assertions before enabling in UI.

---

## 6. Approved Additions: Manual Rating vs. AI Judge vs. Versioned Enhancement

| Concept | Storage & Fields | Write Path & Isolation | UX Rule |
| :--- | :--- | :--- | :--- |
| **Manual Rating** | `rating` (`1.0–5.0`, step `0.5`) | `isEditPromptAction()` (`PromptFormScreen`) | Controlled solely by the human author; AI features never overwrite it. |
| **AI Judge Score** | `judgeScore?`, `judgeVerdict?` (`Pass` / `Needs Work` / `Fail`), `judgeCritique` (`List<String>`, max 6), `judgeLatencyMs?`, `judgeModel?` | `isSaveJudgeAction()` (`PromptRepository.saveJudgeEvaluation` transaction; Room `updateJudgeEvaluation` v2 via `MIGRATION_1_2`) | Structured JSON rubric call gated behind Google Sign-In; safe fallback parsing never crashes on malformed JSON. |
| **Versioned Enhancement** | New `prompts` document (`editingPromptId = null`) | `createPrompt` via `PromptFormScreen` (**Save as New Version**) | Generated from `(promptText, latestOutput, judgeCritique)` with context-separated `<<<EPHEMERAL_TEST_FIXTURE_DO_NOT_HARDCODE>>>` block; keeps templates general by default (auto-parameterizing leaked fixture entities & auditing `{{variable}}` preservation/renames) unless **Bind to this test fixture** is explicitly checked; stale judge state clears on re-run and flags on `testInput`/wording edits. |
| **Idea-to-Prompt Synthesizer** | Transient draft state only (`editingPromptId = null`); provenance stored in `versionNotes` | Zero changes to `firestore.rules` or Room `MIGRATION_1_2` | Collapsible **Draft from Idea** card on `PromptFormScreen` + **New from Idea** shortcut on `TestBenchScreen`; Firebase AI Logic `Schema.obj` with deterministic local fallback (`local-deterministic`) in Guest Mode or on malformed JSON; live `{{variable}}` chips & non-blocking completeness hints; never auto-submits or overwrites manual `rating` or snapshots. |
| **Cross-Feature Logical Audit (2026-12-25)** | Word-boundary HTTP error mapping, mutual Save/Synthesize/Enhance lock, live placeholder recompute | Zero changes to `firestore.rules` or Room `MIGRATION_1_2` | Fixed stale `{{variable}}` chips after in-form enhance, `Save` button race during synthesis/enhancement, `previewExpanded` key leak across prompts, false-positive `401`/`403` matches inside numeric IDs, and `RESOURCE_EXHAUSTED` classification. |



