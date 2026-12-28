package `in`.prashant.paapp.core.scheduling

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import `in`.prashant.paapp.PAApp
import `in`.prashant.paapp.core.notifications.PAAppNotificationManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val reminderId = intent?.getLongExtra(PAAppNotificationManager.EXTRA_REMINDER_ID, -1L) ?: -1L
        if (reminderId <= 0L) return

        val app = context.applicationContext as? PAApp ?: return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                when (intent?.action) {
                    ACTION_TRIGGER -> {
                        val reminder = app.appContainer.reminderRepository.getReminder(reminderId)
                        if (reminder != null && !reminder.isCompleted) {
                            val profile = app.appContainer.userProfileRepository.userProfile.first()
                            PAAppNotificationManager.showReminderNotification(
                                context = context.applicationContext,
                                reminder = reminder,
                                userProfile = profile,
                            )
                        }
                    }
                    ACTION_COMPLETE -> {
                        app.appContainer.reminderRepository.setReminderCompleted(
                            reminderId = reminderId,
                            completed = true,
                        )
                        PAAppNotificationManager.cancelReminderNotification(context.applicationContext, reminderId)
                    }
                    ACTION_DISMISS -> {
                        app.appContainer.reminderRepository.setReminderCompleted(
                            reminderId = reminderId,
                            completed = true,
                        )
                        PAAppNotificationManager.cancelReminderNotification(context.applicationContext, reminderId)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_TRIGGER = "in.prashant.paapp.ACTION_REMINDER_TRIGGER"
        const val ACTION_COMPLETE = "in.prashant.paapp.ACTION_REMINDER_COMPLETE"
        const val ACTION_DISMISS = "in.prashant.paapp.ACTION_REMINDER_DISMISS"
    }
}
