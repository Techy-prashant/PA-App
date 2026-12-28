package `in`.prashant.paapp.core.data.repository

import `in`.prashant.paapp.core.data.local.CalendarEventDao
import `in`.prashant.paapp.core.data.local.toEntity
import `in`.prashant.paapp.core.data.local.toModel
import `in`.prashant.paapp.core.data.model.CalendarEvent
import `in`.prashant.paapp.core.scheduling.NoOpReminderAlarmScheduler
import `in`.prashant.paapp.core.scheduling.ReminderAlarmScheduler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.LocalDate

class OfflineCalendarEventRepository(
    private val calendarEventDao: CalendarEventDao,
    private val scheduler: ReminderAlarmScheduler = NoOpReminderAlarmScheduler,
    private val clock: Clock = Clock.systemDefaultZone(),
) : CalendarEventRepository {

    override fun observeAllEvents(): Flow<List<CalendarEvent>> =
        calendarEventDao.observeAll().map { rows -> rows.map { it.toModel() } }

    override fun observeEventsInRange(
        rangeStart: LocalDate,
        rangeEnd: LocalDate,
    ): Flow<List<CalendarEvent>> =
        calendarEventDao.observeInRange(rangeStart, rangeEnd)
            .map { rows -> rows.map { it.toModel() } }

    override suspend fun getAllEventsSnapshot(): List<CalendarEvent> =
        calendarEventDao.getAllSnapshot().map { it.toModel() }

    override suspend fun getEvent(eventId: Long): CalendarEvent? =
        calendarEventDao.getById(eventId)?.toModel()

    override suspend fun createEvent(event: CalendarEvent): Long {
        val now = clock.millis()
        val normalized = normalizeEvent(
            event = event.copy(
                id = 0L,
                createdAt = now,
                updatedAt = now,
            ),
        )
        val insertedId = calendarEventDao.insert(normalized.toEntity())
        val saved = normalized.copy(id = insertedId)
        if (saved.reminderEnabled) {
            scheduler.scheduleCalendarEventReminder(saved)
        }
        return insertedId
    }

    override suspend fun updateEvent(event: CalendarEvent) {
        val now = clock.millis()
        val normalized = normalizeEvent(event.copy(updatedAt = now))
        calendarEventDao.update(normalized.toEntity())
        if (normalized.reminderEnabled) {
            scheduler.scheduleCalendarEventReminder(normalized)
        } else {
            scheduler.cancelCalendarEventReminder(normalized.id)
        }
    }

    override suspend fun deleteEvent(eventId: Long) {
        scheduler.cancelCalendarEventReminder(eventId)
        calendarEventDao.deleteById(eventId)
    }

    override suspend fun deleteAllEvents() {
        val existing = calendarEventDao.getAllSnapshot()
        existing.forEach { scheduler.cancelCalendarEventReminder(it.id) }
        calendarEventDao.deleteAll()
    }

    override suspend fun restoreEvents(events: List<CalendarEvent>) {
        val now = clock.millis()
        events.forEach { raw ->
            val normalized = normalizeEvent(
                raw.copy(
                    id = 0L,
                    createdAt = if (raw.createdAt > 0L) raw.createdAt else now,
                    updatedAt = if (raw.updatedAt > 0L) raw.updatedAt else now,
                ),
            )
            val id = calendarEventDao.insert(normalized.toEntity())
            val saved = normalized.copy(id = id)
            if (saved.reminderEnabled) {
                scheduler.scheduleCalendarEventReminder(saved)
            }
        }
    }

    private fun normalizeEvent(event: CalendarEvent): CalendarEvent {
        val cleanTitle = event.title.trim()
        require(cleanTitle.isNotEmpty()) { "Event title cannot be blank." }
        val cleanDesc = event.description?.trim()?.takeIf { it.isNotEmpty() }
        val cleanLink = event.optionalLink?.trim()?.takeIf { it.isNotEmpty() }
        val safeEndDate = if (event.endDate.isBefore(event.startDate)) event.startDate else event.endDate
        val safeEndTime = if (safeEndDate == event.startDate && !event.endTime.isAfter(event.startTime)) {
            event.startTime.plusMinutes(30)
        } else {
            event.endTime
        }
        val finalEndDate = if (safeEndDate == event.startDate && safeEndTime.isBefore(event.startTime)) {
            event.startDate.plusDays(1)
        } else {
            safeEndDate
        }
        return event.copy(
            title = cleanTitle,
            description = cleanDesc,
            optionalLink = cleanLink,
            endDate = finalEndDate,
            endTime = safeEndTime,
            reminderMinutesBefore = event.reminderMinutesBefore.coerceIn(0, 1440),
        )
    }
}
