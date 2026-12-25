# PromptVault AI

A native Android (**Kotlin + Jetpack Compose, Material 3**) prompt engineering and evaluation bench built for **CS-281 Mobile Computing (Air University, Islamabad)**. Manage versioned prompt templates per user in Cloud Firestore, run live streaming evaluations through Firebase AI Logic with automatic model failover, and persist atomic latency-stamped output snapshots.

> **Specification reconciliation:** See [`SPEC_ADDENDUM.md`](SPEC_ADDENDUM.md) for the authoritative overrides superseding the original Flutter/REST PDF draft (stack, Google Sign-In, App Check, named Firestore database, Soft Light Bento theme, and locked latency hex palette).

---

## Key Features

- **Auth Gate (`AuthGateScreen`)**: Google Sign-In via Jetpack Credential Manager (`GetSignInWithGoogleOption` + silent `GetGoogleIdOption`), plus an isolated local-only **Guest Mode** (`Room`) that gates live AI runs behind sign-in.
- **Prompt Library (`PromptLibraryScreen`)**: Real-time Firestore snapshot stream (`whereEqualTo("userId", uid)`), search by title/version notes, category filter chips (`All`, `Coding`, `System`, `Marketing`), empty-state `Reset Filter`, edit/test/delete actions with mandatory `AlertDialog` confirmation, and floating `+ Create new` dock.
- **Create / Edit Form (`PromptFormScreen`)**: Validated trimmed title (`3–80` chars), category selector, multiline prompt body, optional version notes (`<= 500` chars), `1.0–5.0` rating slider (`0.5` steps), and double-tap save lock.
- **Evaluation & Test Bench (`TestBenchScreen`)**: Collapsible read-only template preview, optional test input, live streaming Gemini evaluation with monotonic `SystemClock.elapsedRealtime()` latency badge (`<1000ms` `#059669`, `1000–2500ms` `#D97706`, `>2500ms` `#DC2626`), selectable plain-text output, copy action, and atomic **Save Snapshot** (updates only `lastOutput`, `lastLatencyMs`, and `updatedAt`).

---

## Verified Package Structure (`app/src/main/java`)

```text
app/src/main/java/com/example/
├── MainActivity.kt
├── data/
│   ├── local/
│   │   └── GuestPromptDatabase.kt
│   ├── model/
│   │   └── PromptModels.kt
│   ├── network/
│   │   ├── AppCheckInitializer.kt
│   │   └── GeminiEvalService.kt
│   └── repository/
│       ├── AuthController.kt
│       ├── FirestoreErrorHandler.kt
│       ├── GuestPromptRepository.kt
│       ├── PromptDataSource.kt
│       └── PromptRepository.kt
└── ui/
    ├── components/
    │   ├── GuestUpgradeDialog.kt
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

## Firebase & App Check Setup

1. **Configuration files** (no API keys committed in source code):
   - `app/google-services.json` supplies Firebase project metadata and `R.string.default_web_client_id`.
   - `app/src/main/res/values/firebase_applet_config.xml` supplies `R.string.firestore_database_id` (named Cloud Firestore database; `(default)` is never used).
2. **App Check split (`AppCheckInitializer.kt`)** invoked in `MainActivity.onCreate()` before `setContent`:
   - **Debug (`BuildConfig.DEBUG == true`)**: reads optional `FIREBASE_APPCHECK_DEBUG_TOKEN` launch intent extra, stores it synchronously via `.commit()`, and installs `DebugAppCheckProviderFactory`.
   - **Release (`BuildConfig.DEBUG == false`)**: installs `PlayIntegrityAppCheckProviderFactory`. Enable Play Integrity API and register your release signing SHA-256 fingerprint in Google Cloud / Firebase Console before publishing a release build.
3. **Security rules (`firestore.rules`)**:
   - Require `request.auth != null`, `userId == request.auth.uid`, and immutable `userId` on update.
   - Validate trimmed `title` (`3..80` chars), `category` in `["Coding", "System", "Marketing"]`, non-empty trimmed `promptText`, `rating` in `1.0..5.0` (`0.5` step), and `updatedAt <= request.time`.
   - Isolate write paths: edit updates forbid `lastOutput`/`lastLatencyMs`; snapshot updates permit only `lastOutput`, `lastLatencyMs`, and `updatedAt`.

---

## Build & Test Commands

### Android Build & Unit Tests
```bash
./gradlew assembleDebug
./gradlew :app:testDebugUnitTest
```

### Firestore Security Rules Emulator Tests (port `8085`)
```bash
firebase emulators:exec --only firestore --project demo-no-project "node --test firestore.test.js"
```
> Note: `firebase.json` declares **one** named Firestore database matching `R.string.firestore_database_id` on `127.0.0.1:8085` (port `8080` is avoided). Debug logs (`*-debug.log`) are git-ignored.

---

## Model Failover & Billing Constraints

- Primary model: `gemini-4-hydrogen` (`ThinkingLevel.LOW`, `25s` timeout).
- Automatic fallback model: `gemini-3.5-flash-lite` (`ThinkingLevel.MINIMAL`, `35s` timeout) on timeouts, HTTP `429`/`500`/`502`/`503`/`504`, or overload errors (never on `400`/`401`/`403`/App Check failures).
- **Billing status:** Both `gemini-4-hydrogen` and `gemini-3.5-flash-lite` are listed as requiring **no billing plan** in Firebase AI Logic documentation (image-generation models require Blaze). Because this build environment has no Android emulator/ADB, live device failover execution against the active Firebase project plan has **not** been executed here; use `GeminiEvalService.debugSimulatedPrimaryFault` (`SimulatedPrimaryFault.HTTP_429` / `HTTP_503`, ignored in release builds) on a connected device/emulator to verify runtime failover before demoing.
- **No secrets in repo:** Do not place API keys, keystore passwords, or release signing credentials in `README.md`, `SPEC_ADDENDUM.md`, or Kotlin source files.
