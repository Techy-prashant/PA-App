package `in`.prashant.paapp.core.common

enum class QuickCreateOption(
    val title: String,
    val subtitle: String,
    val tag: String,
) {
    TASK(
        title = "Task",
        subtitle = "Add a timed task or deadline to your planner",
        tag = "Planner",
    ),
    REMINDER(
        title = "Gentle Reminder",
        subtitle = "Low-friction nudge for an upcoming commitment",
        tag = "Reminder",
    ),
    ALARM(
        title = "Focus Alarm",
        subtitle = "Dedicated alert to protect a scheduled block",
        tag = "Alarm",
    ),
    ACTIVITY(
        title = "Activity Session",
        subtitle = "Schedule a calendar event or time block",
        tag = "Calendar",
    ),
}
