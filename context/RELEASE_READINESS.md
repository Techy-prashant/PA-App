# RELEASE READINESS — PA-App

> Honest pre-release gate status after final branding, audio, personalisation polish, and local emulator verification. PA-App builds cleanly in Debug, R8 Release APK, and Release AAB configurations, while physical device validation, Play Console metadata, legal owner fields, and release signing remain pending owner action.

---

## 1. Application Metadata & Store Packaging Checklist

| Attribute / Asset | Current State | Verification |
|---|---|---|
| **Application ID** | `in.prashant.paapp` | Verified in `app/build.gradle.kts` & `AndroidManifest.xml` |
| **Version Code / Version Name** | `versionCode = 1`, `versionName = "0.1.0"` | Defined in `app/build.gradle.kts` |
| **Min / Compile / Target SDK** | `minSdk = 26`, `compileSdk = 37`, `targetSdk = 37` | Verified cleanly across debug & release builds |
| **Adaptive + Monochrome + Legacy Launcher Icons** | `mipmap-anydpi/ic_launcher*.xml` (`ic_launcher_background`, `ic_launcher_foreground`, `ic_launcher_monochrome`), `mipmap-mdpi`..`xxxhdpi` PNGs, plus monochrome notification small icon `ic_stat_paapp.xml` | Verified visually on Pixel Launcher & `xxxhdpi` asset inspection |
| **Android SplashScreen API** | `androidx.core:core-splashscreen:1.2.0` (`Theme.PAApp.Starting` light/night + `ic_splash_mark`) | Prevents blank cold-start frame while DataStore loads |
| **Release Signing** | Unsigned (`app-release-unsigned.apk` / unsigned `.aab`) | **Owner action:** Configure local/CI upload keystore outside Git |
| **Play Store Listing Assets Required** | Short description (`<= 80 chars`), Full description (`<= 4000 chars`), `512×512 px` Play icon, `1024×500 px` feature graphic, verified phone + 7"/10" tablet screenshots | Pending owner store asset creation & copy sign-off |

---

## 2. Local Build, Quality & Packaging Verification

| Gate | Command | Verified Result | Notes |
|---|---|---|---|
| **JVM Unit Tests** | `./gradlew testDebugUnitTest --no-daemon` | **Passed** | `17` suites, `50` tests, `0` failures, `0` errors, `0` skipped (includes `FocusAlarmAudioPolicyTest` DND/mute/12-24h coverage) |
| **Instrumentation Tests** | `./gradlew connectedDebugAndroidTest --no-daemon` | **Passed** (`Medium_Phone_API_37.0`) | `28` tests, `0` failures, `0` errors, `0` skipped (includes `MediaPlayer` built-in WAV preparation, Settings personalisation, backup round-trip, Room migrations v1→v4, activity tracking, adaptive layout, privacy centre) |
| **Android Lint** | `./gradlew lintDebug --no-daemon` | **Passed** | `0` errors, `0` warnings (`abortOnError = true`, `lintVitalRelease` passed) |
| **Debug Build & Install** | `./gradlew assembleDebug installDebug --no-daemon` | **Passed** | `app/build/outputs/apk/debug/app-debug.apk` |
| **Release R8 APK** | `./gradlew assembleRelease --no-daemon` | **Passed** | `isMinifyEnabled = true`, `isShrinkResources = true`, `minifyReleaseWithR8` -> `app/build/outputs/apk/release/app-release-unsigned.apk` |
| **Release App Bundle (AAB)** | `./gradlew bundleRelease --no-daemon` | **Passed** | `app/build/outputs/bundle/release/app-release.aab` |

---

## 3. Security, Privacy & Audio Honesty Checks Passed

- **No committed secrets or keystores:** Clean `.gitignore` and git tree (no `.env`, API keys, `.jks`/`.keystore`, or `local.properties`).
- **Cloud Backup & D2D Exclusions:** `app/src/main/res/xml/backup_rules.xml` & `app/src/main/res/xml/data_extraction_rules.xml` omit `databases`, `profile_photos`, `datastore`, and `sharedpref`.
- **No WebViews, ads, analytics, or crash SDKs:** Confirmed across `releaseRuntimeClasspath`; only AndroidX, Material 3, Room `2.8.5`, DataStore `1.3.0`, WorkManager `2.12.0`, Play Services Location `21.4.0`, and MapLibre `13.8.1`.
- **Audible Focus Alarms & DND Respect:** Three bundled original WAV chimes (`pa_chime_calm`, `pa_chime_bright`, `pa_pulse_focus`), system picker support, user volume (`20%–100%`) & vibration toggles, transient `AudioFocusRequest`, soft fade-in, fallback chime, and explicit Total Silence / Priority DND / muted alarm-stream respect in `FocusAlarmAudioPolicy`.
- **Offline Legal Transparency:** `LegalDocumentDialog` renders draft `Privacy Policy` and `Terms of Use` offline in **Onboarding Step 1 & Step 5** and **Settings -> Access & Data**, clearly distinguishing in-app drafts from any hosted HTTPS URL.

---

## 4. Known Limitations & Remaining Blockers Before Public Distribution

1. **Mac Wireless Debugging & Physical Device Validation Pending Owner Pairing:** Mac host has `adb` (`37.0.3-16887417`), Android SDK (`$HOME/Library/Android/sdk`), and Java `25.0.4.1` verified (`brew` not installed and unnecessary since `adb` is present), with zero physical phones paired yet. All 20 physical-device test items (real outdoor GNSS, physical hardware `TYPE_STEP_COUNTER`, speaker alarm volume/vibration, locked-screen ring, reboot survival, OEM battery optimization) remain pending real hardware execution.
2. **Release Signing & Play App Signing:** Unsigned release APK/AAB verified; upload keystore must be provisioned outside source control before signing release builds or running a release-signed device smoke test.
3. **Finalise Privacy Policy & Legal Identity (`[TODO]`):** Replace `[TODO]` developer/legal entity name, verified support email, and host a permanent public HTTPS page for [PRIVACY_POLICY.md](../PRIVACY_POLICY.md) and [TERMS_OF_USE.md](../TERMS_OF_USE.md).
4. **Google Play Console Declarations & Sensitive Permissions Review:** Complete Data Safety, Health Apps, `SCHEDULE_EXACT_ALARM`, `USE_FULL_SCREEN_INTENT`, and `FOREGROUND_SERVICE_*` video/form declarations using [GOOGLE_PLAY_DATA_SAFETY_WORKSHEET.md](./GOOGLE_PLAY_DATA_SAFETY_WORKSHEET.md).
5. **Known Technical Caveats (Honest Android Platform Limits):**
   - `OpenStreetMap` / `OpenFreeMap` HTTPS tile requests transmit visible map tile coordinates (`z/x/y`) and IP address while Home live map displays with location granted; offline horizon renders cleanly otherwise.
   - `Reminder` notifications use Android NotificationChannels whose system channel sound caches after initial OS channel creation (muting/quiet badge via `setSilent` still suppresses on demand), whereas `FocusAlarmRingingService` dynamically applies user-selected built-in/custom sound and volume (`20%–100%`) directly via `MediaPlayer`.
