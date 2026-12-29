# Decisions Log — PA-App

> **Rule:** Record every significant product, design, and engineering decision here with date, rationale, and status. Never silently change an approved decision without updating this log.

### DEC-012 — Live Location-Centred MapLibre Home Map & Adaptive Distance Zoom
- **Date:** 2026-12-28
- **Status:** Approved / Implemented
- **Decision:**
  - Replace the decorative Canvas street map in `LocalTravelMapCard` with a real MapLibre Native Android (`org.maplibre.gl:android-sdk-opengl:13.8.1`) vector map using OpenFreeMap vector tiles (`https://tiles.openfreemap.org/planet`, OpenMapTiles schema) behind configurable `MapTileSourceConfig` and visible `© OpenFreeMap · OpenStreetMap` attribution.
  - Author custom PA-App Light (`#F8F5EC` warm cream base) and Dark (`#122826` slate-teal base) MapLibre Style JSON documents in `PAAppMapStyle` rendering real street, park, water, and flat building geometry without POIs, traffic, 3D buildings, or excessive labels.
  - Implement foreground-only location tracking (`FusedLiveLocationRepository` + `play-services-location:21.4.0`) with `getCurrentLocation()` + foreground `requestLocationUpdates()` (`ON_RESUME` to `ON_STOP`), filtering poor-accuracy, stale, jitter, and single-spike outlier fixes via `LocationFixFilter`.
  - Persist the initial valid fix locally in DataStore (`UserPreferencesRepository`) as the Home reference point (recalibratable/resettable in Settings -> `Access & Data`), while always centering the camera on `currentLocation` (or offering a `Recenter` action after manual pan) and calculating smooth piecewise-linear adaptive zoom (`17.5` stationary down to `6.0` regional, capped at `14.2` for approximate fixes) from distance between Home reference and current location.
- **Rationale:** Satisfies real geographical accuracy, responsive distance-based zoom, zero third-party navigation clutter, full Light/Dark illustration harmony, and strict local-first coordinate privacy without API keys or WebViews.

---

## Decision Entries

### DEC-001 — Native Android Stack (Kotlin + Jetpack Compose + Material 3)
- **Date:** 2026-12-27
- **Status:** Approved
- **Decision:** Build PA-App as a 100% native Android application using Kotlin, Jetpack Compose, Material 3, and Gradle Kotlin DSL. Strictly forbid WebView-based UI.
- **Rationale:** Reliable background alarms, exact scheduling, system notification integration, and tactile micro-interactions require native Android APIs and Compose rendering.

### DEC-002 — Initial Brand Colour Palette & Design Philosophy
- **Date:** 2026-12-27
- **Status:** Approved
- **Decision:** Adopt Warm Cream (`#F8F5EC`), Lime (`#D8F16A`), Periwinkle (`#777DE8`), Tangerine (`#F16A43`), Teal (`#247E78`), and Supporting Coral (`#C64E49`) with clear semantic roles across Light, Dark, and System themes.
- **Rationale:** Balances clean usability with warm, friendly productivity energy inspired by the Brainy Pop visual reference.

### DEC-003 — Offline-First Local Persistence (Room + DataStore)
- **Date:** 2026-12-27
- **Status:** Approved (v1)
- **Decision:** Store user schedules, activities, and preferences locally on-device (Room + DataStore when persistence phases begin); exclude cloud sync and user accounts from v1.
- **Rationale:** Keeps v1 focused, fast, private, and reliable without backend/auth complexity.

### DEC-004 — Android Project Generation via Verified Gradle Wrapper Matching Android Studio 2026.2
- **Date:** 2026-12-27
- **Status:** Approved / Implemented
- **Decision:** Generated the native Android Gradle Kotlin DSL project and Gradle 9.6.0 wrapper via CLI rather than the interactive Android Studio GUI wizard (which cannot be driven headlessly from an automated terminal), aligning with Android Studio 2026.2's bundled toolchain (`AGP 9.5.3`, `Gradle 9.6.0`, `Compose BOM 2026.09.00`).
- **Rationale:** Preserves the existing repository and `context/` history cleanly while producing a standard, Android-Studio-compatible project verified by `./gradlew assembleDebug`.

