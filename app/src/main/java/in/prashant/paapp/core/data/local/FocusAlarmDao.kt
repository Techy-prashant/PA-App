package `in`.prashant.paapp.core.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface FocusAlarmDao {

    @Query("SELECT * FROM focus_alarms ORDER BY is_enabled DESC, hour ASC, minute ASC, id ASC")
    fun observeAllAlarms(): Flow<List<FocusAlarmEntity>>

    @Query("SELECT * FROM focus_alarms ORDER BY hour ASC, minute ASC, id ASC")
    suspend fun getAllAlarmsSnapshot(): List<FocusAlarmEntity>

    @Query("SELECT * FROM focus_alarms WHERE id = :alarmId LIMIT 1")
    suspend fun getAlarmById(alarmId: Long): FocusAlarmEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAlarm(alarm: FocusAlarmEntity): Long

    @Update
    suspend fun updateAlarm(alarm: FocusAlarmEntity)

    @Query(
        """
        UPDATE focus_alarms
        SET is_enabled = :enabled,
            snoozed_until_epoch_millis = CASE WHEN :enabled = 0 THEN NULL ELSE snoozed_until_epoch_millis END,
            ringing_started_at_millis = CASE WHEN :enabled = 0 THEN NULL ELSE ringing_started_at_millis END,
            updated_at = :updatedAt
        WHERE id = :alarmId
        """,
    )
    suspend fun setAlarmEnabled(alarmId: Long, enabled: Boolean, updatedAt: Long)

    @Query(
        """
        UPDATE focus_alarms
        SET ringing_started_at_millis = :ringingStartedAtMillis,
            snoozed_until_epoch_millis = NULL,
            updated_at = :updatedAt
        WHERE id = :alarmId
        """,
    )
    suspend fun markAlarmRinging(alarmId: Long, ringingStartedAtMillis: Long, updatedAt: Long)

    @Query(
        """
        UPDATE focus_alarms
        SET ringing_started_at_millis = NULL,
            snoozed_until_epoch_millis = :snoozedUntilEpochMillis,
            is_enabled = 1,
            updated_at = :updatedAt
        WHERE id = :alarmId
        """,
    )
    suspend fun snoozeAlarm(alarmId: Long, snoozedUntilEpochMillis: Long, updatedAt: Long)

    @Query(
        """
        UPDATE focus_alarms
        SET ringing_started_at_millis = NULL,
            snoozed_until_epoch_millis = NULL,
            is_enabled = :keepEnabled,
            updated_at = :updatedAt
        WHERE id = :alarmId
        """,
    )
    suspend fun dismissAlarm(alarmId: Long, keepEnabled: Boolean, updatedAt: Long)

    @Query("DELETE FROM focus_alarms WHERE id = :alarmId")
    suspend fun deleteAlarmById(alarmId: Long)

    @Query("DELETE FROM focus_alarms")
    suspend fun deleteAllAlarms()
}
