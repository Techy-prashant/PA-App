# PA-App — Full Application Privacy, Security & Permission Audit

> **Audit Date:** 2026-12-28  
> **Codebase Audited:** `in.prashant.paapp` (`main`, post-Phase 06 commit `eda5934fb0a4ddff6e789e8fcba7471c0dcd0917`, Room schema v4)  
> **Scope:** Every screen, repository, database table, DataStore preference, Manifest permission, Service, Receiver, Worker, file path, and transitive runtime dependency (`releaseRuntimeClasspath`).

---

## 1. Executive Summary

PA-App is a **local-first, account-free** Android application. User tasks, recurring rules, reminders, focus alarms, activity sessions, GPS route coordinates, body metrics, and profile preferences live strictly on the device in app-private storage (`pa_app.db`, DataStore `.preferences_pb`, and `filesDir/profile_photos/`).  

**The app is NOT completely offline-only when the Home live map is active with location granted:** MapLibre Native SDK (`org.maplibre.gl:android-sdk-opengl:13.8.1`) requests vector map tiles (`TileJSON` + `.pbf` vector tiles) over HTTPS from `https://tiles.openfreemap.org/planet` (OpenFreeMap / OpenMapTiles), which inherently discloses requested viewport coordinates (`z/x/y`) and device IP address to the tile CDN. Additionally, when the device grants Location permission and Google Location Accuracy is enabled at the OS level, `com.google.android.gms:play-services-location:21.4.0` operates according to the user's device Google Play Services location configuration.

---

## 2. Complete Inventory of Data Flows

| Category | Fields / Artifacts | Source | Storage Location | Transmitted Off-Device? | Retention & Deletion |
|---|---|---|---|---|---|
| **Profile & Onboarding** | Preferred name, avatar ID, optional custom photo (`avatar_*.jpg`), optional age/height (cm)/weight (kg), wake/sleep/work schedule, active days, break rhythm, goals, preferences, retention window | User input in Onboarding or Profile Studio | `DataStore` (`pa_app_profile.preferences_pb`) & `context.filesDir/profile_photos/` | **No** | Deleted via `Delete profile`, full local wipe, or removing photo |
| **App Preferences** | Theme (`LIGHT`/`DARK`/`SYSTEM`), `notif_rationale_dismissed`, optional Home map reference (`home_ref_lat`, `home_ref_lon`) | User toggle or first valid Home map fix | `DataStore` (`pa_app_preferences.preferences_pb`) | **No** | Resettable via `Reset`/`Recalibrate` or full local wipe |
| **Tasks & Timetable** | Task title, optional notes, scheduled date/time, weekly repeat mask, start/end dates, completion/skip/reschedule overrides | User input in Task Editor / Occurrence Sheet | Room DB (`tasks`, `task_occurrences`) | **No** | Deleted individually, series-deleted, pruned via confirmed retention cleanup, or full local wipe |
| **Reminders & Alarms** | Reminder title/notes, date/time, optional linked task ID, scheduling mode; Alarm label, hour/minute, weekdays, snooze length, ringtone URI title | User input in Reminder / Alarm Editor | Room DB (`reminders`, `focus_alarms`) + Android `AlarmManager` / `WorkManager` IDs | **No** (Sound URI stays local unless user selects a cloud-backed system tone via Android Picker) | Cancelled on edit/delete/disable/task cascade delete/full wipe |
| **Activity Sessions & Routes** | Activity type (`WALKING`/`RUNNING`/`MOVEMENT`), timestamps, active duration, distance (km), hardware step count (if available), MET calorie estimate, route `lat`/`lon`/accuracy/speed/timestamp points | User-started Activity session + hardware `Sensor.TYPE_STEP_COUNTER` + `FusedLocationProviderClient` | Room DB (`activity_sessions`, `activity_route_points`) | **No** raw GPS tracks or coordinates are uploaded; if Home map renders nearby tiles simultaneously, MapLibre fetches `z/x/y` tiles around viewport | Individual session deletion (`ON DELETE CASCADE` deletes all route points), Activity-only clear, confirmed retention cleanup, or full wipe |
| **Live Home Map Viewport** | Current foreground GPS/network coordinates (held in memory) | `FusedLiveLocationRepository` (`ON_RESUME`–`ON_STOP` only when Location granted) | **In-memory only** (except optional Home reference in DataStore) | **Indirectly via map tiles:** MapLibre requests `z/x/y` tiles from `tiles.openfreemap.org` covering the visible viewport + device IP | Memory cleared when Activity stops or permission is revoked; HTTP cache managed internally by MapLibre inside `cacheDir` |
| **Diagnostic & Crash Logs** | None collected or transmitted | Code audit (`app/src/main`) | Zero `Log.*` calls writing task content, GPS, PII, or tokens; zero crash-reporting SDKs | **No** | N/A |

---

## 3. Runtime Dependency Audit (`releaseRuntimeClasspath`)

