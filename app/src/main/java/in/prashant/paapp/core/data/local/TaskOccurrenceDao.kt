package `in`.prashant.paapp.core.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import `in`.prashant.paapp.core.data.model.OccurrenceStatus
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.LocalTime

@Dao
interface TaskOccurrenceDao {

    @Query("SELECT * FROM task_occurrences ORDER BY original_date ASC, id ASC")
    fun observeAllOccurrences(): Flow<List<TaskOccurrenceEntity>>

    @Query("SELECT * FROM task_occurrences WHERE task_id = :taskId AND original_date = :originalDate LIMIT 1")
    suspend fun getOccurrence(taskId: Long, originalDate: LocalDate): TaskOccurrenceEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertOccurrence(entity: TaskOccurrenceEntity): Long

    @Update
    suspend fun updateOccurrence(entity: TaskOccurrenceEntity): Int

    @Query("DELETE FROM task_occurrences WHERE task_id = :taskId AND original_date = :originalDate")
    suspend fun deleteOccurrence(taskId: Long, originalDate: LocalDate): Int

    @Transaction
    suspend fun upsertStatus(
        taskId: Long,
        originalDate: LocalDate,
        status: OccurrenceStatus,
        updatedAt: Long,
    ) {
        val existing = getOccurrence(taskId, originalDate)
        if (existing == null) {
            if (status != OccurrenceStatus.PENDING) {
                insertOccurrence(
                    TaskOccurrenceEntity(
                        taskId = taskId,
                        originalDate = originalDate,
                        status = status,
                        updatedAt = updatedAt,
                    ),
                )
            }
        } else {
            val isDefaultState = status == OccurrenceStatus.PENDING &&
                existing.rescheduledDate == null &&
                existing.rescheduledTime == null
            if (isDefaultState) {
                deleteOccurrence(taskId, originalDate)
            } else {
                updateOccurrence(existing.copy(status = status, updatedAt = updatedAt))
            }
        }
    }

    @Transaction
    suspend fun upsertReschedule(
        taskId: Long,
        originalDate: LocalDate,
        rescheduledDate: LocalDate?,
        rescheduledTime: LocalTime?,
        updatedAt: Long,
    ) {
        val existing = getOccurrence(taskId, originalDate)
        if (existing == null) {
            insertOccurrence(
                TaskOccurrenceEntity(
                    taskId = taskId,
                    originalDate = originalDate,
                    status = OccurrenceStatus.PENDING,
                    rescheduledDate = rescheduledDate,
                    rescheduledTime = rescheduledTime,
                    updatedAt = updatedAt,
                ),
            )
        } else {
            updateOccurrence(
                existing.copy(
                    status = OccurrenceStatus.PENDING,
                    rescheduledDate = rescheduledDate,
                    rescheduledTime = rescheduledTime,
                    updatedAt = updatedAt,
                ),
            )
        }
    }
}
