package `in`.prashant.paapp.core.scheduling

import `in`.prashant.paapp.core.data.model.CalendarEvent
import `in`.prashant.paapp.core.data.model.FocusAlarm
import `in`.prashant.paapp.core.data.model.Reminder

interface ReminderAlarmScheduler {
    fun canScheduleExactAlarms(): Boolean
    fun scheduleReminder(reminder: Reminder)
    fun cancelReminder(reminderId: Long)
    fun scheduleCalendarEventReminder(event: CalendarEvent) {}
    fun cancelCalendarEventReminder(eventId: Long) {}
    fun scheduleFocusAlarm(alarm: FocusAlarm)
    fun cancelFocusAlarm(alarmId: Long)
    fun rescheduleAll(reminders: List<Reminder>, alarms: List<FocusAlarm>)
}

object NoOpReminderAlarmScheduler : ReminderAlarmScheduler {
    override fun canScheduleExactAlarms(): Boolean = false
    override fun scheduleReminder(reminder: Reminder) = Unit
    override fun cancelReminder(reminderId: Long) = Unit
    override fun scheduleCalendarEventReminder(event: CalendarEvent) = Unit
    override fun cancelCalendarEventReminder(eventId: Long) = Unit
    override fun scheduleFocusAlarm(alarm: FocusAlarm) = Unit
    override fun cancelFocusAlarm(alarmId: Long) = Unit
    override fun rescheduleAll(reminders: List<Reminder>, alarms: List<FocusAlarm>) = Unit
}
