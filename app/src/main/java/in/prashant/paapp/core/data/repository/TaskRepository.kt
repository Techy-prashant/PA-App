package `in`.prashant.paapp.core.data.repository

import `in`.prashant.paapp.core.data.model.OccurrenceStatus
import `in`.prashant.paapp.core.data.model.ScheduledTaskItem
import `in`.prashant.paapp.core.data.model.Task
import `in`.prashant.paapp.core.data.model.TaskOccurrence
import kotlinx.coroutines.flow.Flow
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

interface TaskRepository {
    fun observeAllTasks(): Flow<List<Task>>
    fun observeAllOccurrences(): Flow<List<TaskOccurrence>>
    fun observeTasksForDate(date: LocalDate): Flow<List<Task>>
    fun observeScheduleInRange(startDate: LocalDate, endDate: LocalDate): Flow<List<ScheduledTaskItem>>
    fun observeTask(id: Long): Flow<Task?>
    suspend fun getTask(id: Long): Task?
    suspend fun createTask(
        title: String,
        description: String? = null,
        scheduledDate: LocalDate,
        scheduledTime: LocalTime? = null,
    ): Long
    suspend fun createRecurringTask(
        title: String,
        description: String? = null,
        startDate: LocalDate,
        endDate: LocalDate? = null,
        scheduledTime: LocalTime? = null,
        weekdays: Set<DayOfWeek>,
    ): Long
    suspend fun updateTask(task: Task): Boolean
    suspend fun setTaskCompleted(id: Long, isCompleted: Boolean): Boolean
    suspend fun setOccurrenceStatus(
        seriesId: Long,
        originalDate: LocalDate,
        status: OccurrenceStatus,
    ): Boolean
    suspend fun rescheduleOccurrence(
        seriesId: Long,
        originalDate: LocalDate,
        newDate: LocalDate,
        newTime: LocalTime?,
    ): Boolean
    suspend fun stopFutureOccurrences(
        seriesId: Long,
        stopAfterDate: LocalDate,
    ): Boolean
    suspend fun deleteTask(id: Long): Boolean
    suspend fun deleteCompletedOneTimeBefore(cutoffDate: LocalDate): Int
    suspend fun deleteAllTasks()
    suspend fun restoreTasksAndOccurrences(
        tasks: List<Task>,
        occurrences: List<TaskOccurrence>,
    ): Map<Long, Long>
}
