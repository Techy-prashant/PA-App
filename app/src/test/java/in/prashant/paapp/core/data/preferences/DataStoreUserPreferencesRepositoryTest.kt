package `in`.prashant.paapp.core.data.preferences

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import `in`.prashant.paapp.core.data.model.GeoPoint
import `in`.prashant.paapp.core.design.ThemeMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class DataStoreUserPreferencesRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun themePreference_defaultsToSystemAndPersistsAcrossInstances() = runTest {
        val prefsFile = File(tempFolder.newFolder("prefs"), "test_user.preferences_pb")

        val scope1 = CoroutineScope(StandardTestDispatcher(testScheduler) + SupervisorJob())
        val dataStore1 = PreferenceDataStoreFactory.create(
            scope = scope1,
            produceFile = { prefsFile },
        )
        val repository1 = DataStoreUserPreferencesRepository(dataStore1)

        assertEquals(ThemeMode.SYSTEM, repository1.themeMode.first())

        repository1.setThemeMode(ThemeMode.DARK)
        assertEquals(ThemeMode.DARK, repository1.themeMode.first())
        scope1.cancel()

        // Simulate app restart with a fresh DataStore instance reading the same file
        val scope2 = CoroutineScope(StandardTestDispatcher(testScheduler) + SupervisorJob())
        val dataStore2 = PreferenceDataStoreFactory.create(
            scope = scope2,
            produceFile = { prefsFile },
        )
        val repository2 = DataStoreUserPreferencesRepository(dataStore2)

        assertEquals(ThemeMode.DARK, repository2.themeMode.first())

        repository2.setThemeMode(ThemeMode.LIGHT)
        assertEquals(ThemeMode.LIGHT, repository2.themeMode.first())
        scope2.cancel()
    }

    @Test
    fun homeReferenceLocation_savesOncePersistsRecalibratesAndClears() = runTest {
        val prefsFile = File(tempFolder.newFolder("prefs_loc"), "test_loc.preferences_pb")

        val scope1 = CoroutineScope(StandardTestDispatcher(testScheduler) + SupervisorJob())
        val ds1 = PreferenceDataStoreFactory.create(scope = scope1, produceFile = { prefsFile })
        val repo1 = DataStoreUserPreferencesRepository(ds1)

        assertNull(repo1.homeReferenceLocation.first())

        val initialHome = GeoPoint(28.6139, 77.2090)
        val secondMove = GeoPoint(28.6500, 77.2500)
        assertEquals(initialHome, repo1.saveHomeReferenceIfUnset(initialHome))
        // Subsequent call must NOT overwrite already saved reference
        assertEquals(initialHome, repo1.saveHomeReferenceIfUnset(secondMove))
        assertEquals(initialHome, repo1.homeReferenceLocation.first())
        scope1.cancel()

        // Reload in new DataStore instance (restart simulation)
        val scope2 = CoroutineScope(StandardTestDispatcher(testScheduler) + SupervisorJob())
        val ds2 = PreferenceDataStoreFactory.create(scope = scope2, produceFile = { prefsFile })
        val repo2 = DataStoreUserPreferencesRepository(ds2)
        assertEquals(initialHome, repo2.homeReferenceLocation.first())

        // Explicit recalibration updates reference
        repo2.setHomeReferenceLocation(secondMove)
        assertEquals(secondMove, repo2.homeReferenceLocation.first())

        // Clear removes persisted reference
        repo2.clearHomeReferenceLocation()
        assertNull(repo2.homeReferenceLocation.first())
        scope2.cancel()
    }
}
