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
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import `in`.prashant.paapp.AppThemeUiState
import `in`.prashant.paapp.MainViewModel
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
    fun navigationTabsAndQuickCreateTaskFlow_createEditCompleteAndDeleteTask() {
        composeRule.setContent {
            PAAppTheme(themeMode = ThemeMode.LIGHT) {
                PAAppShell(
                    appContainer = testContainer,
                    currentThemeMode = ThemeMode.LIGHT,
                    onThemeModeSelected = {},
                )
            }
        }

        // Initial Home state
        composeRule.onNode(navTab("Home")).assertIsSelected()
        composeRule.onNodeWithText("No tasks scheduled for today").assertIsDisplayed()

        // Planner empty state
        composeRule.onNode(navTab("Planner")).performClick()
        composeRule.onNode(navTab("Planner")).assertIsSelected()
        composeRule.onNodeWithText("Your planner is clear").assertIsDisplayed()

        // Quick Create -> Task opens real task creation sheet
        composeRule.onNodeWithContentDescription("Create new item").performClick()
        composeRule.onNode(hasText("Quick create") and isHeading()).assertIsDisplayed()
        composeRule.onNodeWithText("Task").performClick()
        composeRule.onNode(hasText("New task") and isHeading()).assertIsDisplayed()

        // Blank title validation
        composeRule.onNodeWithText("Save task").performClick()
        composeRule.onNodeWithText("Please enter a task title.").assertIsDisplayed()

        // Save valid task
        composeRule.onNodeWithText("Task title").performTextInput("Buy groceries")
        composeRule.onNodeWithText("Save task").performClick()
        composeRule.waitForIdle()

        // Verify in Planner and on Home
        composeRule.onNodeWithText("Buy groceries").assertIsDisplayed()
        composeRule.onNode(navTab("Home")).performClick()
        composeRule.onNodeWithText("0 of 1 tasks completed today").assertIsDisplayed()
        composeRule.onNodeWithText("Buy groceries").assertIsDisplayed()

        // Complete task from Home and verify progress updates
        composeRule.onNodeWithContentDescription("Mark Buy groceries completed").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("1 of 1 tasks completed today").assertIsDisplayed()

        // Open task in Planner to edit and delete with confirmation
        composeRule.onNode(navTab("Planner")).performClick()
        composeRule.onNodeWithText("Buy groceries").performClick()
        composeRule.onNode(hasText("Edit task") and isHeading()).assertIsDisplayed()
        composeRule.onNodeWithText("Task title").performTextClearance()
        composeRule.onNodeWithText("Task title").performTextInput("Buy fresh groceries")
        composeRule.onNodeWithText("Save changes").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Buy fresh groceries").assertIsDisplayed()
        composeRule.onNodeWithText("Buy fresh groceries").performClick()
        composeRule.onNodeWithContentDescription("Delete task").performClick()
        composeRule.onNodeWithText("Delete task?").assertIsDisplayed()
        composeRule.onNodeWithText("Delete").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Your planner is clear").assertIsDisplayed()

        // Activity tab still works cleanly
        composeRule.onNode(navTab("Activity")).performClick()
        composeRule.onNode(navTab("Activity")).assertIsSelected()
        composeRule.onNodeWithText("No recorded activity").assertIsDisplayed()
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
            val persisted = withTimeout(5_000) {
                testContainer.userPreferencesRepository.themeMode.first { it == ThemeMode.DARK }
            }
            assertEquals(ThemeMode.DARK, persisted)
        }
    }
}
