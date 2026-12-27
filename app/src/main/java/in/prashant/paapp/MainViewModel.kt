package `in`.prashant.paapp

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import `in`.prashant.paapp.core.data.model.UserProfile
import `in`.prashant.paapp.core.data.preferences.UserPreferencesRepository
import `in`.prashant.paapp.core.data.profile.UserProfileRepository
import `in`.prashant.paapp.core.design.ThemeMode
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface AppThemeUiState {
    data object Loading : AppThemeUiState
    data class Ready(
        val themeMode: ThemeMode,
        val userProfile: UserProfile,
    ) : AppThemeUiState {
        val showOnboarding: Boolean get() = !userProfile.onboardingCompleted
    }
}

class MainViewModel(
    private val userPreferencesRepository: UserPreferencesRepository,
    private val userProfileRepository: UserProfileRepository,
) : ViewModel() {

    val themeState: StateFlow<AppThemeUiState> = combine(
        userPreferencesRepository.themeMode,
        userProfileRepository.userProfile,
    ) { themeMode, profile ->
        AppThemeUiState.Ready(
            themeMode = themeMode,
            userProfile = profile,
        )
    }.stateIn(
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
            userProfileRepository: UserProfileRepository,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return MainViewModel(userPreferencesRepository, userProfileRepository) as T
            }
        }
    }
}
