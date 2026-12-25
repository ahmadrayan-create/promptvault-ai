# PromptVault AI — Manual Device & Console Verification Runbook

**Project ID:** `gen-lang-client-0124453313` (from `app/google-services.json`)  
**Application ID:** `com.aistudio.promptvault.kqzmpw`  
**Named Firestore DB:** `ai-studio-android-promptva-69c33a38-6dc7-4bef-9d8d-6c758f17e9fb`  
**Purpose:** Execute every verification step below on a **Play-certified physical Android device** (or emulator with Google Play Services) and the Firebase Console before the CS-281 viva. None of the six device items may be marked `Pass` until executed and signed off below.

---

## Pre-Check — Confirm Firebase Plan (Spark vs. Blaze) in Console

> CLI check in the build container returned `FB_EXIT=2` / `SDKCONFIG_EXIT=2` (no interactive Firebase CLI session or `gcloud` installed). Model docs confirm `gemini-3.5-flash-lite` requires **no billing** on the default Gemini Developer API backend, so it works on both Spark and Blaze; confirm the live project plan below for your viva records.

1. Open `https://console.firebase.google.com/project/gen-lang-client-0124453313/usage`.
2. Record whether the bottom-left plan badge shows **Spark** or **Blaze**.
3. Open **Build → AI Logic → Settings** and confirm **Gemini Developer API** is enabled and App Check enforcement status matches your build.

- **Expected result:** Plan badge clearly reads `Spark` (no-cost tier) or `Blaze` (pay-as-you-go), and Gemini Developer API is active.
- **Confirmed Plan:** `Spark / Blaze` (circle one)
- **Result:** `[ ] Pass  [ ] Fail`  
- **Date Tested:** `____-__-__`

---

## 1. Signed Release APK + Play Integrity App Check

1. Ensure Play Integrity API is enabled in Google Cloud Console (`project 989367268580`), and register your release upload keystore **SHA-256** fingerprint under **Firebase Console → Project Settings → Your apps (`com.aistudio.promptvault.kqzmpw`)** and **App Check → Apps → Play Integrity**.
2. Export signing environment variables (never commit these) and build the signed release APK:
   ```bash
   export KEYSTORE_PATH=/path/to/my-upload-key.jks
   export STORE_PASSWORD='your-store-password'
   export KEY_PASSWORD='your-key-password'
   ./gradlew :app:assembleRelease
   ```
3. Install the signed release APK on a Play-certified physical Android device:
   ```bash
   adb install -r app/build/outputs/apk/release/app-release.apk
   ```
4. Sign in with Google, open **Test Bench**, enter a short prompt, and tap **Run Prompt**.
5. Optional Logcat check (confirms no debug App Check provider leaked into release):
   ```bash
   adb logcat -d -s AppCheckInit GeminiEvalService
   ```

- **Expected result:** Release APK installs, Google Sign-In succeeds, **Run Prompt** streams a live Gemini response with **no** `401/403` App Check error, and `DebugAppCheckProviderFactory` does **not** appear in Logcat (nor the release `Log.d` line, which was removed).
- **Result:** `[ ] Pass  [ ] Fail`  
- **Date Tested:** `____-__-__`

---

## 2. Live Failover Call Against Real Firebase AI Logic Backend

> Validates that `gemini-3.5-flash-lite` responds end-to-end against your active project plan and quota (not just the JVM unit test).

1. Build and install a **debug** APK with a registered App Check debug token:
   ```bash
   ./gradlew :app:assembleDebug
   adb install -r app/build/outputs/apk/debug/app-debug.apk
   ```
2. Temporarily pass `debugSimulatedPrimaryFault = SimulatedPrimaryFault.HTTP_503` when constructing `GeminiEvalService` (in `TestBenchScreen.kt`), rebuild, and install the debug build.
   *(Remember to revert this temporary change back to `SimulatedPrimaryFault.NONE` after verification!)*
3. Launch the app with your registered debug token if needed:
   ```bash
   adb shell am start -n com.aistudio.promptvault.kqzmpw/com.example.MainActivity \
     --es FIREBASE_APPCHECK_DEBUG_TOKEN "<your-debug-token>"
   ```
4. Open **Test Bench**, tap **Run Prompt**, and observe Logcat:
   ```bash
   adb logcat -d -s GeminiEvalService
   ```
5. Confirm `Primary model hit transient error; backing off 600ms before fallback` appears and the streamed output completes from **`gemini-3.5-flash-lite`**.
6. Revert `debugSimulatedPrimaryFault` to `SimulatedPrimaryFault.NONE`.

- **Expected result:** UI displays the failover notice/completed output from `gemini-3.5-flash-lite` with a valid latency badge (`ms`) and **no** billing-gate or `403` error.
- **Result:** `[ ] Pass  [ ] Fail`  
- **Date Tested:** `____-__-__`

---

## 3. Airplane-Mode Toggle Mid-Request & 401/403/429/5xx Error Matrix

1. **Offline (Airplane Mode):**
   - On **Prompt Library**, enable **Airplane Mode**. Confirm the persistent non-blocking top banner (`"You're offline"`) appears.
   - Open **Test Bench** and tap **Run Prompt**. Confirm it stops loading immediately and displays `"You're offline"` without crashing.
   - Disable **Airplane Mode**; confirm the banner auto-clears cleanly.
