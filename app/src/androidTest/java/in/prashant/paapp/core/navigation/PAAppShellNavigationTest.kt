package `in`.prashant.paapp.core.navigation

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import `in`.prashant.paapp.MainViewModel
import `in`.prashant.paapp.AppThemeUiState
import `in`.prashant.paapp.core.data.FoundationShellRepository
import `in`.prashant.paapp.core.data.local.PAAppDatabase
import `in`.prashant.paapp.core.data.preferences.DataStoreUserPreferencesRepository
import `in`.prashant.paapp.core.data.preferences.UserPreferencesRepository
import `in`.prashant.paapp.core.data.repository.OfflineTaskRepository
import `in`.prashant.paapp.core.data.repository.TaskRepository
import `in`.prashant.paapp.core.design.PAAppTheme
import `in`.prashant.paapp.core.design.ThemeMode
import `in`.prashant.paapp.core.di.AppContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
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
        val prefsFile = File(tempFolder.newFolder("nav_prefs"), "nav_test.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(
            scope = dataStoreScope,
            produceFile = { prefsFile },
        )
        val prefsRepo = DataStoreUserPreferencesRepository(dataStore)
        val taskRepo = OfflineTaskRepository(database.taskDao())
        val shellRepo = FoundationShellRepository()

        testContainer = object : AppContainer {
            override val taskRepository: TaskRepository = taskRepo
            override val userPreferencesRepository: UserPreferencesRepository = prefsRepo
            override val foundationShellRepository: FoundationShellRepository = shellRepo
        }
    }

    @After
    fun tearDown() {
        database.close()
        dataStoreScope.cancel()
    }

    private fun navTab(label: String) =
        SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab) and hasText(label)

    @Test
    fun navigationTabsAndQuickCreateMenu_workCorrectly() {
        composeRule.setContent {
            PAAppTheme(themeMode = ThemeMode.LIGHT) {
                PAAppShell(
                    appContainer = testContainer,
                    currentThemeMode = ThemeMode.LIGHT,
                    onThemeModeSelected = {},
                )
            }
        }

        composeRule.onNode(navTab("Home")).assertIsSelected()
        composeRule.onNodeWithText("Good day").assertIsDisplayed()

        composeRule.onNode(navTab("Planner")).performClick()
        composeRule.onNode(navTab("Planner")).assertIsSelected()
        composeRule.onNodeWithText("Your timetable is clear").assertIsDisplayed()

        composeRule.onNode(navTab("Activity")).performClick()
        composeRule.onNode(navTab("Activity")).assertIsSelected()
        composeRule.onNodeWithText("No recorded activity").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Create new item").performClick()
        composeRule.onNode(hasText("Quick create") and isHeading()).assertIsDisplayed()
        composeRule.onNodeWithText("Task").assertIsDisplayed()
        composeRule.onNodeWithText("Gentle Reminder").assertIsDisplayed()
        composeRule.onNodeWithText("Focus Alarm").assertIsDisplayed()
        composeRule.onNodeWithText("Activity Session").assertIsDisplayed()
    }

    @Test
    fun profileSettingsSheet_persistsThemeSelectionInDataStore() {
        val viewModel = MainViewModel(testContainer.userPreferencesRepository)

        composeRule.setContent {
            val state by viewModel.themeState.collectAsStateWithLifecycle()
            if (state is AppThemeUiState.Ready) {
                val mode = (state as AppThemeUiState.Ready).themeMode
                PAAppTheme(themeMode = mode) {
                    PAAppShell(
                        appContainer = testContainer,
                        currentThemeMode = mode,
                        onThemeModeSelected = viewModel::setThemeMode,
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
        composeRule.onNodeWithText("Profile & settings").assertIsDisplayed()

        composeRule.onNodeWithText("Dark").performClick()
        composeRule.waitForIdle()

        runBlocking {
            val persisted = testContainer.userPreferencesRepository.themeMode.first()
            assertEquals(ThemeMode.DARK, persisted)
        }
    }
}
