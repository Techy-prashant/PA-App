package `in`.prashant.paapp.feature.activity

import android.content.Context
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import `in`.prashant.paapp.core.activity.ActivitySessionTracker
import `in`.prashant.paapp.core.activity.StepSensorAvailability
import `in`.prashant.paapp.core.activity.StepSensorMonitor
import `in`.prashant.paapp.core.data.FoundationShellRepository
import `in`.prashant.paapp.core.data.local.PAAppDatabase
import `in`.prashant.paapp.core.data.model.ActivitySessionStatus
import `in`.prashant.paapp.core.data.model.GeoPoint
import `in`.prashant.paapp.core.data.model.LocationFix
import `in`.prashant.paapp.core.data.model.LocationPrecision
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
import `in`.prashant.paapp.core.scheduling.NoOpReminderAlarmScheduler
import `in`.prashant.paapp.core.scheduling.ReminderAlarmScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

class ActivityTrackingUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var context: Context
    private lateinit var database: PAAppDatabase
    private lateinit var dataStoreScope: CoroutineScope
    private lateinit var activityRepo: OfflineActivityRepository
    private lateinit var profileRepo: DataStoreUserProfileRepository
    private lateinit var stepFlow: MutableSharedFlow<Int>
    private lateinit var tracker: ActivitySessionTracker
    private lateinit var appContainer: AppContainer
    private var nowMillis = System.currentTimeMillis()

    private val testClock = object : Clock() {
        override fun getZone(): ZoneId = ZoneId.systemDefault()
        override fun withZone(zone: ZoneId?): Clock = this
        override fun instant(): Instant = Instant.ofEpochMilli(nowMillis)
    }

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, PAAppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dataStoreScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        val dir = tempFolder.newFolder("activity_ui_prefs")
        val prefsDs = PreferenceDataStoreFactory.create(
            scope = dataStoreScope,
            produceFile = { File(dir, "prefs.preferences_pb") },
        )
        val profileDs = PreferenceDataStoreFactory.create(
            scope = dataStoreScope,
            produceFile = { File(dir, "profile.preferences_pb") },
        )
        profileRepo = DataStoreUserProfileRepository(profileDs)
        runBlocking {
            profileRepo.saveProfile(
                UserProfile(
                    preferredName = "Prashant",
                    weightKg = 70f,
                    dailyDistanceGoalKm = 4.0f,
                    onboardingCompleted = true,
                ),
            )
        }
        activityRepo = OfflineActivityRepository(database.activitySessionDao(), clock = testClock)
        stepFlow = MutableSharedFlow(extraBufferCapacity = 16)
        val stepMonitor = object : StepSensorMonitor {
            override fun availability(): StepSensorAvailability = StepSensorAvailability.AVAILABLE
            override fun observeStepIncrements(): Flow<Int> = stepFlow
        }
        tracker = ActivitySessionTracker(
            context = context,
            activityRepository = activityRepo,
            userProfileRepository = profileRepo,
            stepSensorMonitor = stepMonitor,
            clock = testClock,
            startServiceHandler = { _, _ -> },
            stopServiceHandler = { _, _ -> },
            cancelNotificationHandler = {},
            hasLocationPermission = { false },
            isLocationServicesEnabled = { false },
        )
        val taskRepo = OfflineTaskRepository(database.taskDao(), database.taskOccurrenceDao())
        val reminderRepo = OfflineReminderRepository(database.reminderDao())
        val alarmRepo = OfflineFocusAlarmRepository(database.focusAlarmDao())
        val prefsRepo = DataStoreUserPreferencesRepository(prefsDs)

        appContainer = object : AppContainer {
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
    fun startPauseResumeFinish_persistsAcrossRestart_andShowsHistoryDetailAndDelete() {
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

        // Activity GPS tracking lives strictly in the Activity tab (Quick Create -> Activity Session opens Calendar Event)
        composeRule.onNodeWithContentDescription("Create new item").performClick()
        assertEquals(0, composeRule.onAllNodesWithText("Soon").fetchSemanticsNodes().size)
        composeRule.onNodeWithText("Activity Session").assertIsDisplayed()
        composeRule.onNodeWithText("Calendar").assertIsDisplayed()
        composeRule.onNodeWithText("Activity Session").performClick()
        composeRule.onNodeWithText("New activity session").assertIsDisplayed()
        composeRule.onNodeWithText("Cancel").performScrollTo().performClick()
        composeRule.onNodeWithContentDescription("Activity").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("No recorded activity").performScrollTo().assertIsDisplayed()

        // Start a walk session
        composeRule.onNodeWithText("Start walk").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithText("Walk · Live").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Walk · Live").assertIsDisplayed()

        // Simulate recorded steps & pause + restart recovery
        runBlocking {
            tracker.recordStepIncrement(850)
            nowMillis += 90_000L
            tracker.pauseSession()
        }
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithText("Walk · Paused").fetchSemanticsNodes().isNotEmpty()
        }

        // Simulate app restart by constructing a new tracker backed by the same database
        val restartedTracker = ActivitySessionTracker(
            context = context,
            activityRepository = activityRepo,
            userProfileRepository = profileRepo,
            stepSensorMonitor = appContainer.stepSensorMonitor,
            clock = testClock,
            startServiceHandler = { _, _ -> },
            stopServiceHandler = { _, _ -> },
            cancelNotificationHandler = {},
            hasLocationPermission = { false },
            isLocationServicesEnabled = { false },
        )
        runBlocking {
            val recovered = restartedTracker.trackingState.first { it.activeSession != null }.activeSession!!
            assertEquals(ActivitySessionStatus.PAUSED, recovered.status)
            assertEquals(90_000L, recovered.activeDurationMillis)
            assertEquals(850, recovered.stepsCount)
        }

        // Resume & Finish via UI
        composeRule.onNodeWithText("Resume").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithText("Walk · Live").fetchSemanticsNodes().isNotEmpty()
        }
        nowMillis += 60_000L
        composeRule.onNodeWithText("Finish").performClick()
        composeRule.waitForIdle()

        // Completed session appears in Daily History + Weekly + Monthly summaries
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithText("1 sessions").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Week").performScrollTo().performClick()
        composeRule.onNodeWithText("1 sessions").assertIsDisplayed()
        composeRule.onNodeWithText("Month").performScrollTo().performClick()
        composeRule.onNodeWithText("1 sessions").assertIsDisplayed()
        composeRule.onNodeWithText("Day").performScrollTo().performClick()

        // Open Session Detail & Delete with confirmation (nudge row cleanly above the floating bottom dock)
        val lazyList = composeRule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
        lazyList.performScrollToNode(hasContentDescription("View Walk session details"))
        lazyList.performTouchInput { swipeUp(startY = bottom * 0.7f, endY = bottom * 0.35f) }
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("View Walk session details").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Walk session").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNode(hasText("Walk session") and isHeading()).assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Delete activity session").performClick()
        composeRule.onNodeWithText("Delete activity session?").assertIsDisplayed()
        composeRule.onNodeWithText("Delete").performClick()
        composeRule.waitForIdle()

        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithText("No recorded activity").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("No recorded activity").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun routeStorageAndRetrieval_handlesPermissionDeniedAndDistanceCalculation() = runBlocking {
        val id = activityRepo.startSession(
            activityType = `in`.prashant.paapp.core.data.model.ActivityType.RUNNING,
            routeTrackingEnabled = true,
            stepsAvailable = false,
            accuracyNote = "GPS route",
        )
        val base = 1_766_900_000_000L
        nowMillis = base + 5_000L
        tracker.appendRouteFix(
            LocationFix(GeoPoint(28.6315, 77.2167), accuracyMeters = 10f, timestampMillis = base + 5_000L, precision = LocationPrecision.PRECISE),
            speedMps = 2.5f,
        )
        nowMillis = base + 45_000L
        tracker.appendRouteFix(
            LocationFix(GeoPoint(28.6335, 77.2167), accuracyMeters = 9f, timestampMillis = base + 45_000L, precision = LocationPrecision.PRECISE),
            speedMps = 2.8f,
        )
        // Rejected inaccurate fix must not corrupt distance or route
        nowMillis = base + 50_000L
        tracker.appendRouteFix(
            LocationFix(GeoPoint(28.6500, 77.2500), accuracyMeters = 600f, timestampMillis = base + 50_000L, precision = LocationPrecision.PRECISE),
            speedMps = 1.0f,
        )

        val stored = activityRepo.getSession(id)
        assertNotNull(stored)
        assertTrue(stored!!.distanceKm in 0.20..0.25)
        val pts = activityRepo.getRoutePoints(id)
        assertEquals(2, pts.size)
        tracker.finishSession()
    }

    @Test
    fun permissionDenied_andUnavailableStepSensor_allowTimerSessionWithHonestStatus() {
        val unavailableMonitor = `in`.prashant.paapp.core.activity.NoOpStepSensorMonitor(
            StepSensorAvailability.HARDWARE_UNAVAILABLE,
        )
        val limitedTracker = ActivitySessionTracker(
            context = context,
            activityRepository = activityRepo,
            userProfileRepository = profileRepo,
            stepSensorMonitor = unavailableMonitor,
            clock = testClock,
            startServiceHandler = { _, _ -> },
            stopServiceHandler = { _, _ -> },
            cancelNotificationHandler = {},
            hasLocationPermission = { false },
            isLocationServicesEnabled = { false },
        )
        val limitedContainer = object : AppContainer by appContainer {
            override val stepSensorMonitor: StepSensorMonitor = unavailableMonitor
            override val activitySessionTracker: ActivitySessionTracker = limitedTracker
        }

        composeRule.setContent {
            PAAppTheme(themeMode = ThemeMode.LIGHT) {
                PAAppShell(
                    appContainer = limitedContainer,
                    currentThemeMode = ThemeMode.LIGHT,
                    onThemeModeSelected = {},
                    onReplayOnboarding = {},
                )
            }
        }

        composeRule.onNodeWithContentDescription("Activity").performClick()
        composeRule.onNodeWithText("Steps: Unavailable").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Start walk").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithText("Timer local").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Steps unavailable").assertIsDisplayed()
        composeRule.onNodeWithText("Finish").performClick()
        composeRule.waitForIdle()
    }
}
