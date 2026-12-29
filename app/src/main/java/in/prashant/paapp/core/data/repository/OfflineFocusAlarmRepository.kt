package `in`.prashant.paapp.core.data.repository

import `in`.prashant.paapp.core.data.local.FocusAlarmDao
import `in`.prashant.paapp.core.data.local.FocusAlarmEntity
import `in`.prashant.paapp.core.data.local.toEntity
import `in`.prashant.paapp.core.data.local.toModel
import `in`.prashant.paapp.core.data.model.FocusAlarm
import `in`.prashant.paapp.core.data.model.FocusAlarmScheduleCalculator
import `in`.prashant.paapp.core.data.model.RecurrenceBitmask
import `in`.prashant.paapp.core.scheduling.NoOpReminderAlarmScheduler
import `in`.prashant.paapp.core.scheduling.ReminderAlarmScheduler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.DayOfWeek

class OfflineFocusAlarmRepository(
    private val focusAlarmDao: FocusAlarmDao,
    private val scheduler: ReminderAlarmScheduler = NoOpReminderAlarmScheduler,
    private val clock: Clock = Clock.systemDefaultZone(),
) : FocusAlarmRepository {

    override fun observeAllAlarms(): Flow<List<FocusAlarm>> =
        focusAlarmDao.observeAllAlarms().map { entities -> entities.map { it.toModel() } }

    override suspend fun getAllAlarmsSnapshot(): List<FocusAlarm> =
        focusAlarmDao.getAllAlarmsSnapshot().map { it.toModel() }

    override suspend fun getAlarm(id: Long): FocusAlarm? =
        focusAlarmDao.getAlarmById(id)?.toModel()

    override suspend fun createAlarm(
        label: String,
        hour: Int,
        minute: Int,
        repeatWeekdays: Set<DayOfWeek>,
        isEnabled: Boolean,
        snoozeDurationMinutes: Int,
        requireCameraDismiss: Boolean,
        soundUri: String?,
    ): Long {
        val cleanLabel = label.trim().ifEmpty { "Focus alarm" }
        val now = clock.millis()
        val id = focusAlarmDao.insertAlarm(
            FocusAlarmEntity(
                label = cleanLabel,
                hour = hour.coerceIn(0, 23),
                minute = minute.coerceIn(0, 59),
                repeatWeekdays = RecurrenceBitmask.encode(repeatWeekdays),
                isEnabled = isEnabled,
                snoozeDurationMinutes = snoozeDurationMinutes.coerceIn(1, 60),
                snoozedUntilEpochMillis = null,
                ringingStartedAtMillis = null,
                requireCameraDismiss = requireCameraDismiss,
                soundUri = soundUri,
                createdAt = now,
                updatedAt = now,
            ),
        )
        focusAlarmDao.getAlarmById(id)?.toModel()?.let { saved ->
            if (saved.isEnabled) {
                scheduler.scheduleFocusAlarm(saved)
            } else {
                scheduler.cancelFocusAlarm(saved.id)
            }
        }
        return id
    }

    override suspend fun updateAlarm(alarm: FocusAlarm) {
        val normalized = alarm.copy(
            label = alarm.label.trim().ifEmpty { "Focus alarm" },
            hour = alarm.hour.coerceIn(0, 23),
            minute = alarm.minute.coerceIn(0, 59),
            snoozeDurationMinutes = alarm.snoozeDurationMinutes.coerceIn(1, 60),
            snoozedUntilEpochMillis = null,
            ringingStartedAtMillis = null,
            updatedAt = clock.millis(),
        )
        focusAlarmDao.updateAlarm(normalized.toEntity())
        if (normalized.isEnabled) {
            scheduler.scheduleFocusAlarm(normalized)
        } else {
            scheduler.cancelFocusAlarm(normalized.id)
        }
    }

    override suspend fun setAlarmEnabled(alarmId: Long, enabled: Boolean) {
        focusAlarmDao.setAlarmEnabled(
            alarmId = alarmId,
            enabled = enabled,
            updatedAt = clock.millis(),
        )
        val alarm = focusAlarmDao.getAlarmById(alarmId)?.toModel() ?: return
        if (enabled) {
            scheduler.scheduleFocusAlarm(alarm)
        } else {
            scheduler.cancelFocusAlarm(alarmId)
        }
    }

    override suspend fun markAlarmRinging(alarmId: Long) {
        val now = clock.millis()
        focusAlarmDao.markAlarmRinging(
            alarmId = alarmId,
            ringingStartedAtMillis = now,
            updatedAt = now,
        )
    }

    override suspend fun snoozeAlarm(alarmId: Long): Long? {
        val alarm = focusAlarmDao.getAlarmById(alarmId)?.toModel() ?: return null
        val now = clock.millis()
        val snoozeUntil = FocusAlarmScheduleCalculator.calculateSnoozeUntilMillis(
            nowMillis = now,
            snoozeDurationMinutes = alarm.snoozeDurationMinutes,
        )
        focusAlarmDao.snoozeAlarm(
            alarmId = alarmId,
            snoozedUntilEpochMillis = snoozeUntil,
            updatedAt = now,
        )
        focusAlarmDao.getAlarmById(alarmId)?.toModel()?.let { updated ->
            scheduler.scheduleFocusAlarm(updated)
        }
        return snoozeUntil
    }

    override suspend fun dismissAlarm(alarmId: Long) {
        val alarm = focusAlarmDao.getAlarmById(alarmId)?.toModel() ?: return
        val keepEnabled = alarm.isRepeating
        focusAlarmDao.dismissAlarm(
            alarmId = alarmId,
            keepEnabled = keepEnabled,
            updatedAt = clock.millis(),
        )
        if (keepEnabled) {
            focusAlarmDao.getAlarmById(alarmId)?.toModel()?.let { nextCycle ->
                scheduler.scheduleFocusAlarm(nextCycle)
            }
        } else {
            scheduler.cancelFocusAlarm(alarmId)
        }
    }

    override suspend fun deleteAlarm(alarmId: Long) {
        scheduler.cancelFocusAlarm(alarmId)
        focusAlarmDao.deleteAlarmById(alarmId)
    }

    override suspend fun deleteAllAlarms() {
        focusAlarmDao.getAllAlarmsSnapshot().forEach { scheduler.cancelFocusAlarm(it.id) }
        focusAlarmDao.deleteAllAlarms()
    }

    override suspend fun restoreAlarms(alarms: List<FocusAlarm>) {
        alarms.forEach { alarm ->
            val entity = alarm.copy(
                id = 0L,
                snoozedUntilEpochMillis = null,
                ringingStartedAtMillis = null,
            ).toEntity()
            val newId = focusAlarmDao.insertAlarm(entity)
            focusAlarmDao.getAlarmById(newId)?.toModel()?.let { saved ->
                if (saved.isEnabled) {
                    scheduler.scheduleFocusAlarm(saved)
                }
            }
        }
    }
}
