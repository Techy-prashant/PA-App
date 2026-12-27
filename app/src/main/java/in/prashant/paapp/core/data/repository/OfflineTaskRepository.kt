package `in`.prashant.paapp.core.data.repository

import `in`.prashant.paapp.core.data.local.TaskDao
import `in`.prashant.paapp.core.data.local.TaskEntity
import `in`.prashant.paapp.core.data.local.toDomain
import `in`.prashant.paapp.core.data.local.toEntity
import `in`.prashant.paapp.core.data.model.Task
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime

class OfflineTaskRepository(
    private val taskDao: TaskDao,
    private val clock: Clock = Clock.systemDefaultZone(),
) : TaskRepository {

    override fun observeAllTasks(): Flow<List<Task>> =
        taskDao.observeAllTasks().map { entities -> entities.map { it.toDomain() } }

    override fun observeTasksForDate(date: LocalDate): Flow<List<Task>> =
        taskDao.observeTasksByDate(date).map { entities -> entities.map { it.toDomain() } }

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
        )
        return taskDao.insertTask(entity)
    }

    override suspend fun updateTask(task: Task): Boolean {
        val normalizedTitle = task.title.trim()
        require(normalizedTitle.isNotEmpty()) { "Task title must not be blank." }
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

    override suspend fun deleteTask(id: Long): Boolean =
        taskDao.deleteTaskById(id) > 0
}
