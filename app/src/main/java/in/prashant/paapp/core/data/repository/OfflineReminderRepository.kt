package `in`.prashant.paapp.core.data.repository

import `in`.prashant.paapp.core.data.local.ReminderDao
import `in`.prashant.paapp.core.data.local.ReminderEntity
import `in`.prashant.paapp.core.data.local.toEntity
import `in`.prashant.paapp.core.data.local.toModel
import `in`.prashant.paapp.core.data.model.Reminder
import `in`.prashant.paapp.core.data.model.ReminderSchedulingMode
import `in`.prashant.paapp.core.scheduling.NoOpReminderAlarmScheduler
import `in`.prashant.paapp.core.scheduling.ReminderAlarmScheduler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime

class OfflineReminderRepository(
    private val reminderDao: ReminderDao,
    private val scheduler: ReminderAlarmScheduler = NoOpReminderAlarmScheduler,
    private val clock: Clock = Clock.systemDefaultZone(),
) : ReminderRepository {

    override fun observeAllReminders(): Flow<List<Reminder>> =
        reminderDao.observeAllReminders().map { entities -> entities.map { it.toModel() } }

    override suspend fun getAllRemindersSnapshot(): List<Reminder> =
        reminderDao.getAllRemindersSnapshot().map { it.toModel() }

    override suspend fun getReminder(id: Long): Reminder? =
        reminderDao.getReminderById(id)?.toModel()

    override suspend fun createReminder(
        title: String,
        description: String?,
        scheduledDate: LocalDate,
        scheduledTime: LocalTime,
        linkedTaskId: Long?,
        schedulingMode: ReminderSchedulingMode,
    ): Long {
        val trimmedTitle = title.trim()
        require(trimmedTitle.isNotEmpty()) { "Reminder title cannot be blank." }
        val trimmedDesc = description?.trim()?.takeIf { it.isNotEmpty() }
        val now = clock.millis()

        val id = reminderDao.insertReminder(
            ReminderEntity(
                title = trimmedTitle,
                description = trimmedDesc,
                scheduledDate = scheduledDate,
                scheduledTime = scheduledTime,
                linkedTaskId = linkedTaskId,
                isCompleted = false,
                schedulingMode = schedulingMode.name,
                createdAt = now,
                updatedAt = now,
            ),
        )
        reminderDao.getReminderById(id)?.toModel()?.let { saved ->
            scheduler.scheduleReminder(saved)
        }
        return id
    }

    override suspend fun updateReminder(reminder: Reminder) {
        val trimmedTitle = reminder.title.trim()
        require(trimmedTitle.isNotEmpty()) { "Reminder title cannot be blank." }
        val normalized = reminder.copy(
            title = trimmedTitle,
            description = reminder.description?.trim()?.takeIf { it.isNotEmpty() },
            updatedAt = clock.millis(),
        )
        reminderDao.updateReminder(normalized.toEntity())
        if (normalized.isCompleted) {
            scheduler.cancelReminder(normalized.id)
        } else {
            scheduler.scheduleReminder(normalized)
        }
    }

    override suspend fun setReminderCompleted(reminderId: Long, completed: Boolean) {
        reminderDao.setReminderCompleted(
            reminderId = reminderId,
            completed = completed,
            updatedAt = clock.millis(),
        )
        val updated = reminderDao.getReminderById(reminderId)?.toModel() ?: return
        if (completed) {
            scheduler.cancelReminder(reminderId)
        } else {
            scheduler.scheduleReminder(updated)
        }
    }

    override suspend fun deleteReminder(reminderId: Long) {
        scheduler.cancelReminder(reminderId)
        reminderDao.deleteReminderById(reminderId)
    }

    override suspend fun cancelScheduledForTask(taskId: Long) {
        val linked = reminderDao.getRemindersForTaskSnapshot(taskId)
        linked.forEach { entity ->
            scheduler.cancelReminder(entity.id)
        }
    }

    override suspend fun deleteCompletedBefore(cutoffDate: LocalDate): Int =
        reminderDao.deleteCompletedRemindersBefore(cutoffDate)

    override suspend fun deleteAllReminders() {
        reminderDao.getAllRemindersSnapshot().forEach { scheduler.cancelReminder(it.id) }
        reminderDao.deleteAllReminders()
    }

    override suspend fun restoreReminders(
        reminders: List<Reminder>,
        taskIdMap: Map<Long, Long>,
    ) {
        reminders.forEach { rem ->
            val mappedLinked = rem.linkedTaskId?.let { oldId -> taskIdMap[oldId] }
            val entity = rem.copy(id = 0L, linkedTaskId = mappedLinked).toEntity()
            val newId = reminderDao.insertReminder(entity)
            reminderDao.getReminderById(newId)?.toModel()?.let { saved ->
                if (!saved.isCompleted) {
                    scheduler.scheduleReminder(saved)
                }
            }
        }
    }
}
