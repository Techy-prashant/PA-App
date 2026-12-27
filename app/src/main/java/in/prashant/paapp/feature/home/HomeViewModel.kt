package `in`.prashant.paapp.feature.home

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import `in`.prashant.paapp.core.data.FoundationShellRepository
import `in`.prashant.paapp.core.data.model.DailyGoalType
import `in`.prashant.paapp.core.data.model.MeasurementSystem
import `in`.prashant.paapp.core.data.model.OccurrenceStatus
import `in`.prashant.paapp.core.data.model.PersonalGoal
import `in`.prashant.paapp.core.data.model.ProfileAvatar
import `in`.prashant.paapp.core.data.model.RecurrenceEngine
import `in`.prashant.paapp.core.data.model.ScheduledTaskItem
import `in`.prashant.paapp.core.data.model.TodayTravelSnapshot
import `in`.prashant.paapp.core.data.model.UserProfile
import `in`.prashant.paapp.core.data.profile.PersonalisationDefaults
import `in`.prashant.paapp.core.data.profile.ProfilePhotoStorage
import `in`.prashant.paapp.core.data.profile.UserProfileRepository
import `in`.prashant.paapp.core.data.repository.TaskRepository
import `in`.prashant.paapp.core.permissions.LocalAnchorResult
import `in`.prashant.paapp.core.permissions.LocalAreaLocationHelper
import `in`.prashant.paapp.core.permissions.PermissionStatusHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime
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
    val nextUpcomingTask: ScheduledTaskItem? = null,
    val upcomingTasks: List<ScheduledTaskItem> = emptyList(),
    val remainingUpcomingCount: Int = 0,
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
    private val clock: Clock = Clock.systemDefaultZone(),
) : ViewModel() {

    private val today: LocalDate = LocalDate.now(clock)
    private val baseSnapshot = shellRepository.getHomeOverview(today)
    private val headerDateFormatter = DateTimeFormatter.ofPattern("EEEE · MMM d", Locale.getDefault())

    private val localAnchorState = MutableStateFlow(LocalAnchorResult(anchor = null))
    private val permissionState = MutableStateFlow(Pair(false, false))

    val uiState: StateFlow<HomeUiState> = combine(
        taskRepository.observeAllTasks(),
        taskRepository.observeAllOccurrences(),
        userProfileRepository.userProfile,
        localAnchorState,
        permissionState,
    ) { allTasks, allOccurrences, profile, anchorResult, perms ->
        val currentDate = LocalDate.now(clock)
        val currentTime = LocalTime.now(clock)

        val expanded = RecurrenceEngine.buildPlannerItems(
            tasks = allTasks,
            occurrences = allOccurrences,
            referenceDate = currentDate,
            pastDaysWindow = 7L,
            futureDaysWindow = 14L,
        )

        // Exclude skipped occurrences from today's active target & count each recurring occurrence independently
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

        val (hasLocationPerm, hasActivityPerm) = perms
        val travelSnapshot = TodayTravelSnapshot(
            localAnchor = anchorResult.anchor,
            localAreaName = null,
            hasLocationPermission = hasLocationPerm,
            hasActivityPermission = hasActivityPerm,
            segments = emptyList(),
            todaySteps = null,
            todayDistanceKm = 0.0,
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
            nextUpcomingTask = nextTask,
            upcomingTasks = previewTasks,
            remainingUpcomingCount = remainingAfterNext,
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
        permissionState.value = snapshot.locationGranted to snapshot.activityRecognitionGranted
        if (snapshot.locationGranted) {
            viewModelScope.launch {
                localAnchorState.value = LocalAreaLocationHelper.readLocalAnchorIfPermitted(context)
            }
        } else {
            localAnchorState.value = LocalAnchorResult(anchor = null)
        }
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

    fun updateProfile(profile: UserProfile) {
        viewModelScope.launch {
            userProfileRepository.saveProfile(profile)
        }
    }

    fun deleteProfileData() {
        val oldPhoto = uiState.value.profilePhotoPath
        viewModelScope.launch {
            ProfilePhotoStorage.deletePhoto(oldPhoto)
            userProfileRepository.clearProfileData(keepOnboardingCompleted = true)
        }
    }

    companion object {
        fun provideFactory(
            taskRepository: TaskRepository,
            userProfileRepository: UserProfileRepository,
            shellRepository: FoundationShellRepository,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return HomeViewModel(
                    taskRepository = taskRepository,
                    userProfileRepository = userProfileRepository,
                    shellRepository = shellRepository,
                ) as T
            }
        }
    }
}
