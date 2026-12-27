# PA-App — Product Brief

> Status: Approved product foundation  
> Product name: PA-App  
> Application ID: `in.prashant.paapp`  
> Repository: `Techy-prashant/PA-App`  
> Platform: Native Android (API 26+)  
> Product principle: Simple on the surface. Reliable underneath.

## 1. Product vision

PA-App is a personal time, productivity and activity companion. It helps one person organise what they need to do, stay accountable to their schedule, understand their daily movement, and review how each day was spent.

The app combines three connected areas:

1. **Time (`Planner`)** — daily timetable, tasks, deadlines, gentle reminders, recurring schedules and focused alarms.
2. **Activity & History (`Activity`)** — walking, running, travel classification, steps, distance, route maps, daily records organised by date, streaks and monthly/yearly progress summaries.
3. **Daily Overview (`Home`)** — today's progress, steps/distance, daily goals, upcoming reminders/alarms and settings access.

The experience should remain calm and straightforward. It must not become a noisy social network, an overloaded project-management tool, or a battery-draining always-on tracker.

## 2. The problem

People often use separate apps for reminders, alarms, step counts, route tracking and personal activity history. PA-App aims to bring the essential parts together in one coherent personal system without adding unnecessary complexity.

The app should answer three questions quickly:

- What do I need to do next?
- How active have I been today?
- What did my day look like?

## 3. Product principles

- **Reliability over feature count:** reminders, alarms and recorded activity must work predictably.
- **Simple by default:** common actions should take very few steps.
- **User control:** users decide what is tracked, when it is tracked and how long it is retained.
- **Honest measurement:** distinguish measured values from estimates and inferred activity types.
- **Battery awareness:** avoid continuous GPS when it is not needed.
- **Privacy by design:** keep personal records on-device by default; do not upload location, camera images or activity data without explicit consent.
- **Quiet notifications:** only useful reminders, alarms and one optional daily activity summary.
- **Accessible and readable:** clear contrast, touch targets, text scaling and understandable labels.
- **Incremental delivery:** build and verify one dependable slice at a time.

## 4. Primary user experience

### Home

The home screen should provide a quick daily overview:

- Steps today.
- Distance today, with a clear distinction between step-derived distance and GPS-recorded distance.
- A compact activity breakdown when available (walking, running and other detected movement).
- The next upcoming task or alarm, with a visible `Reminder` or `Alarm` label.
- A clear action to add a task, reminder or alarm.
- A lightweight progress indicator for an optional daily movement goal.

Do not present fabricated values when permissions are missing. Explain what permission or tracking action is needed.

### Planner (Time Management)

The Planner destination is the central time-management area, paired with the global floating `+` creation action. It lets the user view and manage:

- Daily timetable and upcoming schedule.
- Tasks and assignments with optional due dates/times.
- Deadlines and recurring activities.
- Gentle reminders and scheduled focus alarms.

Repetition should support selected weekdays and an end condition or an explicitly ongoing schedule. The UI should make it easy to skip or reschedule one occurrence without destroying the recurring series.

### Activity (Movement & Date-Organised History)

Activity combines movement tracking with historical daily records organised by date. Inside Activity, users can:

- Track walking, running, and travel activity (steps, distance, pace, estimated calories).
- Browse historical daily records by date (tasks/reminders/alarms completed and activity summaries).
- Review daily route history, streaks, and monthly/yearly progress summaries.

### Floating `+` Quick Creation

A floating `+` action is globally available across the primary shell to quickly initiate creation of a task, reminder, alarm, or activity.

### Settings

Settings should include:

- Username/display name.
- Light, dark and system theme choices.
- Permission and tracking controls.
- Notification preferences.
- Data retention choices: weekly, monthly or yearly where technically meaningful.
- Data export and deletion controls.
- Privacy information and connected assistant/MCP settings if that feature is later approved.

## 5. Time management model

PA-App has two distinct notification concepts:

### Gentle reminder

A reminder is a low-friction nudge for things such as assignments, deadlines, birthdays or other commitments. It should not behave like a demanding wake-up alarm. Users can snooze, mark done or dismiss it, depending on the item type.

### Focus alarm

An alarm is intended to protect a time block or prompt the user to start a scheduled activity. The alarm should use Android's supported alarm and notification mechanisms, with an appropriately prominent full-screen alarm experience when the operating system permits it.

The proposed accountability interaction is a smile-selfie challenge:

