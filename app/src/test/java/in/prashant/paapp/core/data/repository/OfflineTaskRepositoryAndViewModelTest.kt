package `in`.prashant.paapp.core.data.repository

import `in`.prashant.paapp.core.data.FoundationShellRepository
import `in`.prashant.paapp.core.data.local.TaskDao
import `in`.prashant.paapp.core.data.local.TaskEntity
import `in`.prashant.paapp.core.data.local.TaskOccurrenceDao
import `in`.prashant.paapp.core.data.local.TaskOccurrenceEntity
import `in`.prashant.paapp.core.data.model.OccurrenceStatus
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
import java.time.DayOfWeek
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
        val repository = OfflineTaskRepository(FakeTaskDao(), FakeTaskOccurrenceDao(), fixedClock)
        repository.createTask(
            title = "   ",
            scheduledDate = LocalDate.of(2026, 12, 27),
        )
    }

    @Test
    fun homeAndPlannerViewModels_reflectTasksAndPersonalisedProfile() = runTest(testDispatcher) {
        val dao = FakeTaskDao()
        val occDao = FakeTaskOccurrenceDao()
        val repository = OfflineTaskRepository(dao, occDao, fixedClock)
        val profileRepo = FakeUserProfileRepository()
        val shellRepository = FoundationShellRepository()
        val today = LocalDate.now(fixedClock)
        val tomorrow = today.plusDays(1)
        val yesterday = today.minusDays(1)

        val homeViewModel = HomeViewModel(repository, profileRepo, shellRepository, clock = fixedClock)
        val plannerViewModel = PlannerViewModel(repository, shellRepository, fixedClock)

        val homeNoName = homeViewModel.uiState.first { !it.isLoading }
        val expectedBaseGreeting = PersonalisationDefaults.buildPersonalGreeting(
            UserProfile(),
            LocalTime.now(fixedClock),
            today.toEpochDay().toInt(),
        )
        assertEquals(expectedBaseGreeting, homeNoName.greeting)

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

        plannerViewModel.toggleItemCompletion(plannerAll.todayTasks.first { it.seriesId == todayId })
        advanceUntilIdle()

        val homeAfterComplete = homeViewModel.uiState.first { !it.isLoading && it.todayProgressFraction == 0.5f }
        assertEquals("1 of 2 done", homeAfterComplete.todayProgressLabel)
        assertEquals(listOf("Overdue item", "Evening plan", "Tomorrow prep"), homeAfterComplete.upcomingTasks.map { it.title })

        val plannerAfterComplete = plannerViewModel.uiState.first { it.completedTasks.size == 1 }
        assertEquals(listOf("Morning plan"), plannerAfterComplete.completedTasks.map { it.title })

        plannerViewModel.toggleItemCompletion(plannerAfterComplete.completedTasks.first())
        advanceUntilIdle()
        val homeReopened = homeViewModel.uiState.first { it.todayProgressFraction == 0f }
        assertEquals("0 of 2 done", homeReopened.todayProgressLabel)

        plannerViewModel.selectDateFilter(tomorrow)
        val plannerFiltered = plannerViewModel.uiState.first { it.filter is PlannerFilter.ByDate }
        assertEquals(listOf("Tomorrow prep"), plannerFiltered.filteredActiveTasks.map { it.title })

        assertTrue(overdueId > 0L && secondTodayId > 0L)
    }

    @Test
    fun recurringOccurrences_updateHomeProgressIndependentlyAndHonorSkipAndReschedule() = runTest(testDispatcher) {
        val dao = FakeTaskDao()
        val occDao = FakeTaskOccurrenceDao()
        val repository = OfflineTaskRepository(dao, occDao, fixedClock)
        val profileRepo = FakeUserProfileRepository()
        val shellRepository = FoundationShellRepository()
        val today = LocalDate.now(fixedClock) // 2026-12-27 (Sunday)
        val monday = today.plusDays(1)          // 2026-12-28 (Monday)

        val homeViewModel = HomeViewModel(repository, profileRepo, shellRepository, clock = fixedClock)
        val plannerViewModel = PlannerViewModel(repository, shellRepository, fixedClock)

        val seriesId = repository.createRecurringTask(
            title = "Hydrate & stretch",
            startDate = today,
            scheduledTime = LocalTime.of(10, 0),
            weekdays = setOf(DayOfWeek.SUNDAY, DayOfWeek.MONDAY),
        )

        val homeInitial = homeViewModel.uiState.first { !it.isLoading && it.totalTodayCount == 1 }
        assertEquals(0, homeInitial.completedTodayCount)
        assertEquals(seriesId, homeInitial.nextUpcomingTask?.seriesId)
        assertEquals(today, homeInitial.nextUpcomingTask?.effectiveDate)

        // Complete ONLY Sunday occurrence -> Monday remains active on Home & Planner
        homeViewModel.toggleItemCompletion(homeInitial.nextUpcomingTask!!)
        advanceUntilIdle()

        val homeAfterDone = homeViewModel.uiState.first { it.completedTodayCount == 1 }
        assertEquals(1f, homeAfterDone.todayProgressFraction, 0.001f)
        assertEquals(monday, homeAfterDone.nextUpcomingTask?.effectiveDate)

        // Skip Monday -> disappears from active upcoming on Home
        val mondayItem = homeAfterDone.nextUpcomingTask!!
        plannerViewModel.skipOccurrence(mondayItem)
        advanceUntilIdle()

        val homeAfterSkip = homeViewModel.uiState.first { it.nextUpcomingTask?.effectiveDate != monday }
        assertTrue(homeAfterSkip.nextUpcomingTask?.effectiveDate?.isAfter(monday) ?: true)

        // Reschedule skipped Monday item to Tuesday -> reappears pending on Tuesday
        val tuesday = monday.plusDays(1)
        plannerViewModel.rescheduleOccurrence(mondayItem, tuesday, LocalTime.of(15, 0))
        advanceUntilIdle()

        plannerViewModel.selectDateFilter(tuesday)
        val tuesdayPlanner = plannerViewModel.uiState.first {
            it.filter is PlannerFilter.ByDate && it.filteredTimedTasks.isNotEmpty()
        }
        assertEquals("Hydrate & stretch", tuesdayPlanner.filteredTimedTasks.single().title)
        assertTrue(tuesdayPlanner.filteredTimedTasks.single().isRescheduled)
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

        override suspend fun deleteCompletedOneTimeTasksBefore(cutoffDate: LocalDate): Int {
            val before = items.value.size
            items.value = items.value.filterNot {
                it.repeatType == `in`.prashant.paapp.core.data.model.RepeatType.NONE &&
                    it.isCompleted &&
                    it.scheduledDate.isBefore(cutoffDate)
            }
            return before - items.value.size
        }

        override suspend fun deleteAllTasks(): Int {
            val count = items.value.size
            items.value = emptyList()
            return count
        }

        override suspend fun deleteTask(task: TaskEntity): Int = deleteTaskById(task.id)
    }

    private class FakeTaskOccurrenceDao : TaskOccurrenceDao {
        private val items = MutableStateFlow<List<TaskOccurrenceEntity>>(emptyList())
        private var nextId = 1L

        override fun observeAllOccurrences(): Flow<List<TaskOccurrenceEntity>> = items

        override suspend fun getOccurrence(taskId: Long, originalDate: LocalDate): TaskOccurrenceEntity? =
            items.value.find { it.taskId == taskId && it.originalDate == originalDate }

        override suspend fun insertOccurrence(entity: TaskOccurrenceEntity): Long {
            val id = nextId++
            items.value = items.value + entity.copy(id = id)
            return id
        }

        override suspend fun updateOccurrence(entity: TaskOccurrenceEntity): Int {
            val idx = items.value.indexOfFirst { it.id == entity.id }
            if (idx < 0) return 0
            items.value = items.value.toMutableList().apply { set(idx, entity) }
            return 1
        }

        override suspend fun deleteOccurrence(taskId: Long, originalDate: LocalDate): Int {
            val before = items.value.size
            items.value = items.value.filterNot { it.taskId == taskId && it.originalDate == originalDate }
            return if (items.value.size < before) 1 else 0
        }
    }
}
