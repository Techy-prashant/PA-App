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

## Phase 02: Local Persistence & Core Planner Foundation
**Objective:** Introduce Room + DataStore persistence and core Task / Timetable CRUD.
- Implement Room entities/DAOs and repositories for tasks, recurring rules, and completion occurrences.
- Connect Planner and Home "Up Next" overview to persisted local data.
- Connect Settings theme preference (Light / Dark / System) to DataStore.

---

## Phase 03: Reminders, Focus Alarms & Notification Reliability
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
