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

## 2. Original PDF Requirement Status Matrix

| PDF Ref | Requirement | Status | Evidence / Notes |
| :--- | :--- | :--- | :--- |
| §1, §3 | Flutter & Dart layered mobile app | **Substituted** | Kotlin + Jetpack Compose (`app/src/main/java/com/example/`) |
| §3 | Email/Password registration, sign-in, session persistence | **Substituted** | Google Sign-In via Credential Manager (`AuthController.kt`, `AuthGateScreen.kt`) |
| §3 | Optional password-reset trigger | **Waived** | Explicitly struck; not applicable to passwordless Google Sign-In |
| §3 | Single top-level `prompts` Firestore collection | **Implemented** | `PromptRepository.kt`, `firebase-blueprint.json`, `firestore.rules` (named DB via `R.string.firestore_database_id`) |
| §3 | Direct LLM REST HTTPS POST with client API key | **Substituted** | Firebase AI Logic (`GeminiEvalService.kt`), zero API keys |
| §3 | Monotonic round-trip latency capture (`ms`) | **Implemented** | `SystemClock.elapsedRealtime()` in `GeminiEvalService.kt` |
| §4.1 | Screen 1: Auth Gate & Account (auto-route, sign-out in chrome) | **Substituted** | `AuthGateScreen.kt` (Google Sign-In + optional Guest Mode entry) |
| §4.2 | Screen 2: Prompt Library (stream, search, pills, CRUD, delete `AlertDialog`) | **Implemented** | `PromptLibraryScreen.kt`, `PromptVaultComponents.kt` |
| §4.3 | Screen 3: Create / Edit Prompt Form (validated title/body, 1.0–5.0 slider step 0.5, save lock) | **Implemented** | `PromptFormScreen.kt`, `PromptModels.kt` |
| §4.4 | Screen 4: Evaluation & Test Bench (preview, input, spinner lock, latency badge, selectable output, Snapshot-only save) | **Implemented** | `TestBenchScreen.kt`, `PromptRepository.kt#saveSnapshot` |
| §5 | Data contract (`userId`, trimmed `title` 3–80, `category` enum, `promptText`, `versionNotes`, `rating` 1.0–5.0 step 0.5, nullable snapshot, server `updatedAt`) | **Implemented** | `PromptModels.kt`, `firestore.rules`, `firebase-blueprint.json` |
| §7 | Defensive rules (offline, 401/403/429/5xx, double-tap lock, Reset Filter, rotation state, safe deserialization) | **Implemented** | `GeminiEvalService.kt`, `PromptModels.kt`, `PromptLibraryScreen.kt`, `PromptFormScreen.kt`, `TestBenchScreen.kt` |
| §8 | Firestore owner isolation + immutable `userId` + strict edit vs snapshot write-path rules | **Implemented** | `firestore.rules`, verified by `firestore.test.js` on emulator port `8085` |
| §9–10.3 | CS-281 syllabus mapping & Dart/Flutter viva talking points | **Substituted** | Replaced with Kotlin/Compose defense points in §3 below |

---

## 3. Billing Status & Failover Verification (`gemini-3.5-flash-lite`)

- **Model pair:** Primary `gemini-4-hydrogen` (`ThinkingLevel.LOW`, `25_000 ms` primary timeout) -> Fallback `gemini-3.5-flash-lite` (`ThinkingLevel.MINIMAL`, `30_000 ms` hard ceiling per request, bounded `600 ms` transient backoff).
- **Documented billing tier:** Per the Firebase AI Logic model catalog referenced in project configuration, both `gemini-4-hydrogen` and `gemini-3.5-flash-lite` do **not** require a Blaze billing plan (unlike Gemini image-generation models, which require Blaze).
- **Debug simulation hook:** `GeminiEvalService.debugSimulatedPrimaryFault` (`SimulatedPrimaryFault.NONE | HTTP_429 | HTTP_503`) forces a transient primary failure strictly when `BuildConfig.DEBUG == true`; release builds always ignore it (`GeminiFailoverPolicy.resolveSimulatedFault`).
- **Verification boundary (honest status):** Automated JVM tests verify that simulated `429`/`503` faults classify as transient in debug builds and are suppressed in release builds. Because the build environment has **no Android emulator or ADB**, a live end-to-end Firebase backend call confirming the active project's runtime quota/billing behavior on `gemini-3.5-flash-lite` could **not** be executed here. Before the viva demo, run one live debug test with `debugSimulatedPrimaryFault = SimulatedPrimaryFault.HTTP_503` on a connected device/emulator to confirm `gemini-3.5-flash-lite` responds without a billing gate; if blocked, switch `FALLBACK_MODEL` to `gemini-3.8-flash` (`ThinkingLevel.LOW`).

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

