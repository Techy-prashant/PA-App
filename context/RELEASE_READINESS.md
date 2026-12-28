# RELEASE READINESS — PA-App

> Honest pre-release gate status after Phase 07 implementation and local verification. PA-App has verified release compilation, R8 minification/shrinking, AAB bundling, and all automated checks in the local environment, while external Play Console & physical hardware prerequisites remain open.

---

## 1. Local Build, Quality & Packaging Verification

| Gate | Command | Verified Result | Notes |
|---|---|---|---|
| **JVM Unit Tests** | `./gradlew testDebugUnitTest --no-daemon` | **Passed** | `16` suites, `46` tests, `0` failures, `0` errors, `0` skipped |
| **Instrumentation Tests** | `./gradlew connectedDebugAndroidTest --no-daemon` | **Passed** (`Medium_Phone_API_37.0`) | `26` tests, `0` failures, `0` errors, `0` skipped (Room migrations v1→v4, task/recurring, reminders/alarms, activity tracking, backup export/import, adaptive tablet/font UI, privacy centre) |
| **Android Lint** | `./gradlew lintDebug --no-daemon` | **Passed** | `0` errors, `0` warnings (`44` informational/dependency suggestion entries in `lint-results-debug.sarif`); `abortOnError = true` |
| **Debug Build & Install** | `./gradlew assembleDebug installDebug --no-daemon` | **Passed** | `app/build/outputs/apk/debug/app-debug.apk` (`63.43 MB`) |
| **Release R8 APK** | `./gradlew assembleRelease --no-daemon` | **Passed** | `isMinifyEnabled = true`, `isShrinkResources = true`, `minifyReleaseWithR8` & `lintVitalRelease` passed -> `app/build/outputs/apk/release/app-release-unsigned.apk` (`43.24 MB`) |
| **Release App Bundle (AAB)** | `./gradlew bundleRelease --no-daemon` | **Passed** | `app/build/outputs/bundle/release/app-release.aab` (`20.99 MB`) |

---

## 2. Security, Privacy & Hygiene Checks Passed

- **No committed secrets or keystores:** Verified clean `.gitignore` and git tree (no `.env`, API keys, `.jks`/`.keystore`, or `local.properties`).
- **Cloud Backup & Device-to-Device Extraction Hardening:** Configured `app/src/main/res/xml/backup_rules.xml` (`fullBackupContent`) and `app/src/main/res/xml/data_extraction_rules.xml` (`dataExtractionRules`) excluding `databases`, `profile_photos`, `datastore`, and `sharedpref` in `AndroidManifest.xml`, preventing unintentional cloud backup of sensitive GPS routes and personal tasks.
- **No WebViews, ads, analytics, or crash SDKs:** Audited complete `releaseRuntimeClasspath` dependencies; only AndroidX, Material 3, Room `2.8.5`, DataStore `1.3.0`, WorkManager `2.12.0`, Play Services Location `21.4.0`, and MapLibre `13.8.1` are packaged.
- **No sensitive logging:** Zero `Log.*` statements logging task content, personal identifiers, or raw GPS coordinates in `app/src/main`.
- **Portable Local Backup & Accountless Deletion:** `PAAppBackupDataManager` exports/imports validated schema v1 JSON (Home map reference coordinates excluded by default unless opted in), supports retention cleanup confirmation, selective planner/activity clearing, and full wipe returning cleanly to first-launch onboarding.
- **Offline Legal Transparency:** `Privacy Policy` and `Terms of Use` are readable completely offline in `Settings -> Access & Data`, accurately disclosing HTTPS tile requests to `https://tiles.openfreemap.org/planet` and clickable `© OpenMapTiles · © OpenStreetMap contributors` attribution.

---

## 3. Remaining Blockers Before Google Play / Public Distribution

| Blocker | Owner Action Required | Reference |
|---|---|---|
| **1. Release Signing & Play App Signing** | Generate an upload keystore outside source control, configure local/CI signing properties without committing credentials, and enrol in Play App Signing | Unsigned `app-release-unsigned.apk` / `app-release.aab` verified locally |
| **2. Finalise Privacy Policy & Legal Identity** | Replace `[TODO]` developer/legal entity name, support email address, and jurisdiction placeholders in `PRIVACY_POLICY.md` and `TERMS_OF_USE.md`, and host an immutable public HTTPS page for Play Console | [PRIVACY_POLICY.md](../PRIVACY_POLICY.md), [TERMS_OF_USE.md](../TERMS_OF_USE.md) |
| **3. Complete Google Play Data Safety & Sensitive Permissions Declarations** | Paste the public privacy policy URL and complete Play Console Data Safety & sensitive permission forms (`SCHEDULE_EXACT_ALARM`, `USE_FULL_SCREEN_INTENT`, `FOREGROUND_SERVICE_LOCATION`, `FOREGROUND_SERVICE_HEALTH`, `ACTIVITY_RECOGNITION`, `ACCESS_FINE_LOCATION`) using the evidence worksheet | [GOOGLE_PLAY_DATA_SAFETY_WORKSHEET.md](./GOOGLE_PLAY_DATA_SAFETY_WORKSHEET.md) |
| **4. Physical Device Verification** | Verify real outdoor GNSS, real hardware step sensor (`TYPE_STEP_COUNTER`), physical camera/gallery PFP picker, multi-API OS versions (API 26–36), and OEM exact-alarm/Doze reliability on physical phones/tablets | [DEVICE_COMPATIBILITY_MATRIX.md](./DEVICE_COMPATIBILITY_MATRIX.md) |
| **5. Release Build Smoke Test on Device** | Install a release-signed build (via `bundletool` / internal Play testing track) to confirm R8 + MapLibre + Room + DataStore runtime behaviour outside the debug build | ProGuard rules added in `app/proguard-rules.pro`; signed runtime smoke test pending signing key |
