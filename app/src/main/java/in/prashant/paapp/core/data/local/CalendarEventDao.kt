package `in`.prashant.paapp.core.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

@Dao
interface CalendarEventDao {

    @Query("SELECT * FROM calendar_events ORDER BY start_date ASC, start_time ASC, id ASC")
    fun observeAll(): Flow<List<CalendarEventEntity>>

    @Query(
        """
        SELECT * FROM calendar_events
        WHERE end_date >= :rangeStart AND start_date <= :rangeEnd
        ORDER BY start_date ASC, start_time ASC, id ASC
        """,
    )
    fun observeInRange(rangeStart: LocalDate, rangeEnd: LocalDate): Flow<List<CalendarEventEntity>>

    @Query("SELECT * FROM calendar_events ORDER BY start_date ASC, start_time ASC, id ASC")
    suspend fun getAllSnapshot(): List<CalendarEventEntity>

    @Query("SELECT * FROM calendar_events WHERE id = :eventId LIMIT 1")
    suspend fun getById(eventId: Long): CalendarEventEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: CalendarEventEntity): Long

    @Update
    suspend fun update(entity: CalendarEventEntity)

    @Query("DELETE FROM calendar_events WHERE id = :eventId")
    suspend fun deleteById(eventId: Long)

    @Query("DELETE FROM calendar_events")
    suspend fun deleteAll()
}
