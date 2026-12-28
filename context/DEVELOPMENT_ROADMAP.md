# Development Roadmap — PA-App

> **Philosophy:** *Build first, perfect in iterations.* Complete each phase cleanly, verify with builds, tests, lint, and emulator checks, and push one scoped commit per completed phase.

---

## Phase 0: Android Project Setup *(Current Scope)*
**Objective:** Establish documentation alignment and a clean, building native Android project (`in.prashant.paapp`).
- Reconcile documentation conflicts across `AGENTS.md`, `README.md`, and `context/`.
- Generate the native Android project with Gradle Kotlin DSL (`gradle/libs.versions.toml`) and Gradle wrapper.
- Configure `in.prashant.paapp`, display name `PA-App`, `minSdk = 26`, `compileSdk = 37`, Android manifest, launcher resources, and bundled Manrope fonts.
- Verify `.gitignore` excludes build outputs, local SDK paths, secrets, and IDE temporary files.

**Acceptance Criteria:** `./gradlew assembleDebug` succeeds cleanly with zero compilation errors.

---

## Phase 01: Design System & Application Shell *(Current Scope)*
**Objective:** Implement the centralised PA-App design system, 3-destination navigation shell, floating `+` menu, and initial screen shells.
- Package structure under `in.prashant.paapp/`: `core/design/`, `core/navigation/`, `core/common/`, `core/data/`, `core/di/`, `feature/home/`, `feature/planner/`, `feature/activity/`.
- Centralised design tokens: colours, Manrope typography scale, spacing system, shapes/corner radii, reusable buttons, icon buttons, surfaces/containers, and **Light / Dark / System** themes.
- Bottom navigation with **Home**, **Planner**, and **Activity** (preserving screen state) plus global floating **`+`** creation menu (Task, Reminder, Alarm, Activity).
- Initial functional shells for Home (with profile/settings entry point), Planner (with empty state), and Activity (with empty state & date-history framing).

**Acceptance Criteria:** Unit tests and lint pass; app runs on Android emulator in Light and Dark themes; all 3 tabs, selected states, and floating `+` menu work with no layout defects.

---

## Phase 02: Local Persistence Foundation *(Completed)*
**Objective:** Introduce Room + DataStore persistence infrastructure and ViewModel state wiring.
- Implemented `PAAppDatabase` (Room `2.8.5` + KSP `2.3.16`, `exportSchema = true`, no destructive fallback), `TaskEntity` (indexed `tasks` table), `RoomTypeConverters`, `TaskDao`, and `OfflineTaskRepository`.
- Implemented `DataStoreUserPreferencesRepository` (`1.3.0`) persisting `ThemeMode` across app restarts with anti-flicker loading handling in `MainViewModel` / `MainActivity`.
- Integrated `HomeViewModel`, `PlannerViewModel`, and `ActivityViewModel` via `DefaultAppContainer`.

**Acceptance Criteria:** Room in-memory CRUD/date-filter tests, DataStore persistence/restart tests, lint, debug build, and emulator navigation/theme checks pass.

## Phase 03: Complete Task Management *(Completed)*
**Objective:** Deliver complete local task creation, editing, completion, deletion, and Planner/Home Room integration.
- Implemented `TaskEditorViewModel` and `TaskEditorBottomSheet` (title validation, optional notes, Material 3 DatePicker & TimePicker dialogs, duplicate-submission prevention, edit & delete confirmation).
- Transformed `PlannerScreen` and `PlannerViewModel` with Today / Upcoming / Completed sections, date-chip filtering, overdue badges, and clear empty states.
- Connected `HomeScreen` / `HomeViewModel` to reactive Room `Flow` for today's progress and concise upcoming tasks, and wired Quick Create `+` → `Task` to real task creation.

**Acceptance Criteria:** All unit, Room, Compose UI, lint, and emulator visual checks pass.

## Phase 04: Timetable, Recurring Tasks & Human Portrait Refinements *(Completed)*
**Objective:** Extend Planner and Home with chronological timetable ordering, weekly recurring schedules, independent occurrence management, and original human avatar portraits.
- Implemented Room v2 (`PAAppDatabase` `version = 2` with explicit `MIGRATION_1_2`) adding weekly recurrence rule fields on `tasks` and `task_occurrences` (`UNIQUE(task_id, original_date)`, `ON DELETE CASCADE`) without pre-inserting future rows.
- Implemented deterministic `RecurrenceEngine` handling week/month/year boundaries, leap years, timed-before-untimed ordering, occurrence complete/skip/reschedule overrides, series edits, and stopping future occurrences while keeping completed history.
- Integrated recurring occurrences cleanly into `PlannerViewModel`/`PlannerScreen`, `HomeViewModel`, `TaskEditorBottomSheet`, and `RecurringOccurrenceSheet`.
- Replaced emoji-like human profile avatars with 10 original Gmail-inspired VectorDrawable portraits (`portrait_*.xml`) while preserving Animals & World categories.
- Replaced the Home decorative map Canvas with a custom-styled MapLibre Native vector street map (`PAAppMapStyle` + configurable OpenFreeMap tiles) centred on live foreground `FusedLocationProviderClient` updates (`FusedLiveLocationRepository`), persisting a local DataStore Home reference point for deterministic adaptive distance-based zoom (`AdaptiveMapZoomCalculator`, `LocationFixFilter`), manual pan + `Recenter`, approximate vs precise handling, and offline retry.

