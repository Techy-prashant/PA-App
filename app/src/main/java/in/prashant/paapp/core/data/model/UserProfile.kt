package `in`.prashant.paapp.core.data.model

import java.time.DayOfWeek
import java.time.LocalTime

enum class ProfileAvatar(val label: String) {
    SUNNY_PIP("Sunny"),
    PLANNER_PIP("Planner"),
    RUNNER_PIP("Active"),
    FOCUS_OWL("Focused"),
    MORNING_CUP("Warm"),
    SPARK_STAR("Spark"),
}

enum class MeasurementSystem(
    val label: String,
    val distanceUnit: String,
    val heightUnit: String,
    val weightUnit: String,
) {
    METRIC("Metric", "km", "cm", "kg"),
    IMPERIAL("Imperial", "mi", "in", "lb"),
}

enum class PersonalGoal(val label: String, val shortTag: String) {
    DAILY_ORGANISATION("Better daily organisation", "Organisation"),
    CONSISTENT_ROUTINES("Consistent routines", "Routines"),
    ON_TIME_TASKS("Completing tasks on time", "Deadlines"),
    MORE_MOVEMENT("More physical movement", "Movement"),
    TIME_MANAGEMENT("Better time management", "Time"),
    BALANCED_SCHEDULE("Maintaining a balanced schedule", "Balance"),
}

enum class ActivityPreference(val label: String) {
    WALKING("Walking"),
    RUNNING("Running"),
    COMMUTE("Commute & travel"),
    STRETCH_BREAKS("Stretch breaks"),
}

data class UserProfile(
    val preferredName: String = "",
    val avatar: ProfileAvatar = ProfileAvatar.SUNNY_PIP,
    val age: Int? = null,
    val heightCm: Float? = null,
    val weightKg: Float? = null,
    val measurementSystem: MeasurementSystem = MeasurementSystem.METRIC,
    val dailyStepGoal: Int = DEFAULT_STEP_GOAL,
    val wakeUpTime: LocalTime = DEFAULT_WAKE_TIME,
    val sleepTime: LocalTime = DEFAULT_SLEEP_TIME,
    val workStartTime: LocalTime = DEFAULT_WORK_START,
    val workEndTime: LocalTime = DEFAULT_WORK_END,
    val activeWeekDays: Set<DayOfWeek> = DEFAULT_ACTIVE_DAYS,
    val breakFrequencyMinutes: Int = DEFAULT_BREAK_MINUTES,
    val personalGoals: Set<PersonalGoal> = emptySet(),
    val activityPreferences: Set<ActivityPreference> = emptySet(),
    val routeTrackingEnabled: Boolean = false,
    val activityTrackingEnabled: Boolean = false,
    val notificationsEnabled: Boolean = false,
    val exactAlarmsEnabled: Boolean = false,
    val onboardingCompleted: Boolean = false,
) {
    val hasPersonalDetails: Boolean
        get() = preferredName.isNotBlank() || age != null || heightCm != null || weightKg != null

    companion object {
        const val DEFAULT_STEP_GOAL = 6_000
        const val DEFAULT_BREAK_MINUTES = 60
        val DEFAULT_WAKE_TIME: LocalTime = LocalTime.of(7, 0)
        val DEFAULT_SLEEP_TIME: LocalTime = LocalTime.of(22, 30)
        val DEFAULT_WORK_START: LocalTime = LocalTime.of(9, 0)
        val DEFAULT_WORK_END: LocalTime = LocalTime.of(17, 0)
        val DEFAULT_ACTIVE_DAYS: Set<DayOfWeek> = setOf(
            DayOfWeek.MONDAY,
            DayOfWeek.TUESDAY,
            DayOfWeek.WEDNESDAY,
            DayOfWeek.THURSDAY,
            DayOfWeek.FRIDAY,
        )
    }
}
