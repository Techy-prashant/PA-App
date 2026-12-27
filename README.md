# Timetable Tracker (`Vyanq-App`)

A native Android personal productivity application built with **Kotlin** and **Jetpack Compose** to help users organise daily timetables, maintain structured routines, see what is coming next, and configure reliable per-activity **alarms** and **notifications**.

> **Current Status:** **Phase 0 — Project Foundation Initialised**  
> The persistent `context/` knowledge base, agent governance (`AGENTS.md`), and repository hygiene (`.gitignore`) are in place. Feature implementation begins after resolving open project decisions and generating the native Android Studio project structure.

---

## Project Context System

All product, brand, design, architecture, and roadmap truth lives in `context/`:

- [`AGENTS.md`](AGENTS.md) — Mandatory rules and workflow for all coding agents.
- [`context/PRODUCT_BRIEF.md`](context/PRODUCT_BRIEF.md) — Product purpose, target users, and principles.
- [`context/BRAND_IDENTITY.md`](context/BRAND_IDENTITY.md) — Brand personality, colour palette, typography, and tone.
- [`context/DESIGN_SYSTEM.md`](context/DESIGN_SYSTEM.md) — Compose design tokens, spacing, shapes, accessibility, and motion.
- [`context/ILLUSTRATION_GUIDELINES.md`](context/ILLUSTRATION_GUIDELINES.md) — Original illustration concept and placement rules.
- [`context/FEATURES_AND_SCOPE.md`](context/FEATURES_AND_SCOPE.md) — Confirmed v1 scope, backlog ideas, and exclusions.
- [`context/TECHNICAL_ARCHITECTURE.md`](context/TECHNICAL_ARCHITECTURE.md) — Native Android stack, package layout, and conventions.
- [`context/DEVELOPMENT_ROADMAP.md`](context/DEVELOPMENT_ROADMAP.md) — Phased implementation plan with acceptance criteria.
- [`context/DECISIONS_LOG.md`](context/DECISIONS_LOG.md) — Recorded decisions and open questions requiring owner approval.

---

## Tech Stack

- **Language:** Kotlin
- **UI:** Jetpack Compose + Material 3
- **Architecture:** MVVM + Unidirectional Data Flow + Repository pattern
- **Async:** Kotlin Coroutines & Flow
- **Persistence:** Room (SQLite) + Jetpack DataStore
- **Scheduling:** Android `AlarmManager` + `BroadcastReceiver` + `NotificationManagerCompat`
- **Build:** Gradle Kotlin DSL + Version Catalog (`gradle/libs.versions.toml`)

---

## Setting Up the Native Android Project (Android Studio 2026.2)

Because this workspace currently contains only the foundation documentation and `.idea` shell, complete the Android project generation in Android Studio once open decisions (Application ID, `minSdk`) are confirmed:

1. Open **Android Studio** (`2026.2`).
2. Choose **File → New → New Project…** (or **New Project** from the Welcome screen).
3. Select **Phone and Tablet → Empty Activity** (Jetpack Compose).
4. Configure:
   - **Name:** `Timetable Tracker`
   - **Package name:** *(per approved `PROD-01` decision)*
   - **Save location:** `<path-to-local-repository>`
   - **Minimum SDK:** *(per approved `PROD-02` decision)*
   - **Build configuration language:** `Kotlin DSL (build.gradle.kts)`
5. Click **Finish** and let Gradle sync complete.
6. Verify the build from terminal:
   ```zsh
   ./gradlew assembleDebug
   ```

### Optional Shell Environment Setup (macOS `zsh`)
Android Studio includes an embedded JDK (`25.0.4.1`), while the Android SDK is at `~/Library/Android/sdk`. To run `./gradlew` and `adb` from your terminal seamlessly, add to `~/.zshrc`:

```zsh
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
export ANDROID_HOME="$HOME/Library/Android/sdk"
export PATH="$JAVA_HOME/bin:$ANDROID_HOME/platform-tools:$PATH"
```
