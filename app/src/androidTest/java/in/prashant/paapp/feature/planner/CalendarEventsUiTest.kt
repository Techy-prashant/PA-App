package `in`.prashant.paapp.feature.planner

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import `in`.prashant.paapp.core.activity.ActivitySessionTracker
import `in`.prashant.paapp.core.activity.NoOpStepSensorMonitor
import `in`.prashant.paapp.core.data.FoundationShellRepository
import `in`.prashant.paapp.core.data.local.PAAppDatabase
import `in`.prashant.paapp.core.data.model.CalendarEvent
import `in`.prashant.paapp.core.data.model.CalendarEventCategory
import `in`.prashant.paapp.core.data.model.CalendarEventColor
import `in`.prashant.paapp.core.data.preferences.DataStoreUserPreferencesRepository
import `in`.prashant.paapp.core.data.preferences.UserPreferencesRepository
import `in`.prashant.paapp.core.data.profile.DataStoreUserProfileRepository
import `in`.prashant.paapp.core.data.profile.UserProfileRepository
import `in`.prashant.paapp.core.data.repository.ActivityRepository
import `in`.prashant.paapp.core.data.repository.CalendarEventRepository
import `in`.prashant.paapp.core.data.repository.FocusAlarmRepository
import `in`.prashant.paapp.core.data.repository.OfflineActivityRepository
import `in`.prashant.paapp.core.data.repository.OfflineCalendarEventRepository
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
import `in`.prashant.paapp.core.scheduling.NoOpReminderAlarmScheduler
import `in`.prashant.paapp.core.scheduling.ReminderAlarmScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class CalendarEventsUiTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var database: PAAppDatabase
    private lateinit var scope: CoroutineScope
    private lateinit var container: AppContainer

    @Before
    fun setUp() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        database = Room.inMemoryDatabaseBuilder(ctx, PAAppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val suffix = UUID.randomUUID().toString()
        val prefsDs = PreferenceDataStoreFactory.create(scope = scope) {
            File(ctx.cacheDir, "cal_prefs_$suffix.preferences_pb")
        }
        val profileDs = PreferenceDataStoreFactory.create(scope = scope) {
            File(ctx.cacheDir, "cal_profile_$suffix.preferences_pb")
        }
        val taskRepo = OfflineTaskRepository(database.taskDao(), database.taskOccurrenceDao())
        val remRepo = OfflineReminderRepository(database.reminderDao())
        val calRepo = OfflineCalendarEventRepository(database.calendarEventDao())
        val alarmRepo = OfflineFocusAlarmRepository(database.focusAlarmDao())
        val actRepo = OfflineActivityRepository(database.activitySessionDao())
        val prefsRepo = DataStoreUserPreferencesRepository(prefsDs)
        val profileRepo = DataStoreUserProfileRepository(profileDs)
        val stepMonitor = NoOpStepSensorMonitor()
        val tracker = ActivitySessionTracker(
            context = ctx,
            activityRepository = actRepo,
            userProfileRepository = profileRepo,
            stepSensorMonitor = stepMonitor,
            startServiceHandler = { _, _ -> },
            stopServiceHandler = { _, _ -> },
            cancelNotificationHandler = {},
        )

        val today = LocalDate.now()
        runBlocking {
            calRepo.createEvent(
                CalendarEvent(
                    title = "Walking",
                    startDate = today,
                    startTime = LocalTime.of(19, 0),
                    endDate = today,
                    endTime = LocalTime.of(20, 0),
                    category = CalendarEventCategory.FITNESS,
                    color = CalendarEventColor.TEAL,
                ),
            )
            calRepo.createEvent(
                CalendarEvent(
                    title = "Studying",
                    startDate = today,
                    startTime = LocalTime.of(19, 30),
                    endDate = today,
                    endTime = LocalTime.of(20, 30),
                    category = CalendarEventCategory.STUDY,
                    color = CalendarEventColor.PERIWINKLE,
                ),
            )
        }

        container = object : AppContainer {
            override val taskRepository: TaskRepository = taskRepo
            override val reminderRepository: ReminderRepository = remRepo
            override val calendarEventRepository: CalendarEventRepository = calRepo
            override val focusAlarmRepository: FocusAlarmRepository = alarmRepo
            override val activityRepository: ActivityRepository = actRepo
            override val dailyStepRepository: `in`.prashant.paapp.core.data.repository.DailyStepRepository =
                `in`.prashant.paapp.core.data.repository.OfflineDailyStepRepository(database.fitnessDao())
            override val productivityRepository: `in`.prashant.paapp.core.data.repository.ProductivityRepository =
                `in`.prashant.paapp.core.data.repository.OfflineProductivityRepository(database.productivityDao())
            override val stepSensorMonitor = stepMonitor
            override val allDayStepTracker: `in`.prashant.paapp.core.activity.AllDayStepTracker =
                `in`.prashant.paapp.core.activity.AllDayStepTracker(
                    androidx.test.core.app.ApplicationProvider.getApplicationContext(),
                    dailyStepRepository,
                    stepSensorMonitor,
                )
            override val activitySessionTracker = tracker
            override val reminderAlarmScheduler: ReminderAlarmScheduler = NoOpReminderAlarmScheduler
            override val userPreferencesRepository: UserPreferencesRepository = prefsRepo
            override val userProfileRepository: UserProfileRepository = profileRepo
            override val foundationShellRepository = FoundationShellRepository()
            override val liveLocationRepository: LiveLocationRepository = NoOpLiveLocationRepository()
            override val hybridIntelligenceRouter: `in`.prashant.paapp.core.intelligence.HybridIntelligenceRouter =
                `in`.prashant.paapp.core.intelligence.HybridIntelligenceRouter()
            override val voiceCommandExecutor: `in`.prashant.paapp.core.voice.VoiceCommandExecutor =
                `in`.prashant.paapp.core.voice.VoiceCommandExecutor(
                    taskRepository, reminderRepository, calendarEventRepository, focusAlarmRepository, dailyStepRepository, userProfileRepository,
                )
            override val backupDataManager = PAAppBackupDataManager(
                taskRepository = taskRepo,
                reminderRepository = remRepo,
                focusAlarmRepository = alarmRepo,
                activityRepository = actRepo,
                userProfileRepository = profileRepo,
                userPreferencesRepository = prefsRepo,
                sessionController = tracker,
                calendarEventRepository = calRepo,
            )
        }
    }

    @After
    fun tearDown() {
        database.close()
        scope.cancel()
    }

    @Test
    fun quickCreateActivitySession_opensCalendarEventSheetInsteadOfTrackingTab() {
        composeRule.setContent {
            PAAppTheme(themeMode = ThemeMode.LIGHT) {
                PAAppShell(
                    appContainer = container,
                    currentThemeMode = ThemeMode.LIGHT,
                    onThemeModeSelected = {},
                    onReplayOnboarding = {},
                )
            }
        }

        composeRule.onNodeWithContentDescription("Create new item").performClick()
        composeRule.onNodeWithText("Activity Session").performClick()
        composeRule.onNodeWithText("New activity session").assertIsDisplayed()
        composeRule.onNodeWithText("Overlapping events are allowed — existing events stay intact side by side.")
            .assertIsDisplayed()
        composeRule.onNodeWithText("Event title").performTextInput("Evening call")
        composeRule.onNodeWithText("Add event").performScrollTo().performClick()

        composeRule.waitUntil(5_000L) {
            composeRule.onAllNodesWithText("New activity session").fetchSemanticsNodes().isEmpty()
        }
    }

    @Test
    fun plannerCalendarViews_showOverlappingEventsInDayWeekAndMonth() {
        composeRule.setContent {
            PAAppTheme(themeMode = ThemeMode.LIGHT) {
                PAAppShell(
                    appContainer = container,
                    currentThemeMode = ThemeMode.LIGHT,
                    onThemeModeSelected = {},
                    onReplayOnboarding = {},
                )
            }
        }

        composeRule.onNodeWithText("Planner").performClick()
        composeRule.waitUntil(5_000L) {
            composeRule.onAllNodesWithText("Walking").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Walking").assertIsDisplayed()
        composeRule.onNodeWithText("Studying").assertIsDisplayed()

        // Switch through Day, Week, Month views
        composeRule.onNodeWithText("Day").performClick()
        composeRule.onNodeWithText("Walking").assertIsDisplayed()
        composeRule.onNodeWithText("Studying").assertIsDisplayed()

        composeRule.onNodeWithText("Week").performClick()
        composeRule.onNodeWithText("Month").performClick()
        composeRule.onNodeWithText("Walking").assertIsDisplayed()
    }
}
