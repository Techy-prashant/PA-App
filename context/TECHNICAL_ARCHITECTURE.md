# Technical Architecture

> Status: Approved Phase 0 / Phase 01 architecture baseline.

## 1. Platform

- Native Android application (`in.prashant.paapp`).
- Kotlin.
- Jetpack Compose + Material 3 (custom PA-App design system).
- Gradle Kotlin DSL + Version Catalog (`gradle/libs.versions.toml`).
- Minimum SDK: API 26 (Android 8.0).
- Compile SDK: API 37.
- Initial DI: Manual `AppContainer`.
- Android Studio / Git / GitHub (`Techy-prashant/PA-App`).

Do not build the main interface using WebView.

## 2. Architecture principles

Use a pragmatic layered architecture:

- **Presentation:** Compose screens, UI state, navigation and reusable components.
- **Domain:** business rules and use cases where they provide meaningful separation.
- **Data:** repositories, local persistence, Android platform adapters and external integrations.

Prefer unidirectional data flow:
- UI emits user actions.
- ViewModels expose observable UI state.
- Repositories own data access.
- UI collects state lifecycle-aware.

Avoid creating abstractions for every class. Architecture should support testability and change without slowing down a small app.

## 3. Approved package structure

```text
app/
  src/main/
    java/in/prashant/paapp/
      PAApp.kt
      MainActivity.kt
      core/
        common/
        data/
          local/       # PAAppDatabase, TaskEntity, TaskDao, RoomTypeConverters
          model/       # Task domain model
          preferences/ # DataStore UserPreferencesRepository
          repository/  # TaskRepository & OfflineTaskRepository
        design/
        di/            # AppContainer
        navigation/
      feature/
        activity/      # ActivityScreen & ActivityViewModel
        home/          # HomeScreen & HomeViewModel
        planner/       # PlannerScreen & PlannerViewModel
    res/
      font/       # Manrope Regular, Medium, SemiBold, Bold
      values/     # Light/Dark/System theme resources & strings
  schemas/        # Room exported JSON schemas (for safe migrations)
  src/test/
  src/androidTest/
context/
```

As persistence, scheduling, sensors, and settings phases are reached, additional packages (e.g., `core/permissions/`, `core/time/`, `core/notifications/`, `data/local/`, `domain/`) will be added cleanly under `in.prashant.paapp/` without breaking the feature-based module boundaries.

## 4. UI and design system

- Jetpack Compose with Material 3 foundations.
- Centralise colours, typography, shapes, spacing and component styles.
- Support light, dark and system theme.
- Use a single source of truth for design tokens.
- Support dynamic font scaling and accessibility semantics.
- Keep exactly three primary bottom navigation destinations: **Home**, **Planner**, and **Activity**, plus a global floating **`+`** quick-creation action.
- Avoid scattering hard-coded colour values or dimensions through screens.

The approved visual direction is warm, playful and minimal, with Warm Cream (`#F8F5EC`), Periwinkle (`#777DE8`), Lime (`#D8F16A`), Teal (`#247E78`), Tangerine (`#F16A43`), and Coral (`#C64E49`), using **Manrope** typography across Light, Dark, and System themes. See `BRAND_IDENTITY.md` and `DESIGN_SYSTEM.md`.

## 5. Persistence and offline-first behaviour

Current local-first persistence baseline (Phase 06):

- **Room (`2.8.5` via KSP `2.3.16`):** `PAAppDatabase` (`version = 4`, `exportSchema = true` in `app/schemas/`, explicit `MIGRATION_1_2`, `MIGRATION_2_3`, and `MIGRATION_3_4`, zero destructive fallback).
  - `TaskEntity` (`tasks`): one-time tasks and `WEEKLY` recurring series definitions (`repeat_type`, `recurrence_weekdays` bitmask, `recurrence_start_date`, `recurrence_end_date`).
  - `TaskOccurrenceEntity` (`task_occurrences`, FK `ON DELETE CASCADE`, `UNIQUE(task_id, original_date)`): stores only per-occurrence state overrides (`PENDING`, `COMPLETED`, `SKIPPED`), `rescheduled_date`, and `rescheduled_time`.
  - `RecurrenceEngine` expands series rules dynamically across date ranges in chronological order (timed tasks ascending first, then untimed).
  - `ReminderEntity` (`reminders`, optional FK to `tasks` with `ON DELETE CASCADE`): standalone or task-linked scheduled reminders (`FLEXIBLE_WORKMANAGER` / `EXACT_PREFERRED`), completion status, and timestamps.
  - `FocusAlarmEntity` (`focus_alarms`): dedicated alarms (`hour`, `minute`, `repeat_weekdays`, `is_enabled`, `snooze_duration_minutes`, `snoozed_until_epoch_millis`, `ringing_started_at_millis`).
  - `ActivitySessionEntity` (`activity_sessions`) and `ActivityRoutePointEntity` (`activity_route_points`, FK `ON DELETE CASCADE`): user-initiated Walk, Run, and Travel/Movement sessions with pause/resume durations, distance, optional step counts, optional calorie estimates, and filtered route coordinates.
