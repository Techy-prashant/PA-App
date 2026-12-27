package `in`.prashant.paapp.core.data.profile

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import `in`.prashant.paapp.core.data.model.ActivityPreference
import `in`.prashant.paapp.core.data.model.MeasurementSystem
import `in`.prashant.paapp.core.data.model.PersonalGoal
import `in`.prashant.paapp.core.data.model.ProfileAvatar
import `in`.prashant.paapp.core.data.model.UserProfile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.DayOfWeek
import java.time.LocalTime

@OptIn(ExperimentalCoroutinesApi::class)
class DataStoreUserProfileRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun profilePersistence_savesRestoresEditsAndDeletesCleanly() = runTest {
        val prefsFile = File(tempFolder.newFolder("profile_prefs"), "profile.preferences_pb")

        val scope1 = CoroutineScope(StandardTestDispatcher(testScheduler) + SupervisorJob())
        val dataStore1 = PreferenceDataStoreFactory.create(scope = scope1, produceFile = { prefsFile })
        val repo1 = DataStoreUserProfileRepository(dataStore1)

        val initial = repo1.userProfile.first()
        assertFalse(initial.onboardingCompleted)
        assertEquals("", initial.preferredName)
        assertEquals(UserProfile.DEFAULT_STEP_GOAL, initial.dailyStepGoal)

        val savedProfile = UserProfile(
            preferredName = "Prashant",
            avatar = ProfileAvatar.RUNNER_PIP,
            age = 26,
            heightCm = 175f,
            weightKg = 70f,
            measurementSystem = MeasurementSystem.METRIC,
            dailyStepGoal = 8_000,
            wakeUpTime = LocalTime.of(6, 30),
            sleepTime = LocalTime.of(22, 45),
            workStartTime = LocalTime.of(9, 30),
            workEndTime = LocalTime.of(18, 0),
            activeWeekDays = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY),
            breakFrequencyMinutes = 45,
            personalGoals = setOf(PersonalGoal.MORE_MOVEMENT, PersonalGoal.BALANCED_SCHEDULE),
            activityPreferences = setOf(ActivityPreference.WALKING, ActivityPreference.RUNNING),
            onboardingCompleted = true,
        )
        repo1.saveProfile(savedProfile)
        scope1.cancel()

        // Simulate app restart with fresh repository reading same file
        val scope2 = CoroutineScope(StandardTestDispatcher(testScheduler) + SupervisorJob())
        val dataStore2 = PreferenceDataStoreFactory.create(scope = scope2, produceFile = { prefsFile })
        val repo2 = DataStoreUserProfileRepository(dataStore2)

        val restored = repo2.userProfile.first()
        assertTrue(restored.onboardingCompleted)
        assertEquals("Prashant", restored.preferredName)
        assertEquals(ProfileAvatar.RUNNER_PIP, restored.avatar)
        assertEquals(26, restored.age)
        assertEquals(8_000, restored.dailyStepGoal)
        assertEquals(45, restored.breakFrequencyMinutes)
        assertEquals(setOf(PersonalGoal.MORE_MOVEMENT, PersonalGoal.BALANCED_SCHEDULE), restored.personalGoals)

        // Edit profile
        repo2.updateProfile { it.copy(preferredName = "Alex", dailyStepGoal = 10_000) }
        val edited = repo2.userProfile.first()
        assertEquals("Alex", edited.preferredName)
        assertEquals(10_000, edited.dailyStepGoal)

        // Delete personal profile data while keeping onboarding completed
        repo2.clearProfileData(keepOnboardingCompleted = true)
        val cleared = repo2.userProfile.first()
        assertTrue(cleared.onboardingCompleted)
        assertEquals("", cleared.preferredName)
        assertNull(cleared.age)
        assertNull(cleared.heightCm)
        assertNull(cleared.weightKg)
        assertTrue(cleared.personalGoals.isEmpty())
        scope2.cancel()
    }
}
