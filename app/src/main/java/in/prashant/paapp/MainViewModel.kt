package `in`.prashant.paapp

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import `in`.prashant.paapp.core.data.preferences.UserPreferencesRepository
import `in`.prashant.paapp.core.design.ThemeMode
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface AppThemeUiState {
    data object Loading : AppThemeUiState
    data class Ready(val themeMode: ThemeMode) : AppThemeUiState
}

class MainViewModel(
    private val userPreferencesRepository: UserPreferencesRepository,
) : ViewModel() {

    val themeState: StateFlow<AppThemeUiState> = userPreferencesRepository.themeMode
        .map<ThemeMode, AppThemeUiState> { AppThemeUiState.Ready(it) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = AppThemeUiState.Loading,
        )

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            userPreferencesRepository.setThemeMode(mode)
        }
    }

    companion object {
        fun provideFactory(
            userPreferencesRepository: UserPreferencesRepository,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return MainViewModel(userPreferencesRepository) as T
            }
        }
    }
}
