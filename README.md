# PA-App

A native Android personal time, productivity, and activity companion built with **Kotlin** and **Jetpack Compose**.

**Product principle:** Simple on the surface. Reliable underneath.

---

## Product Areas

- **Home:** Daily overview — today's progress, steps and distance, daily goals, upcoming reminders and alarms, and profile/settings entry point.
- **Planner:** Time management — timetable, tasks and assignments, deadlines, gentle reminders, dedicated alarms, and recurring activities.
- **Activity:** Physical movement and history — walking, running, travel activity, steps, distance, date-organised activity records, route history, and progress summaries.
- **Floating `+` Action:** Quick creation entry point for tasks, reminders, alarms, and activities.
- **Settings:** Accessible from Home (not a bottom navigation destination).

The app is local-first by default and usable without a cloud account.

---

## Tech Stack & Configuration

| Setting | Value |
|---|---|
| **Application ID** | `in.prashant.paapp` |
| **Display Name** | `PA-App` |
| **Minimum SDK** | API 26 (Android 8.0) |
| **Compile SDK** | API 37 |
| **Language** | Kotlin |
| **UI** | Jetpack Compose + Material 3 (custom PA-App design system) |
| **Font** | Manrope |
| **Themes** | Light, Dark, and System |
| **DI (Initial)** | Manual `AppContainer` |
| **Build System** | Gradle Kotlin DSL + Version Catalog (`gradle/libs.versions.toml`) |

---

## Repository Structure

```text
PA-App/
├── app/
│   └── src/main/java/in/prashant/paapp/
│       ├── core/
│       │   ├── common/
│       │   ├── data/
│       │   ├── design/
│       │   ├── di/
│       │   └── navigation/
│       └── feature/
│           ├── activity/
│           ├── home/
│           └── planner/
├── context/
│   ├── AGENTS.md
│   ├── BRAND_IDENTITY.md
│   ├── DECISIONS_LOG.md
│   ├── DESIGN_SYSTEM.md
│   ├── DEVELOPMENT_ROADMAP.md
│   ├── FEATURES_AND_SCOPE.md
│   ├── ILLUSTRATION_GUIDELINES.md
│   ├── PRODUCT_BRIEF.md
│   ├── README.md
│   └── TECHNICAL_ARCHITECTURE.md
├── gradle/
├── AGENTS.md
├── README.md
└── .gitignore
```

---

## Getting Started

1. Clone this repository and open `<path-to-local-repository>` in Android Studio (`2026.2` or compatible).
2. Let Gradle sync complete.
3. Run unit tests, lint, and debug build from terminal:
   ```zsh
   ./gradlew testDebugUnitTest lintDebug assembleDebug
   ```
4. Launch on an Android emulator or physical device (API 26+).

### Shell Environment Setup (macOS `zsh`)
If `java` or `adb` is not on your shell `PATH`:

```zsh
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
export ANDROID_HOME="$HOME/Library/Android/sdk"
export PATH="$JAVA_HOME/bin:$ANDROID_HOME/platform-tools:$PATH"
```

---

## Project Status

- **Phase 0 (Android Project Setup):** Completed — Gradle Kotlin DSL project, `in.prashant.paapp`, Manrope font assets, manifest, and launcher resources configured.
- **Phase 01 (Design System & Application Shell):** Completed — PA-App colour tokens, typography, shapes, spacing, Light/Dark/System themes, 3-destination bottom navigation (`Home`, `Planner`, `Activity`), floating `+` creation menu, and initial screen shells.
- **Phase 02 (Local Persistence Foundation):** Completed — `PAAppDatabase` (Room + KSP), `TaskEntity`, `TaskDao`, `OfflineTaskRepository`, `DataStoreUserPreferencesRepository`, and `ViewModel` state wiring via `AppContainer`.
- **Phase 03 (Complete Task Management):** Completed — Task creation/editing/deletion with Material 3 Date & Time pickers, Planner grouping/filtering/overdue indicators, reactive Home progress & upcoming tasks, and Quick Create `+` → `Task` integration.
- **Phase 04 (Timetable, Recurring Tasks & Portrait Refinements):** Completed — Weekly recurring task series (`MIGRATION_1_2`, `RecurrenceEngine`), independent per-occurrence complete/skip/reschedule actions, chronological timed vs untimed Planner timetable, Home recurring progress integration, and 10 original human portrait VectorDrawables.
- **Next Recommended Phase:** Phase 05 — Reminders, Focus Alarms & Notification Reliability (`AlarmManager`, WorkManager, boot rescheduling).
