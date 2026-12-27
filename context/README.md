# PA-App

A native Android personal time, productivity and activity companion.

**Product principle:** Simple on the surface. Reliable underneath.

## Product areas

- **Home:** daily overview — today's progress, steps and distance, daily goals, upcoming reminders and alarms, and profile/settings access.
- **Planner:** time management — timetable, tasks and assignments, deadlines, gentle reminders, dedicated alarms, and recurring activities.
- **Activity:** physical movement and history — walking, running, travel activity, steps, distance, date-organised activity records, route history, and progress summaries.
- **Floating `+` Action:** quick creation for tasks, reminders, alarms, and activities.
- **Settings:** profile, themes, permissions, privacy and data retention (accessible from Home).

The app is designed to work locally by default. Cloud sync and assistant/MCP integrations are not assumed for the first release.

## Technology

Proposed stack:
- Kotlin
- Jetpack Compose
- Material 3
- Gradle Kotlin DSL
- Room
- DataStore
- Android platform APIs for notifications, alarms, sensors and location

Confirmed baseline:
- Application ID: `in.prashant.paapp`
- Display Name: `PA-App`
- Minimum SDK: API 26
- Font: Manrope
- Themes: Light, Dark, and System
- DI (initial): `AppContainer`

## Repository structure

```text
PA-App/
├── app/
├── context/
│   ├── PRODUCT_BRIEF.md
│   ├── FEATURES_AND_SCOPE.md
│   ├── TECHNICAL_ARCHITECTURE.md
│   ├── BRAND_IDENTITY.md
│   ├── DESIGN_SYSTEM.md
│   ├── ILLUSTRATION_GUIDELINES.md
│   ├── DEVELOPMENT_ROADMAP.md
│   └── DECISIONS_LOG.md
├── AGENTS.md
├── README.md
└── .gitignore
```

The Android source tree may differ slightly as the project is initialised.

## Getting started

1. Install Android Studio and the Android SDK components required by the project.
2. Clone this repository.
3. Open the repository root in Android Studio.
4. Allow Gradle sync to complete.
5. Configure an emulator or connect a physical Android device.
6. Run the `app` configuration.

Do not copy machine-specific SDK paths or secrets into the repository.

## Development rules

Read `AGENTS.md` before using an AI coding agent. The `context/` directory is the product and engineering source of truth.

Build incrementally. Do not implement all features in one pass. Run tests, lint and a debug build before considering a milestone complete.

## Privacy and platform notes

- Location recording should be explicit and user-controlled.
- Camera access for the optional smile challenge must be visible and permissioned.
- Exact alarms and full-screen alarm experiences are subject to Android restrictions.
- Activity type and calorie values may be estimates.
- No personal data should be uploaded without explicit consent and a documented design.

## Project status

Foundation and product definition stage. Feature implementation has not been declared complete.

## License

No open-source license has been selected. This repository is private. Do not assume permission to redistribute or reuse its code.
