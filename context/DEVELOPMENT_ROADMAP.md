# Development Roadmap — Timetable Tracker

> **Philosophy:** *Build first, perfect in iterations.* Complete each phase cleanly, verify with builds and tests, and never jump ahead before the current phase's acceptance criteria are met.

---

## Phase 0: Foundation & Project Initialisation *(Current Phase)*
**Objective:** Establish project governance, context system, repository hygiene, and a clean native Android project skeleton.
- [x] Environment reconnaissance completed.
- [x] `context/` documentation system created.
- [x] `AGENTS.md`, `README.md`, and `.gitignore` created.
- [ ] Owner resolves open decisions (Package ID, `minSdk`, font choice, DI choice).
- [ ] Native Android Studio project generated (`Empty Activity` Compose template) and verified to build (`./gradlew assembleDebug`).
- [ ] Git repository initialised and initial commit approved by owner.

**Acceptance Criteria:** Project opens cleanly in Android Studio, `./gradlew assembleDebug` succeeds, and all foundation docs are in place.

---

## Phase 1: Design System & Navigation Shell
**Objective:** Implement the Timetable Tracker visual identity in Jetpack Compose before building feature logic.
- Bundle chosen font (`Manrope` or `Plus Jakarta Sans`) in `res/font/`.
- Implement `Color.kt`, `Type.kt`, `Shape.kt`, and `Theme.kt` matching `DESIGN_SYSTEM.md`.
- Build core reusable components: Activity Card, "Up Next" Hero Card, Day Selector Strip, Pill CTA, Alarm/Notification Status Badges.
- Set up `MainActivity` edge-to-edge layout and bottom navigation shell (Today, Week/Routine, Settings) with placeholder screens.

**Acceptance Criteria:** App launches on the Android emulator (`Medium_Phone`), renders Warm Cream `#F8F5EC` canvas, typography, and navigation smoothly, and passes basic Compose UI preview/render checks.

---

## Phase 2: Local Data Layer & "Today" Timetable View
**Objective:** Persist activities locally and render the real daily timetable.
- Implement Room database (`ActivityEntity`, `ActivityDao`, `TimetableDatabase`) and `TimetableRepository`.
- Support day-of-week recurrence filtering.
- Implement "Today" screen showing chronological activities, "Now" / "Up Next" calculation, daily completion toggles, and illustrated empty state.
- Write unit tests for "Up Next" resolution, recurrence matching, and Room DAO queries.

**Acceptance Criteria:** Sample/seeded or created activities persist across app restarts; "Now" and "Up Next" update accurately; unit tests pass.

---

## Phase 3: Activity CRUD & Weekly Routine Management
**Objective:** Allow users to create, edit, delete, and organise their full weekly timetable.
- Build Add/Edit Activity screen/sheet (title, start/end time, recurrence days, category/colour tag, notes, alarm/notification toggles).
- Implement time-range validation and overlap handling (per approved policy).
- Implement Weekly Routine view with 7-day navigation.

**Acceptance Criteria:** Users can create, edit, and delete recurring or one-off activities with immediate updates in both Today and Weekly views.

---

## Phase 4: Configurable Alarms & Scheduled Notifications
**Objective:** Deliver the core alarm and notification experience reliably across Android OS versions.
- Implement notification channels (`activity_alarms`, `activity_reminders`).
- Implement `AlarmScheduler` using `AlarmManager` for per-activity alarms and notifications.
- Implement `AlarmReceiver` (with Snooze & Dismiss actions) and `BootReceiver` (rescheduling after reboot/timezone change).
- Implement Android 13+ `POST_NOTIFICATIONS` and Android 14+ Exact Alarm permission flows with clear rationales.

**Acceptance Criteria:** Configured alarms and notifications fire reliably at scheduled times (tested on emulator/device), survive app kill and device reboot, and handle denied permissions gracefully without crashing.

---

## Phase 5: Illustrations, Onboarding & Polish
**Objective:** Elevate visual storytelling, onboarding warmth, and release readiness.
- Integrate original vector illustrations (per `ILLUSTRATION_GUIDELINES.md`) into onboarding, empty states, and permission screens.
- Refine micro-interactions, TalkBack accessibility labels, and font-scaling layouts.
- Verify release build configuration, ProGuard/R8 rules, and end-to-end QA checklist.

**Acceptance Criteria:** All core user journeys feel cohesive, accessible, and bug-free; debug and release builds pass all unit and UI tests.
