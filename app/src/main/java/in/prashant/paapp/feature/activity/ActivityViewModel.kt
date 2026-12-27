package `in`.prashant.paapp.feature.activity

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import `in`.prashant.paapp.core.data.ActivityRecordItem
import `in`.prashant.paapp.core.data.DayChipItem
import `in`.prashant.paapp.core.data.FoundationShellRepository
import `in`.prashant.paapp.core.data.model.ActivityPreference
import `in`.prashant.paapp.core.data.model.DailyGoalType
import `in`.prashant.paapp.core.data.model.MeasurementSystem
import `in`.prashant.paapp.core.data.model.UserProfile
import `in`.prashant.paapp.core.data.profile.UserProfileRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.Clock
import java.time.LocalDate

data class ActivityUiState(
    val weekDays: List<DayChipItem>,
    val selectedHistoryDate: LocalDate,
    val records: List<ActivityRecordItem>,
    val dailyGoalType: DailyGoalType = DailyGoalType.STEPS,
    val dailyStepGoal: Int = UserProfile.DEFAULT_STEP_GOAL,
    val dailyDistanceGoalKm: Float = UserProfile.DEFAULT_DISTANCE_GOAL_KM,
    val measurementSystem: MeasurementSystem = MeasurementSystem.METRIC,
    val activityPreferences: Set<ActivityPreference> = emptySet(),
    val routeTrackingEnabled: Boolean = false,
    val stepsDisplay: String = "0",
    val distanceDisplay: String = "0.0 km",
)

class ActivityViewModel(
    private val shellRepository: FoundationShellRepository,
    userProfileRepository: UserProfileRepository,
    clock: Clock = Clock.systemDefaultZone(),
) : ViewModel() {

    private val today: LocalDate = LocalDate.now(clock)
    private val weekDays: List<DayChipItem> = shellRepository.buildWeekStrip(today)
    private val selectedHistoryDateFlow = MutableStateFlow(today)

    val uiState: StateFlow<ActivityUiState> = combine(
        selectedHistoryDateFlow,
        userProfileRepository.userProfile,
    ) { date, profile ->
        ActivityUiState(
            weekDays = weekDays,
            selectedHistoryDate = date,
            records = shellRepository.getInitialActivityRecords(),
            dailyGoalType = profile.dailyGoalType,
            dailyStepGoal = profile.dailyStepGoal,
            dailyDistanceGoalKm = profile.dailyDistanceGoalKm,
            measurementSystem = MeasurementSystem.METRIC,
            activityPreferences = profile.activityPreferences,
            routeTrackingEnabled = profile.routeTrackingEnabled,
            stepsDisplay = "—",
            distanceDisplay = "0.0 km",
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ActivityUiState(
            weekDays = weekDays,
            selectedHistoryDate = today,
            records = emptyList(),
        ),
    )

    fun selectHistoryDate(date: LocalDate) {
        selectedHistoryDateFlow.value = date
    }

    companion object {
        fun provideFactory(
            shellRepository: FoundationShellRepository,
            userProfileRepository: UserProfileRepository,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return ActivityViewModel(shellRepository, userProfileRepository) as T
            }
        }
    }
}
