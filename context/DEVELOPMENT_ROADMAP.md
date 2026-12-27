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

## Phase 05: Reminders, Focus Alarms & Notification Reliability
**Objective:** Implement gentle reminders and dedicated alarms with `AlarmManager`, notification channels, and reboot rescheduling.
- Implement Android 13+ notification and exact-alarm permission flows with clear rationales.
- Support snooze/dismiss and optional accountability challenge (opt-in, on-device, accessible fallback).

---

## Phase 04: Activity Tracking, Steps & Date-Organised History
**Objective:** Implement step/activity summaries, user-started GPS route sessions, and date-organised daily history inside **Activity**.
- Distinguish step-derived distance from GPS session distance honestly.
- Organise historical task/alarm/activity records by date inside Activity, including streaks and monthly/yearly summaries.

---

## Phase 05: Illustrations, Onboarding & Release Polish
**Objective:** Integrate original vector illustrations (per `ILLUSTRATION_GUIDELINES.md`), onboarding, accessibility refinements, and release hardening.
