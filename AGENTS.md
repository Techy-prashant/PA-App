# AGENTS.md — Global Agent Instructions for Timetable Tracker

> **Every AI coding agent working in this repository MUST read and follow this file before making any changes.**

---

## 1. Mandatory Agent Rules

1. **Read `AGENTS.md` before making changes.**
2. **Read the relevant files in `context/` before working on a feature.**
3. **Treat documented product decisions as authoritative.**
4. **Never independently reinvent the brand or visual identity.** Follow `context/BRAND_IDENTITY.md`, `context/DESIGN_SYSTEM.md`, and `context/ILLUSTRATION_GUIDELINES.md`.
5. **Never introduce features outside the approved scope** in `context/FEATURES_AND_SCOPE.md`.
6. **Never replace established design patterns without justification.**
7. **Avoid unnecessary dependencies.** Check maintenance status, compatibility, and actual necessity before adding any library.
8. **Write maintainable, readable, and modular code** following `context/TECHNICAL_ARCHITECTURE.md`.
9. **Never silently remove existing functionality.**
10. **Never claim a build or test passed without actually running it** after your final edit.
11. **Record significant decisions in `context/DECISIONS_LOG.md`.**
12. **Update context documents when approved requirements change.**

---

## 2. Project Context Map (`context/`)

Read the relevant documents before starting any task:

| File | When to Read |
|---|---|
| `context/PRODUCT_BRIEF.md` | Always — product purpose, target users, core principles. |
| `context/BRAND_IDENTITY.md` | Any UI, copywriting, or visual work — palette, typography, tone. |
| `context/DESIGN_SYSTEM.md` | Building or editing Compose UI — tokens, spacing, shapes, accessibility, motion. |
| `context/ILLUSTRATION_GUIDELINES.md` | Creating or placing illustrations, empty states, or onboarding art. |
| `context/FEATURES_AND_SCOPE.md` | Before implementing any feature — confirmed v1 requirements vs exclusions. |
| `context/TECHNICAL_ARCHITECTURE.md` | Any code change — MVVM layers, package structure, Room/AlarmManager conventions. |
| `context/DEVELOPMENT_ROADMAP.md` | Checking current phase, sequence, and acceptance criteria. |
| `context/DECISIONS_LOG.md` | Checking resolved vs unresolved decisions (never silently assume unresolved items). |

---

## 3. Development Philosophy

**BUILD FIRST, PERFECT IN ITERATIONS.**

- Work **phase by phase** according to `context/DEVELOPMENT_ROADMAP.md`.
- Do **not** attempt to build the entire application in one operation.
- Do **not** prematurely optimise or overengineer.
- Prioritise **functional correctness, visual consistency, accessibility, and reliability**.
- Keep the app 100% native Android (Kotlin + Jetpack Compose + Material 3). **Never use `WebView` for application UI.**

---

## 4. Pre-Implementation Checklist

Before implementing any new feature or module:

1. **Understand its requirements:** Re-read `FEATURES_AND_SCOPE.md` and `PRODUCT_BRIEF.md`.
2. **Check for unresolved decisions:** If a requirement depends on an open item in `DECISIONS_LOG.md`, ask the owner rather than guessing.
3. **Identify dependencies:** Check data models, permissions, and design tokens needed.
4. **Define acceptance criteria:** Know what "done" looks like before writing code.
5. **Implement only the approved scope:** Keep diffs focused and clean.
6. **Verify the result:** Run unit tests, lint/build checks (e.g., `./gradlew testDebugUnitTest`, `./gradlew assembleDebug`), and inspect UI where applicable.
7. **Report what changed:** Summarising files modified, checks run, and any follow-ups.

---

## 5. Git & Security Hygiene

- Never commit `local.properties`, signing keystores (`*.jks`, `*.keystore`), API keys, or credentials.
- Never push to GitHub or create public repositories without explicit owner approval.
- Do not create commits without asking the owner first.
