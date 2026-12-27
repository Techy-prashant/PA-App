package `in`.prashant.paapp.feature.onboarding

import androidx.lifecycle.SavedStateHandle
import `in`.prashant.paapp.core.data.model.PersonalGoal
import `in`.prashant.paapp.core.data.model.UserProfile
import `in`.prashant.paapp.core.data.profile.UserProfileRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class OnboardingViewModelTest {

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
    fun onboardingFlow_supportsSkippingValidationGoalsDefaultsAndPersistence() = runTest(testDispatcher) {
        val repo = InMemoryUserProfileRepository()
        val handle = SavedStateHandle()
        val viewModel = OnboardingViewModel(repo, handle)

        assertEquals(OnboardingStep.WELCOME, viewModel.uiState.value.step)

        viewModel.onNameChanged("Prashant")
        viewModel.nextStep {}
        assertEquals(OnboardingStep.PROFILE, viewModel.uiState.value.step)

        // Invalid age rejected
        viewModel.onAgeChanged("2")
        viewModel.nextStep {}
        assertNotNull(viewModel.uiState.value.validationError)
        assertEquals(OnboardingStep.PROFILE, viewModel.uiState.value.step)

        // Skipping clears optional invalid fields and advances
        viewModel.skipCurrentStep {}
        assertNull(viewModel.uiState.value.validationError)
        assertEquals("", viewModel.uiState.value.ageInput)
        assertEquals(OnboardingStep.ROUTINE, viewModel.uiState.value.step)

        viewModel.skipCurrentStep {}
        assertEquals(OnboardingStep.GOALS, viewModel.uiState.value.step)

        // Selecting movement & balanced schedule updates deterministic defaults
        viewModel.toggleGoal(PersonalGoal.MORE_MOVEMENT)
        viewModel.toggleGoal(PersonalGoal.BALANCED_SCHEDULE)
        assertEquals(8_000, viewModel.uiState.value.dailyStepGoal)
        assertEquals(45, viewModel.uiState.value.breakFrequencyMinutes)

        viewModel.nextStep {}
        assertEquals(OnboardingStep.PERMISSIONS, viewModel.uiState.value.step)

        var completionCallbackInvoked = false
        viewModel.skipCurrentStep { completionCallbackInvoked = true }
        advanceUntilIdle()

        assertTrue(completionCallbackInvoked)
        assertEquals(OnboardingStep.COMPLETE, viewModel.uiState.value.step)

        val persisted = repo.userProfile.first()
        assertTrue(persisted.onboardingCompleted)
        assertEquals("Prashant", persisted.preferredName)
        assertEquals(8_000, persisted.dailyStepGoal)
        assertEquals(45, persisted.breakFrequencyMinutes)

        // Process recreation restoration test using same SavedStateHandle
        val recreatedViewModel = OnboardingViewModel(repo, handle)
        assertEquals(OnboardingStep.COMPLETE, recreatedViewModel.uiState.value.step)
        assertEquals("Prashant", recreatedViewModel.uiState.value.preferredName)
    }

    private class InMemoryUserProfileRepository : UserProfileRepository {
        private val profile = MutableStateFlow(UserProfile())
        override val userProfile: Flow<UserProfile> = profile

        override suspend fun saveProfile(profile: UserProfile) {
            this.profile.value = profile
        }

        override suspend fun updateProfile(transform: (UserProfile) -> UserProfile) {
            profile.value = transform(profile.value)
        }

        override suspend fun clearProfileData(keepOnboardingCompleted: Boolean) {
            profile.value = UserProfile(onboardingCompleted = keepOnboardingCompleted)
        }
    }
}
