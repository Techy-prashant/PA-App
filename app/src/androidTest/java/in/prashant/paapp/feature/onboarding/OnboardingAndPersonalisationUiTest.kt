package `in`.prashant.paapp.feature.onboarding

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import `in`.prashant.paapp.AppThemeUiState
import `in`.prashant.paapp.MainViewModel
import `in`.prashant.paapp.core.activity.ActivitySessionTracker
import `in`.prashant.paapp.core.activity.NoOpStepSensorMonitor
import `in`.prashant.paapp.core.activity.StepSensorMonitor
import `in`.prashant.paapp.core.data.FoundationShellRepository
import `in`.prashant.paapp.core.data.local.PAAppDatabase
import `in`.prashant.paapp.core.data.preferences.DataStoreUserPreferencesRepository
import `in`.prashant.paapp.core.data.preferences.UserPreferencesRepository
import `in`.prashant.paapp.core.data.profile.DataStoreUserProfileRepository
import `in`.prashant.paapp.core.data.profile.UserProfileRepository
import `in`.prashant.paapp.core.data.repository.ActivityRepository
import `in`.prashant.paapp.core.data.repository.FocusAlarmRepository
import `in`.prashant.paapp.core.data.repository.OfflineActivityRepository
import `in`.prashant.paapp.core.data.repository.OfflineFocusAlarmRepository
import `in`.prashant.paapp.core.data.repository.OfflineReminderRepository
import `in`.prashant.paapp.core.data.repository.OfflineTaskRepository
import `in`.prashant.paapp.core.data.repository.ReminderRepository
import `in`.prashant.paapp.core.data.repository.TaskRepository
import `in`.prashant.paapp.core.design.PAAppTheme
import `in`.prashant.paapp.core.di.AppContainer
import `in`.prashant.paapp.core.location.LiveLocationRepository
import `in`.prashant.paapp.core.location.NoOpLiveLocationRepository
import `in`.prashant.paapp.core.navigation.PAAppShell
import `in`.prashant.paapp.core.privacy.PAAppBackupDataManager
import `in`.prashant.paapp.core.scheduling.NoOpReminderAlarmScheduler
import `in`.prashant.paapp.core.scheduling.ReminderAlarmScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class OnboardingAndPersonalisationUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var database: PAAppDatabase
    private lateinit var dataStoreScope: CoroutineScope
    private lateinit var testContainer: AppContainer

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, PAAppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dataStoreScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        val dir = tempFolder.newFolder("onboarding_ui_prefs")
        val themeDs = PreferenceDataStoreFactory.create(
            scope = dataStoreScope,
            produceFile = { File(dir, "theme.preferences_pb") },
        )
        val profileDs = PreferenceDataStoreFactory.create(
            scope = dataStoreScope,
            produceFile = { File(dir, "profile.preferences_pb") },
        )
        val profileRepo = DataStoreUserProfileRepository(profileDs)
        val activityRepo = OfflineActivityRepository(database.activitySessionDao())
        val stepMonitor = NoOpStepSensorMonitor()
        val tracker = ActivitySessionTracker(
            context = context,
            activityRepository = activityRepo,
            userProfileRepository = profileRepo,
            stepSensorMonitor = stepMonitor,
            startServiceHandler = { _, _ -> },
            stopServiceHandler = { _, _ -> },
            cancelNotificationHandler = {},
        )
        testContainer = object : AppContainer {
            override val taskRepository: TaskRepository = OfflineTaskRepository(database.taskDao(), database.taskOccurrenceDao())
            override val reminderRepository: ReminderRepository = OfflineReminderRepository(database.reminderDao())
            override val calendarEventRepository: `in`.prashant.paapp.core.data.repository.CalendarEventRepository =
                `in`.prashant.paapp.core.data.repository.OfflineCalendarEventRepository(database.calendarEventDao())
            override val focusAlarmRepository: FocusAlarmRepository = OfflineFocusAlarmRepository(database.focusAlarmDao())
            override val activityRepository: ActivityRepository = activityRepo
            override val dailyStepRepository: `in`.prashant.paapp.core.data.repository.DailyStepRepository =
                `in`.prashant.paapp.core.data.repository.OfflineDailyStepRepository(database.fitnessDao())
            override val productivityRepository: `in`.prashant.paapp.core.data.repository.ProductivityRepository =
                `in`.prashant.paapp.core.data.repository.OfflineProductivityRepository(database.productivityDao())
            override val stepSensorMonitor: StepSensorMonitor = stepMonitor
            override val allDayStepTracker: `in`.prashant.paapp.core.activity.AllDayStepTracker =
                `in`.prashant.paapp.core.activity.AllDayStepTracker(context, dailyStepRepository, stepSensorMonitor)
            override val activitySessionTracker: ActivitySessionTracker = tracker
            override val reminderAlarmScheduler: ReminderAlarmScheduler = NoOpReminderAlarmScheduler
            override val userPreferencesRepository: UserPreferencesRepository = DataStoreUserPreferencesRepository(themeDs)
            override val userProfileRepository: UserProfileRepository = profileRepo
            override val foundationShellRepository: FoundationShellRepository = FoundationShellRepository()
            override val liveLocationRepository: LiveLocationRepository = NoOpLiveLocationRepository()
            override val hybridIntelligenceRouter: `in`.prashant.paapp.core.intelligence.HybridIntelligenceRouter =
                `in`.prashant.paapp.core.intelligence.HybridIntelligenceRouter()
            override val voiceCommandExecutor: `in`.prashant.paapp.core.voice.VoiceCommandExecutor =
                `in`.prashant.paapp.core.voice.VoiceCommandExecutor(
                    taskRepository, reminderRepository, calendarEventRepository, focusAlarmRepository, dailyStepRepository, userProfileRepository,
                )
            override val backupDataManager: PAAppBackupDataManager = PAAppBackupDataManager(
                taskRepository = taskRepository,
                reminderRepository = reminderRepository,
                focusAlarmRepository = focusAlarmRepository,
                activityRepository = activityRepository,
                userProfileRepository = userProfileRepository,
                userPreferencesRepository = userPreferencesRepository,
                sessionController = tracker,
            )
        }
    }

    @After
    fun tearDown() {
        database.close()
        dataStoreScope.cancel()
    }

    @Test
    fun firstLaunchOnboarding_completesPersonalisesHomeAndAllowsProfileDeletion() {
        val mainViewModel = MainViewModel(
            testContainer.userPreferencesRepository,
            testContainer.userProfileRepository,
        )
        val onboardingViewModel = OnboardingViewModel(
            testContainer.userProfileRepository,
            SavedStateHandle(),
        )

        composeRule.setContent {
            val state by mainViewModel.themeState.collectAsStateWithLifecycle()
            var holdForCelebration by rememberSaveable { mutableStateOf(false) }

            if (state is AppThemeUiState.Ready) {
                val ready = state as AppThemeUiState.Ready
                PAAppTheme(themeMode = ready.themeMode) {
                    if (ready.showOnboarding || holdForCelebration) {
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
                                onboardingViewModel.nextStep { holdForCelebration = true }
                            },
                            onSkipClick = {
                                onboardingViewModel.skipCurrentStep { holdForCelebration = true }
                            },
                            onFinishToHomeClick = { holdForCelebration = false },
                        )
                    } else {
                        PAAppShell(
                            appContainer = testContainer,
                            currentThemeMode = ready.themeMode,
                            onThemeModeSelected = mainViewModel::setThemeMode,
                            onReplayOnboarding = {},
                        )
                    }
                }
            }
        }

        // Wait for Step 1: Welcome — verify offline privacy reader & local-first notice
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Your calm daily companion")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeRule.onNodeWithText("Privacy Policy").performClick()
        composeRule.onNodeWithText("Local-first by default").assertIsDisplayed()
        composeRule.onNodeWithText("Close").performClick()

        composeRule.onNodeWithText("What should we call you? (optional)").performTextInput("Prashant")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Get started").performClick()

        // Step 2: Skip optional profile
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("A bit about you").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("A bit about you").assertIsDisplayed()
        composeRule.onNodeWithText("Skip").performClick()

        // Step 3: Skip routine
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithText("Understand your rhythm").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Understand your rhythm").assertIsDisplayed()
        composeRule.onNodeWithText("Skip").performClick()

        // Step 4: Select goal and continue
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithText("What matters most right now?").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("What matters most right now?").assertIsDisplayed()
        composeRule.onNodeWithText("More physical movement").performClick()
        composeRule.onNodeWithText("Continue").performClick()

        // Step 5: Skip permissions -> Celebration screen
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithText("Permissions, on your terms").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Permissions, on your terms").assertIsDisplayed()
        composeRule.onNodeWithText("Skip for now").performClick()

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("You're all set, Prashant!")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeRule.onNodeWithText("8,000 step goal").assertIsDisplayed()

        runBlocking {
            val saved = withTimeout(5_000) {
                testContainer.userProfileRepository.userProfile.first { it.onboardingCompleted }
            }
            assertTrue(saved.onboardingCompleted)
        }

        // Open personalised Home
        composeRule.onNodeWithText("Open Home").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Prashant", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNode(hasText("Prashant", substring = true) and isHeading()).assertIsDisplayed()

        // Delete personal profile from Profile & Settings
        composeRule.onNodeWithContentDescription("Profile and settings").performClick()
        composeRule.onNodeWithText("Delete profile").performScrollTo().performClick()
        composeRule.onNodeWithText("Delete personal profile?").assertIsDisplayed()
        composeRule.onNodeWithText("Delete").performClick()
        composeRule.waitForIdle()

        runBlocking {
            val cleared = withTimeout(5_000) {
                testContainer.userProfileRepository.userProfile.first { it.preferredName.isEmpty() }
            }
            assertTrue(cleared.onboardingCompleted)
        }
    }
}
