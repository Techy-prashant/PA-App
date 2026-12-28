package `in`.prashant.paapp.feature.activity

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import `in`.prashant.paapp.core.activity.ActivitySessionController
import `in`.prashant.paapp.core.activity.LiveActivityTrackingState
import `in`.prashant.paapp.core.data.ActivityRecordItem
import `in`.prashant.paapp.core.data.DayChipItem
import `in`.prashant.paapp.core.data.FoundationShellRepository
import `in`.prashant.paapp.core.data.model.ActivityHistoryPeriod
import `in`.prashant.paapp.core.data.model.ActivityMetricsCalculator
import `in`.prashant.paapp.core.data.model.ActivitySession
import `in`.prashant.paapp.core.data.model.ActivitySessionStatus
import `in`.prashant.paapp.core.data.model.ActivitySessionWithRoute
import `in`.prashant.paapp.core.data.model.ActivitySummaryStats
import `in`.prashant.paapp.core.data.model.ActivityType
import `in`.prashant.paapp.core.data.model.DailyGoalType
import `in`.prashant.paapp.core.data.model.MeasurementSystem
import `in`.prashant.paapp.core.data.model.UserProfile
import `in`.prashant.paapp.core.data.profile.UserProfileRepository
import `in`.prashant.paapp.core.data.repository.ActivityRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale

data class ActivityUiState(
    val weekDays: List<DayChipItem>,
    val selectedHistoryDate: LocalDate,
    val selectedPeriod: ActivityHistoryPeriod = ActivityHistoryPeriod.DAILY,
    val periodTitle: String = "",
    val sessions: List<ActivitySession> = emptyList(),
    val records: List<ActivityRecordItem> = emptyList(),
    val periodSummary: ActivitySummaryStats = ActivitySummaryStats(
        sessionCount = 0,
        totalActiveDurationMillis = 0L,
        totalDistanceKm = 0.0,
        totalSteps = null,
        totalEstimatedCaloriesKcal = null,
        activeDaysCount = 0,
        currentStreakDays = 0,
    ),
    val selectedSessionDetail: ActivitySessionWithRoute? = null,
    val pendingDeleteSessionId: Long? = null,
    val trackingState: LiveActivityTrackingState = LiveActivityTrackingState(),
    val selectedStartType: ActivityType = ActivityType.WALKING,
    val wantRouteTracking: Boolean = false,
    val dailyGoalType: DailyGoalType = DailyGoalType.STEPS,
    val dailyStepGoal: Int = UserProfile.DEFAULT_STEP_GOAL,
    val dailyDistanceGoalKm: Float = UserProfile.DEFAULT_DISTANCE_GOAL_KM,
    val measurementSystem: MeasurementSystem = MeasurementSystem.METRIC,
    val activityPreferences: Set<`in`.prashant.paapp.core.data.model.ActivityPreference> = emptySet(),
    val routeTrackingEnabled: Boolean = false,
    val todaySteps: Int? = null,
    val todayDistanceKm: Double = 0.0,
    val stepsDisplay: String = "—",
    val distanceDisplay: String = "0.0 km",
    val isHistoryLoading: Boolean = true,
)

