package `in`.prashant.paapp.feature.activity

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import `in`.prashant.paapp.core.data.ActivityRecordItem
import `in`.prashant.paapp.core.data.DayChipItem
import `in`.prashant.paapp.core.data.FoundationShellRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.Clock
import java.time.LocalDate

data class ActivityUiState(
    val weekDays: List<DayChipItem>,
    val selectedHistoryDate: LocalDate,
    val records: List<ActivityRecordItem>,
    val stepsDisplay: String = "0",
    val distanceDisplay: String = "0.0 km",
)

class ActivityViewModel(
    private val shellRepository: FoundationShellRepository,
    clock: Clock = Clock.systemDefaultZone(),
) : ViewModel() {

    private val today: LocalDate = LocalDate.now(clock)
    private val weekDays: List<DayChipItem> = shellRepository.buildWeekStrip(today)
    private val selectedHistoryDateFlow = MutableStateFlow(today)

    val uiState: StateFlow<ActivityUiState> = selectedHistoryDateFlow
        .map { date ->
            ActivityUiState(
                weekDays = weekDays,
                selectedHistoryDate = date,
                records = shellRepository.getInitialActivityRecords(),
            )
        }
        .stateIn(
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
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return ActivityViewModel(shellRepository) as T
            }
        }
    }
}