- **DataStore Preferences (`1.3.0`):** `DataStoreUserPreferencesRepository` (`pa_app_preferences` — theme, notification/alarm settings, `notification_rationale_dismissed`, saved Home reference coordinates) and `DataStoreUserProfileRepository` (`pa_app_profile`) persisting theme and local personalisation profile.
- No account or cloud backend required.

Future entities (only added if separately approved):

- `Folder` only if user-defined folders are approved

Do not store every sensor reading indefinitely. Store aggregates and only the route points required for user-recorded sessions.

Use database migrations for schema changes. Never destroy user data to simplify a migration.

## 6. Scheduling and alarms (Phase 05)

- **Reminders (`AndroidReminderAlarmScheduler`, `ReminderWorker`, `ReminderReceiver`):**
  - Uses WorkManager (`androidx.work:work-runtime-ktx:2.12.0`) `OneTimeWorkRequest` (unique work per reminder ID) for deferrable / standard gentle reminders.
  - Uses `AlarmManager.setExactAndAllowWhileIdle` only when the user enables exact reminder timing AND `AlarmManagerCompat.canScheduleExactAlarms(...)` is granted; otherwise transparently falls back to WorkManager / `setAndAllowWhileIdle` (`Reminder.usesApproximateTiming()` / `"May shift slightly"` UI badge).
- **Focus alarms (`FocusAlarmReceiver`, `FocusAlarmRingingService`, `FocusAlarmRingingActivity`):**
  - Uses `AlarmManager.setAlarmClock` when exact alarms are permitted, falling back transparently to `setAndAllowWhileIdle` if revoked on Android 12+.
  - Dedicated ringing experience via foreground `FocusAlarmRingingService` (media/alarm ringtone + vibration respecting user toggles) and lockscreen-friendly `FocusAlarmRingingActivity` supporting Snooze and Dismiss actions.
- **Deterministic PendingIntent identities (`PendingIntentIds`):** Stable non-colliding `requestCode` namespaces (`1_000_000 + id` for reminders, `2_000_000 + id` for alarms, `3_000_000 + id` for snooze/dismiss actions) ensure editing, disabling, deleting, or reboot restoration cancels obsolete alarms cleanly without duplicates.
- **System restoration (`SystemRescheduleReceiver`):** Reconciles all scheduled reminders and enabled alarms on `BOOT_COMPLETED`, `TIMEZONE_CHANGED`, `TIME_SET`, `MY_PACKAGE_REPLACED`, and `ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED`, as well as on app startup (`PAApp.onCreate`).
- **Time-zone & DST handling:** `FocusAlarmScheduleCalculator` converts stored `(hour, minute)` wall-clock schedules against `ZoneId.systemDefault()`, choosing the next future local `ZonedDateTime` (including post-DST shifts) cleanly; `ReminderScheduleCalculator` stores `Instant` timestamps evaluated against current `Clock`.

## 7. Camera / smile challenge

- Camera permission is requested only when the user enables and enters the challenge.
- Start camera only from a visible, user-facing activity and after permission.
- Prefer on-device processing.
- Do not save or upload frames by default.
- Release camera resources immediately after challenge completion or exit.
- Provide a fallback if permission is denied or camera is unavailable.
- The challenge must not be represented as secure identity verification.

Do not rely on background camera activation. Android privacy indicators and background restrictions must be respected.

## 8. Steps, activity recognition and location (Phase 06)

