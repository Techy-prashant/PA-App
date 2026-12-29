package `in`.prashant.paapp.core.navigation

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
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
import `in`.prashant.paapp.core.data.model.UserProfile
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
import `in`.prashant.paapp.core.design.ThemeMode
import `in`.prashant.paapp.core.location.LiveLocationRepository
import `in`.prashant.paapp.core.location.NoOpLiveLocationRepository
import `in`.prashant.paapp.core.privacy.PAAppBackupDataManager
import `in`.prashant.paapp.core.scheduling.NoOpReminderAlarmScheduler
import `in`.prashant.paapp.core.scheduling.ReminderAlarmScheduler
import `in`.prashant.paapp.core.di.AppContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class PAAppShellNavigationTest {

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
        val dir = tempFolder.newFolder("nav_prefs")
        val themeDs = PreferenceDataStoreFactory.create(
            scope = dataStoreScope,
            produceFile = { File(dir, "theme.preferences_pb") },
        )
        val profileDs = PreferenceDataStoreFactory.create(
            scope = dataStoreScope,
            produceFile = { File(dir, "profile.preferences_pb") },
        )
        val prefsRepo = DataStoreUserPreferencesRepository(themeDs)
        val profileRepo = DataStoreUserProfileRepository(profileDs)
        runBlocking {
            profileRepo.saveProfile(UserProfile(preferredName = "Prashant", onboardingCompleted = true))
        }
        val taskRepo = OfflineTaskRepository(database.taskDao(), database.taskOccurrenceDao())
        val reminderRepo = OfflineReminderRepository(database.reminderDao())
        val alarmRepo = OfflineFocusAlarmRepository(database.focusAlarmDao())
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
        val shellRepo = FoundationShellRepository()

        testContainer = object : AppContainer {
            override val taskRepository: TaskRepository = taskRepo
            override val reminderRepository: ReminderRepository = reminderRepo
            override val calendarEventRepository: `in`.prashant.paapp.core.data.repository.CalendarEventRepository =
                `in`.prashant.paapp.core.data.repository.OfflineCalendarEventRepository(database.calendarEventDao())
            override val focusAlarmRepository: FocusAlarmRepository = alarmRepo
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
            override val userPreferencesRepository: UserPreferencesRepository = prefsRepo
            override val userProfileRepository: UserProfileRepository = profileRepo
            override val foundationShellRepository: FoundationShellRepository = shellRepo
            override val liveLocationRepository: LiveLocationRepository = NoOpLiveLocationRepository()
            override val hybridIntelligenceRouter: `in`.prashant.paapp.core.intelligence.HybridIntelligenceRouter =
                `in`.prashant.paapp.core.intelligence.HybridIntelligenceRouter()
            override val voiceCommandExecutor: `in`.prashant.paapp.core.voice.VoiceCommandExecutor =
                `in`.prashant.paapp.core.voice.VoiceCommandExecutor(
                    taskRepository, reminderRepository, calendarEventRepository, focusAlarmRepository, dailyStepRepository, userProfileRepository,
                )
            override val backupDataManager: PAAppBackupDataManager = PAAppBackupDataManager(
                taskRepository = taskRepo,
                reminderRepository = reminderRepo,
                focusAlarmRepository = alarmRepo,
                activityRepository = activityRepo,
                userProfileRepository = profileRepo,
                userPreferencesRepository = prefsRepo,
                sessionController = tracker,
            )
        }
    }

    @After
    fun tearDown() {
        database.close()
        dataStoreScope.cancel()
    }

    private fun navTab(label: String) =
        SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab) and hasContentDescription(label)

    @Test
    fun signatureIconBottomNav_andTaskFlow_workCorrectly() {
        composeRule.setContent {
            PAAppTheme(themeMode = ThemeMode.LIGHT) {
                PAAppShell(
                    appContainer = testContainer,
                    currentThemeMode = ThemeMode.LIGHT,
                    onThemeModeSelected = {},
                    onReplayOnboarding = {},
                )
            }
        }

        // Exactly 3 icon-first tabs with proper Role.Tab semantics
        composeRule.onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))
            .assertCountEquals(3)

        composeRule.onNode(navTab("Home")).assertIsSelected()
        composeRule.onNode(isHeading()).assertHasNoClickAction()
        composeRule.onNodeWithText("No upcoming tasks").assertIsDisplayed()

        // Planner empty state + live local clock (no duplicate Add task button)
        composeRule.onNode(navTab("Planner")).performClick()
        composeRule.onNode(navTab("Planner")).assertIsSelected()
        composeRule.onNode(hasContentDescription("Local time", substring = true)).assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithText("Add task").fetchSemanticsNodes().size)
        composeRule.onNodeWithText("Your planner is clear").assertIsDisplayed()

        // Quick Create -> Task opens real task creation sheet
        composeRule.onNodeWithContentDescription("Create new item").performClick()
        composeRule.onNode(hasText("Quick create") and isHeading()).assertIsDisplayed()
        composeRule.onNodeWithText("Task").performClick()
        composeRule.onNode(hasText("New task") and isHeading()).assertIsDisplayed()

        // Blank title validation
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Save task").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithText("Please enter a task title.")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeRule.onNodeWithText("Please enter a task title.").performScrollTo().assertIsDisplayed()

        // Save valid task
        composeRule.onNodeWithText("Task title").performTextInput("Buy groceries")
        composeRule.onNodeWithText("Save task").performClick()
        composeRule.waitForIdle()

        // Verify in Planner and on Home
        composeRule.onNodeWithText("Buy groceries").assertIsDisplayed()
        composeRule.onNode(navTab("Home")).performClick()
        composeRule.onNodeWithText("0/1").assertIsDisplayed()
        composeRule.onNodeWithText("Buy groceries").assertIsDisplayed()

        // Complete task from Home and verify progress updates
        composeRule.onNodeWithContentDescription("Mark Buy groceries completed").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("1/1").assertIsDisplayed()

        // Open task in Planner to edit and delete with confirmation
        composeRule.onNode(navTab("Planner")).performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Buy groceries").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Buy groceries").performScrollTo().performClick()
        composeRule.onNode(hasText("Edit task") and isHeading()).assertIsDisplayed()
        composeRule.onNodeWithText("Task title").performTextClearance()
        composeRule.onNodeWithText("Task title").performTextInput("Buy fresh groceries")
        composeRule.onNodeWithText("Save changes").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Buy fresh groceries").assertIsDisplayed()
        composeRule.onNodeWithText("Buy fresh groceries").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithContentDescription("Delete task").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithContentDescription("Delete task").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithText("Delete task?").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Delete task?").assertIsDisplayed()
        composeRule.onNodeWithText("Delete").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Your planner is clear").assertIsDisplayed()

        // Activity tab works cleanly without overexplained subtitles
        composeRule.onNode(navTab("Activity")).performClick()
        composeRule.onNode(navTab("Activity")).assertIsSelected()
        composeRule.onNodeWithText("No recorded activity").performScrollTo().assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithText("No fabricated count", substring = true).fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithText("Daily movement sessions", substring = true).fetchSemanticsNodes().size)
    }

    @Test
    fun profileSettingsSheet_persistsThemeAndProfileEdits() {
        val viewModel = MainViewModel(
            testContainer.userPreferencesRepository,
            testContainer.userProfileRepository,
        )

        composeRule.setContent {
            val state by viewModel.themeState.collectAsStateWithLifecycle()
            if (state is AppThemeUiState.Ready) {
                val ready = state as AppThemeUiState.Ready
                PAAppTheme(themeMode = ready.themeMode) {
                    PAAppShell(
                        appContainer = testContainer,
                        currentThemeMode = ready.themeMode,
                        onThemeModeSelected = viewModel::setThemeMode,
                        onReplayOnboarding = {},
                    )
                }
            }
        }

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithContentDescription("Profile and settings")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }

        composeRule.onNodeWithContentDescription("Profile and settings").performClick()
        composeRule.onNodeWithText("You & Goals").assertIsDisplayed()

        composeRule.onNodeWithText("Dark").performClick()
        composeRule.waitForIdle()

        runBlocking {
            val persisted = withTimeout(5_000) {
                testContainer.userPreferencesRepository.themeMode.first { it == ThemeMode.DARK }
            }
            assertEquals(ThemeMode.DARK, persisted)
        }
    }
}
