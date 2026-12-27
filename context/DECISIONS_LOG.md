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

## Remaining Open Decisions (Deferred to Future Phases)

| ID | Category | Question | Notes |
|### DEC-012 — Live Location-Centred MapLibre Home Map & Adaptive Distance Zoom
- **Date:** 2026-12-28
- **Status:** Approved / Implemented
- **Decision:**
  - Replace the decorative Canvas street map in `LocalTravelMapCard` with a real MapLibre Native Android (`org.maplibre.gl:android-sdk-opengl:13.8.1`) vector map using OpenFreeMap vector tiles (`https://tiles.openfreemap.org/planet`, OpenMapTiles schema) behind configurable `MapTileSourceConfig` and visible `© OpenFreeMap · OpenStreetMap` attribution.
  - Author custom PA-App Light (`#F8F5EC` warm cream base) and Dark (`#122826` slate-teal base) MapLibre Style JSON documents in `PAAppMapStyle` rendering real street, park, water, and flat building geometry without POIs, traffic, 3D buildings, or excessive labels.
  - Implement foreground-only location tracking (`FusedLiveLocationRepository` + `play-services-location:21.4.0`) with `getCurrentLocation()` + foreground `requestLocationUpdates()` (`ON_RESUME` to `ON_STOP`), filtering poor-accuracy, stale, jitter, and single-spike outlier fixes via `LocationFixFilter`.
  - Persist the initial valid fix locally in DataStore (`UserPreferencesRepository`) as the Home reference point (recalibratable/resettable in Settings -> `Access & Data`), while always centering the camera on `currentLocation` (or offering a `Recenter` action after manual pan) and calculating smooth piecewise-linear adaptive zoom (`17.5` stationary down to `6.0` regional, capped at `14.2` for approximate fixes) from distance between Home reference and current location.
- **Rationale:** Satisfies real geographical accuracy, responsive distance-based zoom, zero third-party navigation clutter, full Light/Dark illustration harmony, and strict local-first coordinate privacy without API keys or WebViews.

---|### DEC-012 — Live Location-Centred MapLibre Home Map & Adaptive Distance Zoom
- **Date:** 2026-12-28
- **Status:** Approved / Implemented
- **Decision:**
  - Replace the decorative Canvas street map in `LocalTravelMapCard` with a real MapLibre Native Android (`org.maplibre.gl:android-sdk-opengl:13.8.1`) vector map using OpenFreeMap vector tiles (`https://tiles.openfreemap.org/planet`, OpenMapTiles schema) behind configurable `MapTileSourceConfig` and visible `© OpenFreeMap · OpenStreetMap` attribution.
  - Author custom PA-App Light (`#F8F5EC` warm cream base) and Dark (`#122826` slate-teal base) MapLibre Style JSON documents in `PAAppMapStyle` rendering real street, park, water, and flat building geometry without POIs, traffic, 3D buildings, or excessive labels.
  - Implement foreground-only location tracking (`FusedLiveLocationRepository` + `play-services-location:21.4.0`) with `getCurrentLocation()` + foreground `requestLocationUpdates()` (`ON_RESUME` to `ON_STOP`), filtering poor-accuracy, stale, jitter, and single-spike outlier fixes via `LocationFixFilter`.
  - Persist the initial valid fix locally in DataStore (`UserPreferencesRepository`) as the Home reference point (recalibratable/resettable in Settings -> `Access & Data`), while always centering the camera on `currentLocation` (or offering a `Recenter` action after manual pan) and calculating smooth piecewise-linear adaptive zoom (`17.5` stationary down to `6.0` regional, capped at `14.2` for approximate fixes) from distance between Home reference and current location.
- **Rationale:** Satisfies real geographical accuracy, responsive distance-based zoom, zero third-party navigation clutter, full Light/Dark illustration harmony, and strict local-first coordinate privacy without API keys or WebViews.