### DEC-005 — Authoritative Product Identity, Package Name, SDK Targets & DI
- **Date:** 2026-12-27
- **Status:** Approved
- **Decision:**
  - Display name: **PA-App**
  - Application ID / Namespace: `in.prashant.paapp`
  - `minSdk`: **26** (Android 8.0)
  - `compileSdk`: **37**; `targetSdk`: **37**
  - Primary Font: **Manrope** (static TTFs bundled in `res/font/`)
  - Themes: **Light, Dark, and System**
  - Initial DI: Manual **`AppContainer`**
- **Rationale:** Explicit product-owner decisions resolving initial Phase 0 open questions.

### DEC-006 — Approved Primary Navigation Model
- **Date:** 2026-12-27
- **Status:** Approved
- **Decision:** Primary bottom navigation contains **exactly three destinations**: **Home**, **Planner**, and **Activity**, plus a global floating **`+`** quick-creation action. Settings is accessed from Home; historical records are organised by date inside Activity. Neither `Settings` nor `Folders` is a bottom navigation tab.
- **Rationale:** Explicit product-owner override resolving earlier `Home / Add / Folders` vs `Today / Timetable` documentation conflicts.

### DEC-007 — Phase 02 Local Persistence Stack (Room + KSP + DataStore)
- **Date:** 2026-12-27
- **Status:** Approved / Implemented
- **Decision:**
  - Use **Room `2.8.5`** with **KSP `2.3.16`** (`exportSchema = true` into `app/schemas/`, explicit migrations without destructive fallback in production).
  - Store `TaskEntity.scheduledDate` (`LocalDate`) as ISO-8601 `String` and `scheduledTime` (`LocalTime?`) as `Int?` (`toSecondOfDay()`) via `RoomTypeConverters` for deterministic chronological SQL sorting without timezone drift.
  - Use **DataStore Preferences `1.3.0`** (`pa_app_preferences`) for `ThemeMode`, gating initial UI composition in `MainActivity` on `AppThemeUiState.Ready` to prevent theme flicker on cold start.
- **Rationale:** Verified compatible with AGP `9.5.3` (`compileSdk = 37`, Kotlin `2.2.10`) and satisfies offline-first, non-destructive persistence requirements.

### DEC-008 — Custom Compose Illustrations, Icon-First Signature Navigation & Local Personalisation Profile
- **Date:** 2026-12-27
- **Status:** Approved / Implemented
- **Decision:**
  - Build all illustrations ("Pip & Time" family) and animated bottom navigation icons (`SignatureBottomDock`) natively using Jetpack Compose `Canvas` and `updateTransition`/`Animatable`/`spring` APIs rather than external Lottie or third-party icon packages.
  - Persist `UserProfile` and `onboardingCompleted` in a dedicated local `DataStore<Preferences>` (`pa_app_profile`) via `DataStoreUserProfileRepository`, preserving the existing Room task database untouched.
  - Gate first-launch routing in `MainActivity` on `AppThemeUiState.Ready` so onboarding runs only when `!onboardingCompleted`, supports skipping optional fields, and handles `SavedStateHandle` draft restoration.
- **Rationale:** Zero third-party asset license ambiguity, full accessibility (`Role.Tab` + `contentDescription` + reduced-motion support), and zero migration risk to existing Room task data.

### DEC-009 — Streamlined Home Dashboard (2D Local Travel Map + Interactive Widgets) & Profile Studio
- **Date:** 2026-12-28
- **Status:** Approved / Implemented
- **Decision:**
  - Enforce **kilometer metrics only** (`km`, `cm`, `kg`) across Home, Activity, Onboarding, and Profile Settings, while allowing the user to pick either **Steps** or **Distance (km)** as their daily target (`DailyGoalType`).
  - Place a theme-native Jetpack Compose `Canvas` **2D local area map** (`LocalTravelMapCard`) at the top of Home using `TravelMapProjector` to zoom strictly to today's travelled bounding box (color-coded `Walk` Teal, `Run` Tangerine, `Ride` Periwinkle paths with inline mode badges, or an honest local area canvas when no route is recorded yet).
  - Replace verbose Home text blocks with two interactive animated numeric widgets (`PlannerAchievementWidget`, `ActivityDistanceWidget`) and a concise `NextUpcomingTaskSection`.
  - Upgrade Profile & Settings into a responsive 3-tab studio (`You & Goals`, `Alerts & Sound`, `Access & Data`) supporting local PFP upload via Android Photo Picker (`ProfilePhotoStorage` in `filesDir/pfp`), interactive height/weight/target sliders, Planner notification types & system `RingtoneManager` sound pickers for Planner & Alarm notifications, permission toggles (notifications, activity recognition, location), and local data retention windows (`Weekly only`, `1 month`, `6 months`, `1 year`, `2 years`, `5 years`).