- **Step sensing (`AndroidStepSensorMonitor`):** Reads `Sensor.TYPE_STEP_COUNTER` (cumulative delta) with `Sensor.TYPE_STEP_DETECTOR` fallback strictly when hardware sensors exist and `ACTIVITY_RECOGNITION` is granted. Reports `HARDWARE_UNAVAILABLE` or `PERMISSION_REQUIRED` honestly without fabricating step counts.
- **Session lifecycle (`ActivitySessionTracker`, `ActivityTrackingService`):** Active sessions start only on explicit user action, persisting start/pause/resume timestamps in Room (`activity_sessions`) and filtered fixes in `activity_route_points`.
- **Foreground service types:** Declares `foregroundServiceType="location|health"` on `ActivityTrackingService` (`paapp_activity` low-importance notification channel), calling `ServiceCompat.startForeground(...)` with strictly the runtime-granted type mask (`LOCATION` only when location permitted & route enabled; `HEALTH` only when `ACTIVITY_RECOGNITION` & step sensor are available). Falls back to timer-only Room persistence when neither hardware/permission signal is enabled.
- **Route quality & privacy:** `ActivityMetricsCalculator.evaluateRoutePoint` enforces `LocationFixFilter` rules + minimum `3.0 m` displacement before adding Haversine distance or persisting points. Pause and Finish immediately stop location listeners and step collectors. No background location (`ACCESS_BACKGROUND_LOCATION`) is requested.
- **Calories & pace:** MET-based calorie estimates require duration `>= 10 s` and user-configured Profile weight (returning `null` / `"Not estimated"` otherwise). Pace returns `null` below `0.05 km`.
- **Home integration:** Today's recorded routes overlay directly onto MapLibre (`pa_travel_routes_source` / `pa_travel_routes_line_layer`) and the fallback canvas in Walk Teal (`#247E78`), Run Tangerine (`#F16A43`), and Ride Periwinkle (`#777DE8`), alongside real daily step and distance totals.

## 9. Maps & Live Location-Centred Home Map (Phase 04–05)

- **Mapping engine:** MapLibre Native Android SDK (`org.maplibre.gl:android-sdk-opengl:13.8.1`, BSD-2) rendered in `textureMode(true)` inside `LocalTravelMapCard`.
- **Tile source & attribution:** Configurable OpenStreetMap-compatible vector tiles via `MapTileSourceConfig` (defaulting to OpenFreeMap `https://tiles.openfreemap.org/planet`, OpenMapTiles schema, zero API keys). Optional OpenFreeMap branding was removed in Phase 05 in accordance with OpenFreeMap's license statement while keeping a clearly visible clickable attribution pill (`© OpenMapTiles · © OpenStreetMap contributors` linking to `https://www.openstreetmap.org/copyright`) inside `LocalTravelMapCard`, alongside offline/tile-failure recovery (`Offline · Retry`).
- **Custom visual style (`PAAppMapStyle`):** Warm cream `#F8F5EC` ground in Light mode and deep slate-teal `#122826` in Dark mode, with muted parks/meadows/water/flat building footprints, clean rounded road hierarchies, and zero POI icons, traffic, transit overlays, 3D extrusions, or excessive labels.
- **Foreground location tracking & MapView lifecycle (`FusedLiveLocationRepository`, `LocalTravelMapCard`):** Backed by `com.google.android.gms:play-services-location:21.4.0` (`getCurrentLocation()` initial fresh fix with balanced-power & `LocationManagerCompat` fallbacks, plus foreground `requestLocationUpdates()` active between `ON_RESUME` and `ON_STOP`). `MapView` invokes `onCreate(null)` and syncs immediately with the current Lifecycle state on mount so live rendering recovers cleanly post-resume. Fix age uses `SystemClock.elapsedRealtimeNanos()` and initial indoor tolerance is `350f` m. No background location permission, no wake-locks, and raw coordinates are never logged or uploaded. Physical-device outdoor GNSS behaviour remains unverified until tested on hardware (`Medium_Phone_API_37.0` emulator used during Phase 05).
- **Local reference point & adaptive zoom (`AdaptiveMapZoomCalculator`, `LocationFixFilter`):** The first valid location fix persists locally in `UserPreferencesRepository` DataStore (`home_ref_lat`, `home_ref_lon`, resettable/recalibratable from Settings). Camera target always stays centered on the latest valid `currentLocation` (when auto-follow is active, with manual pan revealing a `Recenter` control), while zoom smoothly interpolates from distance between saved home reference and current position (`17.5` stationary -> `16.5` at 500 m -> `15.5` at 1 km -> `14.0` at 3 km -> `13.5` at 5 km -> `12.5` at 10 km -> `11.5` at 20 km -> clamped `[6.0, 17.5]`, and capped at `14.2` for approximate fixes). `LocationFixFilter` rejects invalid coordinates, stale fixes, poor accuracy, implausible unconfirmed spikes, and micro-jitter.

