# AGENTS.md — Global Agent Instructions for PA-App

> **Every AI coding agent working in this repository MUST read and follow this file before making any changes.**

---

## 1. Mandatory Agent Rules

1. **Read `AGENTS.md` and `context/AGENTS.md` before making changes.**
2. **Read the relevant files in `context/` before working on a feature:**
   - `context/PRODUCT_BRIEF.md`
   - `context/FEATURES_AND_SCOPE.md`
   - `context/TECHNICAL_ARCHITECTURE.md`
   - `context/BRAND_IDENTITY.md`
   - `context/DESIGN_SYSTEM.md`
   - `context/ILLUSTRATION_GUIDELINES.md`
   - `context/DEVELOPMENT_ROADMAP.md`
   - `context/DECISIONS_LOG.md`
3. **Treat PA-App as the authoritative product** and follow documented owner decisions.
4. **Preserve the approved navigation model:** Bottom navigation has **exactly three destinations** — **Home**, **Planner**, and **Activity** — plus a global floating **`+`** quick-create action. Do **not** add `Settings` or `Folders` as bottom navigation tabs.
5. **Never independently reinvent the brand or visual identity.** Follow `context/BRAND_IDENTITY.md`, `context/DESIGN_SYSTEM.md`, and `context/ILLUSTRATION_GUIDELINES.md`.
6. **Never introduce features outside the approved scope** in `context/FEATURES_AND_SCOPE.md`.
7. **Avoid unnecessary dependencies.** Verify compatibility and actual necessity before adding any library.
8. **Write maintainable, readable, modular native Android code** (Kotlin + Jetpack Compose + Material 3). Never use `WebView` for application UI.
9. **Never silently remove existing functionality or discard user changes.**
10. **Never claim a build, lint check, test, or emulator check passed without actually running it** after your final edit.
11. **Record significant decisions in `context/DECISIONS_LOG.md`** and keep `context/` documents aligned when requirements change.

---

## 2. Development Philosophy

**BUILD FIRST, PERFECT IN ITERATIONS.**

- Work **phase by phase** according to `context/DEVELOPMENT_ROADMAP.md`.
- Do **not** attempt to build the entire application in one operation.
- Do **not** prematurely optimise or overengineer.
- Prioritise **functional correctness, accessibility, privacy, platform honesty, and visual consistency**.

---

## 3. Platform Honesty & Privacy Rules

- **Local-first by default:** No cloud sync or account required for v1.
- **No fabricated data when permissions are missing:** Explain clearly what permission or tracking action is needed.
- **Honest Android behaviour:** Do not promise exact alarm delivery, background camera access, continuous GPS, or exact calorie/activity classification beyond what Android permits and measures.
- **Never log sensitive personal data:** Never log task content, raw GPS coordinates, camera frames, or secrets.

---

## 4. Strict Git Commit & Push Policy

At the end of each independently scoped prompt:

1. Finish all work within the prompt's scope.
2. Run the required verification (Gradle build, unit tests, lint, emulator/UI verification where applicable).
3. Inspect `git diff` and `git status`.
4. Ensure only relevant files are included (never commit `.env`, API keys, signing keystores, `local.properties`, local SDK paths, or build outputs).
5. Stage the completed changes and create **one meaningful descriptive commit** on `main` (unless instructed otherwise).
6. Push that commit to `origin` (`https://github.com/Techy-prashant/PA-App.git`) and verify the remote branch contains the commit.
7. Never use `git push --force`, `git reset --hard`, or rewrite shared history. Never discard unrelated user changes.