class ActivityViewModel(
    private val shellRepository: FoundationShellRepository,
    userProfileRepository: UserProfileRepository,
    private val activityRepository: ActivityRepository? = null,
    private val sessionController: ActivitySessionController? = null,
    private val clock: Clock = Clock.systemDefaultZone(),
) : ViewModel() {

    private val today: LocalDate = LocalDate.now(clock)
    private val selectedHistoryDateFlow = MutableStateFlow(today)
    private val selectedPeriodFlow = MutableStateFlow(ActivityHistoryPeriod.DAILY)
    private val selectedStartTypeFlow = MutableStateFlow(ActivityType.WALKING)
    private val wantRouteOverrideFlow = MutableStateFlow<Boolean?>(null)
    private val selectedDetailFlow = MutableStateFlow<ActivitySessionWithRoute?>(null)
    private val pendingDeleteFlow = MutableStateFlow<Long?>(null)

    private val dayFormatter = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault())
    private val shortRangeFormatter = DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())
    private val monthFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())

    private val selectionFlow = combine(
        selectedHistoryDateFlow,
        selectedPeriodFlow,
        selectedStartTypeFlow,
        wantRouteOverrideFlow,
        selectedDetailFlow,
    ) { date, period, startType, wantRoute, detail ->
        ActivityUiSelection(date, period, startType, wantRoute, detail)
    }

    val uiState: StateFlow<ActivityUiState> = combine(
        selectionFlow,
        pendingDeleteFlow,
        userProfileRepository.userProfile,
        activityRepository?.observeAllSessions() ?: flowOf(emptyList()),
        sessionController?.trackingState ?: flowOf(LiveActivityTrackingState()),
    ) { sel, pendingDeleteId, profile, allSessions, tracking ->
        val currentToday = LocalDate.now(clock)
        val weekDays = buildWeekStrip(referenceToday = currentToday, anchorDate = sel.date)
        val completedSessions = allSessions.filter { it.status == ActivitySessionStatus.COMPLETED }

        val periodSessions = when (sel.period) {
            ActivityHistoryPeriod.DAILY -> completedSessions.filter { it.localDate == sel.date }
            ActivityHistoryPeriod.WEEKLY -> {
                val (start, end) = ActivityMetricsCalculator.weekBounds(sel.date)
                completedSessions.filter { !it.localDate.isBefore(start) && !it.localDate.isAfter(end) }
            }
            ActivityHistoryPeriod.MONTHLY -> {
                val (start, end) = ActivityMetricsCalculator.monthBounds(sel.date)
                completedSessions.filter { !it.localDate.isBefore(start) && !it.localDate.isAfter(end) }
            }
        }

        val periodTitle = when (sel.period) {
            ActivityHistoryPeriod.DAILY -> {
                if (sel.date == currentToday) "Today · ${sel.date.format(shortRangeFormatter)}" else sel.date.format(dayFormatter)
            }
            ActivityHistoryPeriod.WEEKLY -> {
                val (start, end) = ActivityMetricsCalculator.weekBounds(sel.date)
                "${start.format(shortRangeFormatter)} – ${end.format(shortRangeFormatter)}"
            }
            ActivityHistoryPeriod.MONTHLY -> sel.date.format(monthFormatter)
        }

        val summary = ActivityMetricsCalculator.summarizePeriod(
            sessions = periodSessions,
            allCompletedSessions = completedSessions,
            referenceDate = currentToday,
        )

        val todayAll = allSessions.filter { it.localDate == currentToday }
        val todayStepValues = todayAll.mapNotNull { it.stepsCount }
        val todaySteps = if (todayStepValues.isEmpty()) null else todayStepValues.sum()
        val todayDistanceKm = todayAll.sumOf { it.distanceKm }

        val wantRoute = sel.wantRouteOverride ?: (tracking.locationPermissionGranted && tracking.locationServicesEnabled)

        val recordItems = periodSessions.map { s ->
            ActivityRecordItem(
                id = s.id.toString(),
                title = s.activityType.label,
                summary = "%.2f km".format(s.distanceKm),
                durationLabel = ActivityMetricsCalculator.formatDuration(s.activeDurationMillis),
            )
        }

        ActivityUiState(
            weekDays = weekDays,
            selectedHistoryDate = sel.date,
            selectedPeriod = sel.period,
            periodTitle = periodTitle,
            sessions = periodSessions,
            records = recordItems,
            periodSummary = summary,
            selectedSessionDetail = sel.detail,
            pendingDeleteSessionId = pendingDeleteId,
            trackingState = tracking,
            selectedStartType = sel.startType,
            wantRouteTracking = wantRoute,
            dailyGoalType = profile.dailyGoalType,
            dailyStepGoal = profile.dailyStepGoal,
            dailyDistanceGoalKm = profile.dailyDistanceGoalKm,
            measurementSystem = MeasurementSystem.METRIC,
            activityPreferences = profile.activityPreferences,
            routeTrackingEnabled = profile.routeTrackingEnabled,
            todaySteps = todaySteps,
            todayDistanceKm = todayDistanceKm,
            stepsDisplay = todaySteps?.let { "%,d".format(it) } ?: "—",
            distanceDisplay = "%.2f km".format(todayDistanceKm),
            isHistoryLoading = false,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ActivityUiState(
            weekDays = shellRepository.buildWeekStrip(today),
            selectedHistoryDate = today,
            records = emptyList(),
            isHistoryLoading = true,
        ),
    )

    fun refreshTrackingCapabilities() {
        sessionController?.refreshCapabilities()
    }

    fun selectHistoryDate(date: LocalDate) {
        selectedHistoryDateFlow.value = date
    }

    fun selectPeriod(period: ActivityHistoryPeriod) {
        selectedPeriodFlow.value = period
    }

    fun previousPeriod() {
        val current = selectedHistoryDateFlow.value
        selectedHistoryDateFlow.value = when (selectedPeriodFlow.value) {
            ActivityHistoryPeriod.DAILY -> current.minusWeeks(1L)
            ActivityHistoryPeriod.WEEKLY -> current.minusWeeks(1L)
            ActivityHistoryPeriod.MONTHLY -> current.minusMonths(1L)
        }
    }

    fun nextPeriod() {
        val current = selectedHistoryDateFlow.value
        selectedHistoryDateFlow.value = when (selectedPeriodFlow.value) {
            ActivityHistoryPeriod.DAILY -> current.plusWeeks(1L)
            ActivityHistoryPeriod.WEEKLY -> current.plusWeeks(1L)
            ActivityHistoryPeriod.MONTHLY -> current.plusMonths(1L)
        }
    }

    fun selectActivityType(type: ActivityType) {
        selectedStartTypeFlow.value = type
    }

    fun setWantRouteTracking(enabled: Boolean) {
        wantRouteOverrideFlow.value = enabled
    }

    fun startSession() {
        val controller = sessionController ?: return
        viewModelScope.launch {
            controller.startSession(
                activityType = selectedStartTypeFlow.value,
                wantRouteTracking = uiState.value.wantRouteTracking,
            )
        }
    }

    fun pauseSession() {
        val controller = sessionController ?: return
        viewModelScope.launch {
            controller.pauseSession()
        }
    }

    fun resumeSession() {
        val controller = sessionController ?: return
        viewModelScope.launch {
            controller.resumeSession()
        }
    }

    fun finishSession(notes: String? = null) {
        val controller = sessionController ?: return
        viewModelScope.launch {
            controller.finishSession(notes = notes)
        }
    }

    fun openSessionDetail(sessionId: Long) {
        val repo = activityRepository ?: return
        viewModelScope.launch {
            val session = repo.getSession(sessionId) ?: return@launch
            val route = repo.getRoutePoints(sessionId)
            selectedDetailFlow.value = ActivitySessionWithRoute(session = session, routePoints = route)
        }
    }

    fun closeSessionDetail() {
        selectedDetailFlow.value = null
    }

    fun requestDeleteSession(sessionId: Long) {
        pendingDeleteFlow.value = sessionId
    }

    fun dismissDeleteSession() {
        pendingDeleteFlow.value = null
    }

    fun confirmDeleteSession() {
        val repo = activityRepository ?: return
        val id = pendingDeleteFlow.value ?: return
        pendingDeleteFlow.value = null
        viewModelScope.launch {
            repo.deleteSession(id)
            if (selectedDetailFlow.value?.session?.id == id) {
                selectedDetailFlow.value = null
            }
        }
    }

    private fun buildWeekStrip(referenceToday: LocalDate, anchorDate: LocalDate): List<DayChipItem> {
        val monday = anchorDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        return (0L..6L).map { offset ->
            val date = monday.plusDays(offset)
            DayChipItem(
                date = date,
                dayShort = date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()),
                dayNumber = date.dayOfMonth.toString(),
                isToday = date == referenceToday,
            )
        }
    }

    private data class ActivityUiSelection(
        val date: LocalDate,
        val period: ActivityHistoryPeriod,
        val startType: ActivityType,
        val wantRouteOverride: Boolean?,
        val detail: ActivitySessionWithRoute?,
    )

    companion object {
        fun provideFactory(
            shellRepository: FoundationShellRepository,
            userProfileRepository: UserProfileRepository,
            activityRepository: ActivityRepository? = null,
            sessionController: ActivitySessionController? = null,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return ActivityViewModel(
                    shellRepository = shellRepository,
                    userProfileRepository = userProfileRepository,
                    activityRepository = activityRepository,
                    sessionController = sessionController,
                ) as T
            }
        }
    }
}