- When the user chooses this option, the alarm screen can ask them to look at the camera and smile.
- Camera access must be transparent and user-initiated, with runtime permission.
- The app should process the challenge on-device and discard the captured frame immediately.
- No photo should be saved or uploaded by default.
- Provide an accessible fallback (for example, a deliberate confirmation or a configurable alternative) for camera failure, disability, low light, privacy preference or permission denial.
- Do not claim that Android allows an app to silently start the camera in the background.
- Do not make the alarm impossible to dismiss in emergencies. Provide a safe, deliberate emergency dismissal path and document its behaviour.

The selfie feature is an optional accountability interaction, not identity verification or security authentication.

## 6. Activity and fitness model

The activity area should support:

- Daily step totals.
- Distance estimates derived from steps and/or recorded GPS sessions.
- Walking and running session duration and pace.
- Route visualisation on a 2D map for recorded sessions.
- Optional movement classification such as walking, running, cycling or motor-vehicle travel.
- User-configurable step or distance goals.
- Estimated calories, clearly labelled as estimates and only when adequate user inputs are available.

Important measurement rules:

- Step counting should use Android's supported step sensor where available, or an approved health-data integration.
- GPS route recording should be session-based and explicitly started/controlled by the user in the initial release.
- Activity classification based on speed and location is probabilistic. Do not label a short fast walk as a motorcycle ride with certainty.
- Show confidence/unknown states rather than pretending every movement can be classified.
- GPS-derived distance and step-derived distance must not be added together if they describe the same movement.
- Calories are estimates, not medical measurements.
- Respect location permission scope, foreground-service requirements, battery use and user controls.

## 7. Daily history and retention

Each date should have a compact daily record. Users can browse past days and view a summary.

The app should avoid storing unnecessary raw sensor samples indefinitely. Prefer storing:

- Daily aggregates (steps, distance, duration).
- Activity session summaries.
- Route points only for sessions the user explicitly records.
- Task/reminder/alarm records and occurrence states.

Retention settings should explain what gets deleted or retained. Weekly/monthly/yearly retention must not silently remove active tasks or recurring schedules. Offer export before destructive deletion.

A daily activity notification around midnight is optional and user-configurable. It should be a single summary, not a stream of activity notifications. If the device is off or the app has been restricted, the app must not claim the summary is guaranteed to arrive at an exact time.

## 8. Navigation

## 8. Navigation

The primary bottom navigation has **exactly three destinations**:

1. **Home**
2. **Planner**
3. **Activity**

A floating **`+`** action provides quick creation across tasks, reminders, alarms, and activities.

Settings must be reachable from an appropriate Home/profile entry, not added as a fourth bottom navigation item. There is no separate `Folders` bottom navigation destination; historical records are organised by date inside **Activity**.

## 9. Assistant and MCP direction

The product owner is interested in controlling the app through ChatGPT or Gemini, potentially using the Model Context Protocol (MCP).

This is a future integration, not a baseline assumption for v1. It requires a separate security and architecture decision.

Potential safe capabilities include:
- List today's tasks.
- Create or update a task after confirmation.
- Read daily activity summaries.
- Set or modify a reminder after confirmation.

The integration must use explicit user consent, scoped permissions, authentication, auditability and confirmation for consequential actions. It must not expose raw location history, camera data or personal records by default.

Do not embed API secrets in the Android application. Do not assume that ChatGPT and Gemini share one integration protocol or that an MCP server can run securely inside an ordinary Android app without additional infrastructure.

## 10. Success criteria

The product is successful when:

- A user can create and manage tasks quickly.
- Reminders and alarms behave reliably within Android platform limits.
- Recurring schedules and skipped dates behave correctly.
- Daily step and activity information is honest and understandable.
- GPS sessions can be recorded and reviewed without excessive battery drain.
- - A user can review a specific day's history by date inside Activity.
- The app remains useful with permissions denied or unavailable, with graceful explanations.
- The interface feels calm, polished and consistent.
- Personal data remains under the user's control.

## 11. Resolved & Open Product Decisions

Resolved baseline decisions (see `DECISIONS_LOG.md`):
- Display name: **PA-App**; Application ID: `in.prashant.paapp`.
- Minimum SDK: **API 26**; Compile SDK: **API 37**.
- Primary navigation: **Home**, **Planner**, **Activity** + floating **`+`** quick action.

Still open — do not silently decide these. Record a proposal and ask the product owner:
- Whether v1 supports only personal use or multiple profiles.
- Whether route tracking is strictly manual-session-based or includes optional automatic detection later.
- Which map provider and offline-map expectations apply.
- Whether health data is read through Health Connect, device sensors, or both.
- Whether selfie challenge is included in v1 or a later opt-in phase.
- Exact behaviour of alarm dismissal and emergency override.
- Whether cloud backup/sync is ever required.
- Exact retention periods and export format.
- Whether assistant/MCP integration is a later server-backed feature.
- Whether birthdays and all-day events need special recurrence rules.
