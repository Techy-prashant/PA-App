package `in`.prashant.paapp

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import `in`.prashant.paapp.core.data.preferences.DataStoreUserPreferencesRepository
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
    fun themeState_emitsLoadingThenRestoredThemeAndPersistsUpdates() = runTest(testDispatcher) {
        val prefsFile = File(tempFolder.newFolder("vm_prefs"), "vm_test.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { prefsFile },
        )
        val repository = DataStoreUserPreferencesRepository(dataStore)
        repository.setThemeMode(ThemeMode.DARK)

        val viewModel = MainViewModel(repository)
        assertEquals(AppThemeUiState.Loading, viewModel.themeState.value)

        val ready = viewModel.themeState.first { it is AppThemeUiState.Ready }
        assertEquals(AppThemeUiState.Ready(ThemeMode.DARK), ready)

        viewModel.setThemeMode(ThemeMode.LIGHT)
        advanceUntilIdle()
        assertEquals(AppThemeUiState.Ready(ThemeMode.LIGHT), viewModel.themeState.value)
        assertEquals(ThemeMode.LIGHT, repository.themeMode.first())
    }
}
