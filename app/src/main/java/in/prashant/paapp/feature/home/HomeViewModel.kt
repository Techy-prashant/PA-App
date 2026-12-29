package `in`.prashant.paapp.feature.home

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import `in`.prashant.paapp.core.data.FoundationShellRepository
import `in`.prashant.paapp.core.data.model.ActivitySession
import `in`.prashant.paapp.core.data.model.ActivitySessionStatus
import `in`.prashant.paapp.core.data.model.CalendarEvent
import `in`.prashant.paapp.core.data.model.DailyGoalType
import `in`.prashant.paapp.core.data.model.DailyStepAggregate
import `in`.prashant.paapp.core.data.model.FitnessMetricsCalculator
import `in`.prashant.paapp.core.data.model.FocusAlarm
import `in`.prashant.paapp.core.data.model.FocusAlarmScheduleCalculator
import `in`.prashant.paapp.core.data.model.LiveLocationState
import `in`.prashant.paapp.core.data.model.MeasurementSystem
import `in`.prashant.paapp.core.data.model.OccurrenceStatus
import `in`.prashant.paapp.core.data.model.PersonalGoal
import `in`.prashant.paapp.core.data.model.ProfileAvatar
import `in`.prashant.paapp.core.data.model.RecurrenceEngine
import `in`.prashant.paapp.core.data.model.Reminder
import `in`.prashant.paapp.core.data.model.ReminderScheduleCalculator
import `in`.prashant.paapp.core.data.model.ScheduledTaskItem
import `in`.prashant.paapp.core.data.model.TodayTravelSnapshot
import `in`.prashant.paapp.core.data.model.TravelSegment
import `in`.prashant.paapp.core.data.model.UserProfile
import `in`.prashant.paapp.core.data.profile.PersonalisationDefaults
import `in`.prashant.paapp.core.data.profile.ProfilePhotoStorage
import `in`.prashant.paapp.core.data.profile.UserProfileRepository
import `in`.prashant.paapp.core.data.repository.ActivityRepository
import `in`.prashant.paapp.core.data.repository.CalendarEventRepository
import `in`.prashant.paapp.core.data.repository.DailyStepRepository
import `in`.prashant.paapp.core.data.repository.FocusAlarmRepository
import `in`.prashant.paapp.core.data.repository.ReminderRepository
import `in`.prashant.paapp.core.data.repository.TaskRepository
import `in`.prashant.paapp.core.location.LiveLocationRepository
import `in`.prashant.paapp.core.location.NoOpLiveLocationRepository
import `in`.prashant.paapp.core.permissions.PermissionStatusHelper
import `in`.prashant.paapp.core.scheduling.NoOpReminderAlarmScheduler
import `in`.prashant.paapp.core.scheduling.ReminderAlarmScheduler
import `in`.prashant.paapp.feature.planner.FocusAlarmUiItem
import `in`.prashant.paapp.feature.planner.ReminderUiItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

data class HomeUiState(
    val greeting: String,
    val dateLabel: String,
    val routineHint: String,
    val avatar: ProfileAvatar = ProfileAvatar.SUNNY_PIP,
    val profilePhotoPath: String? = null,
    val userProfile: UserProfile = UserProfile(),
    val referenceDate: LocalDate,
    val referenceTime: LocalTime,
    val todayProgressLabel: String,
    val todayProgressFraction: Float,
    val totalTodayCount: Int = 0,
    val completedTodayCount: Int = 0,
    val overdueCount: Int = 0,
    val dailyGoalType: DailyGoalType = DailyGoalType.STEPS,
    val dailyStepGoal: Int = UserProfile.DEFAULT_STEP_GOAL,
    val dailyDistanceGoalKm: Float = UserProfile.DEFAULT_DISTANCE_GOAL_KM,
    val measurementSystem: MeasurementSystem = MeasurementSystem.METRIC,
    val personalGoals: Set<PersonalGoal> = emptySet(),
    val travelSnapshot: TodayTravelSnapshot = TodayTravelSnapshot(),
    val liveLocationState: LiveLocationState = LiveLocationState(),
    val nextUpcomingTask: ScheduledTaskItem? = null,
    val upcomingTasks: List<ScheduledTaskItem> = emptyList(),
    val remainingUpcomingCount: Int = 0,
    val nextUpcomingReminder: ReminderUiItem? = null,
    val nextUpcomingAlarm: FocusAlarmUiItem? = null,
    val nextUpcomingEvent: CalendarEvent? = null,
    val ringingAlarm: FocusAlarm? = null,
    val activeActivitySession: ActivitySession? = null,
    val autoEstimatedDistanceKm: Double = 0.0,
    val autoStepsAvailable: Boolean = false,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
) {
    val allTodayTasksDone: Boolean
        get() = totalTodayCount > 0 && completedTodayCount == totalTodayCount
}