---|### DEC-012 — Live Location-Centred MapLibre Home Map & Adaptive Distance Zoom
- **Date:** 2026-12-28
- **Status:** Approved / Implemented
- **Decision:**
  - Replace the decorative Canvas street map in `LocalTravelMapCard` with a real MapLibre Native Android (`org.maplibre.gl:android-sdk-opengl:13.8.1`) vector map using OpenFreeMap vector tiles (`https://tiles.openfreemap.org/planet`, OpenMapTiles schema) behind configurable `MapTileSourceConfig` and visible `© OpenFreeMap · OpenStreetMap` attribution.
  - Author custom PA-App Light (`#F8F5EC` warm cream base) and Dark (`#122826` slate-teal base) MapLibre Style JSON documents in `PAAppMapStyle` rendering real street, park, water, and flat building geometry without POIs, traffic, 3D buildings, or excessive labels.
  - Implement foreground-only location tracking (`FusedLiveLocationRepository` + `play-services-location:21.4.0`) with `getCurrentLocation()` + foreground `requestLocationUpdates()` (`ON_RESUME` to `ON_STOP`), filtering poor-accuracy, stale, jitter, and single-spike outlier fixes via `LocationFixFilter`.
  - Persist the initial valid fix locally in DataStore (`UserPreferencesRepository`) as the Home reference point (recalibratable/resettable in Settings -> `Access & Data`), while always centering the camera on `currentLocation` (or offering a `Recenter` action after manual pan) and calculating smooth piecewise-linear adaptive zoom (`17.5` stationary down to `6.0` regional, capped at `14.2` for approximate fixes) from distance between Home reference and current location.
- **Rationale:** Satisfies real geographical accuracy, responsive distance-based zoom, zero third-party navigation clutter, full Light/Dark illustration harmony, and strict local-first coordinate privacy without API keys or WebViews.

---|### DEC-012 — Live Location-Centred MapLibre Home Map & Adaptive Distance Zoom
- **Date:** 2026-12-28
- **Status:** Approved / Implemented
- **Decision:**
  - Replace the decorative Canvas street map in `LocalTravelMapCard` with a real MapLibre Native Android (`org.maplibre.gl:android-sdk-opengl:13.8.1`) vector map using OpenFreeMap vector tiles (`https://tiles.openfreemap.org/planet`, OpenMapTiles schema) behind configurable `MapTileSourceConfig` and visible `© OpenFreeMap · OpenStreetMap` attribution.
  - Author custom PA-App Light (`#F8F5EC` warm cream base) and Dark (`#122826` slate-teal base) MapLibre Style JSON documents in `PAAppMapStyle` rendering real street, park, water, and flat building geometry without POIs, traffic, 3D buildings, or excessive labels.
  - Implement foreground-only location tracking (`FusedLiveLocationRepository` + `play-services-location:21.4.0`) with `getCurrentLocation()` + foreground `requestLocationUpdates()` (`ON_RESUME` to `ON_STOP`), filtering poor-accuracy, stale, jitter, and single-spike outlier fixes via `LocationFixFilter`.
  - Persist the initial valid fix locally in DataStore (`UserPreferencesRepository`) as the Home reference point (recalibratable/resettable in Settings -> `Access & Data`), while always centering the camera on `currentLocation` (or offering a `Recenter` action after manual pan) and calculating smooth piecewise-linear adaptive zoom (`17.5` stationary down to `6.0` regional, capped at `14.2` for approximate fixes) from distance between Home reference and current location.
- **Rationale:** Satisfies real geographical accuracy, responsive distance-based zoom, zero third-party navigation clutter, full Light/Dark illustration harmony, and strict local-first coordinate privacy without API keys or WebViews.

---|
| **SCOPE-01** | Product | Overlapping tasks/timetable policy | Warn softly vs block overlaps (Phase 02) |
| **SCOPE-02** | Product | Alarm audio & snooze customisation | System default vs bundled tones (Phase 03) |
| **SCOPE-03** | Engineering | Exact alarm & full-screen intent policy | `SCHEDULE_EXACT_ALARM` / fallback behaviour (Phase 03) |
| **SCOPE-04** | Product | Retention period semantics & export format | Retention window vs aggregation view (Phase 04) |
| **SCOPE-05** | Engineering | Activity-session Health Connect & route recording scope | Sensor vs Health Connect & Activity route persistence (Activity phase) |
