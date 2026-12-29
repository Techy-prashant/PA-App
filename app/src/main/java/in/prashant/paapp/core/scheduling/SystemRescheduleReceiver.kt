package `in`.prashant.paapp.core.scheduling

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import `in`.prashant.paapp.PAApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Restores all active reminders and enabled focus alarms cleanly across device reboot,
 * timezone changes, manual clock changes, app updates, and exact-alarm permission changes.
 */
class SystemRescheduleReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action !in SUPPORTED_ACTIONS) return

        val app = context.applicationContext as? PAApp ?: return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val reminders = app.appContainer.reminderRepository.getAllRemindersSnapshot()
                val alarms = app.appContainer.focusAlarmRepository.getAllAlarmsSnapshot()
                val events = app.appContainer.calendarEventRepository.getAllEventsSnapshot()
                app.appContainer.reminderAlarmScheduler.rescheduleAll(
                    reminders = reminders,
                    alarms = alarms,
                )
                events.filter { it.reminderEnabled }.forEach { event ->
                    app.appContainer.reminderAlarmScheduler.scheduleCalendarEventReminder(event)
                }
                `in`.prashant.paapp.core.activity.AllDayStepTracker.schedulePeriodicSync(context)
                `in`.prashant.paapp.core.activity.AllDayStepTracker.enqueueImmediateSync(context)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private companion object {
        val SUPPORTED_ACTIONS: Set<String> = buildSet {
            add(Intent.ACTION_BOOT_COMPLETED)
            add(Intent.ACTION_TIMEZONE_CHANGED)
            add(Intent.ACTION_TIME_CHANGED)
            add(Intent.ACTION_MY_PACKAGE_REPLACED)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED)
            }
        }
    }
}
