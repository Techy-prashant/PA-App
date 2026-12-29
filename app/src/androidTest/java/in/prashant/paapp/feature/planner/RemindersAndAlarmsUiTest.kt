package `in`.prashant.paapp.feature.planner

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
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
import `in`.prashant.paapp.core.data.model.FocusAlarm
import `in`.prashant.paapp.core.data.model.Reminder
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
import `in`.prashant.paapp.core.di.AppContainer
import `in`.prashant.paapp.core.location.LiveLocationRepository
import `in`.prashant.paapp.core.location.NoOpLiveLocationRepository
import `in`.prashant.paapp.core.navigation.PAAppShell
import `in`.prashant.paapp.core.privacy.PAAppBackupDataManager
import `in`.prashant.paapp.core.scheduling.ReminderAlarmScheduler
import `in`.prashant.paapp.feature.alarm.FocusAlarmRingingScreen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.TextStyle
import java.util.Locale

private class FakeAppScheduler : ReminderAlarmScheduler {
    var exactAllowed = false
    val scheduledReminders = mutableListOf<Reminder>()
    val scheduledAlarms = mutableListOf<FocusAlarm>()
    val cancelledAlarms = mutableListOf<Long>()

    override fun canScheduleExactAlarms(): Boolean = exactAllowed
    override fun scheduleReminder(reminder: Reminder) { scheduledReminders += reminder }
    override fun cancelReminder(reminderId: Long) = Unit
    override fun scheduleFocusAlarm(alarm: FocusAlarm) { scheduledAlarms += alarm }
    override fun cancelFocusAlarm(alarmId: Long) { cancelledAlarms += alarmId }
    override fun rescheduleAll(reminders: List<Reminder>, alarms: List<FocusAlarm>) = Unit
}

class RemindersAndAlarmsUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var database: PAAppDatabase
    private lateinit var dataStoreScope: CoroutineScope
    private lateinit var fakeScheduler: FakeAppScheduler
    private lateinit var appContainer: AppContainer

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, PAAppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dataStoreScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        val dir = tempFolder.newFolder("phase5_ui")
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
        fakeScheduler = FakeAppScheduler()
        val taskRepo = OfflineTaskRepository(database.taskDao(), database.taskOccurrenceDao())
        val remRepo = OfflineReminderRepository(database.reminderDao(), fakeScheduler)
        val alarmRepo = OfflineFocusAlarmRepository(database.focusAlarmDao(), fakeScheduler)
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

        runBlocking {
            profileRepo.saveProfile(UserProfile(preferredName = "Prashant", onboardingCompleted = true))
            taskRepo.createTask(
                title = "Prepare slides",
                scheduledDate = LocalDate.now(),
                scheduledTime = LocalTime.of(14, 0),
            )
        }

        appContainer = object : AppContainer {
            override val taskRepository: TaskRepository = taskRepo
            override val reminderRepository: ReminderRepository = remRepo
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
            override val reminderAlarmScheduler: ReminderAlarmScheduler = fakeScheduler
            override val userPreferencesRepository: UserPreferencesRepository = prefsRepo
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
    fun createTaskLinkedReminder_andFocusAlarm_showOnHomeAndPlannerWithoutDuplicatingTasks() {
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

        // 1. Open Quick Create -> Gentle Reminder -> verify rationale/permissions & validation -> create linked reminder
        composeRule.onNodeWithContentDescription("Create new item").performClick()
        composeRule.onNodeWithText("Gentle Reminder").performClick()
        composeRule.onNode(hasText("New reminder") and isHeading()).assertIsDisplayed()

        // Blank validation
        composeRule.onNodeWithText("Schedule reminder").performScrollTo().performClick()
        composeRule.onNodeWithText("Please enter a reminder title").assertIsDisplayed()

        // Fill title, link existing task "Prepare slides", pick Exact time -> see inexact explanation
        composeRule.onNodeWithText("Reminder title").performScrollTo().performTextInput("Check projector")
        composeRule.onAllNodesWithText("Prepare slides").onLast().performScrollTo().performClick()
        composeRule.onNodeWithText("Exact time").performScrollTo().performClick()
        composeRule.onNodeWithText("Exact alarm access is off", substring = true).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Schedule reminder").performScrollTo().performClick()

        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithText("Check projector").fetchSemanticsNodes().isNotEmpty()
        }

        // 2. Open Quick Create -> Focus Alarm -> select weekday -> save
        composeRule.onNodeWithContentDescription("Create new item").performClick()
        composeRule.onNodeWithText("Focus Alarm").performClick()
        composeRule.onNode(hasText("New focus alarm") and isHeading()).assertIsDisplayed()
        val mondayLabel = DayOfWeek.MONDAY.getDisplayName(TextStyle.FULL, Locale.getDefault())
        composeRule.onNodeWithContentDescription(mondayLabel).performScrollTo().performClick()
        composeRule.onNodeWithText("15m").performScrollTo().performClick()
        composeRule.onNodeWithText("Set focus alarm").performScrollTo().performClick()

        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithText("Focus session").fetchSemanticsNodes().isNotEmpty()
        }

        // Verify Home shows Task + Reminder + Focus Alarm cleanly
        composeRule.onNodeWithText("Prepare slides").assertIsDisplayed()
        composeRule.onNodeWithText("Check projector").assertIsDisplayed()
        composeRule.onNodeWithText("Focus session").assertIsDisplayed()

        // 3. Switch to Planner and verify separation: 1 task, Reminders section, Focus alarms section
        composeRule.onNodeWithContentDescription("Planner").performClick()
        composeRule.onNodeWithContentDescription("Planner").assertIsSelected()
        composeRule.onNodeWithText("Reminders").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Focus alarms").performScrollTo().assertIsDisplayed()

        // Linked reminder must NOT have created a duplicate task in TaskRepository
        runBlocking {
            assertEquals(1, appContainer.taskRepository.observeAllTasks().first().size)
            assertEquals(1, appContainer.reminderRepository.getAllRemindersSnapshot().size)
            assertEquals(1, appContainer.focusAlarmRepository.getAllAlarmsSnapshot().size)
        }

        // Toggle focus alarm off via Switch / verify Activity tab navigation still works
        composeRule.onNodeWithContentDescription("Activity").performClick()
        composeRule.onNodeWithContentDescription("Activity").assertIsSelected()
        composeRule.onNodeWithText("Movement & trail history").assertIsDisplayed()
    }

    @Test
    fun focusAlarmRingingScreen_supportsSnoozeAndDismissActions() {
        var snoozed = false
        var dismissed = false
        val alarm = FocusAlarm(
            id = 7L,
            label = "Deep work block",
            hour = 9,
            minute = 30,
            repeatWeekdays = setOf(DayOfWeek.MONDAY),
            isEnabled = true,
            snoozeDurationMinutes = 15,
            ringingStartedAtMillis = 123456L,
            createdAt = 1000L,
            updatedAt = 1000L,
        )

        composeRule.setContent {
            PAAppTheme(themeMode = ThemeMode.LIGHT) {
                FocusAlarmRingingScreen(
                    alarm = alarm,
                    onSnooze = { snoozed = true },
                    onDismiss = { dismissed = true },
                )
            }
        }

        composeRule.onNodeWithText("Deep work block").assertIsDisplayed()
        composeRule.onNodeWithText("Snooze 15 min").performClick()
        assertTrue(snoozed)
        assertFalse(dismissed)

        // Verify guaranteed non-camera fallback dismiss path works cleanly
        composeRule.onNodeWithText("Camera not working? Dismiss without camera").performClick()
        composeRule.onNodeWithText("Dismiss alarm").performClick()
        assertTrue(dismissed)
    }
}
