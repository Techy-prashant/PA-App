package `in`.prashant.paapp.core.data.repository

import `in`.prashant.paapp.core.data.model.Reminder
import `in`.prashant.paapp.core.data.model.ReminderSchedulingMode
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.LocalTime

interface ReminderRepository {
    fun observeAllReminders(): Flow<List<Reminder>>
    suspend fun getAllRemindersSnapshot(): List<Reminder>
    suspend fun getReminder(id: Long): Reminder?
    suspend fun createReminder(
        title: String,
        description: String? = null,
        scheduledDate: LocalDate,
        scheduledTime: LocalTime,
        linkedTaskId: Long? = null,
        schedulingMode: ReminderSchedulingMode = ReminderSchedulingMode.FLEXIBLE_WORKMANAGER,
    ): Long

    suspend fun updateReminder(reminder: Reminder)
    suspend fun setReminderCompleted(reminderId: Long, completed: Boolean)
    suspend fun deleteReminder(reminderId: Long)
    suspend fun cancelScheduledForTask(taskId: Long)
    suspend fun deleteCompletedBefore(cutoffDate: LocalDate): Int
    suspend fun deleteAllReminders()
    suspend fun restoreReminders(
        reminders: List<Reminder>,
        taskIdMap: Map<Long, Long>,
    )
}
