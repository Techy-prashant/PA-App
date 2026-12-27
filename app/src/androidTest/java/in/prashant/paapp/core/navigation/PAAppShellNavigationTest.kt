package `in`.prashant.paapp.core.navigation

import androidx.compose.runtime.getValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import `in`.prashant.paapp.core.design.PAAppTheme
import `in`.prashant.paapp.core.design.ThemeMode
import `in`.prashant.paapp.core.di.DefaultAppContainer
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class PAAppShellNavigationTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun navTab(label: String) =
        SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab) and hasText(label)

    @Test
    fun navigationTabsAndQuickCreateMenu_workCorrectly() {
        val container = DefaultAppContainer()

        composeRule.setContent {
            PAAppTheme(themeMode = ThemeMode.LIGHT) {
                PAAppShell(
                    appContainer = container,
                    currentThemeMode = ThemeMode.LIGHT,
                    onThemeModeSelected = {},
                )
            }
        }

        // Home is selected initially
        composeRule.onNode(navTab("Home")).assertIsSelected()
        composeRule.onNodeWithText("Good day").assertIsDisplayed()

        // Navigate to Planner
        composeRule.onNode(navTab("Planner")).performClick()
        composeRule.onNode(navTab("Planner")).assertIsSelected()
        composeRule.onNodeWithText("Your timetable is clear").assertIsDisplayed()

        // Navigate to Activity
        composeRule.onNode(navTab("Activity")).performClick()
        composeRule.onNode(navTab("Activity")).assertIsSelected()
        composeRule.onNodeWithText("No recorded activity").assertIsDisplayed()

        // Open floating '+' menu
        composeRule.onNodeWithContentDescription("Create new item").performClick()
        composeRule.onNode(hasText("Quick create") and isHeading()).assertIsDisplayed()
        composeRule.onNodeWithText("Task").assertIsDisplayed()
        composeRule.onNodeWithText("Gentle Reminder").assertIsDisplayed()
        composeRule.onNodeWithText("Focus Alarm").assertIsDisplayed()
        composeRule.onNodeWithText("Activity Session").assertIsDisplayed()
    }

    @Test
    fun profileSettingsSheet_allowsSwitchingThemes() {
        val container = DefaultAppContainer()

        composeRule.setContent {
            val mode by container.themeStateHolder.themeMode.collectAsStateWithLifecycle()
            PAAppTheme(themeMode = mode) {
                PAAppShell(
                    appContainer = container,
                    currentThemeMode = mode,
                    onThemeModeSelected = container.themeStateHolder::setThemeMode,
                )
            }
        }

        composeRule.onNodeWithContentDescription("Profile and settings").performClick()
        composeRule.onNodeWithText("Profile & settings").assertIsDisplayed()
        composeRule.onNodeWithText("Dark").performClick()
        assertEquals(ThemeMode.DARK, container.themeStateHolder.themeMode.value)

        composeRule.onNodeWithText("Light").performClick()
        assertEquals(ThemeMode.LIGHT, container.themeStateHolder.themeMode.value)
    }
}