Audited via `./gradlew :app:dependencies --configuration releaseRuntimeClasspath --no-daemon`:

- **AndroidX / Jetpack & Kotlin (`androidx.*`, `org.jetbrains.kotlin:kotlin-stdlib`):** Core KTX `1.20.0`, Activity Compose `1.13.1`, Lifecycle `2.11.1`, Compose BOM `2026.09.00`, Material 3 `1.4.0`, Navigation `2.10.2`, Room `2.8.5`, DataStore `1.3.0`, WorkManager `2.12.0`. Strictly local UI, persistence, and job scheduling.
- **MapLibre Native Android (`org.maplibre.gl:android-sdk-opengl:13.8.1`, BSD-2):** Native OpenGL vector map renderer. Connects over HTTPS solely to the configured `MapTileSourceConfig.tileJsonUrl` (`https://tiles.openfreemap.org/planet`) when rendering the Home map after a valid location fix.
- **Google Play Services Location (`com.google.android.gms:play-services-location:21.4.0`):** Provides `FusedLocationProviderClient` for initial fresh fix and foreground location updates when user grants Location permission. Dispatched through system Google Play Services; governed by Android location settings when Google Location Accuracy is enabled by the device owner.
- **Confirmed Absent:** Zero ad networks, zero analytics/telemetry SDKs (no Firebase, Crashlytics, AppsFlyer, Mixpanel, Sentry), zero social login SDKs, zero cloud storage SDKs, zero WebViews.

---

## 4. Permission Audit (`AndroidManifest.xml`)

| Permission | Feature / Screen | When Requested | Essential? | Denial Behavior & Fallback | Alternatives Considered |
|---|---|---|---|---|---|
| `INTERNET` | Home live map vector tiles; opening external OSM attribution / Privacy links | Install-time (normal permission) | Optional enhancement | Map displays local-only Canvas horizon & `Offline · Retry` state cleanly | Shipping bundled offline planet tiles is impractical (>100 GB); OSM links open system browser |
| `ACCESS_NETWORK_STATE` | MapLibre connectivity checks | Install-time (normal permission) | Optional helper | Avoids blind tile retries when offline | Checking `ConnectivityManager` directly avoids wasted requests |
| `ACCESS_COARSE_LOCATION` | Home live map (approximate mode); Activity route tracking (approximate fallback) | Contextual tap on Home map, Onboarding Step 5, Activity `Route GPS` chip, or Settings | Optional | App operates fully as planner + timer-only activity tracker; map displays location prompt CTA | Device-only manual location entry cannot render real current position |
| `ACCESS_FINE_LOCATION` | Precise neighborhood map centering & accurate Activity GPS routes | Requested alongside `COARSE` contextually when user opts into map/route | Optional | Degrades gracefully to approximate mode (zoom capped at `14.2`, labeled `Approx`) if user chooses Approximate in Android 12+ dialog | Coarse-only degrades route distance accuracy markedly |
| `ACTIVITY_RECOGNITION` | Hardware step counter (`Sensor.TYPE_STEP_COUNTER` / `STEP_DETECTOR`) during active sessions & Home/Activity step readout | Contextual tap in Onboarding Step 5, Activity `Steps` chip, or Settings | Optional | Steps display `"—"` / `"Unavailable"` honestly without fabricating counts | None; required by Android 10+ to read hardware step sensors |
| `POST_NOTIFICATIONS` | Gentle reminder notifications, Focus Alarm alerts, active workout foreground notification | Contextual prompt when creating/saving first Reminder or Focus Alarm, Onboarding Step 5, or Settings Alerts tab | Optional | Tasks, planner, and in-app active alarm/session banners continue working; silent skip without crash or repeated prompts | None on Android 13+ |
| `SCHEDULE_EXACT_ALARM` | User-opted exact Reminder minute & Focus Alarm `setAlarmClock` | Contextual Settings shortcut (`OS settings`) when user selects Exact time / Focus Alarm | Optional | Transparently falls back to WorkManager / `setAndAllowWhileIdle` (`"May shift slightly"` badge displayed honestly) | Using `USE_EXACT_ALARM` would exceed Play alarm-clock eligibility unless solely an alarm app |
| `USE_FULL_SCREEN_INTENT` | Show Focus Alarm lockscreen ringing screen (`FocusAlarmRingingActivity`) when alarm fires | Checked via `NotificationManager.canUseFullScreenIntent()` on Android 14+ | Optional | Falls back cleanly to high-priority notification with `Snooze` & `Dismiss` actions + in-app Home/Planner ringing banner | High-priority notification alone works unlocked, full-screen helps lockscreen wakeups where permitted |
| `FOREGROUND_SERVICE` + `FOREGROUND_SERVICE_MEDIA_PLAYBACK` | `FocusAlarmRingingService` plays alarm sound while ringing screen/notification is active | Started only when a scheduled Focus Alarm fires | Required for ringing audio | Notification remains visible if audio stopped/muted; 90s auto-silence safety | Notification channel sound alone cannot respect dynamic user Snooze/Dismiss stop instantaneously |
| `FOREGROUND_SERVICE_LOCATION` | `ActivityTrackingService` (`location` type only when user starts Activity with Route GPS on & permitted) | Only when user explicitly presses `Start` on Activity with Route GPS enabled | Required for screen-off route recording without background location permission | Falls back to local Room start-timestamp timer without route updates when location denied/disabled | Alternative (`ACCESS_BACKGROUND_LOCATION`) is far more invasive and explicitly avoided |
| `FOREGROUND_SERVICE_HEALTH` | `ActivityTrackingService` (`health` type only when `ACTIVITY_RECOGNITION` + hardware step sensor are both active) | Only when user explicitly presses `Start` with hardware step tracking enabled | Required for screen-off step deltas when route GPS is off | Falls back to timer-only or `LOCATION`-only FGS cleanly without throwing `SecurityException` | Running un-typed background service is disallowed on Android 14+ |
| `RECEIVE_BOOT_COMPLETED` | `SystemRescheduleReceiver` restores scheduled Reminders & Focus Alarms after reboot/update | System broadcast | Essential for reliable local alarms | Alarms would be lost on reboot if omitted | No reliable local alternative |
| `VIBRATE` | Gentle haptic/alarm vibration for Focus Alarms & notifications | Install-time (normal) | Optional | Respects silent/notification toggles cleanly | Notification channel defaults |