- **Rationale:** Delivers instant customization, clear numeric comprehension on Home, and strict local-first privacy with zero cloud dependencies or map API keys.

### DEC-010 — Official Google Noto Avatar Gallery, Planner Live Clock & 48 Time-Aware Greetings
- **Date:** 2026-12-28
- **Status:** Approved / Implemented
- **Decision:**
  - Remove the duplicate top-right `+ Add task` button (and duplicate empty-state `Add task` button) from `PlannerScreen`, consolidating task creation cleanly in the bottom dock `+` button and replacing the header slot with a live local time pill (`LiveLocalClockPill`) so users can compare scheduled vs actual time immediately.
  - Replace custom-drawn simple avatar badges with **24 bundled official Google Noto Color Emoji 512px illustrations** (`googlefonts/noto-emoji`, Apache License 2.0) across three categories (`People & Bots`, `Animals`, `Nature & Vibes`) in `AvatarGalleryDialog`.
  - Expand `PersonalisationDefaults.buildPersonalGreeting` to **48 unique conversational time-based prompts** across 6 time frames (`00:00–04:59` late night questions such as `"Still up?"`, `"Don't wanna sleep?"`, `"Hustlin' tonight?"`, early morning, morning, afternoon, evening, and wind-down), rotating cleanly per session launch and on tap.
- **Rationale:** Eliminates duplicate creation affordances, upgrades avatar craft with verified Apache 2.0 Google illustrations, and keeps Home greetings engaging without repetition.

### DEC-011 — Room v2 Recurrence Schema, Dynamic Occurrence Expansion & Original Human Portrait Vectors
- **Date:** 2026-12-28
- **Status:** Approved / Implemented
- **Decision:**
  - Upgrade `PAAppDatabase` to `version = 2` via explicit non-destructive `MIGRATION_1_2` (`ALTER TABLE tasks` with `repeat_type`, `recurrence_weekdays` bitmask, `recurrence_start_date`, `recurrence_end_date`, plus `task_occurrences` table with `FOREIGN KEY ON DELETE CASCADE` and `UNIQUE(task_id, original_date)`).
  - Expand recurring series dynamically over requested date ranges via `RecurrenceEngine` (sorting timed items chronologically before untimed items) instead of inserting future occurrence rows into SQLite; persist only per-occurrence status (`COMPLETED`, `SKIPPED`) and date/time reschedules cleanly in `task_occurrences`.
  - Replace emoji human PFP artwork with 10 original multi-layer VectorDrawable human character portraits (`res/drawable/portrait_*.xml`, inspired by expressive flat portrait proportions without proprietary copying or black stroke outlines), preserving existing `ProfileAvatar` enum identifiers and Animal/World badges.
- **Rationale:** Guarantees lossless v1 -> v2 upgrades, true occurrence independence across leap-year/month/year boundaries, zero future-row database bloat, and cohesive original human PFP illustrations.

