package `in`.prashant.paapp.core.scheduling

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.text.format.DateFormat
import androidx.core.content.ContextCompat
import `in`.prashant.paapp.PAApp
import `in`.prashant.paapp.core.notifications.PAAppNotificationManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class FocusAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val alarmId = intent?.getLongExtra(PAAppNotificationManager.EXTRA_ALARM_ID, -1L) ?: -1L
        if (alarmId <= 0L) return

        val app = context.applicationContext as? PAApp ?: return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                when (intent?.action) {
                    ACTION_TRIGGER -> {
                        val alarm = app.appContainer.focusAlarmRepository.getAlarm(alarmId)
                        if (alarm != null && alarm.isEnabled) {
                            val profile = app.appContainer.userProfileRepository.userProfile.first()
                            val is24Hour = profile.timeFormatPreference.resolveIs24Hour(
                                DateFormat.is24HourFormat(context.applicationContext),
                            )
                            app.appContainer.focusAlarmRepository.markAlarmRinging(alarmId)
                            PAAppNotificationManager.showFocusAlarmNotification(
                                context = context.applicationContext,
                                alarm = alarm.copy(ringingStartedAtMillis = System.currentTimeMillis()),
                                is24Hour = is24Hour,
                            )
                            val serviceIntent = FocusAlarmRingingService.startIntent(
                                context = context.applicationContext,
                                alarmId = alarmId,
                            )
                            runCatching {
                                ContextCompat.startForegroundService(context.applicationContext, serviceIntent)
                            }
                        }
                    }
                    ACTION_SNOOZE -> {
                        FocusAlarmRingingService.stop(context.applicationContext)
                        PAAppNotificationManager.cancelAlarmNotification(context.applicationContext, alarmId)
                        app.appContainer.focusAlarmRepository.snoozeAlarm(alarmId)
                    }
                    ACTION_DISMISS -> {
                        FocusAlarmRingingService.stop(context.applicationContext)
                        PAAppNotificationManager.cancelAlarmNotification(context.applicationContext, alarmId)
                        app.appContainer.focusAlarmRepository.dismissAlarm(alarmId)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_TRIGGER = "in.prashant.paapp.ACTION_FOCUS_ALARM_TRIGGER"
        const val ACTION_SNOOZE = "in.prashant.paapp.ACTION_FOCUS_ALARM_SNOOZE"
        const val ACTION_DISMISS = "in.prashant.paapp.ACTION_FOCUS_ALARM_DISMISS"
    }
}
