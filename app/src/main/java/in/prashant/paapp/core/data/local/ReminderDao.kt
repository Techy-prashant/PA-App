package `in`.prashant.paapp.core.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

@Dao
interface ReminderDao {

    @Query("SELECT * FROM reminders ORDER BY is_completed ASC, scheduled_date ASC, scheduled_time ASC, id ASC")
    fun observeAllReminders(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders ORDER BY scheduled_date ASC, scheduled_time ASC, id ASC")
    suspend fun getAllRemindersSnapshot(): List<ReminderEntity>

    @Query("SELECT * FROM reminders WHERE id = :reminderId LIMIT 1")
    suspend fun getReminderById(reminderId: Long): ReminderEntity?

    @Query("SELECT * FROM reminders WHERE linked_task_id = :taskId")
    suspend fun getRemindersForTaskSnapshot(taskId: Long): List<ReminderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReminder(reminder: ReminderEntity): Long

    @Update
    suspend fun updateReminder(reminder: ReminderEntity)

    @Query("UPDATE reminders SET is_completed = :completed, updated_at = :updatedAt WHERE id = :reminderId")
    suspend fun setReminderCompleted(reminderId: Long, completed: Boolean, updatedAt: Long)

    @Query("DELETE FROM reminders WHERE id = :reminderId")
    suspend fun deleteReminderById(reminderId: Long)

    @Query("DELETE FROM reminders WHERE is_completed = 1 AND scheduled_date < :cutoffDate")
    suspend fun deleteCompletedRemindersBefore(cutoffDate: LocalDate): Int

    @Query("DELETE FROM reminders")
    suspend fun deleteAllReminders()
}
