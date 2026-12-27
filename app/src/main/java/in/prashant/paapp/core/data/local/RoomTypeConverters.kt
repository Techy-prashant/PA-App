package `in`.prashant.paapp.core.data.local

import androidx.room.TypeConverter
import `in`.prashant.paapp.core.data.model.OccurrenceStatus
import `in`.prashant.paapp.core.data.model.RepeatType
import java.time.LocalDate
import java.time.LocalTime

class RoomTypeConverters {

    @TypeConverter
    fun fromLocalDate(value: LocalDate?): String? = value?.toString()

    @TypeConverter
    fun toLocalDate(value: String?): LocalDate? = value?.let(LocalDate::parse)

    @TypeConverter
    fun fromLocalTime(value: LocalTime?): Int? = value?.toSecondOfDay()

    @TypeConverter
    fun toLocalTime(seconds: Int?): LocalTime? = seconds?.toLong()?.let(LocalTime::ofSecondOfDay)

    @TypeConverter
    fun fromRepeatType(value: RepeatType?): String = (value ?: RepeatType.NONE).name

    @TypeConverter
    fun toRepeatType(value: String?): RepeatType =
        value?.let { raw -> RepeatType.entries.find { it.name == raw } } ?: RepeatType.NONE

    @TypeConverter
    fun fromOccurrenceStatus(value: OccurrenceStatus?): String =
        (value ?: OccurrenceStatus.PENDING).name

    @TypeConverter
    fun toOccurrenceStatus(value: String?): OccurrenceStatus =
        value?.let { raw -> OccurrenceStatus.entries.find { it.name == raw } } ?: OccurrenceStatus.PENDING
}
