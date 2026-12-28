package `in`.prashant.paapp.core.scheduling

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import `in`.prashant.paapp.MainActivity
import `in`.prashant.paapp.core.data.model.CalendarEvent
import `in`.prashant.paapp.core.data.model.FocusAlarm
import `in`.prashant.paapp.core.data.model.FocusAlarmScheduleCalculator
import `in`.prashant.paapp.core.data.model.PendingIntentIds
import `in`.prashant.paapp.core.data.model.Reminder
import `in`.prashant.paapp.core.data.model.ReminderScheduleAction
import `in`.prashant.paapp.core.data.model.ReminderScheduleCalculator
import `in`.prashant.paapp.core.data.model.ReminderSchedulingMode
import `in`.prashant.paapp.core.notifications.PAAppNotificationManager
import `in`.prashant.paapp.core.permissions.PermissionStatusHelper
import java.time.Clock
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

class AndroidReminderAlarmScheduler(
    context: Context,
    private val clock: Clock = Clock.systemDefaultZone(),
) : ReminderAlarmScheduler {

    private val appContext = context.applicationContext
    private val alarmManager: AlarmManager?
        get() = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager

    override fun canScheduleExactAlarms(): Boolean =
        PermissionStatusHelper.canScheduleExactAlarms(appContext)

    override fun scheduleReminder(reminder: Reminder) {
        if (reminder.id <= 0L) return
        val nowMs = clock.millis()
        val zone = clock.zone
        val action = ReminderScheduleCalculator.evaluateScheduleAction(
            reminder = reminder,
            exactAlarmsAllowed = canScheduleExactAlarms(),
            nowMillis = nowMs,
            zoneId = zone,
        )

        when (action) {
            ReminderScheduleAction.Cancel -> {
                cancelReminder(reminder.id)
            }
            is ReminderScheduleAction.ScheduleWorkManager -> {
                cancelReminderAlarmIntent(reminder.id)
                val request = OneTimeWorkRequestBuilder<ReminderWorker>()
                    .setInitialDelay(action.initialDelayMillis, TimeUnit.MILLISECONDS)
                    .setInputData(workDataOf(PAAppNotificationManager.EXTRA_REMINDER_ID to reminder.id))
                    .addTag(reminderWorkName(reminder.id))
                    .build()
                WorkManager.getInstance(appContext).enqueueUniqueWork(
                    reminderWorkName(reminder.id),
                    ExistingWorkPolicy.REPLACE,
                    request,
                )
            }
            is ReminderScheduleAction.ScheduleAlarmManager -> {
                WorkManager.getInstance(appContext).cancelUniqueWork(reminderWorkName(reminder.id))
                val triggerPi = buildReminderTriggerPendingIntent(reminder.id)
                val manager = alarmManager ?: return
                manager.cancel(triggerPi)
                if (action.useExact && canScheduleExactAlarms()) {
                    runCatching {
                        manager.setExactAndAllowWhileIdle(
                            AlarmManager.RTC_WAKEUP,
                            action.triggerAtMillis,
                            triggerPi,
                        )
                    }.onFailure {
                        manager.setAndAllowWhileIdle(
                            AlarmManager.RTC_WAKEUP,
                            action.triggerAtMillis,
                            triggerPi,
                        )
                    }
                } else {
                    manager.setAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        action.triggerAtMillis,
                        triggerPi,
                    )
                }
            }
        }
    }

    override fun cancelReminder(reminderId: Long) {
        if (reminderId <= 0L) return
        WorkManager.getInstance(appContext).cancelUniqueWork(reminderWorkName(reminderId))
        cancelReminderAlarmIntent(reminderId)
        PAAppNotificationManager.cancelReminderNotification(appContext, reminderId)
    }

    override fun scheduleCalendarEventReminder(event: CalendarEvent) {
        if (event.id <= 0L) return
        if (!event.reminderEnabled) {
            cancelCalendarEventReminder(event.id)
            return
        }
        val nowMs = clock.millis()
        val triggerMs = event.reminderTriggerEpochMillis(clock.zone) ?: run {
            cancelCalendarEventReminder(event.id)
            return
        }
        if (triggerMs + ReminderScheduleCalculator.PAST_DUE_GRACE_MILLIS < nowMs) {
            cancelCalendarEventReminder(event.id)
            return
        }
        val effectiveTriggerMs = maxOf(triggerMs, nowMs + 250L)
        val manager = alarmManager ?: return
        val triggerPi = buildCalendarEventTriggerPendingIntent(event.id)
        manager.cancel(triggerPi)
        if (event.reminderSchedulingMode == ReminderSchedulingMode.EXACT_PREFERRED && canScheduleExactAlarms()) {
            runCatching {
                manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, effectiveTriggerMs, triggerPi)
            }.onFailure {
                manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, effectiveTriggerMs, triggerPi)
            }
        } else {
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, effectiveTriggerMs, triggerPi)
        }
    }

    override fun cancelCalendarEventReminder(eventId: Long) {
        if (eventId <= 0L) return
        alarmManager?.cancel(buildCalendarEventTriggerPendingIntent(eventId))
        PAAppNotificationManager.cancelCalendarEventNotification(appContext, eventId)
    }

    private fun buildCalendarEventTriggerPendingIntent(eventId: Long): PendingIntent {
        val intent = Intent(appContext, CalendarEventReminderReceiver::class.java).apply {
            action = CalendarEventReminderReceiver.ACTION_TRIGGER
            data = Uri.parse("paapp://calendar-event/$eventId")
            putExtra(PAAppNotificationManager.EXTRA_CALENDAR_EVENT_ID, eventId)
        }
        return PendingIntent.getBroadcast(
            appContext,
            PendingIntentIds.calendarEventTriggerRequestCode(eventId),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    override fun scheduleFocusAlarm(alarm: FocusAlarm) {
        if (alarm.id <= 0L) return
        if (!alarm.isEnabled) {
            cancelFocusAlarm(alarm.id)
            return
        }
        val now = ZonedDateTime.now(clock)
        val next = FocusAlarmScheduleCalculator.nextTriggerDateTime(alarm, now) ?: run {
            cancelFocusAlarm(alarm.id)
            return
        }
        val triggerMs = next.toInstant().toEpochMilli()
        val manager = alarmManager ?: return
        val triggerPi = buildAlarmTriggerPendingIntent(alarm.id)
        manager.cancel(triggerPi)

        val showPi = PendingIntent.getActivity(
            appContext,
            PendingIntentIds.alarmTriggerRequestCode(alarm.id),
            Intent(appContext, MainActivity::class.java).apply {
                putExtra(PAAppNotificationManager.EXTRA_OPEN_DESTINATION, PAAppNotificationManager.DESTINATION_PLANNER)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        if (canScheduleExactAlarms()) {
            runCatching {
                val info = AlarmManager.AlarmClockInfo(triggerMs, showPi)
                manager.setAlarmClock(info, triggerPi)
            }.onFailure {
                manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, triggerPi)
            }
        } else {
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, triggerPi)
        }
    }

    override fun cancelFocusAlarm(alarmId: Long) {
        if (alarmId <= 0L) return
        val manager = alarmManager
        val triggerPi = buildAlarmTriggerPendingIntent(alarmId)
        manager?.cancel(triggerPi)
        FocusAlarmRingingService.stop(appContext)
        PAAppNotificationManager.cancelAlarmNotification(appContext, alarmId)
    }

    override fun rescheduleAll(reminders: List<Reminder>, alarms: List<FocusAlarm>) {
        reminders.forEach { reminder ->
            scheduleReminder(reminder)
        }
        alarms.forEach { alarm ->
            if (alarm.isEnabled) {
                scheduleFocusAlarm(alarm)
            } else {
                cancelFocusAlarm(alarm.id)
            }
        }
    }

    private fun cancelReminderAlarmIntent(reminderId: Long) {
        val manager = alarmManager ?: return
        manager.cancel(buildReminderTriggerPendingIntent(reminderId))
    }

    private fun buildReminderTriggerPendingIntent(reminderId: Long): PendingIntent {
        val intent = Intent(appContext, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_TRIGGER
            data = Uri.parse("paapp://reminder/$reminderId")
            putExtra(PAAppNotificationManager.EXTRA_REMINDER_ID, reminderId)
        }
        return PendingIntent.getBroadcast(
            appContext,
            PendingIntentIds.reminderTriggerRequestCode(reminderId),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun buildAlarmTriggerPendingIntent(alarmId: Long): PendingIntent {
        val intent = Intent(appContext, FocusAlarmReceiver::class.java).apply {
            action = FocusAlarmReceiver.ACTION_TRIGGER
            data = Uri.parse("paapp://alarm/$alarmId")
            putExtra(PAAppNotificationManager.EXTRA_ALARM_ID, alarmId)
        }
        return PendingIntent.getBroadcast(
            appContext,
            PendingIntentIds.alarmTriggerRequestCode(alarmId),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun reminderWorkName(reminderId: Long): String = "paapp_reminder_$reminderId"
}
