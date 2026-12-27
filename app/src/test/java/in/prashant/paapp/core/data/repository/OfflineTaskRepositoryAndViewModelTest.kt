package `in`.prashant.paapp.core.data.repository

import `in`.prashant.paapp.core.data.FoundationShellRepository
import `in`.prashant.paapp.core.data.local.TaskDao
import `in`.prashant.paapp.core.data.local.TaskEntity
import `in`.prashant.paapp.feature.home.HomeViewModel
import `in`.prashant.paapp.feature.planner.PlannerViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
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
import java.time.ZoneId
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
    fun homeAndPlannerViewModels_reflectRepositoryUpdates() = runTest(testDispatcher) {
        val dao = FakeTaskDao()
        val repository = OfflineTaskRepository(dao, fixedClock)
        val shellRepository = FoundationShellRepository()
        val today = LocalDate.now(fixedClock)

        val homeViewModel = HomeViewModel(repository, shellRepository, fixedClock)
        val plannerViewModel = PlannerViewModel(repository, shellRepository, fixedClock)

        val taskId = repository.createTask(
            title = "Morning plan",
            scheduledDate = today,
            scheduledTime = LocalTime.of(8, 30),
        )

        val plannerReady = plannerViewModel.uiState.first { !it.isLoading && it.tasks.isNotEmpty() }
        assertEquals(listOf("Morning plan"), plannerReady.tasks.map { it.title })

        repository.setTaskCompleted(taskId, true)
        val homeReady = homeViewModel.uiState.first { !it.isLoading && it.todayProgressFraction == 1f }
        assertEquals("1 of 1 scheduled items completed", homeReady.todayProgressLabel)
        assertTrue(homeReady.upcomingTasks.isEmpty())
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
