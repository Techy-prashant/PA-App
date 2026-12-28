package `in`.prashant.paapp

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import `in`.prashant.paapp.core.design.PAAppTheme
import `in`.prashant.paapp.core.design.ThemeMode
import `in`.prashant.paapp.core.design.WarmEditorialBackdrop
import `in`.prashant.paapp.core.navigation.PAAppShell
import `in`.prashant.paapp.core.navigation.TopLevelDestination
import `in`.prashant.paapp.core.notifications.PAAppNotificationManager
import `in`.prashant.paapp.feature.onboarding.OnboardingScreen
import `in`.prashant.paapp.feature.onboarding.OnboardingViewModel

class MainActivity : ComponentActivity() {

    private val mainViewModel: MainViewModel by viewModels {
        val appContainer = (application as PAApp).appContainer
        MainViewModel.provideFactory(
            userPreferencesRepository = appContainer.userPreferencesRepository,
            userProfileRepository = appContainer.userProfileRepository,
        )
    }

    private var deepLinkDestination by mutableStateOf<TopLevelDestination?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)
        splashScreen.setKeepOnScreenCondition {
            mainViewModel.themeState.value is AppThemeUiState.Loading
        }
        enableEdgeToEdge()
        deepLinkDestination = extractDestination(intent)

        val appContainer = (application as PAApp).appContainer

        setContent {
            val themeState by mainViewModel.themeState.collectAsStateWithLifecycle()
            var holdForCelebration by rememberSaveable { mutableStateOf(false) }
            var isReplayingOnboarding by rememberSaveable { mutableStateOf(false) }

            when (val currentState = themeState) {
                AppThemeUiState.Loading -> {
                    PAAppTheme(themeMode = ThemeMode.SYSTEM) {
                        WarmEditorialBackdrop(modifier = Modifier.fillMaxSize()) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
                is AppThemeUiState.Ready -> {
                    PAAppTheme(themeMode = currentState.themeMode) {
                        val showOnboarding = currentState.showOnboarding ||
                            holdForCelebration ||
                            isReplayingOnboarding

                        val onboardingViewModel: OnboardingViewModel = viewModel(
                            factory = OnboardingViewModel.provideFactory(
                                userProfileRepository = appContainer.userProfileRepository,
                            ),
                        )

                        if (showOnboarding) {
                            val onboardingState by onboardingViewModel.uiState.collectAsStateWithLifecycle()

                            OnboardingScreen(
                                uiState = onboardingState,
                                onNameChanged = onboardingViewModel::onNameChanged,
                                onAvatarSelected = onboardingViewModel::onAvatarSelected,
                                onAgeChanged = onboardingViewModel::onAgeChanged,
                                onHeightChanged = onboardingViewModel::onHeightChanged,
                                onWeightChanged = onboardingViewModel::onWeightChanged,
                                onMeasurementSelected = onboardingViewModel::onMeasurementSystemSelected,
                                onStepGoalSelected = onboardingViewModel::onDailyStepGoalSelected,
                                onWakeTimeSelected = onboardingViewModel::onWakeUpTimeSelected,
                                onSleepTimeSelected = onboardingViewModel::onSleepTimeSelected,
                                onWorkStartSelected = onboardingViewModel::onWorkStartTimeSelected,
                                onWorkEndSelected = onboardingViewModel::onWorkEndTimeSelected,
                                onToggleActiveDay = onboardingViewModel::toggleActiveDay,
                                onBreakMinutesSelected = onboardingViewModel::onBreakFrequencySelected,
                                onToggleGoal = onboardingViewModel::toggleGoal,
                                onToggleActivityPreference = onboardingViewModel::toggleActivityPreference,
                                onNotificationsStatusChanged = onboardingViewModel::setNotificationsGranted,
                                onActivityStatusChanged = onboardingViewModel::setActivityTrackingGranted,
                                onRouteTrackingChanged = onboardingViewModel::setRouteTrackingEnabled,
                                onExactAlarmsStatusChanged = onboardingViewModel::setExactAlarmsEnabled,
                                onPreviousClick = onboardingViewModel::previousStep,
                                onNextClick = {
                                    onboardingViewModel.nextStep(
                                        onCompletedSaved = { holdForCelebration = true },
                                    )
                                },
                                onSkipClick = {
                                    onboardingViewModel.skipCurrentStep(
                                        onCompletedSaved = { holdForCelebration = true },
                                    )
                                },
                                onFinishToHomeClick = {
                                    holdForCelebration = false
                                    isReplayingOnboarding = false
                                },
                            )
                        } else {
                            PAAppShell(
                                appContainer = appContainer,
                                currentThemeMode = currentState.themeMode,
                                onThemeModeSelected = mainViewModel::setThemeMode,
                                initialOpenDestination = deepLinkDestination,
                                onDeepLinkConsumed = { deepLinkDestination = null },
                                onReplayOnboarding = {
                                    onboardingViewModel.resetForReplay(currentState.userProfile)
                                    isReplayingOnboarding = true
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractDestination(intent)?.let { dest ->
            deepLinkDestination = dest
        }
    }

    private fun extractDestination(intent: Intent?): TopLevelDestination? {
        return when (intent?.getStringExtra(PAAppNotificationManager.EXTRA_OPEN_DESTINATION)) {
            PAAppNotificationManager.DESTINATION_PLANNER -> TopLevelDestination.PLANNER
            PAAppNotificationManager.DESTINATION_ACTIVITY -> TopLevelDestination.ACTIVITY
            else -> null
        }
    }
}
