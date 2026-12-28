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

/**
 * Surfaces normal notification alerts for scheduled calendar events (Activity Sessions).
 * Never launches the full-screen focus alarm camera screen.
 */
class CalendarEventReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val eventId = intent?.getLongExtra(PAAppNotificationManager.EXTRA_CALENDAR_EVENT_ID, -1L) ?: -1L
        if (eventId <= 0L) return

        val pendingResult = goAsync()
        val app = context.applicationContext as? PAApp
        if (app == null) {
            pendingResult.finish()
            return
        }

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val container = app.appContainer
                when (intent?.action) {
                    ACTION_TRIGGER -> {
                        val event = container.calendarEventRepository.getEvent(eventId)
                        if (event != null && event.reminderEnabled) {
                            val profile = container.userProfileRepository.userProfile.first()
                            PAAppNotificationManager.showCalendarEventReminderNotification(
                                context = context.applicationContext,
                                event = event,
                                userProfile = profile,
                            )
                        }
                    }
                    ACTION_DISMISS -> {
                        PAAppNotificationManager.cancelCalendarEventNotification(
                            context.applicationContext,
                            eventId,
                        )
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_TRIGGER = "in.prashant.paapp.ACTION_CALENDAR_EVENT_REMINDER_TRIGGER"
        const val ACTION_DISMISS = "in.prashant.paapp.ACTION_CALENDAR_EVENT_REMINDER_DISMISS"
    }
}
