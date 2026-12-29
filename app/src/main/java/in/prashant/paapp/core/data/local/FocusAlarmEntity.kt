package `in`.prashant.paapp.core.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import `in`.prashant.paapp.core.data.model.FocusAlarm
import `in`.prashant.paapp.core.data.model.RecurrenceBitmask

@Entity(
    tableName = "focus_alarms",
    indices = [
        Index(value = ["is_enabled", "hour", "minute"]),
    ],
)
data class FocusAlarmEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val label: String,
    val hour: Int,
    val minute: Int,
    @ColumnInfo(name = "repeat_weekdays")
    val repeatWeekdays: Int = 0,
    @ColumnInfo(name = "is_enabled")
    val isEnabled: Boolean = true,
    @ColumnInfo(name = "snooze_duration_minutes")
    val snoozeDurationMinutes: Int = FocusAlarm.DEFAULT_SNOOZE_MINUTES,
    @ColumnInfo(name = "snoozed_until_epoch_millis")
    val snoozedUntilEpochMillis: Long? = null,
    @ColumnInfo(name = "ringing_started_at_millis")
    val ringingStartedAtMillis: Long? = null,
    @ColumnInfo(name = "require_camera_dismiss")
    val requireCameraDismiss: Boolean = true,
    @ColumnInfo(name = "sound_uri")
    val soundUri: String? = null,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,
)

fun FocusAlarmEntity.toModel(): FocusAlarm = FocusAlarm(
    id = id,
    label = label,
    hour = hour,
    minute = minute,
    repeatWeekdays = RecurrenceBitmask.decode(repeatWeekdays),
    isEnabled = isEnabled,
    snoozeDurationMinutes = snoozeDurationMinutes,
    snoozedUntilEpochMillis = snoozedUntilEpochMillis,
    ringingStartedAtMillis = ringingStartedAtMillis,
    requireCameraDismiss = requireCameraDismiss,
    soundUri = soundUri,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

fun FocusAlarm.toEntity(): FocusAlarmEntity = FocusAlarmEntity(
    id = id,
    label = label,
    hour = hour,
    minute = minute,
    repeatWeekdays = RecurrenceBitmask.encode(repeatWeekdays),
    isEnabled = isEnabled,
    snoozeDurationMinutes = snoozeDurationMinutes,
    snoozedUntilEpochMillis = snoozedUntilEpochMillis,
    ringingStartedAtMillis = ringingStartedAtMillis,
    requireCameraDismiss = requireCameraDismiss,
    soundUri = soundUri,
    createdAt = createdAt,
    updatedAt = updatedAt,
)