**Confirmed Not Requested:** `ACCESS_BACKGROUND_LOCATION`, `CAMERA`, `RECORD_AUDIO`, `READ_CONTACTS`, `READ_EXTERNAL_STORAGE`, `WRITE_EXTERNAL_STORAGE`, `READ_MEDIA_*`, `AD_ID`, `ACCESS_FINE_LOCATION` silently in background.

---

## 5. Components, Backup, and Storage Security Audit Findings

1. **Services & Receivers (`AndroidManifest.xml`):**
   - `FocusAlarmRingingService` (`exported="false"`, `foregroundServiceType="mediaPlayback"`)
   - `ActivityTrackingService` (`exported="false"`, `foregroundServiceType="location|health"`)
   - `ReminderReceiver` (`exported="false"`), `FocusAlarmReceiver` (`exported="false"`)
   - `SystemRescheduleReceiver` (`exported="true"` required by OS for `BOOT_COMPLETED`, `TIMEZONE_CHANGED`, `TIME_SET`, `MY_PACKAGE_REPLACED`, `ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED`; reconciles local schedules idempotently).
2. **Backup Configuration Finding (Action Required in Phase 07):**
   - Currently `AndroidManifest.xml` only sets `android:allowBackup="false"`, which triggers Android Lint `DataExtractionRules` and does not govern Android 12+ (`API 31+`) Google cloud backup or device-to-device (D2D) transfers cleanly.
   - **Remediation:** Add explicit `res/xml/data_extraction_rules.xml` (Android 12+) and `res/xml/backup_rules.xml` (Android 11 and below) excluding Room databases (`pa_app.db`), DataStore preferences (`datastore/`), and `files/profile_photos/` from cloud backup/D2D so sensitive location trails, tasks, and health measurements stay device-local and users rely on explicit, transparent JSON Export/Import.
3. **Logging & Secret Audit:**
   - Zero `Log.*`, `println`, or network secrets in `app/src/main`.
   - One `InlinedApi` warning in `lintDebug` on `AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED` inside `SystemRescheduleReceiver.kt` (compile-time constant string, safe to guard with `Build.VERSION_CODES.S` + action string literal or `@SuppressLint`).
4. **Dead Code Audit:**
   - `LocalAreaLocationHelper.kt` was superseded in Phase 04 by `FusedLiveLocationRepository`. Remove it in Phase 07 cleanup to minimize attack/audit surface.
5. **Retention Setting Audit:**
   - `UserProfile.localDataRetention` exists in DataStore, but previously had no user-triggered pruning flow ("All settings must actually affect application behaviour"). Remediate in Phase 07 with explicit, user-confirmed historical cleanup inside Privacy & Data controls (never silent deletion).
6. **Encryption at Rest Evaluation:**
   - Room SQLite and DataStore currently rely on Android's OS-level file-based encryption (FBE / keystore per-user sandboxing on API 26+, private app internal storage `MODE_PRIVATE`). Adding SQLCipher/Tink would add ~5–8 MB native libraries and keystore recovery complexity (risking unrecoverable user data loss on key invalidation). Because PA-App is account-free and protects app-private storage + excludes cloud backups + never transmits DB rows, OS FBE + explicit JSON Export + optional local Privacy lock / clean data deletion is the balanced security posture for v1, documented transparently without claiming application-layer DB encryption.
