package `in`.prashant.paapp.core.data.local

import androidx.room.TypeConverter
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
}