### DEC-012 — Live Location-Centred MapLibre Home Map & Adaptive Distance Zoom
- **Date:** 2026-12-28
- **Status:** Approved / Implemented
- **Decision:**
  - Replace the decorative Canvas street map in `LocalTravelMapCard` with a real MapLibre Native Android (`org.maplibre.gl:android-sdk-opengl:13.8.1`) vector map using OpenFreeMap vector tiles (`https://tiles.openfreemap.org/planet`, OpenMapTiles schema) behind configurable `MapTileSourceConfig` and visible `© OpenFreeMap · OpenStreetMap` attribution.
  - Author custom PA-App Light (`#F8F5EC` warm cream base) and Dark (`#122826` slate-teal base) MapLibre Style JSON documents in `PAAppMapStyle` rendering real street, park, water, and flat building geometry without POIs, traffic, 3D buildings, or excessive labels.
  - Implement foreground-only location tracking (`FusedLiveLocationRepository` + `play-services-location:21.4.0`) with `getCurrentLocation()` + foreground `requestLocationUpdates()` (`ON_RESUME` to `ON_STOP`), filtering poor-accuracy, stale, jitter, and single-spike outlier fixes via `LocationFixFilter`.
  - Persist the initial valid fix locally in DataStore (`UserPreferencesRepository`) as the Home reference point (recalibratable/resettable in Settings -> `Access & Data`), while always centering the camera on `currentLocation` (or offering a `Recenter` action after manual pan) and calculating smooth piecewise-linear adaptive zoom (`17.5` stationary down to `6.0` regional, capped at `14.2` for approximate fixes) from distance between Home reference and current location.
- **Rationale:** Satisfies real geographical accuracy, responsive distance-based zoom, zero third-party navigation clutter, full Light/Dark illustration harmony, and strict local-first coordinate privacy without API keys or WebViews.

---

### DEC-013 — Reminders, Focus Alarms, Notification Channels & Map Closeout (Phase 05)
- **Date:** 2026-12-28
- **Status:** Approved / Implemented
- **Decision:**
  - Upgrade Room to `PAAppDatabase` `version = 3` (`MIGRATION_2_3`, schema exported to `app/schemas/.../3.json`), adding `reminders` (`task_id` FK `ON DELETE SET NULL`) and `focus_alarms` without altering or losing existing tasks, occurrences, profile, or preferences.
  - Schedule deferrable reminders via WorkManager (`2.12.0` unique `OneTimeWorkRequest`) and exact/time-critical schedules via `AlarmManager` (`setExactAndAllowWhileIdle` when opted in + permitted, `setAlarmClock` for Focus Alarms), with transparent inexact fallback (`"May shift slightly"`), deterministic `PendingIntentIds`, and `SystemRescheduleReceiver` across reboot, timezone, system time, package replacement, and exact-alarm permission changes.
  - Add dedicated notification channels (`reminders`, `focus_alarms`), `FocusAlarmRingingService`, lockscreen-friendly `FocusAlarmRingingActivity` (Snooze / Dismiss), and DataStore `notification_rationale_dismissed` so denied `POST_NOTIFICATIONS` states never crash or nag repeatedly.
  - Close out Home map issues: remove optional `"OpenFreeMap"` text (permitted per `openfreemap.org` notice while preserving required OpenMapTiles/OpenStreetMap attribution) with clickable `© OpenMapTiles · © OpenStreetMap contributors` linked to `https://www.openstreetmap.org/copyright`; fix `MapView.onCreate(null)` post-resume lifecycle attachment and add balanced-power/`LocationManagerCompat` fallbacks + `elapsedRealtimeNanos()` fix-age handling.
- **Rationale:** Guarantees reliable offline reminders and focus alarms across Android 12–16+ permission models while preserving frozen Phase 04 visual design, legal open-map attribution, and truthful GPS status reporting.

---

### DEC-014 — User-Initiated Activity Tracking, Foreground Service & Route History (Phase 06)
- **Date:** 2026-12-28
- **Status:** Approved / Implemented
- **Decision:**
  - Upgrade Room to `PAAppDatabase` `version = 4` (`MIGRATION_3_4`, exported `4.json`), adding `activity_sessions` and `activity_route_points` (`ON DELETE CASCADE`) without affecting tasks, occurrences, reminders, or focus alarms.
  - Use a foreground `ActivityTrackingService` (`location|health` masked strictly at runtime by permitted/available hardware signals) paired with `paapp_activity` ongoing notification controls (**Pause/Resume**, **Finish**) rather than requesting `ACCESS_BACKGROUND_LOCATION`. Timer-only mode runs locally via persisted Room timestamps if location and step sensors are unavailable.
  - Filter route candidates through `LocationFixFilter` + minimum `3.0 m` displacement in `ActivityMetricsCalculator`, keep step counts `null` (`"Unavailable"`) when hardware sensors or permission are absent, and compute MET calorie estimates only when duration `>= 10 s` and Profile weight is set.
  - Render today's recorded session routes directly onto Home's MapLibre vector map (`pa_travel_routes_line_layer`) and expose `Day` / `Week` / `Month` summaries, streaks, session detail route previews, and confirmed deletion inside **Activity** without modifying bottom navigation.
