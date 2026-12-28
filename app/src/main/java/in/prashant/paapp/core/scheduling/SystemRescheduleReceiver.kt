package `in`.prashant.paapp.core.scheduling

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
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
                app.appContainer.reminderAlarmScheduler.rescheduleAll(
                    reminders = reminders,
                    alarms = alarms,
                )
            } finally {
                pendingResult.finish()
            }
        }
    }

    private companion object {
        val SUPPORTED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED,
        )
    }
}