2. **429 / 5xx (Transient):**
   - Use debug build with `SimulatedPrimaryFault.HTTP_429` or `HTTP_503` (if fallback also fails or while offline right after backoff), or throttle network to induce timeout (`> 25s`/`30s`).
   - Confirm prior saved output stays intact and a manual **Retry** button appears (timeout message: `"Request timed out — model may be under load"`).
3. **401 / 403 (Auth / App Check — Zero Silent Retry / Zero Failover):**
   - Temporarily remove or invalidate the device's App Check debug token in **Firebase Console → App Check → Debug tokens** (or launch debug APK with an unregistered token string).
   - Tap **Run Prompt** on **Test Bench**.
   - Confirm Logcat shows **no** `backing off 600ms before fallback` retry line and UI prompts **Re-auth / Sign in again** for `(401/403)`.
   - Re-enable your valid debug token afterward.

- **Expected result:** Each state renders distinctly (persistent offline banner, `401/403` re-auth with zero failover/retry, `429/5xx`/timeout with manual **Retry** preserving prior output).
- **Result:** `[ ] Pass  [ ] Fail`  
- **Date Tested:** `____-__-__`

---

## 4. Device Clock Skew (+10 Minutes) — Save & Save Snapshot

1. Open **Settings → System → Date & time**.
2. Disable **Set time automatically** and set the device clock **+10 minutes** ahead of real time.
3. Return to **PromptVault AI** (signed in to Google / Firestore mode).
4. Create or edit a prompt on **Prompt Form** and tap **Save**.
5. Open that prompt in **Test Bench**, run a live evaluation (or confirm an evaluation completes), and tap **Save Snapshot**.
6. Restore **Set time automatically** when finished.

- **Expected result:** Both **Save** (edit) and **Save Snapshot** succeed with **no** `PERMISSION_DENIED` error because `PromptPayloadBuilder` writes `FieldValue.serverTimestamp()` exclusively, satisfying `updatedAt <= request.time` in `firestore.rules`.
- **Result:** `[ ] Pass  [ ] Fail`  
- **Date Tested:** `____-__-__`

---

## 5. TalkBack Accessibility Walkthrough (All 4 Screens)

1. Enable **Settings → Accessibility → TalkBack → Use TalkBack**.
2. **Auth Gate:** Swipe through the title, Google Sign-In button, and Guest Mode option. Verify each interactive button announces a clear label and role.
3. **Prompt Library:** Swipe through the `UserAvatar`, search field, category filter chips (`All`, `Coding`, `System`, `Marketing`, and `Uncategorized` if present), a prompt card's **Edit / Test / Delete** icons, and the **Create** FAB. Confirm selected chip state is announced and latency badges read icon/tier/duration (e.g., `"Fast, 412 milliseconds"`).
4. **Prompt Form:** Focus the **Rating Slider** and swipe up/down to adjust by `0.5`. Confirm TalkBack reads `stateDescription` as **`"<rating> out of 5"`** (e.g., `"3.5 out of 5"`).
5. **Test Bench:** Focus the latency badge (`Fast` / `Moderate` / `Slow` + `{ms} ms`), output viewer (`SelectionContainer`), and **Save Snapshot** button. Confirm latency status never relies on color alone.
6. Disable TalkBack when finished.

- **Expected result:** Every interactive element meets 48dp touch targets, chips announce selected state, the rating slider announces `"<value> out of 5"`, and latency badges read both tier label (`Fast`/`Moderate`/`Slow`) and milliseconds.
- **Result:** `[ ] Pass  [ ] Fail`  
- **Date Tested:** `____-__-__`

---

## 6. Reduced Motion (`Animator duration scale = 0x`)

1. Enable Developer Options (**Settings → About phone → tap Build number 7×**).
2. Open **Settings → System → Developer options → Animator duration scale** and set it to **Animation off (0x)**.
   *(Or via ADB: `adb shell settings put global animator_duration_scale 0.0`)*
3. **Zero-prompts ambient halo (`PromptLibraryScreen`):** With an account containing zero prompts (or empty Guest Mode), confirm the floating **Create** FAB renders **statically** with no pulsing halo animation and remains immediately clickable.
4. **Live latency badge color sweep (`TestBenchScreen`):** Run an evaluation lasting > `2500 ms`. Confirm the latency badge **snaps** cleanly across `< 1000 ms` (`#059669` `Fast`), `1000–2500 ms` (`#D97706` `Moderate`), and `> 2500 ms` (`#DC2626` `Slow`) with **no** animated fade transition and zero UI lag.
5. Restore Animator duration scale to **1x** (`adb shell settings put global animator_duration_scale 1.0`).

- **Expected result:** Both micro-interactions detect `Settings.Global.ANIMATOR_DURATION_SCALE == 0f` and degrade to crisp static/snap equivalents without blocking **Create**, **Run**, **Save**, or **Save Snapshot**.
- **Result:** `[ ] Pass  [ ] Fail`  
- **Date Tested:** `____-__-__`