## 10. Notifications and daily summary (Phase 05)

- **Notification channels (`PAAppNotificationManager`):**
  - `reminders` (`NotificationManager.IMPORTANCE_HIGH`): gentle or exact scheduled reminder notifications with **Done**, **Dismiss**, and deep-link tap (`PAAppActions.EXTRA_DESTINATION = "planner"`).
  - `focus_alarms` (`NotificationManager.IMPORTANCE_HIGH` with `USAGE_ALARM` audio attributes): full-screen intent / high-priority alarm alerts backed by `FocusAlarmRingingService`, supporting **Snooze** and **Dismiss** actions.
- **Android 13+ notification permission:** Requested contextually when creating/saving notifications or from Settings, persisting a rationale-dismissal flag (`notification_rationale_dismissed`) in DataStore so denied permissions never crash or trigger repetitive nagging. Notifications are skipped cleanly when disabled in OS or app preferences.
- **Future daily summary:** At most one daily activity summary notification (scheduled in Activity phase, respecting platform background constraints).

## 11. MCP / external assistant integration

Future architecture only.

Do not embed provider API keys in the Android APK. A secure MCP integration may require a separately hosted service or a supported local bridge.

Before implementation define:
- Which assistant clients are supported.
- Authentication and account linking.
- OAuth/token storage and revocation.
- Tool allowlist and data scopes.
- Confirmation requirements for create/update/delete actions.
- Rate limits and audit log.
- Whether any server stores user data.
- Data deletion and retention policy.

Start with read-only, narrow tools if this feature is approved. Add write operations only with confirmation.

## 12. Security and privacy

- Keep personal data local by default.
- Do not log task content, location coordinates, camera frames or personal identifiers.
- Use Android Keystore-backed protection for secrets if any are introduced.
- Do not store secrets in source control.
- Minimise permissions.
- Provide data export and deletion.
- Document what each permission enables.
- Do not transmit data without explicit consent and a documented purpose.

## 13. Testing strategy

### Unit tests
- Recurrence generation and skipped dates.
- Time-zone and clock-change behaviour.
- Alarm identity and rescheduling logic.
- Distance, pace and GPS filtering.
- Activity classification uncertainty.
- Daily summary and streak calculations.
- Retention policy.

### Instrumentation tests
- Room persistence and migrations.
- Notification setup where testable.
- Permission-denial flows.
- Compose navigation and key user journeys.
- Reboot/alarm flows on supported test devices.

### Manual device tests
- At least one physical device with step sensor.
- Device without step sensor if available.
- Location denied/approximate/precise.
- Battery saver and background restrictions.
- Reboot and app update.
- Camera unavailable/denied.
- Light/dark themes and large font sizes.

## 14. Build and quality gates

Before declaring a phase complete:
- Run the relevant unit tests.
- Run Android lint.
- Build the debug variant.
- Run instrumentation tests where available.
- Inspect Git diff and status.
- Record known limitations.
- Do not claim success for commands that were not run.

Exact SDK, dependency and plugin versions must be selected after checking current compatibility. Do not invent version numbers in documentation.

---

## 15. Phase 07 Privacy, Backup, Export/Import & Adaptive Architecture

- **Cloud Backup & D2D Exclusions (`backup_rules.xml`, `data_extraction_rules.xml`):** `AndroidManifest.xml` binds explicit XML exclusion rules so Android Auto Backup and device-to-device transfer omit `databases`, `profile_photos`, `datastore`, and `sharedpref`. Portable transfers happen strictly via user-initiated JSON export/import.
- **Portable Backup, Retention & Wipe (`core/privacy/PAAppBackupDataManager`):**
  - Exports structured `schemaVersion = 1` JSON snapshots across Room entities (tasks, occurrences, reminders, focus alarms, activity sessions + route points) and DataStore profile/preferences, excluding saved Home reference coordinates by default unless explicitly opted in.
  - `parseAndValidateBackup()` strictly validates schema version, JSON structure, enum integrity, and counts before confirming restore (`restoreFromBackup()` remaps IDs safely across foreign keys cleanly inside repositories).
  - Enforces selected `LocalDataRetention` windows via previewed eligibility counts (`countRetentionEligibleItems`) and user-confirmed pruning (`applyRetentionCleanup`), alongside selective (`clearActivityDataOnly`, `clearPlannerDataOnly`) and full wipe (`wipeAllLocalData(resetToFirstLaunchOnboarding = true)`).