class HomeViewModel(
    private val taskRepository: TaskRepository,
    private val userProfileRepository: UserProfileRepository,
    shellRepository: FoundationShellRepository,
    private val liveLocationRepository: LiveLocationRepository = NoOpLiveLocationRepository(),
    private val clock: Clock = Clock.systemDefaultZone(),
    private val reminderRepository: ReminderRepository? = null,
    private val focusAlarmRepository: FocusAlarmRepository? = null,
    private val scheduler: ReminderAlarmScheduler = NoOpReminderAlarmScheduler,
    private val activityRepository: ActivityRepository? = null,
    private val dailyStepRepository: DailyStepRepository? = null,
    private val calendarEventRepository: CalendarEventRepository? = null,
) : ViewModel() {

    private val today: LocalDate = LocalDate.now(clock)
    private val baseSnapshot = shellRepository.getHomeOverview(today)
    private val headerDateFormatter = DateTimeFormatter.ofPattern("EEEE · MMM d", Locale.getDefault())

    private val activityPermissionState = MutableStateFlow(false)

    private val activityDataFlow = combine(
        activityRepository?.observeAllSessions() ?: flowOf(emptyList()),
        activityRepository?.observeAllRoutePoints() ?: flowOf(emptyList()),
        dailyStepRepository?.observeAggregateForDate(today) ?: flowOf(null),
        calendarEventRepository?.observeAllEvents() ?: flowOf(emptyList()),
    ) { sessions, points, stepAgg, calEvents -> HomeActivityExtras(sessions, points, stepAgg, calEvents) }

    private val coreDataFlow = combine(
        taskRepository.observeAllTasks(),
        taskRepository.observeAllOccurrences(),
        reminderRepository?.observeAllReminders() ?: flowOf(emptyList()),
        focusAlarmRepository?.observeAllAlarms() ?: flowOf(emptyList()),
        activityDataFlow,
    ) { allTasks, allOccurrences, allReminders, allAlarms, extras ->
        HomeScheduleData(
            tasks = allTasks,
            occurrences = allOccurrences,
            reminders = allReminders,
            alarms = allAlarms,
            activitySessions = extras.sessions,
            activityRoutePoints = extras.points,
            todayStepAggregate = extras.stepAggregate,
            calendarEvents = extras.calendarEvents,
        )
    }

    val uiState: StateFlow<HomeUiState> = combine(
        coreDataFlow,
        userProfileRepository.userProfile,
        liveLocationRepository.locationState,
        activityPermissionState,
    ) { scheduleData, profile, liveLocation, hasActivityPerm ->
        val allTasks = scheduleData.tasks
        val allOccurrences = scheduleData.occurrences
        val allReminders = scheduleData.reminders
        val allAlarms = scheduleData.alarms

        val currentDate = LocalDate.now(clock)
        val currentTime = LocalTime.now(clock)
        val nowZoned = ZonedDateTime.now(clock)
        val nowMillis = clock.millis()
        val exactAllowed = scheduler.canScheduleExactAlarms()
        val taskTitlesById = allTasks.associate { it.id to it.title }

        val expanded = RecurrenceEngine.buildPlannerItems(
            tasks = allTasks,
            occurrences = allOccurrences,
            referenceDate = currentDate,
            pastDaysWindow = 7L,
            futureDaysWindow = 14L,
        )

        val todayItems = expanded.filter { it.effectiveDate == currentDate && !it.isSkipped }
        val totalToday = todayItems.size
        val completedToday = todayItems.count { it.isCompleted }
        val fraction = if (totalToday == 0) 0f else completedToday.toFloat() / totalToday.toFloat()
        val progressLabel = when {
            totalToday == 0 -> "No tasks today"
            completedToday == totalToday -> "$completedToday/$totalToday done"
            else -> "$completedToday of $totalToday done"
        }

        val allUpcoming = expanded.filter { it.isActivePending }
        val overdueCount = allUpcoming.count {
            RecurrenceEngine.isItemOverdue(it, currentDate, currentTime)
        }
        val nextTask = allUpcoming.firstOrNull()
        val previewTasks = allUpcoming.take(4)
        val remainingAfterNext = (allUpcoming.size - if (nextTask != null) 1 else 0).coerceAtLeast(0)

        val nextReminder = allReminders
            .filter { !it.isCompleted }
            .firstOrNull()
            ?.let { rem ->
                ReminderUiItem(
                    reminder = rem,
                    linkedTaskTitle = rem.linkedTaskId?.let { id -> taskTitlesById[id] },
                    precision = ReminderScheduleCalculator.resolvePrecision(
                        reminder = rem,
                        exactAlarmsAllowed = exactAllowed,
                        nowMillis = nowMillis,
                        zoneId = clock.zone,
                    ),
                    isPastDue = ReminderScheduleCalculator.isPastDue(rem, nowMillis, clock.zone),
                )
            }

        val ringingAlarm = allAlarms.firstOrNull { it.isRinging }
        val nextAlarm = allAlarms
            .filter { it.isEnabled && !it.isRinging }
            .mapNotNull { alarm ->
                val nextTrigger = FocusAlarmScheduleCalculator.nextTriggerDateTime(alarm, nowZoned)
                nextTrigger?.let { alarm to it }
            }
            .minByOrNull { it.second }
            ?.let { (alarm, _) ->
                FocusAlarmUiItem(
                    alarm = alarm,
                    nextOccurrenceLabel = FocusAlarmScheduleCalculator.formatNextOccurrence(alarm, nowZoned),
                    exactAlarmsAllowed = exactAllowed,
                )
            }

        val todaySessions = scheduleData.activitySessions.filter { it.localDate == currentDate }
        val activeActivity = scheduleData.activitySessions.firstOrNull {
            it.status == ActivitySessionStatus.ACTIVE || it.status == ActivitySessionStatus.PAUSED
        }
        val pointsBySession = scheduleData.activityRoutePoints.groupBy { it.sessionId }
        val todaySegments = todaySessions.mapNotNull { session ->
            val pts = pointsBySession[session.id].orEmpty()
            if (pts.size >= 2) {
                TravelSegment(
                    id = "session_${session.id}",
                    mode = session.activityType.travelMode,
                    points = pts.map { it.toGeoPoint() },
                    distanceKm = session.distanceKm,
                )
            } else {
                null
            }
        }
        val recordedSteps = todaySessions.mapNotNull { it.stepsCount }
        val autoStepCount = scheduleData.todayStepAggregate?.totalSteps
        val todayStepsTotal = when {
            autoStepCount != null && autoStepCount > 0 -> autoStepCount
            recordedSteps.isNotEmpty() -> recordedSteps.sum()
            hasActivityPerm && scheduleData.todayStepAggregate != null -> scheduleData.todayStepAggregate.totalSteps
            else -> null
        }
        val strideMeters = FitnessMetricsCalculator.resolveStrideLengthMeters(
            customStrideLengthMeters = profile.strideLengthMeters,
            heightCm = profile.heightCm,
        )
        val estimatedStepDistKm = todayStepsTotal?.let { FitnessMetricsCalculator.estimateDistanceKm(it, strideMeters) } ?: 0.0
        val todayDistanceTotalKm = todaySessions.sumOf { it.distanceKm }

        val nextEvent = scheduleData.calendarEvents
            .filter {
                it.endDate.isAfter(currentDate) ||
                    (it.endDate == currentDate && it.endTime.isAfter(currentTime))
            }
            .minByOrNull { it.startDateTime }

        val travelSnapshot = TodayTravelSnapshot(
            localAnchor = liveLocation.currentLocation?.point,
            localAreaName = null,
            hasLocationPermission = liveLocation.permissionState.isGranted,
            hasActivityPermission = hasActivityPerm,
            segments = todaySegments,
            todaySteps = todayStepsTotal,
            todayDistanceKm = todayDistanceTotalKm,
        )

        HomeUiState(
            greeting = PersonalisationDefaults.buildPersonalGreeting(
                profile = profile,
                currentTime = currentTime,
                sessionSalt = currentDate.toEpochDay().toInt(),
            ),
            dateLabel = currentDate.format(headerDateFormatter).uppercase(Locale.getDefault()),
            routineHint = PersonalisationDefaults.buildRoutineHint(profile, currentTime),
            avatar = profile.avatar,
            profilePhotoPath = profile.profilePhotoPath,
            userProfile = profile,
            referenceDate = currentDate,
            referenceTime = currentTime,
            todayProgressLabel = progressLabel,
            todayProgressFraction = fraction,
            totalTodayCount = totalToday,
            completedTodayCount = completedToday,
            overdueCount = overdueCount,
            dailyGoalType = profile.dailyGoalType,
            dailyStepGoal = profile.dailyStepGoal,
            dailyDistanceGoalKm = profile.dailyDistanceGoalKm,
            measurementSystem = MeasurementSystem.METRIC,
            personalGoals = profile.personalGoals,
            travelSnapshot = travelSnapshot,
            liveLocationState = liveLocation,
            nextUpcomingTask = nextTask,
            upcomingTasks = previewTasks,
            remainingUpcomingCount = remainingAfterNext,
            nextUpcomingReminder = nextReminder,
            nextUpcomingAlarm = nextAlarm,
            nextUpcomingEvent = nextEvent,
            ringingAlarm = ringingAlarm,
            activeActivitySession = activeActivity,
            autoEstimatedDistanceKm = estimatedStepDistKm,
            autoStepsAvailable = todayStepsTotal != null,
            isLoading = false,
            errorMessage = null,
        )
    }.catch { error ->
        emit(
            HomeUiState(
                greeting = baseSnapshot.greeting,
                dateLabel = baseSnapshot.dateLabel.uppercase(Locale.getDefault()),
                routineHint = "",
                referenceDate = today,
                referenceTime = LocalTime.now(clock),
                todayProgressLabel = "No tasks today",
                todayProgressFraction = 0f,
                isLoading = false,
                errorMessage = error.message ?: "Unable to load today's tasks.",
            ),
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState(
            greeting = baseSnapshot.greeting,
            dateLabel = baseSnapshot.dateLabel.uppercase(Locale.getDefault()),
            routineHint = "",
            referenceDate = today,
            referenceTime = LocalTime.now(clock),
            todayProgressLabel = "No tasks today",
            todayProgressFraction = 0f,
            isLoading = true,
        ),
    )

    fun refreshLocalContext(context: Context) {
        val snapshot = PermissionStatusHelper.snapshot(context)
        activityPermissionState.value = snapshot.activityRecognitionGranted
        liveLocationRepository.refreshNow()
    }

    fun startLocationUpdates() {
        liveLocationRepository.startForegroundUpdates()
    }

    fun stopLocationUpdates() {
        liveLocationRepository.stopForegroundUpdates()
    }

    fun setMapAutoFollow(enabled: Boolean) {
        liveLocationRepository.setAutoFollow(enabled)
    }

    fun recalibrateHomeReference() {
        liveLocationRepository.recalibrateReferenceToCurrent()
    }

    fun resetHomeReference() {
        liveLocationRepository.resetReferenceLocation()
    }

    fun toggleItemCompletion(item: ScheduledTaskItem) {
        viewModelScope.launch {
            runCatching {
                val target = if (item.isCompleted) OccurrenceStatus.PENDING else OccurrenceStatus.COMPLETED
                taskRepository.setOccurrenceStatus(
                    seriesId = item.seriesId,
                    originalDate = item.originalDate,
                    status = target,
                )
            }
        }
    }

    fun toggleReminderCompleted(reminder: Reminder) {
        val repo = reminderRepository ?: return
        viewModelScope.launch {
            runCatching {
                repo.setReminderCompleted(reminder.id, !reminder.isCompleted)
            }
        }
    }

    fun snoozeAlarm(alarmId: Long) {
        val repo = focusAlarmRepository ?: return
        viewModelScope.launch {
            runCatching { repo.snoozeAlarm(alarmId) }
        }
    }

    fun dismissAlarm(alarmId: Long) {
        val repo = focusAlarmRepository ?: return
        viewModelScope.launch {
            runCatching { repo.dismissAlarm(alarmId) }
        }
    }

    fun updateProfile(profile: UserProfile) {
        viewModelScope.launch {
            userProfileRepository.saveProfile(profile)
        }
    }

    fun deleteProfileData() {
        val oldPhoto = uiState.value.profilePhotoPath
        liveLocationRepository.resetReferenceLocation()
        viewModelScope.launch {
            ProfilePhotoStorage.deletePhoto(oldPhoto)
            userProfileRepository.clearProfileData(keepOnboardingCompleted = true)
        }
    }

    private data class HomeActivityExtras(
        val sessions: List<ActivitySession>,
        val points: List<`in`.prashant.paapp.core.data.model.ActivityRoutePoint>,
        val stepAggregate: DailyStepAggregate?,
        val calendarEvents: List<CalendarEvent>,
    )

    private data class HomeScheduleData(
        val tasks: List<`in`.prashant.paapp.core.data.model.Task>,
        val occurrences: List<`in`.prashant.paapp.core.data.model.TaskOccurrence>,
        val reminders: List<Reminder>,
        val alarms: List<FocusAlarm>,
        val activitySessions: List<ActivitySession> = emptyList(),
        val activityRoutePoints: List<`in`.prashant.paapp.core.data.model.ActivityRoutePoint> = emptyList(),
        val todayStepAggregate: DailyStepAggregate? = null,
        val calendarEvents: List<CalendarEvent> = emptyList(),
    )

    companion object {
        fun provideFactory(
            taskRepository: TaskRepository,
            userProfileRepository: UserProfileRepository,
            shellRepository: FoundationShellRepository,
            liveLocationRepository: LiveLocationRepository,
            reminderRepository: ReminderRepository,
            focusAlarmRepository: FocusAlarmRepository,
            scheduler: ReminderAlarmScheduler,
            activityRepository: ActivityRepository? = null,
            dailyStepRepository: DailyStepRepository? = null,
            calendarEventRepository: CalendarEventRepository? = null,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return HomeViewModel(
                    taskRepository = taskRepository,
                    userProfileRepository = userProfileRepository,
                    shellRepository = shellRepository,
                    liveLocationRepository = liveLocationRepository,
                    reminderRepository = reminderRepository,
                    focusAlarmRepository = focusAlarmRepository,
                    scheduler = scheduler,
                    activityRepository = activityRepository,
                    dailyStepRepository = dailyStepRepository,
                    calendarEventRepository = calendarEventRepository,
                ) as T
            }
        }
    }
}
