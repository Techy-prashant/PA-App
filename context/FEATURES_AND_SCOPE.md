# Features and Scope

> Status: Initial scope baseline. Items marked `Proposed` require product-owner approval.

## 1. Scope principles

- Ship a small, dependable v1.
- Separate confirmed requirements from proposals.
- Do not add social, gamification or analytics complexity without approval.
- Every feature must have acceptance criteria and permission/error states.
- Do not claim a feature works until it has been tested on supported Android versions and real devices.

## 2. Navigation

| Area | Scope | Priority |
|---|---|---|
| Home | Daily overview, steps/distance, daily goals, upcoming reminders/alarms, Settings entry | P0 |
| Planner | Timetable, tasks, deadlines, gentle reminders, dedicated alarms, recurring activities | P0 |
| Activity | Walking/running/travel tracking, steps/distance, date-organised history, routes, streaks | P0 |
| Floating `+` | Quick creation menu (task, reminder, alarm, activity) | P0 |
| Settings | Profile, Light/Dark/System themes, permissions, retention (reached from Home) | P0 |

Exactly three primary bottom navigation destinations: **Home**, **Planner**, and **Activity**. No `Settings` or `Folders` tab.

## 3. Tasks and reminders

### Confirmed requirements

- Create, edit, complete and delete tasks.
- Optional title, details, date and time.
- Gentle reminder notification.
- Upcoming item displayed on Home.
- Distinguish reminder from alarm visually.
- Recurring option.
- Select weekdays on which a recurring item occurs.
- Skip or reschedule an individual occurrence without deleting the series.
- Support one-time and ongoing recurring items.

### Proposed details requiring approval

- Priority levels.
- Folder/category assignment.
- Snooze presets.
- All-day tasks.
- Birthday-specific recurrence.
- Task attachments and notes.

### Acceptance criteria

- A one-time task appears on its scheduled date.
- A reminder is not presented as a full-screen alarm.
- Completing one recurring occurrence does not complete future occurrences.
- Skipping one date does not alter other dates in the series.
- Time-zone and daylight-saving changes do not silently shift the intended local schedule.
- Past-due items are represented consistently.

## 4. Focus alarms

### Confirmed direction

- Alarms are distinct from gentle reminders.
- Alarm screen should clearly show what the user scheduled.
- User wants an optional smile-selfie accountability challenge.
- Alarm should be persistent/prominent enough to serve as an actual alarm, subject to Android platform behaviour.

### Platform and safety constraints

- Use Android AlarmManager/notification mechanisms appropriate to the target SDK and use case.
- Request exact-alarm access only when justified and explain why.
- Full-screen intent access is restricted by Android and may not be available to every app or use case.
- Do not attempt to bypass lock-screen, camera or background execution restrictions.
- Do not start the camera secretly or without an obvious user action and permission.
- The selfie flow begins from the visible alarm activity after the user interacts with it.
- Process the image on-device; do not save or upload it by default.
- Provide a non-camera fallback and an emergency dismissal path.
- Never describe smile detection as identity verification.

### Proposed later enhancements

- Gradual alarm volume.
- Custom alarm sounds.
- Multiple snooze settings.
- Alarm challenge options other than selfie.

### Acceptance criteria

- Alarm schedule survives process death and device restart where supported.
- Reboot rescheduling is tested.
- Permission denial produces a clear explanation and usable fallback.
- Duplicate alarms are not created after editing or reboot.
- Alarm dismissal updates the correct occurrence only.
- Selfie challenge is opt-in, transparent and locally processed.

## 5. Activity and fitness

### Confirmed requirements

- Daily steps.
- Distance travelled.
- Distinguish walking, running and vehicle travel where reasonably possible.
- Walking/running pace.
- User-set step or kilometre goal.
- 2D route map showing recorded travel.
- Daily activity summary.
- Estimated calories for walking/running when sufficient inputs exist.

### Proposed implementation boundaries for v1

- Use step sensor/Health Connect where available.
- Support manually started and stopped GPS activity sessions.
- Classify recorded sessions using a combination of speed, duration and available motion signals; include `Unknown/Other`.
- Do not continuously record GPS by default.
- Keep route points for explicitly recorded sessions only.
- Clearly distinguish step-derived distance from GPS distance.
- Calories are optional estimates, not exact measurements.

### Acceptance criteria

- Step count gracefully handles unavailable sensors and revoked permissions.
- A GPS session shows recording status and a clear stop control.
- Route points are timestamped and associated with the correct session.
- GPS loss does not crash the session.
- Distance and pace calculations handle gaps and inaccurate GPS points.
- Activity classification can remain unknown.
- The user can delete an individual session and its route.
- No location tracking occurs after the user stops a session, except any clearly disclosed platform cleanup.

## 6. Activity history by date (inside Activity)

### Confirmed requirements

- Organise historical records by date inside **Activity**.
- Open a date and review its tasks, reminders, alarms and activity.
- Daily streak concept.
- Monthly and yearly wrap/summary.
- Avoid excessive storage.

### Proposed details

- Calendar/list hybrid date browser.
- Monthly totals and activity trends.
- Yearly recap.
- Export individual day or all data.

### Acceptance criteria

- Every record uses a consistent local date/time interpretation.
- Empty days have a useful empty state.
- Deleted records are not shown in historical summaries.
- Streak rules are documented and consistent.
- Retention does not delete active recurring schedules or future tasks.

## 7. Notifications

### Allowed notification categories

1. User-created gentle reminders.
2. User-created alarms.
3. One optional daily activity summary, scheduled around the end of the day.

No marketing, engagement bait, unnecessary streak reminders or repeated fitness nudges.

### Acceptance criteria

- Users can configure notification categories.
- Notification permission denial does not break task management.
- Daily summary is not duplicated.
- Exact delivery time is not promised where Android scheduling restrictions prevent it.

## 8. Settings and privacy

### Confirmed requirements

- Username/display name.
- Light and dark theme selector.
- User choice over how much history to retain: weekly, monthly or yearly.

### Required privacy controls

- Permission status and explanation.
- Location tracking controls.
- Camera permission controls for the optional challenge.
- Data deletion.
- Data export.
- Retention explanation.
- Clear local-first data policy.

### Open question

The meaning of weekly/monthly/yearly retention must be clarified: does it mean retaining only that much history, or choosing the aggregation period? Do not implement destructive retention until this is resolved.

## 9. Assistant / MCP integration

**Status: Future / not in v1 by default.**

Potential integration with ChatGPT or Gemini through a secure MCP-compatible service or another supported integration.

Possible actions:
- Read today's tasks.
- Create or edit a task with confirmation.
- Read daily activity summaries.
- Create a reminder with confirmation.

Out of scope unless separately approved:
- Camera access.
- Raw GPS route access.
- Silent alarm creation.
- Bulk deletion.
- Access to all personal data by default.

Must include scoped authentication, explicit consent, confirmation for writes and revocation.

## 10. Explicitly out of scope for initial release

- Social feeds, friends and public leaderboards.
- Advertising and user tracking.
- Cloud account requirement.
- Cloud sync or multi-device sync without approval.
- AI chatbot embedded in the app.
- Medical advice or health diagnosis.
- Guaranteed automatic recognition of every vehicle or movement type.
- Continuous background GPS tracking by default.
- Secret camera activation.
- Unbounded raw sensor/location storage.
- Complex project-management boards.
- Unapproved premium/subscription system.

## 11. Priority definitions

- **P0:** required for a coherent, usable first release.
- **P1:** valuable follow-up after P0 is stable.
- **P2:** exploratory/future.

The development roadmap should sequence work by dependency and risk, not by visual excitement.
