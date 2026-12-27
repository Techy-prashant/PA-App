# Decisions Log — Timetable Tracker

> **Rule:** Record every significant product, design, and engineering decision here with date, rationale, and status. Never silently change an approved decision without updating this log.

---

## Decision Entries

### DEC-001 — Native Android Stack (Kotlin + Jetpack Compose + Material 3)
- **Date:** 2026-12-27
- **Status:** Approved
- **Decision:** Build Timetable Tracker as a 100% native Android application using Kotlin, Jetpack Compose, Material 3, and Gradle Kotlin DSL. Strictly forbid WebView-based UI.
- **Rationale:** Reliable background alarms, exact scheduling, system notification integration, and fluid tactile micro-interactions require native Android APIs and Compose rendering.

### DEC-002 — Initial Brand Colour Palette & Design Philosophy
- **Date:** 2026-12-27
- **Status:** Approved
- **Decision:** Adopt Warm Cream (`#F8F5EC`), Lime (`#D8F16A`), Periwinkle (`#777DE8`), Tangerine (`#F16A43`), Teal (`#247E78`), and Supporting Coral (`#C64E49`) with clear semantic roles rather than uniform multi-colour usage.
- **Rationale:** Balances Apple-like clean usability with warm, friendly productivity energy inspired by the Brainy Pop visual reference.

### DEC-003 — Offline-First Local Persistence (Room + DataStore)
- **Date:** 2026-12-27
- **Status:** Approved (v1)
- **Decision:** Store all timetable activities, routines, and preferences locally on-device using Room and Jetpack DataStore; exclude cloud sync and user accounts from v1.
- **Rationale:** Keeps v1 focused, fast, private, and reliable without backend/auth complexity.

### DEC-004 — Android Studio Project Creation Deferred to Interactive Wizard / Owner Approval
- **Date:** 2026-12-27
- **Status:** Pending Owner Action
- **Decision:** Do not hand-craft partial Gradle/Android boilerplate before the owner confirms Application ID, `minSdk`, and generates the project via Android Studio `2026.2`.
- **Rationale:** Generating the project with Android Studio's Compose wizard ensures a valid Gradle wrapper, AGP/Kotlin version alignment, and clean `.idea` integration.

---

## Open / Unresolved Decisions (Awaiting Owner Approval)

| ID | Category | Question | Options |
|---|---|---|---|
| **PROD-01** | Product | Application ID / Package Name | `com.vyanq.timetabletracker` vs `com.timetabletracker.app` |
| **PROD-02** | Platform | `minSdk` Version | API 26 (Android 8.0) vs API 28 (Android 9.0) vs API 29 (Android 10) |
| **PROD-03** | Product | App Display Name | Confirm **Timetable Tracker** (while repo folder is `Vyanq-App`) |
| **BRAND-01** | Design | Primary Font Family | **Manrope** vs **Plus Jakarta Sans** |
| **DS-01** | Design | Dark Mode in v1 | Light-only (Warm Cream) for v1 vs include Dark Mode in v1 |
| **SCOPE-01** | Product | Overlapping Activities | Allow with soft warning vs block overlaps |
| **SCOPE-02** | Product | Alarm Audio & Snooze | System default alarm tone vs bundled custom tones |
| **SCOPE-03** | Engineering | Exact Alarm Permission | `SCHEDULE_EXACT_ALARM` vs `USE_EXACT_ALARM` |
| **TECH-01** | Engineering | Dependency Injection | Manual `AppContainer` vs **Hilt** |
| **TECH-02** | Engineering | SDK Versions | `compileSdk` / `targetSdk` (e.g., 36 or 37) |
| **TECH-03** | Engineering | Alarm Ringing UX | High-priority notification vs Full-screen lockscreen alarm UI |
