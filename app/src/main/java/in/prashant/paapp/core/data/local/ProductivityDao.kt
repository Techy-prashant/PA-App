package `in`.prashant.paapp.core.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

@Dao
interface ProductivityDao {

    // Habits
    @Query("SELECT * FROM habits WHERE is_archived = 0 ORDER BY created_at ASC")
    fun observeActiveHabits(): Flow<List<HabitEntity>>

    @Query("SELECT * FROM habits ORDER BY created_at ASC")
    fun observeAllHabits(): Flow<List<HabitEntity>>

    @Query("SELECT * FROM habits ORDER BY created_at ASC")
    suspend fun getAllHabitsSnapshot(): List<HabitEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHabit(habit: HabitEntity): Long

    @Update
    suspend fun updateHabit(habit: HabitEntity)

    @Query("DELETE FROM habits WHERE id = :habitId")
    suspend fun deleteHabit(habitId: Long): Int

    @Query("DELETE FROM habits")
    suspend fun deleteAllHabits()

    // Habit completions
    @Query("SELECT * FROM habit_completions ORDER BY local_date DESC")
    fun observeAllCompletions(): Flow<List<HabitCompletionEntity>>

    @Query("SELECT * FROM habit_completions ORDER BY local_date DESC")
    suspend fun getAllCompletionsSnapshot(): List<HabitCompletionEntity>

    @Query("SELECT * FROM habit_completions WHERE habit_id = :habitId AND local_date = :date LIMIT 1")
    suspend fun getCompletion(habitId: Long, date: LocalDate): HabitCompletionEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCompletion(entity: HabitCompletionEntity): Long

    @Query("DELETE FROM habit_completions WHERE habit_id = :habitId AND local_date = :date")
    suspend fun deleteCompletion(habitId: Long, date: LocalDate): Int

    // Focus sessions
    @Query("SELECT * FROM focus_sessions ORDER BY started_at_millis DESC")
    fun observeAllFocusSessions(): Flow<List<FocusSessionEntity>>

    @Query("SELECT * FROM focus_sessions WHERE status = 'ACTIVE' ORDER BY started_at_millis DESC LIMIT 1")
    fun observeActiveFocusSession(): Flow<FocusSessionEntity?>

    @Query("SELECT * FROM focus_sessions WHERE id = :id LIMIT 1")
    suspend fun getFocusSessionById(id: Long): FocusSessionEntity?

    @Query("SELECT * FROM focus_sessions ORDER BY started_at_millis DESC")
    suspend fun getAllFocusSessionsSnapshot(): List<FocusSessionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFocusSession(session: FocusSessionEntity): Long

    @Update
    suspend fun updateFocusSession(session: FocusSessionEntity)

    @Query("DELETE FROM focus_sessions WHERE id = :id")
    suspend fun deleteFocusSession(id: Long): Int

    @Query("DELETE FROM focus_sessions WHERE local_date < :cutoffDate AND status != 'ACTIVE'")
    suspend fun deleteFocusSessionsBefore(cutoffDate: LocalDate): Int

    @Query("DELETE FROM focus_sessions")
    suspend fun deleteAllFocusSessions()
}
