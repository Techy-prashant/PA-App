package `in`.prashant.paapp.core.data.repository

import `in`.prashant.paapp.core.data.FoundationShellRepository
import `in`.prashant.paapp.core.data.local.TaskDao
import `in`.prashant.paapp.core.data.local.TaskEntity
import `in`.prashant.paapp.core.data.model.UserProfile
import `in`.prashant.paapp.core.data.profile.PersonalisationDefaults
import `in`.prashant.paapp.core.data.profile.UserProfileRepository
import `in`.prashant.paapp.feature.home.HomeViewModel
import `in`.prashant.paapp.feature.planner.PlannerFilter
import `in`.prashant.paapp.feature.planner.PlannerViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class OfflineTaskRepositoryAndViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val fixedClock: Clock = Clock.fixed(
        Instant.parse("2026-12-27T09:00:00Z"),
        ZoneOffset.UTC,
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test(expected = IllegalArgumentException::class)
    fun createTask_rejectsBlankTitle() = runTest(testDispatcher) {
        val repository = OfflineTaskRepository(FakeTaskDao(), fixedClock)
        repository.createTask(
            title = "   ",
            scheduledDate = LocalDate.of(2026, 12, 27),
        )
    }

    @Test
    fun homeAndPlannerViewModels_reflectTasksAndPersonalisedProfile() = runTest(testDispatcher) {
        val dao = FakeTaskDao()
        val repository = OfflineTaskRepository(dao, fixedClock)
        val profileRepo = FakeUserProfileRepository()
        val shellRepository = FoundationShellRepository()
        val today = LocalDate.now(fixedClock)
        val tomorrow = today.plusDays(1)
        val yesterday = today.minusDays(1)

        val homeViewModel = HomeViewModel(repository, profileRepo, shellRepository, fixedClock)
        val plannerViewModel = PlannerViewModel(repository, shellRepository, fixedClock)

        // Missing profile info still yields a clean greeting and defaults
        val homeNoName = homeViewModel.uiState.first { !it.isLoading }
        val expectedBaseGreeting = PersonalisationDefaults.buildPersonalGreeting(
            UserProfile(),
            LocalTime.now(fixedClock),
            today.toEpochDay().toInt(),
        )
        assertEquals(expectedBaseGreeting, homeNoName.greeting)

        // Updating profile personalises greeting & step goal
        val namedProfile = UserProfile(
            preferredName = "Prashant",
            dailyStepGoal = 8_000,
            onboardingCompleted = true,
        )
        profileRepo.saveProfile(namedProfile)
        val expectedNamedGreeting = PersonalisationDefaults.buildPersonalGreeting(
            namedProfile,
            LocalTime.now(fixedClock),
            today.toEpochDay().toInt(),
        )
        val homeWithName = homeViewModel.uiState.first { it.greeting == expectedNamedGreeting }
        assertEquals(8_000, homeWithName.dailyStepGoal)

        val overdueId = repository.createTask(
            title = "Overdue item",
            scheduledDate = yesterday,
        )
        val todayId = repository.createTask(
            title = "Morning plan",
            scheduledDate = today,
            scheduledTime = LocalTime.of(10, 0),
        )
        val secondTodayId = repository.createTask(
            title = "Evening plan",
            scheduledDate = today,
            scheduledTime = LocalTime.of(19, 0),
        )
        repository.createTask(
            title = "Tomorrow prep",
            scheduledDate = tomorrow,
        )

        val plannerAll = plannerViewModel.uiState.first { !it.isLoading && it.totalTaskCount == 4 }
        assertEquals(listOf("Overdue item", "Morning plan", "Evening plan"), plannerAll.todayTasks.map { it.title })
        assertEquals(listOf("Tomorrow prep"), plannerAll.upcomingTasks.map { it.title })
        assertTrue(plannerAll.completedTasks.isEmpty())

        plannerViewModel.toggleTaskCompletion(plannerAll.todayTasks.first { it.id == todayId })
        advanceUntilIdle()

        val homeAfterComplete = homeViewModel.uiState.first { !it.isLoading && it.todayProgressFraction == 0.5f }
        assertEquals("1 of 2 done", homeAfterComplete.todayProgressLabel)
        assertEquals(listOf("Overdue item", "Evening plan", "Tomorrow prep"), homeAfterComplete.upcomingTasks.map { it.title })

        val plannerAfterComplete = plannerViewModel.uiState.first { it.completedTasks.size == 1 }
        assertEquals(listOf("Morning plan"), plannerAfterComplete.completedTasks.map { it.title })

        plannerViewModel.toggleTaskCompletion(plannerAfterComplete.completedTasks.first())
        advanceUntilIdle()
        val homeReopened = homeViewModel.uiState.first { it.todayProgressFraction == 0f }
        assertEquals("0 of 2 done", homeReopened.todayProgressLabel)

        plannerViewModel.selectDateFilter(tomorrow)
        val plannerFiltered = plannerViewModel.uiState.first { it.filter is PlannerFilter.ByDate }
        assertEquals(listOf("Tomorrow prep"), plannerFiltered.filteredActiveTasks.map { it.title })

        assertTrue(overdueId > 0L && secondTodayId > 0L)
    }

    private class FakeUserProfileRepository : UserProfileRepository {
        private val flow = MutableStateFlow(UserProfile())
        override val userProfile: Flow<UserProfile> = flow
        override suspend fun saveProfile(profile: UserProfile) {
            flow.value = profile
        }

        override suspend fun updateProfile(transform: (UserProfile) -> UserProfile) {
            flow.value = transform(flow.value)
        }

        override suspend fun clearProfileData(keepOnboardingCompleted: Boolean) {
            flow.value = UserProfile(onboardingCompleted = keepOnboardingCompleted)
        }
    }

    private class FakeTaskDao : TaskDao {
        private val items = MutableStateFlow<List<TaskEntity>>(emptyList())
        private var nextId = 1L

        override fun observeAllTasks(): Flow<List<TaskEntity>> = items

        override fun observeTasksByDate(date: LocalDate): Flow<List<TaskEntity>> =
            items.map { list -> list.filter { it.scheduledDate == date } }

        override fun observeTaskById(id: Long): Flow<TaskEntity?> =
            items.map { list -> list.find { it.id == id } }

        override suspend fun getTaskById(id: Long): TaskEntity? =
            items.value.find { it.id == id }

        override suspend fun insertTask(task: TaskEntity): Long {
            val id = nextId++
            items.value = items.value + task.copy(id = id)
            return id
        }

        override suspend fun updateTask(task: TaskEntity): Int {
            val idx = items.value.indexOfFirst { it.id == task.id }
            if (idx < 0) return 0
            items.value = items.value.toMutableList().apply { set(idx, task) }
            return 1
        }

        override suspend fun updateCompletion(id: Long, isCompleted: Boolean, updatedAt: Long): Int {
            val idx = items.value.indexOfFirst { it.id == id }
            if (idx < 0) return 0
            val current = items.value[idx]
            items.value = items.value.toMutableList().apply {
                set(idx, current.copy(isCompleted = isCompleted, updatedAt = updatedAt))
            }
            return 1
        }

        override suspend fun deleteTaskById(id: Long): Int {
            val before = items.value.size
            items.value = items.value.filterNot { it.id == id }
            return if (items.value.size < before) 1 else 0
        }

        override suspend fun deleteTask(task: TaskEntity): Int = deleteTaskById(task.id)
    }
}
