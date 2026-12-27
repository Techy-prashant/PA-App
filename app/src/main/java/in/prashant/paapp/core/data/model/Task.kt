package `in`.prashant.paapp.core.data.model

import java.time.LocalDate
import java.time.LocalTime

data class Task(
    val id: Long = 0L,
    val title: String,
    val description: String? = null,
    val scheduledDate: LocalDate,
    val scheduledTime: LocalTime? = null,
    val isCompleted: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long,
)