- **Rationale:** Satisfies full workout/movement tracking reliability while maintaining least-privilege permissions, honest hardware/estimation reporting, and the approved Phase 04 visual freeze.

## Remaining Open Decisions (Deferred to Future Phases)

| ID | Category | Question | Notes |
|---|---|---|---|
| **SCOPE-01** | Product | Overlapping tasks/timetable policy | Warn softly vs block overlaps (Planner refinement) |
| **SCOPE-02** | Product | Custom bundled alarm audio tones | Default alarm sound vs bundled tones (Phase 05 implemented system alarm sound + mute/vibration toggles) |
| **SCOPE-03** | Engineering | Exact alarm & full-screen intent UX | Resolved in DEC-013 with transparent exact-alarm fallback + Settings link; refine OEM battery guidance later |
| **SCOPE-04** | Product | Retention period semantics & export format | Retention window vs aggregation view (Activity phase) |
| **SCOPE-05** | Engineering | Activity-session Health Connect & route recording scope | Sensor vs Health Connect & Activity route persistence (Activity phase) |

---

### DEC-015 — Privacy Hardening, Portable Backup, Adaptive Layouts & Release Readiness (Phase 07)
- **Date:** 2026-12-28
- **Status:** Approved / Implemented
- **Decision:**
  - Harden local privacy via explicit `backup_rules.xml` and `data_extraction_rules.xml` exclusions (omitting Room databases, DataStore preferences, and local profile photos from Android cloud backup & D2D transfer) and expose a complete local-first Privacy & Data Centre (`Settings -> Access & Data`) backed by `PAAppBackupDataManager`.
  - Support portable `schemaVersion = 1` JSON export (excluding Home reference coordinates unless explicitly opted in), validated import preview/restore, user-confirmed retention cleanup matching `LocalDataRetention`, selective planner/activity clearing, and full wipe returning to first-launch onboarding, alongside offline Privacy Policy & Terms of Use readers (`PRIVACY_POLICY.md`, `TERMS_OF_USE.md`) with clear `[TODO]` owner identity/URL placeholders.
  - Introduce `PAAppWidthClass` (`COMPACT`, `MEDIUM`, `EXPANDED`, `isShortLandscape`) via `AdaptiveLayout.kt` to adapt Home, Planner, Activity, Onboarding, and `SignatureBottomDock` (`460.dp` capped dock) for phones, landscape, foldables, and tablets without altering the approved frozen theme or three-tab bottom navigation.
  - Enable R8 code & resource shrinking (`isMinifyEnabled = true`, `isShrinkResources = true`) with explicit `proguard-rules.pro` rules, produce unsigned release APK/AAB verification artifacts (`context/RELEASE_READINESS.md`), and publish an evidence-only `context/DEVICE_COMPATIBILITY_MATRIX.md` separating verified emulator/test checks from unverified physical-hardware targets.
- **Rationale:** Ensures truthful privacy disclosures, portable user data ownership, responsive multi-form-factor usability, zero lint errors/warnings, and transparent Google Play / physical-device readiness without inventing unverified claims or external accounts.

---

