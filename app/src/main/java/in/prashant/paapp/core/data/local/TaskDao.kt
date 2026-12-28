package `in`.prashant.paapp.core.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

@Dao
interface TaskDao {

    @Query(
        """
        SELECT * FROM tasks
        ORDER BY scheduled_date ASC,
                 CASE WHEN scheduled_time IS NULL THEN 1 ELSE 0 END ASC,
                 scheduled_time ASC,
                 id ASC
        """,
    )
    fun observeAllTasks(): Flow<List<TaskEntity>>

    @Query(
        """
        SELECT * FROM tasks
        WHERE scheduled_date = :date
        ORDER BY CASE WHEN scheduled_time IS NULL THEN 1 ELSE 0 END ASC,
                 scheduled_time ASC,
                 id ASC
        """,
    )
    fun observeTasksByDate(date: LocalDate): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE id = :id")
    fun observeTaskById(id: Long): Flow<TaskEntity?>

    @Query("SELECT * FROM tasks WHERE id = :id")
    suspend fun getTaskById(id: Long): TaskEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertTask(task: TaskEntity): Long

    @Update
    suspend fun updateTask(task: TaskEntity): Int

    @Query("UPDATE tasks SET is_completed = :isCompleted, updated_at = :updatedAt WHERE id = :id")
    suspend fun updateCompletion(id: Long, isCompleted: Boolean, updatedAt: Long): Int

    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun deleteTaskById(id: Long): Int

    @Query("DELETE FROM tasks WHERE repeat_type = 'NONE' AND is_completed = 1 AND scheduled_date < :cutoffDate")
    suspend fun deleteCompletedOneTimeTasksBefore(cutoffDate: LocalDate): Int

    @Query("DELETE FROM tasks")
    suspend fun deleteAllTasks(): Int

    @Delete
    suspend fun deleteTask(task: TaskEntity): Int
}
