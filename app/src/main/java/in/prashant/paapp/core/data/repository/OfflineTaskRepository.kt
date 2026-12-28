package `in`.prashant.paapp.core.data.repository

import `in`.prashant.paapp.core.data.local.TaskDao
import `in`.prashant.paapp.core.data.local.TaskEntity
import `in`.prashant.paapp.core.data.local.TaskOccurrenceDao
import `in`.prashant.paapp.core.data.local.TaskOccurrenceEntity
import `in`.prashant.paapp.core.data.local.toDomain
import `in`.prashant.paapp.core.data.local.toEntity
import `in`.prashant.paapp.core.data.model.OccurrenceStatus
import `in`.prashant.paapp.core.data.model.RecurrenceBitmask
import `in`.prashant.paapp.core.data.model.RecurrenceEngine
import `in`.prashant.paapp.core.data.model.RepeatType
import `in`.prashant.paapp.core.data.model.ScheduledTaskItem
import `in`.prashant.paapp.core.data.model.Task
import `in`.prashant.paapp.core.data.model.TaskOccurrence
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

class OfflineTaskRepository(
    private val taskDao: TaskDao,
    private val taskOccurrenceDao: TaskOccurrenceDao? = null,
    private val clock: Clock = Clock.systemDefaultZone(),
    private val onBeforeDeleteTask: (suspend (Long) -> Unit)? = null,
) : TaskRepository {

    override fun observeAllTasks(): Flow<List<Task>> =
        taskDao.observeAllTasks().map { entities -> entities.map { it.toDomain() } }

    override fun observeAllOccurrences(): Flow<List<TaskOccurrence>> =
        taskOccurrenceDao?.observeAllOccurrences()
            ?.map { entities -> entities.map { it.toDomain() } }
            ?: flowOf(emptyList())

    override fun observeTasksForDate(date: LocalDate): Flow<List<Task>> =
        taskDao.observeTasksByDate(date).map { entities -> entities.map { it.toDomain() } }

    override fun observeScheduleInRange(
        startDate: LocalDate,
        endDate: LocalDate,
    ): Flow<List<ScheduledTaskItem>> = combine(
        observeAllTasks(),
        observeAllOccurrences(),
    ) { tasks, occurrences ->
        RecurrenceEngine.expandSchedule(
            tasks = tasks,
            occurrences = occurrences,
            rangeStart = startDate,
            rangeEnd = endDate,
        )
    }

    override fun observeTask(id: Long): Flow<Task?> =
        taskDao.observeTaskById(id).map { it?.toDomain() }

    override suspend fun getTask(id: Long): Task? =
        taskDao.getTaskById(id)?.toDomain()

    override suspend fun createTask(
        title: String,
        description: String?,
        scheduledDate: LocalDate,
        scheduledTime: LocalTime?,
    ): Long {
        val normalizedTitle = title.trim()
        require(normalizedTitle.isNotEmpty()) { "Task title must not be blank." }
        val now = clock.millis()
        val entity = TaskEntity(
            title = normalizedTitle,
            description = description?.trim()?.takeIf { it.isNotEmpty() },
            scheduledDate = scheduledDate,
            scheduledTime = scheduledTime,
            isCompleted = false,
            createdAt = now,
            updatedAt = now,
            repeatType = RepeatType.NONE,
        )
        return taskDao.insertTask(entity)
    }

    override suspend fun createRecurringTask(
        title: String,
        description: String?,
        startDate: LocalDate,
        endDate: LocalDate?,
        scheduledTime: LocalTime?,
        weekdays: Set<DayOfWeek>,
    ): Long {
        val normalizedTitle = title.trim()
        require(normalizedTitle.isNotEmpty()) { "Task title must not be blank." }
        require(weekdays.isNotEmpty()) { "Select at least one weekday for recurring tasks." }
        require(endDate == null || !endDate.isBefore(startDate)) {
            "End date must not be before start date."
        }
        val now = clock.millis()
        val entity = TaskEntity(
            title = normalizedTitle,
            description = description?.trim()?.takeIf { it.isNotEmpty() },
            scheduledDate = startDate,
            scheduledTime = scheduledTime,
            isCompleted = false,
            createdAt = now,
            updatedAt = now,
            repeatType = RepeatType.WEEKLY,
            recurrenceWeekdays = RecurrenceBitmask.encode(weekdays),
            recurrenceStartDate = startDate,
            recurrenceEndDate = endDate,
        )
        return taskDao.insertTask(entity)
    }

    override suspend fun updateTask(task: Task): Boolean {
        val normalizedTitle = task.title.trim()
        require(normalizedTitle.isNotEmpty()) { "Task title must not be blank." }
        if (task.repeatType == RepeatType.WEEKLY) {
            require(task.recurrenceWeekdays.isNotEmpty()) {
                "Select at least one weekday for recurring tasks."
            }
            require(task.recurrenceEndDate == null || !task.recurrenceEndDate.isBefore(task.recurrenceStartDate)) {
                "End date must not be before start date."
            }
        }
        val updated = task.copy(
            title = normalizedTitle,
            description = task.description?.trim()?.takeIf { it.isNotEmpty() },
            updatedAt = clock.millis(),
        )
        return taskDao.updateTask(updated.toEntity()) > 0
    }

    override suspend fun setTaskCompleted(id: Long, isCompleted: Boolean): Boolean =
        taskDao.updateCompletion(
            id = id,
            isCompleted = isCompleted,
            updatedAt = clock.millis(),
        ) > 0

    override suspend fun setOccurrenceStatus(
        seriesId: Long,
        originalDate: LocalDate,
        status: OccurrenceStatus,
    ): Boolean {
        val existing = taskDao.getTaskById(seriesId)?.toDomain() ?: return false
        if (!existing.isRecurring) {
            return taskDao.updateCompletion(
                id = seriesId,
                isCompleted = status == OccurrenceStatus.COMPLETED,
                updatedAt = clock.millis(),
            ) > 0
        }
        val occurrenceDao = taskOccurrenceDao ?: return false
        occurrenceDao.upsertStatus(
            taskId = seriesId,
            originalDate = originalDate,
            status = status,
            updatedAt = clock.millis(),
        )
        return true
    }

    override suspend fun rescheduleOccurrence(
        seriesId: Long,
        originalDate: LocalDate,
        newDate: LocalDate,
        newTime: LocalTime?,
    ): Boolean {
        val existing = taskDao.getTaskById(seriesId)?.toDomain() ?: return false
        val now = clock.millis()
        if (!existing.isRecurring) {
            return taskDao.updateTask(
                existing.copy(
                    scheduledDate = newDate,
                    scheduledTime = newTime,
                    updatedAt = now,
                ).toEntity(),
            ) > 0
        }
        val occurrenceDao = taskOccurrenceDao ?: return false
        occurrenceDao.upsertReschedule(
            taskId = seriesId,
            originalDate = originalDate,
            rescheduledDate = newDate,
            rescheduledTime = newTime,
            updatedAt = now,
        )
        return true
    }

    override suspend fun stopFutureOccurrences(
        seriesId: Long,
        stopAfterDate: LocalDate,
    ): Boolean {
        val existing = taskDao.getTaskById(seriesId)?.toDomain() ?: return false
        if (!existing.isRecurring) return false
        val currentEnd = existing.recurrenceEndDate
        val boundedEnd = if (currentEnd == null || currentEnd.isAfter(stopAfterDate)) {
            stopAfterDate
        } else {
            currentEnd
        }
        val updated = existing.copy(
            recurrenceEndDate = boundedEnd,
            updatedAt = clock.millis(),
        )
        return taskDao.updateTask(updated.toEntity()) > 0
    }

    override suspend fun deleteTask(id: Long): Boolean {
        onBeforeDeleteTask?.invoke(id)
        return taskDao.deleteTaskById(id) > 0
    }

    override suspend fun deleteCompletedOneTimeBefore(cutoffDate: LocalDate): Int =
        taskDao.deleteCompletedOneTimeTasksBefore(cutoffDate)

    override suspend fun deleteAllTasks() {
        taskDao.deleteAllTasks()
    }

    override suspend fun restoreTasksAndOccurrences(
        tasks: List<Task>,
        occurrences: List<TaskOccurrence>,
    ): Map<Long, Long> {
        val idMap = mutableMapOf<Long, Long>()
        tasks.forEach { task ->
            val newId = taskDao.insertTask(task.copy(id = 0L).toEntity())
            idMap[task.id] = newId
        }
        val occDao = taskOccurrenceDao ?: return idMap
        occurrences.forEach { occ ->
            val mappedTaskId = idMap[occ.taskId] ?: return@forEach
            occDao.insertOccurrence(
                TaskOccurrenceEntity(
                    id = 0L,
                    taskId = mappedTaskId,
                    originalDate = occ.originalDate,
                    status = occ.status,
                    rescheduledDate = occ.rescheduledDate,
                    rescheduledTime = occ.rescheduledTime,
                    updatedAt = occ.updatedAt,
                ),
            )
        }
        return idMap
    }
}
