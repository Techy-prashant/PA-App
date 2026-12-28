package `in`.prashant.paapp.core.data.repository

import `in`.prashant.paapp.core.data.model.CalendarEvent
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

interface CalendarEventRepository {
    fun observeAllEvents(): Flow<List<CalendarEvent>>
    fun observeEventsInRange(rangeStart: LocalDate, rangeEnd: LocalDate): Flow<List<CalendarEvent>>
    suspend fun getAllEventsSnapshot(): List<CalendarEvent>
    suspend fun getEvent(eventId: Long): CalendarEvent?
    suspend fun createEvent(event: CalendarEvent): Long
    suspend fun updateEvent(event: CalendarEvent)
    suspend fun deleteEvent(eventId: Long)
    suspend fun deleteAllEvents()
    suspend fun restoreEvents(events: List<CalendarEvent>)
}