### DEC-016 — Branding Assets, SplashScreen API, Audible Alarm Controls & Time Format Completeness
- **Date:** 2026-12-28
- **Status:** Approved / Implemented
- **Decision:**
  - Upgrade PA-App branding with an original geometric time-orbit emblem (`Warm Cream #F8F5EC`, `Periwinkle #777DE8`, `Teal #247E78`, `Lime #D8F16A`, `Tangerine #F16A43`), Android 13+ `<monochrome>` themed icon (`ic_launcher_monochrome.xml`), legacy `mdpi`–`xxxhdpi` PNGs, monochrome notification small icon `ic_stat_paapp.xml`, and `androidx.core:core-splashscreen:1.2.0` (`Theme.PAApp.Starting`) holding cleanly until DataStore `AppThemeUiState.Ready` loads.
  - Synthesize three original `.wav` chimes (`pa_chime_calm`, `pa_chime_bright`, `pa_pulse_focus`) in `res/raw/`, implement `FocusAlarmAudioPolicy` so alarms never bypass Android Total Silence DND, Priority DND disallows-alarms, or muted `STREAM_ALARM` volume, and add persisted `alarmVolumePercent` (`20%–100%`) + `alarmVibrationEnabled` + transient `AudioFocusRequest` playback in `FocusAlarmRingingService` and Settings `Alerts & Sound`.
  - Add persisted `TimeFormatPreference` (`SYSTEM | HOUR_12 | HOUR_24`) via `LocalUse24HourFormat` across every composable screen/sheet, notification, and `FocusAlarmScheduleCalculator`; expose `ActivityPreference` toggles inside Settings `You & Goals`; add lightweight loading states across Activity history init, MapLibre tile init, and JSON backup operations; and surface offline `LegalDocumentDialog` inside Onboarding Step 1 & Step 5 with `ON_RESUME` permission refresh.
- **Rationale:** Completes every visible user-facing control honestly without redesigning the approved UI or falsely declaring physical-device / Play release readiness while a phone has not been paired yet.

---

### DEC-017: Calendar Event System (Room v5), Shared Date Picker, On-Device Camera Alarm & Locality Map (2026-12-28)
- **Decision:** Implement the final product refinement while freezing the approved 3-tab shell (`Home | Planner | Activity` + global `+`), palette, and Manrope typography:
  1. **Calendar Events (`Room v4 → v5`):** Added `calendar_events` table, `CalendarEventEntity`/`Dao`/`Repository`, `OfflineCalendarEventRepository`, and pure `CalendarOverlapLayoutEngine` supporting non-destructive overlapping events rendered in side-by-side columns across **Day**, **Week**, and **Month** views inside `Planner` (keeping `List` view intact). Rewired Quick Create `+ → Activity Session` to open `CalendarEventEditorBottomSheet` instead of navigating to the GPS Activity tracking tab. Tasks remain distinct records with normal notification alerts; calendar event reminders use `CalendarEventReminderReceiver` and never launch the full-screen alarm screen.
  2. **Shared Date Picker:** Added `PAAppDatePickerDialog` in `core/design/` and replaced duplicate raw Material `DatePickerDialog` calls across Event, Task (due + recurrence end), and Reminder editors.
  3. **Focus Alarm Camera Dismissal & Loud Sound Library:** Added `require_camera_dismiss` column to `focus_alarms` (default `1` on migration with editable toggle), `CAMERA` permission + optional camera `<uses-feature>`, CameraX `1.5.0` + bundled offline ML Kit Face Detection `16.1.7` (`PERFORMANCE_MODE_FAST`, `LANDMARK_MODE_NONE`, `CLASSIFICATION_MODE_NONE` — presence check ONLY, zero saved photos/templates, zero recognition, immediate unbind on dispose/dismiss/snooze). Always includes a safe non-camera fallback (`Dismiss without camera`) so users are never locked out. Added 5 original synthesized loud/Indian-inspired alarm WAV assets (`pa_alarm_classic_loud`, `pa_alarm_phonk_pulse`, `pa_alarm_dhol_beat`, `pa_alarm_urgent_beep`, `pa_alarm_raga_wake`, `< 495 KB` total) ahead of the 3 existing calm chimes.
  4. **Map Locality & Attribution:** Added cached `AndroidLocalityResolver` (`Geocoder` off main thread, `>= 500 m` or `30 min` cache policy, no hardcoded cities). Home map displays the concise locality pill prominently and moves legally required OSM/OpenMapTiles attribution to a subtle clickable `© OSM` corner badge. Decoupled route GeoJSON updates from the halo pulse animation and paused the pulse when reduced motion is enabled or Home is not resumed. Added an optional `Trail` / `Street map` toggle inside `ActivitySessionDetailSheet` (one interactive map at a time).
  5. **OpenAI & MCP Proposal Only:** Documented architecture, security gateway requirement, scoped tools, privacy exclusions, and offline fallback in `context/OPENAI_MCP_ARCHITECTURE.md`. No OpenAI SDKs, MCP clients, or API keys are included.
