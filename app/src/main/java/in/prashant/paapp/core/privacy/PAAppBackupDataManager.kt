package `in`.prashant.paapp.core.privacy

import android.content.Context
import android.net.Uri
import `in`.prashant.paapp.core.activity.ActivitySessionController
import `in`.prashant.paapp.core.data.model.ActivityPreference
import `in`.prashant.paapp.core.data.model.ActivityRoutePoint
import `in`.prashant.paapp.core.data.model.ActivitySession
import `in`.prashant.paapp.core.data.model.ActivitySessionStatus
import `in`.prashant.paapp.core.data.model.ActivityType
import `in`.prashant.paapp.core.data.model.CalendarEvent
import `in`.prashant.paapp.core.data.model.CalendarEventCategory
import `in`.prashant.paapp.core.data.model.CalendarEventColor
import `in`.prashant.paapp.core.data.model.DailyGoalType
import `in`.prashant.paapp.core.data.model.DailyStepAggregate
import `in`.prashant.paapp.core.data.model.FocusAlarm
import `in`.prashant.paapp.core.data.model.FocusSession
import `in`.prashant.paapp.core.data.model.FocusSessionStatus
import `in`.prashant.paapp.core.data.model.GeoPoint
import `in`.prashant.paapp.core.data.model.Habit
import `in`.prashant.paapp.core.data.model.HabitCategory
import `in`.prashant.paapp.core.data.model.HabitCompletion
import `in`.prashant.paapp.core.data.model.HabitFrequency
import `in`.prashant.paapp.core.data.model.LocalDataRetention
import `in`.prashant.paapp.core.data.model.LocationPrecision
import `in`.prashant.paapp.core.data.model.MeasurementSystem
import `in`.prashant.paapp.core.data.model.OccurrenceStatus
import `in`.prashant.paapp.core.data.model.PersonalGoal
import `in`.prashant.paapp.core.data.model.PlannerNotificationType
import `in`.prashant.paapp.core.data.model.ProfileAvatar
import `in`.prashant.paapp.core.data.model.Reminder
import `in`.prashant.paapp.core.data.model.ReminderSchedulingMode
import `in`.prashant.paapp.core.data.model.RepeatType
import `in`.prashant.paapp.core.data.model.Task
import `in`.prashant.paapp.core.data.model.TaskOccurrence
import `in`.prashant.paapp.core.data.model.TimeFormatPreference
import `in`.prashant.paapp.core.data.model.UserProfile
import `in`.prashant.paapp.core.data.preferences.UserPreferencesRepository
import `in`.prashant.paapp.core.data.profile.ProfilePhotoStorage
import `in`.prashant.paapp.core.data.profile.UserProfileRepository
import `in`.prashant.paapp.core.data.repository.ActivityRepository
import `in`.prashant.paapp.core.data.repository.CalendarEventRepository
import `in`.prashant.paapp.core.data.repository.DailyStepRepository
import `in`.prashant.paapp.core.data.repository.FocusAlarmRepository
import `in`.prashant.paapp.core.data.repository.ProductivityRepository
import `in`.prashant.paapp.core.data.repository.ReminderRepository
import `in`.prashant.paapp.core.data.repository.TaskRepository
import `in`.prashant.paapp.core.design.ThemeMode
import `in`.prashant.paapp.core.location.LiveLocationRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.abs

data class BackupSummaryCounts(
    val tasksCount: Int,
    val occurrencesCount: Int,
    val remindersCount: Int,
    val alarmsCount: Int,
    val activitySessionsCount: Int,
    val routePointsCount: Int,
    val includesHomeReference: Boolean,
    val calendarEventsCount: Int = 0,
    val dailyStepDaysCount: Int = 0,
    val habitsCount: Int = 0,
    val focusSessionsCount: Int = 0,
)

data class ParsedPAAppBackup(
    val schemaVersion: Int,
    val exportedAtMillis: Long,
    val themeMode: ThemeMode,
    val homeReferenceLocation: GeoPoint?,
    val profile: UserProfile,
    val tasks: List<Task>,
    val occurrences: List<TaskOccurrence>,
    val reminders: List<Reminder>,
    val alarms: List<FocusAlarm>,
    val activitySessions: List<ActivitySession>,
    val routePoints: List<ActivityRoutePoint>,
    val summary: BackupSummaryCounts,
    val calendarEvents: List<CalendarEvent> = emptyList(),
    val dailyStepAggregates: List<DailyStepAggregate> = emptyList(),
    val habits: List<Habit> = emptyList(),
    val habitCompletions: List<HabitCompletion> = emptyList(),
    val focusSessions: List<FocusSession> = emptyList(),
)

sealed interface BackupParseResult {
    data class Success(val backup: ParsedPAAppBackup) : BackupParseResult
    data class Error(val message: String) : BackupParseResult
}

data class RetentionEligibleSummary(
    val completedTasksCount: Int,
    val completedRemindersCount: Int,
    val completedActivitySessionsCount: Int,
    val cutoffDate: LocalDate,
) {
    val totalCount: Int
        get() = completedTasksCount + completedRemindersCount + completedActivitySessionsCount
}

/**
 * Handles portable local JSON export, validated import/restore, retention pruning,
 * and confirmed selective or full local data deletion. Never logs raw coordinates or user content.
 */
