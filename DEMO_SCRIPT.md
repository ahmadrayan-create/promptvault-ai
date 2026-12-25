# PromptVault AI — Two-Minute Live Demo & Proof Script (CS-281 Viva)

**Duration:** `2:00` (120 seconds)  
**Aligns with:** Master PDF §10.2 (*Two-Minute Live Demo Flow*) + Reconciliation Addendum (`SPEC_ADDENDUM.md`)  
**Pre-Demo Setup:** Logged-out app ready on a Play-enabled Android device or emulator with Wi-Fi on, 2–3 pre-seeded prompts (including one `Coding` prompt and optionally one legacy `"Research"` Firestore doc to show `Uncategorized`).

---

| Time | Step & Presenter Action | Screen & Source File | Hardening Feature / Proof Visible |
| :--- | :--- | :--- | :--- |
| **0:00–0:15** | Tap **Continue with Google** via Credential Manager; show automatic routing into the Library and point to the circular profile avatar + sign-out icon. | `AuthGateScreen.kt` → `PromptLibraryScreen.kt` (`AuthController.kt`, `MainActivity.kt`) | Passwordless OAuth (`GetSignInWithGoogleOption`), UID-scoped `SessionScopeHolder`, Coil `UserAvatar` with initial fallback, `SnackbarHost` error path. |
| **0:15–0:30** | Tap the **Coding** pill chip to filter in real time. Briefly type a gibberish query (e.g., `zzzz`) to show the empty search state, then tap **Reset Filter**. *(If seeded, tap `Uncategorized` chip to show `"Research"` doc.)* | `PromptLibraryScreen.kt` (`PromptModels.kt#LibraryFilter`) | Real-time Firestore `whereEqualTo("userId", uid)` stream; filtered zero-matches renders **only** `Reset Filter` (no duplicate Create CTA); out-of-enum `"Uncategorized"` visibility. |
| **0:30–0:50** | Tap **+ Create new** (`FloatingCreateDock`). Enter title `"Kotlin Diff Reviewer"`, keep category `Coding`, paste a short prompt body, add version note `"v1.0"`, slide Rating to **`4.5`** (note live numeric readout), and tap **Save**. | `PromptFormScreen.kt` (`PromptRepository.kt#createPrompt`, `PromptPayloadBuilder`) | Client + server validation (trimmed `3–80` title, `0.5` step slider with TalkBack `stateDescription`), `FieldValue.serverTimestamp()`, double-tap save lock. |
| **0:50–1:15** | Tap **Test** on the new card. Expand the read-only template preview + version note, type a short snippet in **Test Input**, and tap **Run Prompt**. Point out the live latency pill transitioning color/tier (`Fast` `<1000ms` `#059669`, `Moderate` `1000–2500ms` `#D97706`, `Slow` `>2500ms` `#DC2626`) as output streams in. | `TestBenchScreen.kt` (`GeminiEvalService.kt`, `PromptVaultComponents.kt#LatencyBadge`) | Firebase AI Logic + App Check (zero API keys), `RequestCoalescer` + hoisted `isRunning`, `25s` primary / `30s` hard ceiling timeout, `SystemClock.elapsedRealtime()`, color-independent icon + text tier pill, `animateColorAsState` sweep. |
| **1:15–1:28** | Highlight a word in the selectable output (`SelectionContainer`), then tap **Save Snapshot**. Return briefly to Library and confirm the new latency badge (`ms`) appears on the card. | `TestBenchScreen.kt` → `PromptRepository.kt#saveSnapshot` | Transactional `.update()` (never `.set()`) mutating **only** `lastOutput`, `lastLatencyMs`, `updatedAt` with delete-race guard (`PromptNotFoundException`). |
| **1:28–1:42** | Tap **Edit** on the same card, update version note to `"v1.1"` and rating to **`5.0`**, and tap **Save**. Point out that the **latency badge and saved snapshot stayed untouched**. | `PromptFormScreen.kt` → `PromptRepository.kt#updatePrompt` | Strict write-path isolation enforced in **both** `PromptPayloadBuilder.buildEditUpdateMap` and `firestore.rules` (`isEditPromptAction` vs. `isSaveSnapshotAction`). |
| **1:42–1:52** | Tap **Delete** on the test card, show the mandatory confirmation `AlertDialog`, and confirm deletion. Point out the undo-free snackbar `"Deleted \"Kotlin Diff Reviewer\"."`. | `PromptLibraryScreen.kt` (`PromptRepository.kt#deletePrompt`) | Mandatory delete confirmation prevents accidental loss; instant removal from real-time stream. |
| **1:52–2:00** | Tap **Sign Out** in the top bar and confirm. Show instant return to `AuthGateScreen`. *(Optional 2-second bonus: mention toggling Airplane Mode shows the persistent `"You're offline"` banner.)* | `PromptLibraryScreen.kt` → `AuthGateScreen.kt` (`SessionScopeHolder.kt`) | Synchronous coroutine-scope cancellation & listener detachment prevent cross-user leakage or stale Gemini writes. |

---

## Quick Viva Closing Talking Points (If Asked)
- **Rules & Proof:** Show `firestore.rules` + `firebase emulators:exec --only firestore --project demo-no-project "node --test firestore.test.js"` (`4/4` pass) and `./gradlew testDebugUnitTest assembleDebug` (`26/26` pass).
- **Deferred Scope:** Mention Upgrades `#17` (previous `promptText` diff) and `#18` (last-5 rolling latency sparkline) are intentionally excluded pending CS-281 instructor approval (`SPEC_ADDENDUM.md` §5).
- **Honest Verification Status:** Point reviewers to `MANUAL_VERIFICATION.md` for physical-device/console sign-off items (Play Integrity release APK, live failover, airplane mode/401–5xx, `+10m` clock skew, TalkBack, reduced motion).
