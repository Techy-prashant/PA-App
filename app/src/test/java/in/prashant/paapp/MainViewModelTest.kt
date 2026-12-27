package `in`.prashant.paapp

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import `in`.prashant.paapp.core.data.model.UserProfile
import `in`.prashant.paapp.core.data.preferences.DataStoreUserPreferencesRepository
import `in`.prashant.paapp.core.data.profile.DataStoreUserProfileRepository
import `in`.prashant.paapp.core.design.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModelTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun launchState_emitsLoadingThenReadyWithThemeAndOnboardingState() = runTest(testDispatcher) {
        val dir = tempFolder.newFolder("vm_prefs")
        val themeDs = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { File(dir, "theme.preferences_pb") },
        )
        val profileDs = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { File(dir, "profile.preferences_pb") },
        )
        val prefsRepo = DataStoreUserPreferencesRepository(themeDs)
        val profileRepo = DataStoreUserProfileRepository(profileDs)
        prefsRepo.setThemeMode(ThemeMode.DARK)

        val viewModel = MainViewModel(prefsRepo, profileRepo)
        assertEquals(AppThemeUiState.Loading, viewModel.themeState.value)

        val readyFirstLaunch = viewModel.themeState.first { it is AppThemeUiState.Ready } as AppThemeUiState.Ready
        assertEquals(ThemeMode.DARK, readyFirstLaunch.themeMode)
        assertTrue(readyFirstLaunch.showOnboarding)

        profileRepo.saveProfile(UserProfile(preferredName = "Prashant", onboardingCompleted = true))
        advanceUntilIdle()

        val afterOnboarding = viewModel.themeState.first {
            it is AppThemeUiState.Ready && !it.showOnboarding
        } as AppThemeUiState.Ready
        assertFalse(afterOnboarding.showOnboarding)
        assertEquals("Prashant", afterOnboarding.userProfile.preferredName)

        viewModel.setThemeMode(ThemeMode.LIGHT)
        advanceUntilIdle()
        assertEquals(ThemeMode.LIGHT, prefsRepo.themeMode.first())
    }
}
