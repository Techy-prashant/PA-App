package `in`.prashant.paapp.feature.privacy

import android.content.Context
import android.content.res.Configuration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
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
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.LocalDate

class PrivacyAndAdaptiveUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var database: PAAppDatabase
    private lateinit var scope: CoroutineScope
    private lateinit var container: AppContainer

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, PAAppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        val dir = tempFolder.newFolder("privacy_adaptive_ui")
        val prefsRepo = DataStoreUserPreferencesRepository(
            PreferenceDataStoreFactory.create(scope = scope) { File(dir, "prefs.preferences_pb") },
        )
        val profileRepo = DataStoreUserProfileRepository(
            PreferenceDataStoreFactory.create(scope = scope) { File(dir, "profile.preferences_pb") },
        )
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
        val backupMgr = PAAppBackupDataManager(
            taskRepository = taskRepo,
            reminderRepository = reminderRepo,
            focusAlarmRepository = alarmRepo,
            activityRepository = activityRepo,
            userProfileRepository = profileRepo,
            userPreferencesRepository = prefsRepo,
            sessionController = tracker,
        )
        runBlocking {
            profileRepo.saveProfile(UserProfile(preferredName = "Prashant", onboardingCompleted = true))
            taskRepo.createTask("Adaptive check task", scheduledDate = LocalDate.now())
        }
        container = object : AppContainer {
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
            override val backupDataManager: PAAppBackupDataManager = backupMgr
        }
    }

    @After
    fun tearDown() {
        database.close()
        scope.cancel()
    }

    @Test
    fun privacyCentre_displaysOfflinePoliciesAndExportControls() {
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

        composeRule.onNodeWithContentDescription("Profile and settings").performClick()
        composeRule.onNodeWithText("Access & Data").performClick()

        composeRule.onNodeWithText("Export JSON").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Import JSON").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Privacy Policy").performScrollTo().performClick()
        composeRule.onNodeWithText("Local-first by default").assertIsDisplayed()
        composeRule.onNodeWithText("Close").performClick()

        composeRule.onNodeWithText("Terms of Use").performScrollTo().performClick()
        composeRule.onNodeWithText("Non-medical fitness estimates").assertIsDisplayed()
        composeRule.onNodeWithText("Close").performClick()
    }

    @Test
    fun expandedTablet_andLargeFontScale_renderBothPanesWithoutOverflow() {
        composeRule.setContent {
            val baseDensity = LocalDensity.current
            val expandedDensity = Density(density = baseDensity.density, fontScale = 1.5f)
            val tabletConfig = Configuration(LocalConfiguration.current).apply {
                screenWidthDp = 1000
                screenHeightDp = 700
            }
            CompositionLocalProvider(
                LocalDensity provides expandedDensity,
                LocalConfiguration provides tabletConfig,
            ) {
                PAAppTheme(themeMode = ThemeMode.LIGHT) {
                    Box(modifier = Modifier.size(width = 1000.dp, height = 700.dp)) {
                        PAAppShell(
                            appContainer = container,
                            currentThemeMode = ThemeMode.LIGHT,
                            onThemeModeSelected = {},
                            onReplayOnboarding = {},
                        )
                    }
                }
            }
        }

        composeRule.onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))
            .assertCountEquals(3)
        composeRule.onNodeWithText("ACHIEVED").assertIsDisplayed()
        composeRule.onNodeWithText("Adaptive check task").assertIsDisplayed()
    }

    @Test
    fun personalisationControls_timeFormatAndBuiltInAlarmTone_persistAcrossSettings() {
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

        composeRule.onNodeWithContentDescription("Profile and settings").performClick()
        composeRule.onNodeWithText("24h").performScrollTo().performClick()

        composeRule.onNodeWithText("Alerts & Sound").performScrollTo().performClick()
        composeRule.onNodeWithContentDescription("Alarm tone: Morning Bell").performScrollTo().performClick()
        composeRule.onNodeWithText("Morning Bell (Built-in)").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("85%").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Vibrate while ringing").performScrollTo().assertIsDisplayed()
    }
}