**Acceptance Criteria:** Room `1 -> 2` migration test, recurrence/occurrence unit & Compose UI tests, adaptive zoom & filter unit/UI tests, lint, debug build, and emulator walkthrough + simulated coordinate zoom checks pass cleanly.

---

## Phase 05: Reminders, Focus Alarms & Home Map Finalisation *(Completed)*
**Objective:** Implement local reminders, dedicated focus alarms, notification channels, reboot/timezone rescheduling, and close out OpenFreeMap attribution and real-device location reliability on Home.
- Implemented Room v3 (`PAAppDatabase` `version = 3` with explicit `MIGRATION_2_3`, schema `3.json`) adding `reminders` (`task_id` FK `ON DELETE SET NULL`) and `focus_alarms` (`repeat_weekdays_mask`, `snooze_minutes`, `snoozed_until_epoch_millis`).
- Implemented `ReminderScheduleCalculator`, `FocusAlarmScheduleCalculator`, deterministic `PendingIntentIds`, `AndroidReminderAlarmScheduler` (WorkManager `2.12.0` + `AlarmManager.setExactAndAllowWhileIdle` / `setAlarmClock` with transparent inexact fallback when exact alarms are denied), and `SystemRescheduleReceiver` (`BOOT_COMPLETED`, `TIMEZONE_CHANGED`, `TIME_SET`, `MY_PACKAGE_REPLACED`, `SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED`).
- Implemented `PAAppNotificationManager` (`reminders` and `focus_alarms` channels), `ReminderWorker`, `ReminderReceiver`, `FocusAlarmReceiver`, foreground `FocusAlarmRingingService` (media/ringtone sound + vibration respeccing settings), and lockscreen-friendly `FocusAlarmRingingActivity` (Snooze & Dismiss).
- Integrated Reminders and Focus Alarms cleanly into `PlannerScreen`/`PlannerViewModel`, Global Quick Create (`+`), and Home's concise `Up next` view without redesigning the approved UI or duplicating task-linked reminders.
- Finalised Home map closeout: removed optional `"OpenFreeMap"` branding per OpenFreeMap's license notice while retaining clickable `© OpenMapTiles · © OpenStreetMap contributors` attribution linking to `https://www.openstreetmap.org/copyright`; fixed `MapView.onCreate(null)` post-resume lifecycle attachment, balanced-power & `LocationManagerCompat` indoor fallbacks, `SystemClock.elapsedRealtimeNanos()` fix-age handling, and indoor accuracy threshold (`350f` m). Note: physical-device outdoor GPS remains unverified until tested on physical hardware (`emulator-5554` used for automated & simulated checks).

**Acceptance Criteria:** Room `2 -> 3` migration & cascade tests, reminder/alarm scheduling & timezone/reboot unit tests, Compose UI tests, lint, debug build, and emulator notification/ringing walkthrough pass.

---

## Phase 06: Activity Tracking, Steps & Date-Organised History *(Completed)*
**Objective:** Implement user-initiated activity tracking, foreground GPS/step tracking service, persistent session & route history, summaries, and Home integration.
- Upgraded Room to `PAAppDatabase` `version = 4` (`MIGRATION_3_4`, schema `4.json`) adding `activity_sessions` and `activity_route_points` (`ON DELETE CASCADE`, indexed by `local_date`, `status`, `(session_id, sequence_index)`).
- Implemented pure `ActivityMetricsCalculator` (active duration across pause/resume, jitter/outlier/inaccuracy route filtering, honest pace & MET calorie estimates requiring duration `>= 10 s` + body weight, and daily/weekly/monthly/streak aggregations).
- Implemented `AndroidStepSensorMonitor` (`Sensor.TYPE_STEP_COUNTER` / `TYPE_STEP_DETECTOR`, honest `HARDWARE_UNAVAILABLE` / `PERMISSION_REQUIRED` states), `ActivitySessionTracker`, and foreground `ActivityTrackingService` (`FOREGROUND_SERVICE_TYPE_LOCATION` / `FOREGROUND_SERVICE_TYPE_HEALTH` masked strictly by granted runtime permissions, `paapp_activity` channel with Pause/Resume & Finish actions, zero background tracking outside active sessions).
- Transformed `ActivityScreen` / `ActivityViewModel` with live session controls, `Day` / `Week` / `Month` summaries, week navigation, `ActivitySessionDetailSheet` (route preview + deletion confirmation), Quick Create `+ -> Activity Session`, and live Walk/Run/Ride route overlays + distance/step metrics on Home (`LocalTravelMapCard`, `HomeViewModel`).

