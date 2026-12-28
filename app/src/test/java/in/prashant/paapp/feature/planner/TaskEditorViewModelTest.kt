package `in`.prashant.paapp.feature.planner

import `in`.prashant.paapp.core.data.model.OccurrenceStatus
import `in`.prashant.paapp.core.data.model.RecurrenceEngine
import `in`.prashant.paapp.core.data.model.RepeatType
import `in`.prashant.paapp.core.data.model.ScheduledTaskItem
import `in`.prashant.paapp.core.data.model.Task
import `in`.prashant.paapp.core.data.model.TaskOccurrence
import `in`.prashant.paapp.core.data.repository.TaskRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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
class TaskEditorViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val fixedClock: Clock = Clock.fixed(
        Instant.parse("2026-12-27T10:00:00Z"),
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

    @Test
    fun saveTask_withBlankTitle_showsValidationErrorAndDoesNotPersist() = runTest(testDispatcher) {
        val repo = InMemoryTaskRepository()
        val viewModel = TaskEditorViewModel(repo, fixedClock)

        viewModel.startCreate()
        viewModel.onTitleChanged("   ")
        viewModel.saveTask()
        advanceUntilIdle()

        assertNotNull(viewModel.uiState.value.titleError)
        assertFalse(viewModel.uiState.value.isCompletedActionDone)
        assertTrue(repo.observeAllTasks().first().isEmpty())
    }

    @Test
    fun saveTask_createsNewTaskAndCompletesEditor() = runTest(testDispatcher) {
        val repo = InMemoryTaskRepository()
        val viewModel = TaskEditorViewModel(repo, fixedClock)
        val date = LocalDate.of(2026, 12, 28)
        val time = LocalTime.of(9, 15)

        viewModel.startCreate(date)
        viewModel.onTitleChanged("Submit assignment")
        viewModel.onDescriptionChanged("Upload PDF")
        viewModel.onTimeSelected(time)
        viewModel.saveTask()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.isCompletedActionDone)
        val saved = repo.observeAllTasks().first().single()
        assertEquals("Submit assignment", saved.title)
        assertEquals("Upload PDF", saved.description)
        assertEquals(date, saved.scheduledDate)
        assertEquals(time, saved.scheduledTime)
        assertEquals(RepeatType.NONE, saved.repeatType)
    }

    @Test
    fun editAndDeleteTask_updatesThenDeletesOnConfirmation() = runTest(testDispatcher) {
        val repo = InMemoryTaskRepository()
        val id = repo.createTask(
            title = "Initial",
            scheduledDate = LocalDate.of(2026, 12, 27),
        )
        val existing = repo.getTask(id)!!
        val viewModel = TaskEditorViewModel(repo, fixedClock)

        viewModel.startEdit(existing)
        viewModel.onTitleChanged("Updated task")
        viewModel.onCompletionChanged(true)
        viewModel.saveTask()
        advanceUntilIdle()

        val updated = repo.getTask(id)!!
        assertEquals("Updated task", updated.title)
        assertTrue(updated.isCompleted)

        viewModel.startEdit(updated)
        viewModel.requestDeleteConfirmation()
        assertTrue(viewModel.uiState.value.showDeleteConfirmation)
        viewModel.confirmDeleteTask()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.isCompletedActionDone)
        assertNull(repo.getTask(id))
    }

    @Test
    fun createEditAndStopRecurringTask_validatesWeekdaysAndDates() = runTest(testDispatcher) {
        val repo = InMemoryTaskRepository()
        val viewModel = TaskEditorViewModel(repo, fixedClock)
        val startDate = LocalDate.of(2026, 12, 28) // Monday

        viewModel.startCreate(startDate)
        viewModel.onTitleChanged("Team sync")
        viewModel.onTimeSelected(LocalTime.of(9, 30))
        viewModel.onRepeatTypeSelected(RepeatType.WEEKLY)
        // Toggle Monday off leaving zero weekdays -> validation error
        viewModel.onToggleRecurrenceWeekday(DayOfWeek.MONDAY)
        viewModel.saveTask()
        advanceUntilIdle()
        assertNotNull(viewModel.uiState.value.recurrenceError)

        // End date before start date -> error
        viewModel.onToggleRecurrenceWeekday(DayOfWeek.MONDAY)
        viewModel.onToggleRecurrenceWeekday(DayOfWeek.WEDNESDAY)
        viewModel.onRecurrenceEndDateSelected(startDate.minusDays(1))
        assertNotNull(viewModel.uiState.value.recurrenceError)

        // Valid end date & save
        val endDate = LocalDate.of(2027, 1, 15)
        viewModel.onRecurrenceEndDateSelected(endDate)
        viewModel.saveTask()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.isCompletedActionDone)
        val saved = repo.observeAllTasks().first().single()
        assertEquals(RepeatType.WEEKLY, saved.repeatType)
        assertEquals(setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY), saved.recurrenceWeekdays)
        assertEquals(startDate, saved.recurrenceStartDate)
        assertEquals(endDate, saved.recurrenceEndDate)

        // Edit series -> stop future occurrences
        viewModel.startEdit(saved)
        assertTrue(viewModel.uiState.value.isEditingRecurringSeries)
        viewModel.requestStopFutureConfirmation()
        assertTrue(viewModel.uiState.value.showStopFutureConfirmation)
        viewModel.confirmStopFutureOccurrences()
        advanceUntilIdle()

        val stopped = repo.getTask(saved.id)!!
        assertEquals(LocalDate.now(fixedClock), stopped.recurrenceEndDate)
    }

    private class InMemoryTaskRepository : TaskRepository {
        private val tasks = MutableStateFlow<List<Task>>(emptyList())
        private val occurrences = MutableStateFlow<List<TaskOccurrence>>(emptyList())
        private var nextId = 1L
        private var nextOccId = 1L

        override fun observeAllTasks(): Flow<List<Task>> = tasks
        override fun observeAllOccurrences(): Flow<List<TaskOccurrence>> = occurrences
        override fun observeTasksForDate(date: LocalDate): Flow<List<Task>> =
            tasks.map { list -> list.filter { it.scheduledDate == date } }

        override fun observeScheduleInRange(
            startDate: LocalDate,
            endDate: LocalDate,
        ): Flow<List<ScheduledTaskItem>> = combine(tasks, occurrences) { t, o ->
            RecurrenceEngine.expandSchedule(t, o, startDate, endDate)
        }

        override fun observeTask(id: Long): Flow<Task?> =
            tasks.map { list -> list.find { it.id == id } }

        override suspend fun getTask(id: Long): Task? = tasks.value.find { it.id == id }

        override suspend fun createTask(
            title: String,
            description: String?,
            scheduledDate: LocalDate,
            scheduledTime: LocalTime?,
        ): Long {
            val id = nextId++
            tasks.value = tasks.value + Task(
                id = id,
                title = title.trim(),
                description = description?.trim()?.takeIf { it.isNotEmpty() },
                scheduledDate = scheduledDate,
                scheduledTime = scheduledTime,
                isCompleted = false,
                createdAt = 1_000L,
                updatedAt = 1_000L,
            )
            return id
        }

        override suspend fun createRecurringTask(
            title: String,
            description: String?,
            startDate: LocalDate,
            endDate: LocalDate?,
            scheduledTime: LocalTime?,
            weekdays: Set<DayOfWeek>,
        ): Long {
            val id = nextId++
            tasks.value = tasks.value + Task(
                id = id,
                title = title.trim(),
                description = description?.trim()?.takeIf { it.isNotEmpty() },
                scheduledDate = startDate,
                scheduledTime = scheduledTime,
                isCompleted = false,
                createdAt = 1_000L,
                updatedAt = 1_000L,
                repeatType = RepeatType.WEEKLY,
                recurrenceWeekdays = weekdays,
                recurrenceStartDate = startDate,
                recurrenceEndDate = endDate,
            )
            return id
        }

        override suspend fun updateTask(task: Task): Boolean {
            val idx = tasks.value.indexOfFirst { it.id == task.id }
            if (idx < 0) return false
            tasks.value = tasks.value.toMutableList().apply { set(idx, task) }
            return true
        }

        override suspend fun setTaskCompleted(id: Long, isCompleted: Boolean): Boolean {
            val idx = tasks.value.indexOfFirst { it.id == id }
            if (idx < 0) return false
            tasks.value = tasks.value.toMutableList().apply {
                set(idx, get(idx).copy(isCompleted = isCompleted))
            }
            return true
        }

        override suspend fun setOccurrenceStatus(
            seriesId: Long,
            originalDate: LocalDate,
            status: OccurrenceStatus,
        ): Boolean {
            val current = occurrences.value.toMutableList()
            val idx = current.indexOfFirst { it.taskId == seriesId && it.originalDate == originalDate }
            if (idx >= 0) {
                current[idx] = current[idx].copy(status = status)
            } else {
                current += TaskOccurrence(
                    id = nextOccId++,
                    taskId = seriesId,
                    originalDate = originalDate,
                    status = status,
                    updatedAt = 2_000L,
                )
            }
            occurrences.value = current
            return true
        }

        override suspend fun rescheduleOccurrence(
            seriesId: Long,
            originalDate: LocalDate,
            newDate: LocalDate,
            newTime: LocalTime?,
        ): Boolean = true

        override suspend fun stopFutureOccurrences(seriesId: Long, stopAfterDate: LocalDate): Boolean {
            val idx = tasks.value.indexOfFirst { it.id == seriesId }
            if (idx < 0) return false
            tasks.value = tasks.value.toMutableList().apply {
                set(idx, get(idx).copy(recurrenceEndDate = stopAfterDate))
            }
            return true
        }

        override suspend fun deleteTask(id: Long): Boolean {
            val before = tasks.value.size
            tasks.value = tasks.value.filterNot { it.id == id }
            return tasks.value.size < before
        }

        override suspend fun deleteCompletedOneTimeBefore(cutoffDate: LocalDate): Int = 0

        override suspend fun deleteAllTasks() {
            tasks.value = emptyList()
            occurrences.value = emptyList()
        }

        override suspend fun restoreTasksAndOccurrences(
            tasks: List<Task>,
            occurrences: List<TaskOccurrence>,
        ): Map<Long, Long> = emptyMap()
    }
}
