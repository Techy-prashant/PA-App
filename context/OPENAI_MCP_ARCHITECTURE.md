# PA-App — OpenAI & MCP Feasibility Architecture Proposal

> **Status:** PROPOSAL ONLY — Not approved for implementation in the current release.  
> **Date:** 2026-12-28  
> **Rules:** No OpenAI SDKs, no MCP client libraries, no API keys, and no paid network calls exist anywhere in the Android app or repository.

---

## 1. Purpose

This document evaluates how PA-App could safely integrate an optional AI scheduling assistant powered by **OpenAI APIs** and/or the **Model Context Protocol (MCP)** in a future phase — without compromising PA-App's local-first privacy model, Android platform honesty, or security.

---

## 2. Critical Distinction: Desktop MCP vs. Android App

| Environment | Role | How MCP Works |
|---|---|---|
| **Desktop / Antigravity / Coding Agent** | Developer tool during engineering | Local MCP servers run as subprocesses or local HTTP servers alongside the IDE/agent to inspect code, docs, or tooling. **Not present on the user's phone.** |
| **Android Device (`PA-App`)** | End-user mobile app | Cannot host arbitrary desktop stdio MCP subprocesses. Any AI assistant must communicate over HTTPS to a **secured backend gateway** (never holding raw OpenAI API keys inside the APK). |

**Bottom line:** Desktop MCP servers cannot be bundled inside PA-App as-is. If MCP is adopted for end users, it should sit behind a **stateless, authenticated cloud or self-hosted MCP gateway** that exposes only narrowly scoped, user-consented PA-App tool schemas.

---

## 3. Recommended High-Level Architecture (Future Phase)

```
[PA-App Android (Room + DataStore)]
       │  (explicit user opt-in + per-action confirmation)
       ▼  HTTPS + short-lived user session token
[PA-App Secure Backend Gateway / BFF]
       │  (holds OpenAI API key in KMS/Secrets Manager — NEVER in APK)
       ├─► OpenAI Responses API (structured tool calls)
       └─► Scoped MCP Tool Server (optional, internal to gateway)
               • list_schedule(dateRange)
               • create_calendar_event(payload)
               • create_task(payload)
               • list_activity_summaries(period)
```

### Why a Backend Gateway Is Mandatory
1. **API-Key Protection:** Shipping an OpenAI API key inside an Android APK (even obfuscated via R8/BuildConfig/NDK) allows trivial extraction and abuse. Keys must remain exclusively server-side.
2. **Rate Limiting & Cost Guardrails:** Enforces per-user quotas, model caps, and budget alerts.
3. **Schema Validation & Prompt-Injection Defense:** Validates tool arguments strictly server-side before returning draft actions to Android.

---

## 4. Proposed Scoped Tool Surface

All write actions should return **preview drafts** to the Android app for explicit user confirmation before mutating Room.

| Tool Name | Mode | Allowed Fields | Explicitly Excluded |
|---|---|---|---|
| `list_schedule` | Read | Date range, event titles, start/end times, categories, task titles/due dates | Notes marked private, raw GPS coordinates, camera data |
| `draft_calendar_event` | Propose | Title, start/end date & time, category, color, optional reminder lead minutes | Auto-deleting or overwriting overlapping events |
| `draft_task` | Propose | Title, due date, optional time, weekly repeat days | Creating accidental Focus Alarms |
| `list_activity_summary` | Read | Aggregated distance km, active duration, session count, steps availability | Raw route polylines / home reference coordinates |
| `propose_focus_alarm` | Propose | Label, hour, minute, repeat days, snooze length | Silently activating camera checks or overriding DND |

---

## 5. Privacy & Permission Boundaries

1. **Opt-in only:** AI assistant features remain disabled by default. PA-App stays 100% functional offline.
2. **Never send automatically:**
   - Raw GPS coordinates or `homeReferenceLocation`.
   - Recorded activity route polylines.
   - Camera frames or ML Kit face detection buffers.
   - Profile photos or backup files.
   - Sensitive personal notes without explicit user selection.
3. **No autonomous background execution:** Assistant calls happen only in direct response to a user prompt inside the app.
4. **Data minimization & disclosure:** Privacy Policy and Google Play Data Safety Worksheet must be updated *before* shipping any cloud/AI call, documenting the exact OpenAI API retention and processing terms.

---

## 6. Offline Fallback Behavior

When offline, unauthenticated, or when AI is disabled:
- All core features (**Home**, **Planner** Day/Week/Month/List, **Tasks**, **Reminders**, **Focus Alarms**, **Activity tracking & history**, **Backup/Export**) continue working identically with zero degradation.
- Assistant UI (if later added) shows an honest offline state and links directly to the local `+` quick-create sheet.

---

## 7. Security & Cost Checklist Before Approval

- [ ] Decide deployment model: hosted multi-user backend vs. user-supplied self-hosted endpoint.
- [ ] Implement authentication, TLS certificate hygiene, and per-user rate limits.
- [ ] Store OpenAI credentials exclusively in server-side secret storage.
- [ ] Define clear retention policy (zero prompt/schedule persistence by default on gateway).
- [ ] Update `PRIVACY_POLICY.md`, `context/PRIVACY_AUDIT.md`, and `context/GOOGLE_PLAY_DATA_SAFETY_WORKSHEET.md`.
- [ ] Require explicit owner sign-off in `context/DECISIONS_LOG.md` before writing any production code.