class PAAppBackupDataManager(
    private val taskRepository: TaskRepository,
    private val reminderRepository: ReminderRepository,
    private val focusAlarmRepository: FocusAlarmRepository,
    private val activityRepository: ActivityRepository,
    private val userProfileRepository: UserProfileRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val liveLocationRepository: LiveLocationRepository? = null,
    private val sessionController: ActivitySessionController? = null,
    private val clock: Clock = Clock.systemDefaultZone(),
    private val calendarEventRepository: CalendarEventRepository? = null,
    private val dailyStepRepository: DailyStepRepository? = null,
    private val productivityRepository: ProductivityRepository? = null,
) {

    suspend fun exportToJson(includeHomeReference: Boolean = false): Result<String> = runCatching {
        val profile = userProfileRepository.userProfile.first()
        val theme = userPreferencesRepository.themeMode.first()
        val homeRef = if (includeHomeReference) userPreferencesRepository.homeReferenceLocation.first() else null
        val tasks = taskRepository.observeAllTasks().first()
        val occurrences = taskRepository.observeAllOccurrences().first()
        val reminders = reminderRepository.getAllRemindersSnapshot()
        val alarms = focusAlarmRepository.getAllAlarmsSnapshot()
        val sessions = activityRepository.observeAllSessions().first()
        val routePoints = activityRepository.observeAllRoutePoints().first()
        val calendarEvents = calendarEventRepository?.getAllEventsSnapshot().orEmpty()
        val dailySteps = dailyStepRepository?.getAllAggregatesSnapshot().orEmpty()
        val habits = productivityRepository?.getAllHabitsSnapshot().orEmpty()
        val habitCompletions = productivityRepository?.getAllHabitCompletionsSnapshot().orEmpty()
        val focusSessions = productivityRepository?.getAllFocusSessionsSnapshot().orEmpty()

        val root = JSONObject().apply {
            put("format", FORMAT_ID)
            put("schemaVersion", SUPPORTED_SCHEMA_VERSION)
            put("databaseVersion", 6)
            put("exportedAtMillis", clock.millis())
            put("themeMode", theme.name)
            if (homeRef != null) {
                put(
                    "homeReferenceLocation",
                    JSONObject().apply {
                        put("latitude", homeRef.latitude)
                        put("longitude", homeRef.longitude)
                    },
                )
            }
            put("profile", encodeProfile(profile))
            put("tasks", JSONArray(tasks.map(::encodeTask)))
            put("taskOccurrences", JSONArray(occurrences.map(::encodeOccurrence)))
            put("reminders", JSONArray(reminders.map(::encodeReminder)))
            put("calendarEvents", JSONArray(calendarEvents.map(::encodeCalendarEvent)))
            put("focusAlarms", JSONArray(alarms.map(::encodeAlarm)))
            put("activitySessions", JSONArray(sessions.map(::encodeActivitySession)))
            put("activityRoutePoints", JSONArray(routePoints.map(::encodeRoutePoint)))
            put("dailyStepAggregates", JSONArray(dailySteps.map(::encodeDailySteps)))
            put("habits", JSONArray(habits.map(::encodeHabit)))
            put("habitCompletions", JSONArray(habitCompletions.map(::encodeHabitCompletion)))
            put("focusSessions", JSONArray(focusSessions.map(::encodeFocusSession)))
        }
        root.toString(2)
    }

    suspend fun writeBackupToUri(
        context: Context,
        targetUri: Uri,
        includeHomeReference: Boolean = false,
    ): Result<BackupSummaryCounts> = withContext(Dispatchers.IO) {
        runCatching {
            val json = exportToJson(includeHomeReference).getOrThrow()
            val parsed = when (val p = parseAndValidateBackup(json)) {
                is BackupParseResult.Success -> p.backup
                is BackupParseResult.Error -> throw IllegalStateException(p.message)
            }
            context.contentResolver.openOutputStream(targetUri)?.use { out ->
                out.write(json.toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: throw IllegalStateException("Could not open selected destination file.")
            parsed.summary
        }
    }

    suspend fun readAndValidateBackupFromUri(
        context: Context,
        sourceUri: Uri,
    ): BackupParseResult = withContext(Dispatchers.IO) {
        runCatching {
            val bytes = context.contentResolver.openInputStream(sourceUri)?.use { input ->
                val raw = input.readBytes()
                if (raw.size > MAX_BACKUP_BYTES) {
                    return@withContext BackupParseResult.Error("Backup file exceeds maximum supported size (20 MB).")
                }
                raw
            } ?: return@withContext BackupParseResult.Error("Unable to open selected backup file.")
            parseAndValidateBackup(String(bytes, Charsets.UTF_8))
        }.getOrElse { err ->
            BackupParseResult.Error(err.message ?: "Unable to read backup file.")
        }
    }

    fun parseAndValidateBackup(rawJson: String): BackupParseResult {
        return runCatching {
            val root = JSONObject(rawJson)
            val format = root.optString("format", "")
            if (format != FORMAT_ID) {
                return BackupParseResult.Error("Not a recognized PA-App backup file.")
            }
            if (!root.has("schemaVersion")) {
                return BackupParseResult.Error("Missing backup schema version.")
            }
            val schemaVersion = root.getInt("schemaVersion")
            if (schemaVersion != SUPPORTED_SCHEMA_VERSION) {
                return BackupParseResult.Error(
                    "Unsupported backup schema version ($schemaVersion). Expected version $SUPPORTED_SCHEMA_VERSION.",
                )
            }

            val exportedAt = root.optLong("exportedAtMillis", clock.millis())
            val themeMode = root.optString("themeMode", ThemeMode.SYSTEM.name).let { raw ->
                ThemeMode.entries.find { it.name == raw } ?: ThemeMode.SYSTEM
            }

            val homeRef = if (root.has("homeReferenceLocation") && !root.isNull("homeReferenceLocation")) {
                val obj = root.getJSONObject("homeReferenceLocation")
                val lat = obj.getDouble("latitude")
                val lon = obj.getDouble("longitude")
                requireValidCoordinate(lat, lon)
                GeoPoint(lat, lon)
            } else {
                null
            }

            val profile = decodeProfile(root.optJSONObject("profile"))
            val tasks = decodeArray(root.optJSONArray("tasks"), ::decodeTask)
            val occurrences = decodeArray(root.optJSONArray("taskOccurrences"), ::decodeOccurrence)
            val reminders = decodeArray(root.optJSONArray("reminders"), ::decodeReminder)
            val calendarEvents = decodeArray(root.optJSONArray("calendarEvents"), ::decodeCalendarEvent)
            val alarms = decodeArray(root.optJSONArray("focusAlarms"), ::decodeAlarm)
            val sessions = decodeArray(root.optJSONArray("activitySessions"), ::decodeActivitySession)
            val routePoints = decodeArray(root.optJSONArray("activityRoutePoints"), ::decodeRoutePoint)
            val dailySteps = decodeArray(root.optJSONArray("dailyStepAggregates"), ::decodeDailySteps)
            val habits = decodeArray(root.optJSONArray("habits"), ::decodeHabit)
            val habitCompletions = decodeArray(root.optJSONArray("habitCompletions"), ::decodeHabitCompletion)
            val focusSessions = decodeArray(root.optJSONArray("focusSessions"), ::decodeFocusSession)

            val counts = BackupSummaryCounts(
                tasksCount = tasks.size,
                occurrencesCount = occurrences.size,
                remindersCount = reminders.size,
                alarmsCount = alarms.size,
                activitySessionsCount = sessions.size,
                routePointsCount = routePoints.size,
                includesHomeReference = homeRef != null,
                calendarEventsCount = calendarEvents.size,
                dailyStepDaysCount = dailySteps.size,
                habitsCount = habits.size,
                focusSessionsCount = focusSessions.size,
            )

            BackupParseResult.Success(
                ParsedPAAppBackup(
                    schemaVersion = schemaVersion,
                    exportedAtMillis = exportedAt,
                    themeMode = themeMode,
                    homeReferenceLocation = homeRef,
                    profile = profile.copy(onboardingCompleted = true, profilePhotoPath = null),
                    tasks = tasks,
                    occurrences = occurrences,
                    reminders = reminders,
                    alarms = alarms,
                    activitySessions = sessions,
                    routePoints = routePoints,
                    summary = counts,
                    calendarEvents = calendarEvents,
                    dailyStepAggregates = dailySteps,
                    habits = habits,
                    habitCompletions = habitCompletions,
                    focusSessions = focusSessions,
                ),
            )
        }.getOrElse { err ->
            BackupParseResult.Error(err.message ?: "Malformed backup JSON structure.")
        }
    }

    suspend fun restoreFromBackup(backup: ParsedPAAppBackup): Result<BackupSummaryCounts> = runCatching {
        sessionController?.finishSession()
        reminderRepository.deleteAllReminders()
        calendarEventRepository?.deleteAllEvents()
        focusAlarmRepository.deleteAllAlarms()
        taskRepository.deleteAllTasks()
        activityRepository.deleteAllSessions()
        dailyStepRepository?.deleteAll()
        productivityRepository?.deleteAll()

        val taskIdMap = taskRepository.restoreTasksAndOccurrences(
            tasks = backup.tasks,
            occurrences = backup.occurrences,
        )
        reminderRepository.restoreReminders(
            reminders = backup.reminders,
            taskIdMap = taskIdMap,
        )
        calendarEventRepository?.restoreEvents(backup.calendarEvents)
        focusAlarmRepository.restoreAlarms(backup.alarms)

        val routesBySession = backup.routePoints.groupBy { it.sessionId }
        activityRepository.restoreSessionsAndRoutes(
            sessions = backup.activitySessions.map { session ->
                if (session.status != ActivitySessionStatus.COMPLETED) {
                    session.copy(status = ActivitySessionStatus.COMPLETED)
                } else {
                    session
                }
            },
            routesByOldSessionId = routesBySession,
        )
        dailyStepRepository?.restoreAggregates(backup.dailyStepAggregates)
        productivityRepository?.restoreHabitsAndCompletions(backup.habits, backup.habitCompletions)
        productivityRepository?.restoreFocusSessions(backup.focusSessions)

        val existingPhoto = userProfileRepository.userProfile.first().profilePhotoPath
        userPreferencesRepository.setThemeMode(backup.themeMode)
        if (backup.homeReferenceLocation != null) {
            userPreferencesRepository.setHomeReferenceLocation(backup.homeReferenceLocation)
        } else {
            userPreferencesRepository.clearHomeReferenceLocation()
        }
        userProfileRepository.saveProfile(
            backup.profile.copy(
                profilePhotoPath = existingPhoto,
                onboardingCompleted = true,
            ),
        )
        backup.summary
    }

    suspend fun countRetentionEligibleItems(retention: LocalDataRetention): RetentionEligibleSummary {
        val cutoff = LocalDate.now(clock).minusDays(retention.days.toLong())
        val tasks = taskRepository.observeAllTasks().first()
        val reminders = reminderRepository.getAllRemindersSnapshot()
        val sessions = activityRepository.observeAllSessions().first()

        val eligibleTasks = tasks.count {
            it.repeatType == RepeatType.NONE && it.isCompleted && it.scheduledDate.isBefore(cutoff)
        }
        val eligibleReminders = reminders.count {
            it.isCompleted && it.scheduledDate.isBefore(cutoff)
        }
        val eligibleSessions = sessions.count {
            it.status == ActivitySessionStatus.COMPLETED && it.localDate.isBefore(cutoff)
        }
        return RetentionEligibleSummary(
            completedTasksCount = eligibleTasks,
            completedRemindersCount = eligibleReminders,
            completedActivitySessionsCount = eligibleSessions,
            cutoffDate = cutoff,
        )
    }

    suspend fun applyRetentionCleanup(retention: LocalDataRetention): Int {
        val cutoff = LocalDate.now(clock).minusDays(retention.days.toLong())
        val deletedTasks = taskRepository.deleteCompletedOneTimeBefore(cutoff)
        val deletedReminders = reminderRepository.deleteCompletedBefore(cutoff)
        val deletedSessions = activityRepository.deleteCompletedBefore(cutoff)
        return deletedTasks + deletedReminders + deletedSessions
    }

    suspend fun clearActivityDataOnly() {
        sessionController?.finishSession()
        activityRepository.deleteAllSessions()
    }

    suspend fun clearPlannerDataOnly() {
        reminderRepository.deleteAllReminders()
        calendarEventRepository?.deleteAllEvents()
        focusAlarmRepository.deleteAllAlarms()
        taskRepository.deleteAllTasks()
    }

    suspend fun wipeAllLocalData(resetToFirstLaunchOnboarding: Boolean = true) {
        sessionController?.finishSession()
        val currentProfile = userProfileRepository.userProfile.first()
        ProfilePhotoStorage.deletePhoto(currentProfile.profilePhotoPath)
        reminderRepository.deleteAllReminders()
        calendarEventRepository?.deleteAllEvents()
        focusAlarmRepository.deleteAllAlarms()
        taskRepository.deleteAllTasks()
        activityRepository.deleteAllSessions()
        dailyStepRepository?.deleteAll()
        productivityRepository?.deleteAll()
        liveLocationRepository?.resetReferenceLocation()
        userPreferencesRepository.clearHomeReferenceLocation()
        userPreferencesRepository.setThemeMode(ThemeMode.SYSTEM)
        userPreferencesRepository.setNotificationRationaleDismissed(false)
        userProfileRepository.clearProfileData(keepOnboardingCompleted = !resetToFirstLaunchOnboarding)
    }

    private fun requireValidCoordinate(lat: Double, lon: Double) {
        require(!lat.isNaN() && !lon.isNaN() && abs(lat) <= 90.0 && abs(lon) <= 180.0) {
            "Invalid geographic coordinate in backup."
        }
    }

    private fun <T> decodeArray(array: JSONArray?, mapper: (JSONObject) -> T): List<T> {
        if (array == null) return emptyList()
        return buildList(array.length()) {
            for (i in 0 until array.length()) {
                add(mapper(array.getJSONObject(i)))
            }
        }
    }

    private fun encodeProfile(p: UserProfile): JSONObject = JSONObject().apply {
        put("preferredName", p.preferredName)
        put("avatar", p.avatar.name)
        p.age?.let { put("age", it) }
        p.heightCm?.let { put("heightCm", it.toDouble()) }
        p.weightKg?.let { put("weightKg", it.toDouble()) }
        put("dailyGoalType", p.dailyGoalType.name)
        put("dailyStepGoal", p.dailyStepGoal)
        put("dailyDistanceGoalKm", p.dailyDistanceGoalKm.toDouble())
        put("wakeUpTime", p.wakeUpTime.toString())
        put("sleepTime", p.sleepTime.toString())
        put("workStartTime", p.workStartTime.toString())
        put("workEndTime", p.workEndTime.toString())
        put("activeWeekDays", JSONArray(p.activeWeekDays.map { it.name }))
        put("breakFrequencyMinutes", p.breakFrequencyMinutes)
        put("personalGoals", JSONArray(p.personalGoals.map { it.name }))
        put("activityPreferences", JSONArray(p.activityPreferences.map { it.name }))
        put("plannerNotificationsEnabled", p.plannerNotificationsEnabled)
        put("plannerNotificationType", p.plannerNotificationType.name)
        p.plannerNotificationSoundUri?.let { put("plannerNotificationSoundUri", it) }
        put("plannerNotificationSoundTitle", p.plannerNotificationSoundTitle)
        put("alarmNotificationsEnabled", p.alarmNotificationsEnabled)
        p.alarmSoundUri?.let { put("alarmSoundUri", it) }
        put("alarmSoundTitle", p.alarmSoundTitle)
        put("alarmVolumePercent", p.alarmVolumePercent)
        put("alarmVibrationEnabled", p.alarmVibrationEnabled)
        put("timeFormatPreference", p.timeFormatPreference.name)
        put("localDataRetention", p.localDataRetention.name)
    }

    private fun decodeProfile(obj: JSONObject?): UserProfile {
        if (obj == null) return UserProfile()
        val avatar = obj.optString("avatar", ProfileAvatar.SUNNY_PIP.name)
            .let { name -> ProfileAvatar.entries.find { it.name == name } ?: ProfileAvatar.SUNNY_PIP }
        val goalType = obj.optString("dailyGoalType", DailyGoalType.STEPS.name)
            .let { name -> DailyGoalType.entries.find { it.name == name } ?: DailyGoalType.STEPS }
        val plannerType = obj.optString("plannerNotificationType", PlannerNotificationType.GENTLE_BANNER.name)
            .let { name -> PlannerNotificationType.entries.find { it.name == name } ?: PlannerNotificationType.GENTLE_BANNER }
        val timeFormat = obj.optString("timeFormatPreference", TimeFormatPreference.SYSTEM.name)
            .let { name -> TimeFormatPreference.entries.find { it.name == name } ?: TimeFormatPreference.SYSTEM }
        val alarmVolume = obj.optInt("alarmVolumePercent", UserProfile.DEFAULT_ALARM_VOLUME_PERCENT)
            .coerceIn(UserProfile.MIN_ALARM_VOLUME_PERCENT, UserProfile.MAX_ALARM_VOLUME_PERCENT)

        val activeDays = mutableSetOf<DayOfWeek>()
        obj.optJSONArray("activeWeekDays")?.let { arr ->
            for (i in 0 until arr.length()) {
                DayOfWeek.entries.find { it.name == arr.optString(i) }?.let(activeDays::add)
            }
        }
        val personalGoals = mutableSetOf<PersonalGoal>()
        obj.optJSONArray("personalGoals")?.let { arr ->
            for (i in 0 until arr.length()) {
                PersonalGoal.entries.find { it.name == arr.optString(i) }?.let(personalGoals::add)
            }
        }
        val actPrefs = mutableSetOf<ActivityPreference>()
        obj.optJSONArray("activityPreferences")?.let { arr ->
            for (i in 0 until arr.length()) {
                ActivityPreference.entries.find { it.name == arr.optString(i) }?.let(actPrefs::add)
            }
        }

        return UserProfile(
            preferredName = obj.optString("preferredName", ""),
            avatar = avatar,
            age = if (obj.has("age") && !obj.isNull("age")) obj.getInt("age") else null,
            heightCm = if (obj.has("heightCm") && !obj.isNull("heightCm")) obj.getDouble("heightCm").toFloat() else null,
            weightKg = if (obj.has("weightKg") && !obj.isNull("weightKg")) obj.getDouble("weightKg").toFloat() else null,
            measurementSystem = MeasurementSystem.METRIC,
            dailyGoalType = goalType,
            dailyStepGoal = obj.optInt("dailyStepGoal", UserProfile.DEFAULT_STEP_GOAL),
            dailyDistanceGoalKm = obj.optDouble("dailyDistanceGoalKm", UserProfile.DEFAULT_DISTANCE_GOAL_KM.toDouble()).toFloat(),
            wakeUpTime = obj.optString("wakeUpTime", "").takeIf { it.isNotEmpty() }?.let(LocalTime::parse)
                ?: UserProfile.DEFAULT_WAKE_TIME,
            sleepTime = obj.optString("sleepTime", "").takeIf { it.isNotEmpty() }?.let(LocalTime::parse)
                ?: UserProfile.DEFAULT_SLEEP_TIME,
            workStartTime = obj.optString("workStartTime", "").takeIf { it.isNotEmpty() }?.let(LocalTime::parse)
                ?: UserProfile.DEFAULT_WORK_START,
            workEndTime = obj.optString("workEndTime", "").takeIf { it.isNotEmpty() }?.let(LocalTime::parse)
                ?: UserProfile.DEFAULT_WORK_END,
            activeWeekDays = activeDays.ifEmpty { UserProfile.DEFAULT_ACTIVE_DAYS },
            breakFrequencyMinutes = obj.optInt("breakFrequencyMinutes", UserProfile.DEFAULT_BREAK_MINUTES),
            personalGoals = personalGoals,
            activityPreferences = actPrefs,
            plannerNotificationsEnabled = obj.optBoolean("plannerNotificationsEnabled", true),
            plannerNotificationType = plannerType,
            plannerNotificationSoundUri = if (obj.has("plannerNotificationSoundUri") && !obj.isNull("plannerNotificationSoundUri")) {
                obj.getString("plannerNotificationSoundUri")
            } else {
                null
            },
            plannerNotificationSoundTitle = obj.optString("plannerNotificationSoundTitle", UserProfile.DEFAULT_NOTIFICATION_SOUND_TITLE),
            alarmNotificationsEnabled = obj.optBoolean("alarmNotificationsEnabled", true),
            alarmSoundUri = if (obj.has("alarmSoundUri") && !obj.isNull("alarmSoundUri")) {
                obj.getString("alarmSoundUri")
            } else {
                null
            },
            alarmSoundTitle = obj.optString("alarmSoundTitle", UserProfile.DEFAULT_ALARM_SOUND_TITLE),
            alarmVolumePercent = alarmVolume,
            alarmVibrationEnabled = obj.optBoolean("alarmVibrationEnabled", true),
            timeFormatPreference = timeFormat,
            localDataRetention = obj.optString("localDataRetention", LocalDataRetention.ONE_YEAR.name)
                .let { name -> LocalDataRetention.entries.find { it.name == name } ?: LocalDataRetention.ONE_YEAR },
            onboardingCompleted = true,
        )
    }

    private fun encodeTask(t: Task): JSONObject = JSONObject().apply {
        put("id", t.id)
        put("title", t.title)
        t.description?.let { put("description", it) }
        put("scheduledDate", t.scheduledDate.toString())
        t.scheduledTime?.let { put("scheduledTime", it.toString()) }
        put("isCompleted", t.isCompleted)
        put("repeatType", t.repeatType.name)
        put("recurrenceWeekdays", JSONArray(t.recurrenceWeekdays.map { it.name }))
        t.recurrenceStartDate?.let { put("recurrenceStartDate", it.toString()) }
        t.recurrenceEndDate?.let { put("recurrenceEndDate", it.toString()) }
        put("createdAt", t.createdAt)
        put("updatedAt", t.updatedAt)
    }

    private fun decodeTask(obj: JSONObject): Task {
        val title = obj.getString("title").trim()
        require(title.isNotEmpty()) { "Task in backup has blank title." }
        val repeatType = RepeatType.valueOf(obj.optString("repeatType", RepeatType.NONE.name))
        val weekdays = mutableSetOf<DayOfWeek>()
        obj.optJSONArray("recurrenceWeekdays")?.let { arr ->
            for (i in 0 until arr.length()) {
                DayOfWeek.entries.find { it.name == arr.getString(i) }?.let(weekdays::add)
            }
        }
        val scheduledDate = LocalDate.parse(obj.getString("scheduledDate"))
        return Task(
            id = obj.getLong("id"),
            title = title,
            description = if (obj.has("description") && !obj.isNull("description")) obj.getString("description") else null,
            scheduledDate = scheduledDate,
            scheduledTime = if (obj.has("scheduledTime") && !obj.isNull("scheduledTime")) {
                LocalTime.parse(obj.getString("scheduledTime"))
            } else {
                null
            },
            isCompleted = obj.optBoolean("isCompleted", false),
            repeatType = repeatType,
            recurrenceWeekdays = weekdays,
            recurrenceStartDate = if (obj.has("recurrenceStartDate") && !obj.isNull("recurrenceStartDate")) {
                LocalDate.parse(obj.getString("recurrenceStartDate"))
            } else {
                scheduledDate
            },
            recurrenceEndDate = if (obj.has("recurrenceEndDate") && !obj.isNull("recurrenceEndDate")) {
                LocalDate.parse(obj.getString("recurrenceEndDate"))
            } else {
                null
            },
            createdAt = obj.optLong("createdAt", clock.millis()),
            updatedAt = obj.optLong("updatedAt", clock.millis()),
        )
    }

    private fun encodeOccurrence(o: TaskOccurrence): JSONObject = JSONObject().apply {
        put("id", o.id)
        put("taskId", o.taskId)
        put("originalDate", o.originalDate.toString())
        put("status", o.status.name)
        o.rescheduledDate?.let { put("rescheduledDate", it.toString()) }
        o.rescheduledTime?.let { put("rescheduledTime", it.toString()) }
        put("updatedAt", o.updatedAt)
    }

    private fun decodeOccurrence(obj: JSONObject): TaskOccurrence = TaskOccurrence(
        id = obj.optLong("id", 0L),
        taskId = if (obj.has("taskId")) obj.getLong("taskId") else obj.getLong("seriesId"),
        originalDate = LocalDate.parse(obj.getString("originalDate")),
        status = OccurrenceStatus.valueOf(obj.getString("status")),
        rescheduledDate = if (obj.has("rescheduledDate") && !obj.isNull("rescheduledDate")) {
            LocalDate.parse(obj.getString("rescheduledDate"))
        } else {
            null
        },
        rescheduledTime = if (obj.has("rescheduledTime") && !obj.isNull("rescheduledTime")) {
            LocalTime.parse(obj.getString("rescheduledTime"))
        } else {
            null
        },
        updatedAt = obj.optLong("updatedAt", clock.millis()),
    )

    private fun encodeReminder(r: Reminder): JSONObject = JSONObject().apply {
        put("id", r.id)
        put("title", r.title)
        r.description?.let { put("description", it) }
        put("scheduledDate", r.scheduledDate.toString())
        put("scheduledTime", r.scheduledTime.toString())
        r.linkedTaskId?.let { put("linkedTaskId", it) }
        put("isCompleted", r.isCompleted)
        put("schedulingMode", r.schedulingMode.name)
        put("createdAt", r.createdAt)
        put("updatedAt", r.updatedAt)
    }

    private fun decodeReminder(obj: JSONObject): Reminder {
        val title = obj.getString("title").trim()
        require(title.isNotEmpty()) { "Reminder in backup has blank title." }
        return Reminder(
            id = obj.optLong("id", 0L),
            title = title,
            description = if (obj.has("description") && !obj.isNull("description")) obj.getString("description") else null,
            scheduledDate = LocalDate.parse(obj.getString("scheduledDate")),
            scheduledTime = LocalTime.parse(obj.getString("scheduledTime")),
            linkedTaskId = if (obj.has("linkedTaskId") && !obj.isNull("linkedTaskId")) obj.getLong("linkedTaskId") else null,
            isCompleted = obj.optBoolean("isCompleted", false),
            schedulingMode = ReminderSchedulingMode.valueOf(
                obj.optString("schedulingMode", ReminderSchedulingMode.FLEXIBLE_WORKMANAGER.name),
            ),
            createdAt = obj.optLong("createdAt", clock.millis()),
            updatedAt = obj.optLong("updatedAt", clock.millis()),
        )
    }

    private fun encodeAlarm(a: FocusAlarm): JSONObject = JSONObject().apply {
        put("id", a.id)
        put("label", a.label)
        put("hour", a.hour)
        put("minute", a.minute)
        put("repeatWeekdays", JSONArray(a.repeatWeekdays.map { it.name }))
        put("isEnabled", a.isEnabled)
        put("snoozeDurationMinutes", a.snoozeDurationMinutes)
        put("requireCameraDismiss", a.requireCameraDismiss)
        a.soundUri?.let { put("soundUri", it) }
        put("createdAt", a.createdAt)
        put("updatedAt", a.updatedAt)
    }

    private fun decodeAlarm(obj: JSONObject): FocusAlarm {
        val weekdays = mutableSetOf<DayOfWeek>()
        obj.optJSONArray("repeatWeekdays")?.let { arr ->
            for (i in 0 until arr.length()) {
                DayOfWeek.entries.find { it.name == arr.getString(i) }?.let(weekdays::add)
            }
        }
        return FocusAlarm(
            id = obj.optLong("id", 0L),
            label = obj.getString("label").ifBlank { "Focus alarm" },
            hour = obj.getInt("hour").coerceIn(0, 23),
            minute = obj.getInt("minute").coerceIn(0, 59),
            repeatWeekdays = weekdays,
            isEnabled = obj.optBoolean("isEnabled", true),
            snoozeDurationMinutes = obj.optInt("snoozeDurationMinutes", FocusAlarm.DEFAULT_SNOOZE_MINUTES).coerceIn(1, 60),
            requireCameraDismiss = obj.optBoolean("requireCameraDismiss", true),
            soundUri = if (obj.has("soundUri") && !obj.isNull("soundUri")) obj.getString("soundUri") else null,
            createdAt = obj.optLong("createdAt", clock.millis()),
            updatedAt = obj.optLong("updatedAt", clock.millis()),
        )
    }

    private fun encodeCalendarEvent(e: CalendarEvent): JSONObject = JSONObject().apply {
        put("id", e.id)
        put("title", e.title)
        e.description?.let { put("description", it) }
        put("startDate", e.startDate.toString())
        put("startTime", e.startTime.toString())
        put("endDate", e.endDate.toString())
        put("endTime", e.endTime.toString())
        e.optionalLink?.let { put("optionalLink", it) }
        put("category", e.category.name)
        put("color", e.color.name)
        put("reminderEnabled", e.reminderEnabled)
        put("reminderMinutesBefore", e.reminderMinutesBefore)
        put("reminderSchedulingMode", e.reminderSchedulingMode.name)
        put("createdAt", e.createdAt)
        put("updatedAt", e.updatedAt)
    }

    private fun decodeCalendarEvent(obj: JSONObject): CalendarEvent = CalendarEvent(
        id = obj.optLong("id", 0L),
        title = obj.getString("title").ifBlank { "Event" },
        description = if (obj.has("description") && !obj.isNull("description")) obj.getString("description") else null,
        startDate = LocalDate.parse(obj.getString("startDate")),
        startTime = LocalTime.parse(obj.getString("startTime")),
        endDate = LocalDate.parse(obj.getString("endDate")),
        endTime = LocalTime.parse(obj.getString("endTime")),
        optionalLink = if (obj.has("optionalLink") && !obj.isNull("optionalLink")) obj.getString("optionalLink") else null,
        category = CalendarEventCategory.entries.find { it.name == obj.optString("category") } ?: CalendarEventCategory.PERSONAL,
        color = CalendarEventColor.entries.find { it.name == obj.optString("color") } ?: CalendarEventColor.PERIWINKLE,
        reminderEnabled = obj.optBoolean("reminderEnabled", false),
        reminderMinutesBefore = obj.optInt("reminderMinutesBefore", CalendarEvent.DEFAULT_REMINDER_MINUTES_BEFORE),
        reminderSchedulingMode = ReminderSchedulingMode.entries.find { it.name == obj.optString("reminderSchedulingMode") }
            ?: ReminderSchedulingMode.FLEXIBLE_WORKMANAGER,
        createdAt = obj.optLong("createdAt", clock.millis()),
        updatedAt = obj.optLong("updatedAt", clock.millis()),
    )

    private fun encodeActivitySession(s: ActivitySession): JSONObject = JSONObject().apply {
        put("id", s.id)
        put("activityType", s.activityType.name)
        put("status", s.status.name)
        put("localDate", s.localDate.toString())
        put("startedAtMillis", s.startedAtMillis)
        s.endedAtMillis?.let { put("endedAtMillis", it) }
        put("activeDurationMillis", s.activeDurationMillis)
        put("distanceKm", s.distanceKm)
        s.stepsCount?.let { put("stepsCount", it) }
        put("stepsAvailable", s.stepsAvailable)
        s.estimatedCaloriesKcal?.let { put("estimatedCaloriesKcal", it) }
        put("routeTrackingEnabled", s.routeTrackingEnabled)
        s.averageAccuracyMeters?.let { put("averageAccuracyMeters", it.toDouble()) }
        put("accuracyNote", s.accuracyNote)
        s.notes?.let { put("notes", it) }
        put("createdAtMillis", s.createdAtMillis)
        put("updatedAtMillis", s.updatedAtMillis)
    }

    private fun decodeActivitySession(obj: JSONObject): ActivitySession = ActivitySession(
        id = obj.getLong("id"),
        activityType = ActivityType.valueOf(obj.getString("activityType")),
        status = ActivitySessionStatus.valueOf(obj.optString("status", ActivitySessionStatus.COMPLETED.name)),
        localDate = LocalDate.parse(obj.getString("localDate")),
        startedAtMillis = obj.getLong("startedAtMillis").also {
            require(it > 0L) { "Activity session timestamp invalid." }
        },
        endedAtMillis = if (obj.has("endedAtMillis") && !obj.isNull("endedAtMillis")) obj.getLong("endedAtMillis") else null,
        activeDurationMillis = obj.optLong("activeDurationMillis", 0L).coerceAtLeast(0L),
        distanceKm = obj.optDouble("distanceKm", 0.0).coerceAtLeast(0.0),
        stepsCount = if (obj.has("stepsCount") && !obj.isNull("stepsCount")) obj.getInt("stepsCount") else null,
        stepsAvailable = obj.optBoolean("stepsAvailable", false),
        estimatedCaloriesKcal = if (obj.has("estimatedCaloriesKcal") && !obj.isNull("estimatedCaloriesKcal")) {
            obj.getInt("estimatedCaloriesKcal")
        } else {
            null
        },
        routeTrackingEnabled = obj.optBoolean("routeTrackingEnabled", false),
        averageAccuracyMeters = if (obj.has("averageAccuracyMeters") && !obj.isNull("averageAccuracyMeters")) {
            obj.getDouble("averageAccuracyMeters").toFloat()
        } else {
            null
        },
        accuracyNote = obj.optString("accuracyNote", ""),
        notes = if (obj.has("notes") && !obj.isNull("notes")) obj.getString("notes") else null,
        createdAtMillis = obj.optLong("createdAtMillis", clock.millis()),
        updatedAtMillis = obj.optLong("updatedAtMillis", clock.millis()),
    )

    private fun encodeRoutePoint(p: ActivityRoutePoint): JSONObject = JSONObject().apply {
        put("id", p.id)
        put("sessionId", p.sessionId)
        put("latitude", p.latitude)
        put("longitude", p.longitude)
        put("accuracyMeters", p.accuracyMeters.toDouble())
        put("timestampMillis", p.timestampMillis)
        put("precision", p.precision.name)
        p.speedMps?.let { put("speedMps", it.toDouble()) }
        put("sequenceIndex", p.sequenceIndex)
    }

    private fun decodeRoutePoint(obj: JSONObject): ActivityRoutePoint {
        val lat = obj.getDouble("latitude")
        val lon = obj.getDouble("longitude")
        requireValidCoordinate(lat, lon)
        val acc = obj.getDouble("accuracyMeters").toFloat()
        require(!acc.isNaN() && acc > 0f) { "Route point accuracy invalid." }
        return ActivityRoutePoint(
            id = obj.optLong("id", 0L),
            sessionId = obj.getLong("sessionId"),
            latitude = lat,
            longitude = lon,
            accuracyMeters = acc,
            timestampMillis = obj.getLong("timestampMillis"),
            precision = LocationPrecision.valueOf(obj.optString("precision", LocationPrecision.PRECISE.name)),
            speedMps = if (obj.has("speedMps") && !obj.isNull("speedMps")) obj.getDouble("speedMps").toFloat() else null,
            sequenceIndex = obj.getInt("sequenceIndex"),
        )
    }

    private fun encodeDailySteps(d: DailyStepAggregate): JSONObject = JSONObject().apply {
        put("localDate", d.localDate.toString())
        put("totalSteps", d.totalSteps)
        put("walkingDurationMillis", d.walkingDurationMillis)
        put("runningDurationMillis", d.runningDurationMillis)
        put("lastUpdatedAtMillis", d.lastUpdatedAtMillis)
        put("sourceNote", d.sourceNote)
    }

    private fun decodeDailySteps(obj: JSONObject): DailyStepAggregate = DailyStepAggregate(
        localDate = LocalDate.parse(obj.getString("localDate")),
        totalSteps = obj.optInt("totalSteps", 0).coerceAtLeast(0),
        walkingDurationMillis = obj.optLong("walkingDurationMillis", 0L).coerceAtLeast(0L),
        runningDurationMillis = obj.optLong("runningDurationMillis", 0L).coerceAtLeast(0L),
        lastUpdatedAtMillis = obj.optLong("lastUpdatedAtMillis", 0L),
        sourceNote = obj.optString("sourceNote", "Hardware step counter"),
    )

    private fun encodeHabit(h: Habit): JSONObject = JSONObject().apply {
        put("id", h.id)
        put("title", h.title)
        put("category", h.category.name)
        put("frequency", h.frequency.name)
        put("targetWeekdays", JSONArray(h.targetWeekdays.map { it.name }))
        put("targetPerWeek", h.targetPerWeek)
        put("colorKey", h.colorKey.name)
        put("isArchived", h.isArchived)
        put("createdAt", h.createdAt)
        put("updatedAt", h.updatedAt)
    }

    private fun decodeHabit(obj: JSONObject): Habit {
        val weekdays = mutableSetOf<DayOfWeek>()
        obj.optJSONArray("targetWeekdays")?.let { arr ->
            for (i in 0 until arr.length()) {
                DayOfWeek.entries.find { it.name == arr.optString(i) }?.let(weekdays::add)
            }
        }
        return Habit(
            id = obj.optLong("id", 0L),
            title = obj.getString("title").ifBlank { "Habit" },
            category = HabitCategory.entries.find { it.name == obj.optString("category") } ?: HabitCategory.CUSTOM,
            frequency = HabitFrequency.entries.find { it.name == obj.optString("frequency") } ?: HabitFrequency.DAILY,
            targetWeekdays = weekdays.ifEmpty { DayOfWeek.entries.toSet() },
            targetPerWeek = obj.optInt("targetPerWeek", 7).coerceIn(1, 7),
            colorKey = CalendarEventColor.entries.find { it.name == obj.optString("colorKey") } ?: CalendarEventColor.TEAL,
            isArchived = obj.optBoolean("isArchived", false),
            createdAt = obj.optLong("createdAt", clock.millis()),
            updatedAt = obj.optLong("updatedAt", clock.millis()),
        )
    }

    private fun encodeHabitCompletion(c: HabitCompletion): JSONObject = JSONObject().apply {
        put("id", c.id)
        put("habitId", c.habitId)
        put("localDate", c.localDate.toString())
        put("completedAtMillis", c.completedAtMillis)
    }

    private fun decodeHabitCompletion(obj: JSONObject): HabitCompletion = HabitCompletion(
        id = obj.optLong("id", 0L),
        habitId = obj.getLong("habitId"),
        localDate = LocalDate.parse(obj.getString("localDate")),
        completedAtMillis = obj.optLong("completedAtMillis", clock.millis()),
    )

    private fun encodeFocusSession(s: FocusSession): JSONObject = JSONObject().apply {
        put("id", s.id)
        put("label", s.label)
        put("targetDurationMinutes", s.targetDurationMinutes)
        put("actualDurationMillis", s.actualDurationMillis)
        s.linkedEventId?.let { put("linkedEventId", it) }
        put("startedAtMillis", s.startedAtMillis)
        s.endedAtMillis?.let { put("endedAtMillis", it) }
        put("localDate", s.localDate.toString())
        put("status", s.status.name)
    }

    private fun decodeFocusSession(obj: JSONObject): FocusSession = FocusSession(
        id = obj.optLong("id", 0L),
        label = obj.optString("label", "Focus session"),
        targetDurationMinutes = obj.optInt("targetDurationMinutes", 25).coerceIn(1, 240),
        actualDurationMillis = obj.optLong("actualDurationMillis", 0L).coerceAtLeast(0L),
        linkedEventId = if (obj.has("linkedEventId") && !obj.isNull("linkedEventId")) obj.getLong("linkedEventId") else null,
        startedAtMillis = obj.optLong("startedAtMillis", clock.millis()),
        endedAtMillis = if (obj.has("endedAtMillis") && !obj.isNull("endedAtMillis")) obj.getLong("endedAtMillis") else null,
        localDate = LocalDate.parse(obj.getString("localDate")),
        status = FocusSessionStatus.entries.find { it.name == obj.optString("status") } ?: FocusSessionStatus.COMPLETED,
    )

    companion object {
        const val FORMAT_ID = "pa_app_backup"
        const val SUPPORTED_SCHEMA_VERSION = 1
        private const val MAX_BACKUP_BYTES = 20 * 1024 * 1024
    }
}