- **Offline Legal Transparency (`core/privacy/PAAppLegalContent.kt` & `ProfileSettingsSheet` `Access & Data`):** Exposes offline Privacy Policy and Terms of Use modals alongside granular permission status cards (including location precision, Android location services state, exact alarm capability, notification channel access, and activity recognition).
- **Adaptive Layout System (`core/design/AdaptiveLayout.kt`):** Classifies viewport dimensions into `COMPACT` (`< 600 dp`), `MEDIUM` (`600–839 dp`), and `EXPANDED` (`>= 840 dp`) width classes plus `isShortLandscape` (`height < 480 dp && width >= 560 dp`). `AdaptiveLayoutContainer`, `SignatureBottomDock`, `OnboardingScreen`, `HomeScreen`, `PlannerScreen`, and `ActivityScreen` cap `widthIn(max = ...)` before `fillMaxWidth()` and adapt into clean two-pane splits (`MEDIUM >= 700 dp` and `EXPANDED`) while preserving the three-tab bottom dock and frozen design tokens.
- **Release Optimization:** Release variant (`app/build.gradle.kts`) enables `isMinifyEnabled = true` and `isShrinkResources = true` with dedicated Room, Compose, DataStore, Play Services Location, and MapLibre ProGuard keep rules in `app/proguard-rules.pro`.

---

## 16. Brand Polish, Alarm Audio Policy & Time Format Consistency

- **Official SplashScreen & Launcher Assets:** `MainActivity` uses `androidx.core:core-splashscreen:1.2.0` (`Theme.PAApp.Starting` light/night + `ic_splash_mark.xml`), keeping the splash visible cleanly until `AppThemeUiState.Ready` emits. Launcher iconography lives in `mipmap-anydpi/` (`ic_launcher_background.xml`, `ic_launcher_foreground.xml`, `ic_launcher_monochrome.xml`) plus generated anti-aliased legacy `ic_launcher.png` / `ic_launcher_round.png` across `mdpi`–`xxxhdpi` and monochrome notification badge `ic_stat_paapp.xml`.
- **Alarm Audio Architecture (`FocusAlarmAudioPolicy`, `FocusAlarmRingingService`, `RingtonePickerHelper`):**
  - Bundles three original PCM `.wav` chimes in `res/raw/` (`pa_chime_calm`, `pa_chime_bright`, `pa_pulse_focus`) resolved via portable `pa_raw://` identifiers alongside optional Android Ringtone Picker system URIs.
  - Before ringing, `FocusAlarmAudioPolicy` evaluates Android `NotificationManager.currentInterruptionFilter` (`INTERRUPTION_FILTER_NONE` / `INTERRUPTION_FILTER_PRIORITY` category checks on API 28+), device `STREAM_ALARM` volume, user mute toggles, `alarmVolumePercent` (`20%–100%`), and `alarmVibrationEnabled`.
  - Requests transient `AudioFocusRequest` (`AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK`, `USAGE_ALARM`), fades `MediaPlayer` in smoothly, falls back to built-in `pa_chime_calm` if an external URI fails, and abandons audio focus cleanly on Snooze, Dismiss, timeout, or `onDestroy()`.
- **Global Time Format (`TimeFormatPreference`, `LocalUse24HourFormat`) & Onboarding Privacy:** `UserProfile.timeFormatPreference` (`SYSTEM | HOUR_12 | HOUR_24`) drives `PAAppShell`'s `LocalUse24HourFormat` `CompositionLocal`, keeping clocks, tasks, reminders, alarms, ringing screen, notifications, and session logs aligned. `OnboardingScreen` shares `LegalDocumentDialog` in Steps 1 & 5 and refreshes permissions on `ON_RESUME`.