- **Rationale:** Satisfies every product refinement requirement cleanly within PA-App's local-first, privacy-honest Android architecture. Note: bundled ML Kit Face Detection increases universal APK size (`app-debug.apk` `103 MB`, `app-release-unsigned.apk` `81 MB`); Play App Bundle / ABI splits should be used for distribution.

---

### DEC-018 — Phase 2: All-Day Hardware Step Tracking, Local Voice Assistant, Hybrid AI Architecture & Productivity Suite
- **Date:** 2026-12-29
- **Status:** Approved / Implemented (Phase A–D local foundation; cloud OpenAI backend remains unconfigured pending explicit approval)
- **Decision:**
  1. **Room `v5 → v6` (`MIGRATION_5_6`):** Added `sound_uri TEXT` nullable override column on `focus_alarms` (allowing voice-selected tones such as `pa_raw://pa_alarm_dhol_beat`), plus separated tables `daily_step_aggregates`, `step_sensor_state`, `movement_periods`, `habits`, `habit_completions` (`ON DELETE CASCADE`), and `focus_sessions`.
  2. **All-Day Automatic Step Tracking (`StepCounterEngine`, `AllDayStepTracker`, `DailyStepSyncWorker`):** Prefers Android hardware `TYPE_STEP_COUNTER` (cumulative-since-reboot baseline/delta stored inside a Room `@Transaction` to prevent duplicate counting), with `TYPE_STEP_DETECTOR` fallback when needed. Uses 60-second hardware sensor batching while the process is active plus a 15-minute `WorkManager` periodic snapshot sync and `BOOT_COMPLETED` / `TIMEZONE_CHANGED` / `TIME_SET` recovery. Zero continuous GPS, zero `ACCESS_BACKGROUND_LOCATION`, zero permanent foreground service. Stride-length distance estimates (`est.`) and MET/step calorie estimates are explicitly separated from manually tracked GPS activity routes.
  3. **Global Voice-First Creation (`SignatureBottomDock`, `VoiceAssistantSheet`, `LocalVoiceCommandParser`, `VoiceCommandExecutor`):** Preserves **exact 3 bottom tabs (`Home | Planner | Activity`)** + global `+` FAB by adding one consistent circular mic button beside `+`. Supports English, Hindi (Devanagari), and Hinglish via `SpeechRecognizer` (preferring on-device recognition on API 31+ when available), editable transcripts before saving, strict AM/PM ambiguity clarification chips, duplicate fingerprint prevention, explicit confirmation for deletes/moves/updates, and optional low-risk quick-save toggle in Settings.
  4. **Hybrid Local + OpenAI Intelligence Layer (`HybridIntelligenceRouter`, `AssistantToolSchemaValidator`):** Always executes predictable commands locally offline first. Complex multi-step planning/prioritization prompts route to `AssistantBackendClient` (defaulting to `UnconfiguredOfflineBackendClient` with zero API keys, zero BuildConfig secrets, and zero paid network calls). Strict tool allowlist rejects unauthorized tools, raw SQL, GPS coordinates, camera data, and out-of-bounds arguments.
  5. **Productivity Suite & Smart Home:** Upgraded Home's `ActivityDistanceWidget` with automatic daily steps + `(est.)` distance and surfaced next upcoming `CalendarEvent` inside `Up next`. Added 7-day / 30-day step trend charts, Habits tracker, Focus Mode countdown timer, Weekly Insights summary (transparent fractions, zero fabricated productivity scores), Vivo/Android battery optimization guidance link, and updated `PAAppBackupDataManager` JSON export/import/wipe to include steps, habits, focus sessions, and per-alarm `soundUri`.
- **Rationale:** Transforms PA-App into one unified offline-capable personal companion while preserving approved brand identity, least-privilege privacy, and platform honesty.
- **Note on MCP:** As documented in `context/OPENAI_MCP_ARCHITECTURE.md`, desktop stdio MCP servers cannot run natively inside an Android APK. A straightforward authenticated HTTPS backend gateway (BFF) is preferred over adding an MCP client to the mobile app.
