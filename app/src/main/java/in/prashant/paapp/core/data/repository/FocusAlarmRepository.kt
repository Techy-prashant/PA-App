package `in`.prashant.paapp.core.data.repository

import `in`.prashant.paapp.core.data.model.FocusAlarm
import kotlinx.coroutines.flow.Flow
import java.time.DayOfWeek

interface FocusAlarmRepository {
    fun observeAllAlarms(): Flow<List<FocusAlarm>>
    suspend fun getAllAlarmsSnapshot(): List<FocusAlarm>
    suspend fun getAlarm(id: Long): FocusAlarm?
    suspend fun createAlarm(
        label: String,
        hour: Int,
        minute: Int,
        repeatWeekdays: Set<DayOfWeek> = emptySet(),
        isEnabled: Boolean = true,
        snoozeDurationMinutes: Int = FocusAlarm.DEFAULT_SNOOZE_MINUTES,
        requireCameraDismiss: Boolean = true,
        soundUri: String? = null,
    ): Long

    suspend fun updateAlarm(alarm: FocusAlarm)
    suspend fun setAlarmEnabled(alarmId: Long, enabled: Boolean)
    suspend fun markAlarmRinging(alarmId: Long)
    suspend fun snoozeAlarm(alarmId: Long): Long?
    suspend fun dismissAlarm(alarmId: Long)
    suspend fun deleteAlarm(alarmId: Long)
    suspend fun deleteAllAlarms()
    suspend fun restoreAlarms(alarms: List<FocusAlarm>)
}
