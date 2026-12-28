package `in`.prashant.paapp.feature.home

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import `in`.prashant.paapp.core.data.model.ProfileAvatar
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import `in`.prashant.paapp.core.data.FoundationShellRepository
import `in`.prashant.paapp.core.data.local.PAAppDatabase
import `in`.prashant.paapp.core.data.model.DailyGoalType
import `in`.prashant.paapp.core.data.model.LocalDataRetention
import `in`.prashant.paapp.core.data.model.PlannerNotificationType
import `in`.prashant.paapp.core.data.model.UserProfile
import `in`.prashant.paapp.core.data.profile.DataStoreUserProfileRepository
import `in`.prashant.paapp.core.data.repository.OfflineTaskRepository
import `in`.prashant.paapp.core.design.PAAppTheme
import `in`.prashant.paapp.core.design.ThemeMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.LocalDate

class HomeDashboardAndProfileSettingsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var database: PAAppDatabase
    private lateinit var dataStoreScope: CoroutineScope
    private lateinit var profileRepo: DataStoreUserProfileRepository
    private lateinit var taskRepo: OfflineTaskRepository
    private lateinit var homeViewModel: HomeViewModel

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, PAAppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dataStoreScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        val dsFile = File(tempFolder.newFolder("home_dash_test"), "profile.preferences_pb")
        profileRepo = DataStoreUserProfileRepository(
            PreferenceDataStoreFactory.create(
                scope = dataStoreScope,
                produceFile = { dsFile },
            ),
        )
        taskRepo = OfflineTaskRepository(database.taskDao())

        runBlocking {
            profileRepo.saveProfile(
                UserProfile(
                    preferredName = "Prashant",
                    onboardingCompleted = true,
                    dailyStepGoal = 6_000,
                ),
            )
            taskRepo.createTask(
                title = "Read paper",
                description = "",
                scheduledDate = LocalDate.now(),
                scheduledTime = null,
            )
        }

        homeViewModel = HomeViewModel(
            taskRepository = taskRepo,
            userProfileRepository = profileRepo,
            shellRepository = FoundationShellRepository(),
        )
    }

    @After
    fun tearDown() {
        database.close()
        dataStoreScope.cancel()
    }

    @Test
    fun homeMapAndInteractiveWidgets_andCreativeProfileSettings_persistUpdates() {
        composeRule.setContent {
            val state = homeViewModel.uiState.collectAsStateWithLifecycle()
            PAAppTheme(themeMode = ThemeMode.LIGHT) {
                HomeScreen(
                    uiState = state.value,
                    currentThemeMode = ThemeMode.LIGHT,
                    onThemeModeSelected = {},
                    onSaveProfileEdits = homeViewModel::updateProfile,
                    onRefreshLocalContext = {},
                    onReplayOnboarding = {},
                    onDeleteProfileData = homeViewModel::deleteProfileData,
                    onToggleTaskCompletion = homeViewModel::toggleItemCompletion,
                    onTaskClick = {},
                    onQuickAddTask = {},
                    onNavigateToPlanner = {},
                    onNavigateToActivity = {},
                )
            }
        }

        // Verify topmost 2D map, mode pills, animated Planner & Activity widgets, and next task
        composeRule.waitUntil(timeoutMillis = 5_000) {
            runCatching {
                composeRule.onNodeWithText("Walk").assertIsDisplayed()
            }.isSuccess
        }
        composeRule.onNodeWithText("Run").assertIsDisplayed()
        composeRule.onNodeWithText("Ride").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithText("Mountain View").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithText("Enable location").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithText("ACHIEVED").assertIsDisplayed()
        composeRule.onNodeWithText("0/1").assertIsDisplayed()
        composeRule.onNodeWithText("STEPS").assertIsDisplayed()
        composeRule.onNodeWithText("Read paper").assertIsDisplayed()

        // Tap Activity widget to flip between Steps and Distance (km)
        composeRule.onNodeWithText("STEPS").performClick()
        composeRule.onNodeWithText("KM").assertIsDisplayed()

        // Open Profile & Settings studio
        composeRule.onNodeWithContentDescription("Profile and settings").performClick()

        // Open full 28-avatar gallery, inspect original human portraits ("People"), then pick Fox ("Animals")
        composeRule.onNodeWithText("Browse (28)").performScrollTo().performClick()
        composeRule.onNodeWithText("People").performClick()
        composeRule.onNodeWithText("Maya").assertIsDisplayed()
        composeRule.onNodeWithText("Animals").performClick()
        composeRule.onNodeWithText("Fox").performClick()

        // Switch daily target to Distance (km) and choose 8 km preset, then tap Update profile
        composeRule.onNodeWithText("Distance").performScrollTo().performClick()
        composeRule.onNodeWithText("8 km").performScrollTo().performClick()
        composeRule.onNodeWithText("Update profile").performScrollTo().performClick()

        // Switch to Alerts & Sound tab and configure Planner notification type
        composeRule.onNodeWithText("Alerts & Sound").performScrollTo().performClick()
        composeRule.onNodeWithText("Priority ping").performScrollTo().performClick()
        composeRule.onNodeWithText("Alarm notification").assertIsDisplayed()

        // Switch to Access & Data tab and select 2 years retention
        composeRule.onNodeWithText("Access & Data").performScrollTo().performClick()
        composeRule.onNodeWithText("2 years").performScrollTo().performClick()

        runBlocking {
            val updated = withTimeout(5_000) {
                profileRepo.userProfile.first {
                    it.avatar == ProfileAvatar.FOREST_FOX &&
                        it.dailyGoalType == DailyGoalType.DISTANCE_KM &&
                        it.dailyDistanceGoalKm == 8.0f &&
                        it.plannerNotificationType == PlannerNotificationType.PRIORITY_PING &&
                        it.localDataRetention == LocalDataRetention.TWO_YEARS
                }
            }
            assertEquals(ProfileAvatar.FOREST_FOX, updated.avatar)
            assertEquals(DailyGoalType.DISTANCE_KM, updated.dailyGoalType)
            assertEquals(8.0f, updated.dailyDistanceGoalKm, 0.01f)
            assertEquals(LocalDataRetention.TWO_YEARS, updated.localDataRetention)
        }
    }
}
