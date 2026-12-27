package `in`.prashant.paapp.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import `in`.prashant.paapp.core.data.FoundationShellRepository
import `in`.prashant.paapp.core.data.model.MeasurementSystem
import `in`.prashant.paapp.core.data.model.PersonalGoal
import `in`.prashant.paapp.core.data.model.ProfileAvatar
import `in`.prashant.paapp.core.data.model.Task
import `in`.prashant.paapp.core.data.model.UserProfile
import `in`.prashant.paapp.core.data.profile.PersonalisationDefaults
import `in`.prashant.paapp.core.data.profile.UserProfileRepository
import `in`.prashant.paapp.core.data.repository.TaskRepository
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
    val userProfile: UserProfile = UserProfile(),
    val referenceDate: LocalDate,
    val referenceTime: LocalTime,
    val todayProgressLabel: String,
    val todayProgressFraction: Float,
    val totalTodayCount: Int = 0,
    val completedTodayCount: Int = 0,
    val dailyStepGoal: Int = UserProfile.DEFAULT_STEP_GOAL,
    val measurementSystem: MeasurementSystem = MeasurementSystem.METRIC,
    val personalGoals: Set<PersonalGoal> = emptySet(),
    val upcomingTasks: List<Task> = emptyList(),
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

    val uiState: StateFlow<HomeUiState> = combine(
        taskRepository.observeAllTasks(),
        userProfileRepository.userProfile,
    ) { allTasks, profile ->
        val currentDate = LocalDate.now(clock)
        val currentTime = LocalTime.now(clock)
        val todayTasks = allTasks.filter { it.scheduledDate == currentDate }
        val totalToday = todayTasks.size
        val completedToday = todayTasks.count { it.isCompleted }
        val fraction = if (totalToday == 0) 0f else completedToday.toFloat() / totalToday.toFloat()
        val progressLabel = when {
            totalToday == 0 -> "No tasks scheduled for today"
            completedToday == totalToday -> "All $totalToday tasks completed today"
            else -> "$completedToday of $totalToday tasks completed today"
        }

        val allUpcoming = allTasks.filterNot { it.isCompleted }
        val previewTasks = allUpcoming.take(4)
        val remaining = (allUpcoming.size - previewTasks.size).coerceAtLeast(0)

        HomeUiState(
            greeting = PersonalisationDefaults.buildPersonalGreeting(profile, currentTime),
            dateLabel = currentDate.format(headerDateFormatter).uppercase(Locale.getDefault()),
            routineHint = PersonalisationDefaults.buildRoutineHint(profile, currentTime),
            avatar = profile.avatar,
            userProfile = profile,
            referenceDate = currentDate,
            referenceTime = currentTime,
            todayProgressLabel = progressLabel,
            todayProgressFraction = fraction,
            totalTodayCount = totalToday,
            completedTodayCount = completedToday,
            dailyStepGoal = profile.dailyStepGoal,
            measurementSystem = profile.measurementSystem,
            personalGoals = profile.personalGoals,
            upcomingTasks = previewTasks,
            remainingUpcomingCount = remaining,
            isLoading = false,
            errorMessage = null,
        )
    }.catch { error ->
        emit(
            HomeUiState(
                greeting = baseSnapshot.greeting,
                dateLabel = baseSnapshot.dateLabel.uppercase(Locale.getDefault()),
                routineHint = "Set up your daily rhythm anytime in Profile.",
                referenceDate = today,
                referenceTime = LocalTime.now(clock),
                todayProgressLabel = "No tasks scheduled for today",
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
            routineHint = "Loading your daily overview...",
            referenceDate = today,
            referenceTime = LocalTime.now(clock),
            todayProgressLabel = "No tasks scheduled for today",
            todayProgressFraction = 0f,
            isLoading = true,
        ),
    )

    fun toggleTaskCompletion(task: Task) {
        viewModelScope.launch {
            runCatching {
                taskRepository.setTaskCompleted(task.id, !task.isCompleted)
            }
        }
    }

    fun updateProfile(profile: UserProfile) {
        viewModelScope.launch {
            userProfileRepository.saveProfile(profile)
        }
    }

    fun deleteProfileData() {
        viewModelScope.launch {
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
                return HomeViewModel(taskRepository, userProfileRepository, shellRepository) as T
            }
        }
    }
}
