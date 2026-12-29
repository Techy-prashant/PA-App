package `in`.prashant.paapp.core.data.model

import java.time.DayOfWeek
import java.time.LocalTime

enum class AvatarCategory(val label: String) {
    COMPANIONS("People"),
    CREATURES("Animals"),
    WORLD("World"),
}

enum class ProfileAvatar(val label: String, val category: AvatarCategory) {
    PLANNER_PIP("Aria", AvatarCategory.COMPANIONS),
    RUNNER_PIP("Kai", AvatarCategory.COMPANIONS),
    ASTRO_EXPLORER("Nova", AvatarCategory.COMPANIONS),
    MUSIC_BEATS("Zayn", AvatarCategory.COMPANIONS),
    COZY_SCHOLAR("Clara", AvatarCategory.COMPANIONS),
    ZEN_MIND("Meera", AvatarCategory.COMPANIONS),
    MAYA_PORTRAIT("Maya", AvatarCategory.COMPANIONS),
    DEV_PORTRAIT("Dev", AvatarCategory.COMPANIONS),
    HANA_PORTRAIT("Hana", AvatarCategory.COMPANIONS),
    SAM_PORTRAIT("Sam", AvatarCategory.COMPANIONS),
    SUNNY_PIP("Sunny", AvatarCategory.WORLD),
    FOREST_FOX("Fox", AvatarCategory.CREATURES),
    SHIBA_PUP("Shiba", AvatarCategory.CREATURES),
    CALM_CAT("Cat", AvatarCategory.CREATURES),
    KOALA_PAL("Koala", AvatarCategory.CREATURES),
    FOCUS_OWL("Owl", AvatarCategory.CREATURES),
    PANDA_ZEN("Panda", AvatarCategory.CREATURES),
    LION_HEART("Lion", AvatarCategory.CREATURES),
    BUNNY_HOP("Bunny", AvatarCategory.CREATURES),
    RACCOON_PAL("Raccoon", AvatarCategory.CREATURES),
    FROG_BUDDY("Frog", AvatarCategory.CREATURES),
    BOT_BUDDY("Bot", AvatarCategory.WORLD),
    BONSAI_LEAF("Sprout", AvatarCategory.WORLD),
    MORNING_CUP("Matcha", AvatarCategory.WORLD),
    SPARK_STAR("Cosmos", AvatarCategory.WORLD),
    SUMMIT_PEAK("Peak", AvatarCategory.WORLD),
    CLOUD_NIMBUS("Rainbow", AvatarCategory.WORLD),
    CYCLIST_WHEEL("Cyclist", AvatarCategory.WORLD),
}

enum class MeasurementSystem(
    val label: String,
    val distanceUnit: String,
    val heightUnit: String,
    val weightUnit: String,
) {
    METRIC("Metric", "km", "cm", "kg"),
}

enum class DailyGoalType(val label: String, val unit: String) {
    STEPS("Steps", "steps"),
    DISTANCE_KM("Distance", "km"),
}

enum class TimeFormatPreference(val label: String) {
    SYSTEM("System"),
    HOUR_12("12h"),
    HOUR_24("24h");

    fun resolveIs24Hour(systemIs24Hour: Boolean): Boolean = when (this) {
        SYSTEM -> systemIs24Hour
        HOUR_12 -> false
        HOUR_24 -> true
    }
}

enum class PlannerNotificationType(val label: String, val subtitle: String) {
    GENTLE_BANNER("Gentle banner", "Calm card alert"),
    QUIET_BADGE("Quiet badge", "Visual indicator only"),
    PRIORITY_PING("Priority ping", "Heads-up banner & tone"),
}

enum class LocalDataRetention(
    val label: String,
    val days: Int,
    val footprintHint: String,
) {
    WEEKLY("Weekly only", 7, "Tiny"),
    ONE_MONTH("1 month", 30, "Light"),
    SIX_MONTHS("6 months", 180, "Balanced"),
    ONE_YEAR("1 year", 365, "Standard"),
    TWO_YEARS("2 years", 730, "Extended"),
    FIVE_YEARS("5 years", 1825, "Archive"),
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
    val profilePhotoPath: String? = null,
    val age: Int? = null,
    val heightCm: Float? = null,
    val weightKg: Float? = null,
    val measurementSystem: MeasurementSystem = MeasurementSystem.METRIC,
    val dailyGoalType: DailyGoalType = DailyGoalType.STEPS,
    val dailyStepGoal: Int = DEFAULT_STEP_GOAL,
    val dailyDistanceGoalKm: Float = DEFAULT_DISTANCE_GOAL_KM,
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
    val plannerNotificationsEnabled: Boolean = true,
    val plannerNotificationType: PlannerNotificationType = PlannerNotificationType.GENTLE_BANNER,
    val plannerNotificationSoundUri: String? = null,
    val plannerNotificationSoundTitle: String = DEFAULT_NOTIFICATION_SOUND_TITLE,
    val alarmNotificationsEnabled: Boolean = true,
    val alarmSoundUri: String? = null,
    val alarmSoundTitle: String = DEFAULT_ALARM_SOUND_TITLE,
    val alarmVolumePercent: Int = DEFAULT_ALARM_VOLUME_PERCENT,
    val alarmVibrationEnabled: Boolean = true,
    val timeFormatPreference: TimeFormatPreference = TimeFormatPreference.SYSTEM,
    val localDataRetention: LocalDataRetention = LocalDataRetention.ONE_YEAR,
    val strideLengthMeters: Float? = null,
    val allDayStepTrackingEnabled: Boolean = true,
    val voiceQuickSaveEnabled: Boolean = false,
    val focusDndConsentEnabled: Boolean = false,
    val onboardingCompleted: Boolean = false,
) {
    val hasPersonalDetails: Boolean
        get() = preferredName.isNotBlank() ||
            profilePhotoPath != null ||
            age != null ||
            heightCm != null ||
            weightKg != null

    companion object {
        const val DEFAULT_STEP_GOAL = 6_000
        const val DEFAULT_DISTANCE_GOAL_KM = 5.0f
        const val DEFAULT_BREAK_MINUTES = 60
        const val DEFAULT_HEIGHT_CM = 170f
        const val DEFAULT_WEIGHT_KG = 68f
        const val DEFAULT_NOTIFICATION_SOUND_TITLE = "Default notification tone"
        const val DEFAULT_ALARM_SOUND_TITLE = "Calm Chime (Built-in)"
        const val DEFAULT_ALARM_VOLUME_PERCENT = 85
        const val MIN_ALARM_VOLUME_PERCENT = 20
        const val MAX_ALARM_VOLUME_PERCENT = 100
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
