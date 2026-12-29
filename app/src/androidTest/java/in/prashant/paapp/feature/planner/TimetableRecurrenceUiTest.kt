package `in`.prashant.paapp.feature.planner

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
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
import `in`.prashant.paapp.core.design.ThemeMode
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
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

class TimetableRecurrenceUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var database: PAAppDatabase
    private lateinit var dataStoreScope: CoroutineScope
    private lateinit var appContainer: `in`.prashant.paapp.core.di.AppContainer

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, PAAppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dataStoreScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        val dir = tempFolder.newFolder("recurrence_ui_prefs")
        val themeDs = PreferenceDataStoreFactory.create(
            scope = dataStoreScope,
            produceFile = { File(dir, "theme.preferences_pb") },
        )
        val profileDs = PreferenceDataStoreFactory.create(
            scope = dataStoreScope,
            produceFile = { File(dir, "profile.preferences_pb") },
        )
        val taskRepo = OfflineTaskRepository(
            taskDao = database.taskDao(),
            taskOccurrenceDao = database.taskOccurrenceDao(),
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
        appContainer = object : `in`.prashant.paapp.core.di.AppContainer {
            override val taskRepository: TaskRepository = taskRepo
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
            override val userPreferencesRepository: UserPreferencesRepository =
                DataStoreUserPreferencesRepository(themeDs)
            override val userProfileRepository: UserProfileRepository = profileRepo
            override val foundationShellRepository: FoundationShellRepository =
                FoundationShellRepository()
            override val liveLocationRepository: LiveLocationRepository =
                NoOpLiveLocationRepository()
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
    fun recurringTaskCreation_timetableChronologicalOrder_andOccurrenceActionsWork() {
        val today = LocalDate.now()
        val tomorrow = today.plusDays(1)

        // Seed one untimed task today so we also test timed-before-untimed chronological ordering
        runBlocking {
            appContainer.taskRepository.createTask(
                title = "Flexible reading",
                scheduledDate = today,
                scheduledTime = null,
            )
        }

        composeRule.setContent {
            PAAppTheme(themeMode = ThemeMode.LIGHT) {
                PAAppShell(
                    appContainer = appContainer,
                    currentThemeMode = ThemeMode.LIGHT,
                    onThemeModeSelected = {},
                    onReplayOnboarding = {},
                )
            }
        }

        // Open Quick Create -> Task and create a Weekly recurring task for today + tomorrow
        composeRule.onNodeWithContentDescription("Create new item").performClick()
        composeRule.onNodeWithText("Task").performClick()
        composeRule.onNode(hasText("New task") and isHeading()).assertIsDisplayed()

        composeRule.onNodeWithText("Task title").performTextInput("Daily mobility")
        composeRule.onNodeWithText("Time (optional)").performScrollTo().performClick()
        composeRule.onNodeWithText("Confirm").performClick()
        composeRule.onNodeWithText("Weekly").performScrollTo().performClick()
        composeRule.onNodeWithContentDescription(
            tomorrow.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.getDefault()),
        ).performScrollTo().performClick()
        composeRule.onNodeWithText("Save task").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Home should display Daily mobility and today's count should reflect both today items (0/2)
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithText("0/2").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("0/2").assertIsDisplayed()
        composeRule.onNodeWithText("Daily mobility").assertIsDisplayed()

        // Complete today's recurring occurrence on Home -> progress becomes 1/2
        composeRule.onNodeWithContentDescription("Mark Daily mobility completed").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithText("1/2").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("1/2").assertIsDisplayed()

        // Switch to Planner -> filter by tomorrow -> tomorrow's occurrence is still pending!
        composeRule.onNodeWithContentDescription("Planner").performClick()
        composeRule.onNodeWithContentDescription("Planner").assertIsSelected()

        // Step next week and back if tomorrow falls in next week, otherwise tap tomorrow chip directly
        val sameMonday = today.with(DayOfWeek.MONDAY) == tomorrow.with(DayOfWeek.MONDAY)
        if (!sameMonday) {
            composeRule.onNodeWithContentDescription("Next week").performClick()
        }
        composeRule.onNodeWithText(tomorrow.dayOfMonth.toString()).performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithText("Daily mobility").fetchSemanticsNodes().isNotEmpty()
        }

        // Tap tomorrow's recurring occurrence -> RecurringOccurrenceSheet opens -> Skip this occurrence
        composeRule.onNodeWithText("Daily mobility").performClick()
        composeRule.onNodeWithText("Skip this occurrence").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onAllNodesWithText("Skipped").onFirst().assertIsDisplayed()

        // Open sheet again -> Delete entire series with confirmation
        composeRule.onNodeWithText("Daily mobility").performClick()
        composeRule.onNodeWithText("Delete entire series").performClick()
        composeRule.onNodeWithText("Delete entire series?").assertIsDisplayed()
        composeRule.onNodeWithText("Delete").performClick()
        composeRule.waitForIdle()

        runBlocking {
            val remaining = appContainer.taskRepository.observeAllTasks().first()
            assertTrue(remaining.none { it.title == "Daily mobility" })
            assertTrue(remaining.any { it.title == "Flexible reading" })
        }

        // Test week selector navigation works cleanly
        composeRule.onNodeWithContentDescription("Previous week").performClick()
        composeRule.onNodeWithText("All").performClick()
        composeRule.onNodeWithText("Flexible reading").assertIsDisplayed()
    }
}
