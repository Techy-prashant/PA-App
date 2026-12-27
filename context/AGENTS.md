# Agent Instructions — PA-App

You are working in the PA-App Android repository.

## 1. Mandatory context reading

Before making changes:

1. Read this file.
2. Read `context/PRODUCT_BRIEF.md`.
3. Read `context/FEATURES_AND_SCOPE.md`.
4. Read the relevant design and technical context documents.
5. Read the latest entries in `context/DECISIONS_LOG.md`.

If a required context file does not exist yet, report that fact. Do not invent its contents.

## 2. Source of truth

The approved project context and explicit product-owner decisions are authoritative.

When instructions conflict:
1. Follow the latest explicit product-owner decision.
2. Follow the approved product/feature scope.
3. Follow the architecture and design documents.
4. Ask before making a consequential assumption.

Do not silently change product behaviour, navigation, brand identity, data retention or privacy rules.

## 3. Product identity

PA-App is a simple personal time, productivity and activity application.

Its core areas are:
- Time: tasks, reminders, recurring schedules and alarms.
- Activity: steps, distance, walking/running sessions, travel classification and goals.
- History: daily records, folders, streaks and summaries.

The primary bottom navigation has **exactly three destinations**:
- **Home**
- **Planner**
- **Activity**

A global floating **`+`** action provides quick creation. Settings are reached from within Home, and historical records are organised by date inside **Activity** — do not add `Settings` or `Folders` as fourth primary destinations.

## 4. Engineering rules

- Build a native Android app using Kotlin and Jetpack Compose.
- Follow the approved architecture; do not introduce a web-based UI.
- Prefer small, readable, testable changes.
- Use lifecycle-aware state collection.
- Keep business rules out of composable UI functions.
- Keep scheduling, recurrence, location and sensor logic isolated and testable.
- Avoid unnecessary dependencies and abstractions.
- Do not upgrade Gradle, Kotlin, AGP or major dependencies without checking compatibility and explaining the reason.
- Do not change application ID/package name without approval.
- Do not commit generated build outputs, local SDK paths, secrets or signing keys.

## 5. Android platform honesty

Never promise behaviour that Android does not guarantee.

In particular:
- Exact alarms require appropriate access and policy compliance.
- Full-screen intents are restricted.
- Background work may be deferred.
- Background camera activation must not be attempted.
- Camera use must be visible, permissioned and user-initiated.
- Location tracking must be transparent and controllable.
- Activity classification is an estimate and may be unknown.
- Calories are estimates.
- Midnight notifications are not guaranteed to arrive at an exact minute.

When platform restrictions affect a requirement, explain the limitation and propose the closest safe, reliable experience. Do not implement a bypass.

## 6. Privacy rules

- Local-first by default.
- Never upload personal data without explicit approval and a documented architecture.
- Never log camera frames, raw location, task text or sensitive personal data.
- Selfie challenge is optional, processed on-device and not saved by default.
- Do not expose raw GPS or camera data to an assistant integration.
- Do not request permissions before they are needed.
- Provide graceful behaviour when permissions are denied.

## 7. Scope discipline

- Implement only approved scope.
- Mark suggestions as proposals.
- Do not add social feeds, advertising, cloud accounts, AI chat or other unapproved features.
- Do not implement MCP/assistant integration as part of v1 unless explicitly approved.
- Do not silently reinterpret weekly/monthly/yearly retention.

## 8. Design rules

- Read `context/BRAND_IDENTITY.md` and `context/DESIGN_SYSTEM.md` before UI work.
- Use centralised design tokens.
- Maintain a calm, minimal, friendly and illustrated visual identity.
- Prioritise readability, accessibility and task completion over decoration.
- Avoid generic template screens, excessive cards, unnecessary gradients and clutter.
- Do not copy the reference case study's proprietary artwork or exact layouts.
- Support light, dark and system themes as specified.

## 9. Required workflow

For each task:

1. Inspect relevant files and current Git status.
2. Summarise the intended change and affected areas.
3. Identify assumptions and platform constraints.
4. Implement the smallest complete change.
5. Add or update tests.
6. Run relevant tests, lint and build.
7. Inspect the final diff.
8. Update context documents and `DECISIONS_LOG.md` when decisions or scope change.
9. Report changed files, commands actually run, results and remaining limitations.

Do not claim tests/builds passed unless they were actually executed.

## 10. Git rules

- Follow the repository's scoped-prompt Git commit and push policy:
  - Run verification (tests, lint, debug build, UI/emulator checks) before committing.
  - Inspect `git diff` and `git status` before staging.
  - Create one meaningful commit per completed prompt/phase and push to `origin` (`main`) when authorised by the prompt, then verify the remote push succeeded.
  - Never use `git push --force`, `git reset --hard`, or rewrite shared Git history.
  - Never discard user changes or silently switch branches/repositories.
  - Never commit `.env`, signing credentials, API keys, `local.properties`, local SDK paths, or build outputs.

## 11. Communication

Be direct and specific. Avoid vague claims such as "everything is done".

When blocked, state:
- What is blocked.
- Why.
- What decision or permission is required.
- The safest recommended next step.

Prefer working software and verified behaviour over large amounts of speculative code.