**Acceptance Criteria:** Room `3 -> 4` migration & route cascade tests, duration/GPS filter/calories/streak unit tests, Compose session lifecycle/restart/detail/delete UI tests, lint, debug build, and emulator FGS + live route walkthrough pass.

---

## Phase 07: Complete Privacy, Security, Adaptive Design & Personal Readiness
**Status:** Implemented & verified locally (release-signed physical hardware & Play Console submission blockers remain)
**Objective:** Audit the entire application, document authentic privacy policy and Play Data Safety worksheet, implement least-privilege permissions, Privacy & Data Centre (export, validated import, selective & full wipe), backup hardening, adaptive responsive layouts (`WindowSizeClass`), accessibility verification, and release-readiness checks.
- Completed full repository and `releaseRuntimeClasspath` dependency audit in `context/PRIVACY_AUDIT.md` and Play Console Data Safety draft in `context/GOOGLE_PLAY_DATA_SAFETY_WORKSHEET.md`.
- Created honest local-first `PRIVACY_POLICY.md` and `TERMS_OF_USE.md` (with explicit `[TODO]` legal/contact/URL placeholders until owner finalisation) plus offline in-app readers inside `Settings -> Access & Data`.
- Hardened Android backup exclusions via `backup_rules.xml` & `data_extraction_rules.xml`, fixed `SystemRescheduleReceiver` `InlinedApi` API-level guard, removed dead `LocalAreaLocationHelper`, and added R8 + resource-shrinking rules (`isMinifyEnabled = true`, `isShrinkResources = true`).
- Implemented `PAAppBackupDataManager` (`schemaVersion = 1` portable JSON export with opt-in Home reference coordinates, validated JSON preview & ID-remapped import/restore, retention eligibility counter + confirmed pruning, selective planner/activity clearing, and full wipe resetting to onboarding).
- Added `AdaptiveLayout.kt` (`COMPACT`, `MEDIUM`, `EXPANDED`, `isShortLandscape`) and updated `SignatureBottomDock`, `OnboardingScreen`, `HomeScreen`, `PlannerScreen`, and `ActivityScreen` for multi-pane tablet/foldable/landscape responsiveness without altering the approved frozen visual design or bottom bar destinations.
- Documented `context/DEVICE_COMPATIBILITY_MATRIX.md` and `context/RELEASE_READINESS.md`; verified `46/46` unit tests, `26/26` instrumentation tests, `0` lint errors/warnings, debug APK, release R8 APK, release `.aab`, and emulator visual checks across portrait, landscape, expanded tablet viewport, `1.5x` font scale, and dark mode.

**Acceptance Criteria:** All local automated tests, R8 release builds/bundles, lint, backup hardening, Privacy Centre workflows, and responsive emulator layouts pass; remaining owner blockers (`[TODO]` privacy URL/email, release signing key, and physical hardware/Play Console checks) are transparently recorded.

---

## Final Polish: Brand Identity, Alarm Audio Completeness & Physical Device Readiness
**Status:** Verified locally on `Medium_Phone_API_37.0`; physical Wi-Fi ADB validation & Play release blockers remain awaiting owner action
**Objective:** Close out production-readiness gaps discovered during final codebase audit without redesigning the approved UI or architecture.
- Replaced placeholder launcher artwork with PA-App adaptive icon (`mipmap-anydpi` with Warm Cream/Periwinkle/Teal/Lime/Tangerine emblem), Android 13+ `ic_launcher_monochrome.xml`, legacy `mdpi`–`xxxhdpi` PNGs, crisp monochrome notification icon `ic_stat_paapp.xml`, and official `androidx.core:core-splashscreen:1.2.0` (`Theme.PAApp.Starting`).
- Added three original synthesized chime `.wav` resources (`pa_chime_calm`, `pa_chime_bright`, `pa_pulse_focus`), `FocusAlarmAudioPolicy` (DND Total Silence, Priority category alarms, and muted stream checks), `AudioFocusRequest`, fade-in `MediaPlayer` alarm playback, volume slider (`20%–100%`), vibration toggle, and unified `Settings -> Alerts & Sound` chips & previews.
- Added user-configurable `TimeFormatPreference` (`System | 12h | 24h`) via `LocalUse24HourFormat` across every clock, alarm, reminder, task, and session timestamp; exposed `ActivityPreference` editing in `You & Goals`; and added lightweight loading feedback across startup splash, Activity Room initial load, MapLibre tile initialization, and backup export/import/wipe operations.
- Added offline `Privacy Policy` & `Terms of Use` access in Onboarding Step 1 and Step 5 via shared `LegalDocumentDialog` and live `ON_RESUME` permission refresh + multi-location opt-in in Step 5.
- Updated `DEVICE_COMPATIBILITY_MATRIX.md`, `RELEASE_READINESS.md`, `TECHNICAL_ARCHITECTURE.md`, and `DECISIONS_LOG.md` (`DEC-016`); verified Mac `adb` readiness and prepared physical-device Wi-Fi pairing & 20-point validation guide.
