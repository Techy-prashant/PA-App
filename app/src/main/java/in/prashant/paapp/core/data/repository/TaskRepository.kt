package `in`.prashant.paapp.core.data.repository

import `in`.prashant.paapp.core.data.model.Task
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.LocalTime

interface TaskRepository {
    fun observeAllTasks(): Flow<List<Task>>
    fun observeTasksForDate(date: LocalDate): Flow<List<Task>>
    fun observeTask(id: Long): Flow<Task?>
    suspend fun getTask(id: Long): Task?
    suspend fun createTask(
        title: String,
        description: String? = null,
        scheduledDate: LocalDate,
        scheduledTime: LocalTime? = null,
    ): Long
    suspend fun updateTask(task: Task): Boolean
    suspend fun setTaskCompleted(id: Long, isCompleted: Boolean): Boolean
    suspend fun deleteTask(id: Long): Boolean
}
