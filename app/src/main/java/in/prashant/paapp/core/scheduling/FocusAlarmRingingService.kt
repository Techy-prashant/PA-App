package `in`.prashant.paapp.core.scheduling

import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import `in`.prashant.paapp.PAApp
import `in`.prashant.paapp.R
import `in`.prashant.paapp.core.data.model.FocusAlarm
import `in`.prashant.paapp.core.data.model.FocusAlarmScheduleCalculator
import `in`.prashant.paapp.core.data.model.PendingIntentIds
import `in`.prashant.paapp.core.notifications.PAAppNotificationManager
import `in`.prashant.paapp.core.permissions.RingtonePickerHelper
import `in`.prashant.paapp.feature.alarm.FocusAlarmRingingActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Short-lived foreground service active only while a Focus Alarm is actively ringing.
 * Respects user alarm sound & notification preferences and stops immediately on Snooze,
 * Dismiss, or the 90-second safety timeout.
 */
class FocusAlarmRingingService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaPlayer: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var timeoutJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelfCleanly()
            return START_NOT_STICKY
        }

        val alarmId = intent?.getLongExtra(PAAppNotificationManager.EXTRA_ALARM_ID, -1L) ?: -1L
        if (alarmId <= 0L) {
            stopSelf()
            return START_NOT_STICKY
        }

        PAAppNotificationManager.ensureChannels(this)
        promoteToForeground(alarmId)

        serviceScope.launch {
            val container = (application as? PAApp)?.appContainer
            val alarm = container?.focusAlarmRepository?.getAlarm(alarmId)
            val profile = container?.userProfileRepository?.userProfile?.first()

            if (alarm == null) {
                stopSelfCleanly()
                return@launch
            }

            // Refresh notification with rich title/snooze/dismiss actions
            updateForegroundNotification(alarm)

            val canPlayAlert = profile == null ||
                (profile.notificationsEnabled && profile.alarmNotificationsEnabled)
            val soundUriString = profile?.alarmSoundUri

            if (canPlayAlert && soundUriString != RingtonePickerHelper.SILENT_SENTINEL) {
                startAlarmAudio(soundUriString)
            }
            if (canPlayAlert) {
                startVibration()
            }

            timeoutJob?.cancel()
            timeoutJob = launch {
                delay(AUTO_SILENCE_MS)
                container.focusAlarmRepository.snoozeAlarm(alarmId)
                PAAppNotificationManager.cancelAlarmNotification(this@FocusAlarmRingingService, alarmId)
                stopSelfCleanly()
            }
        }

        return START_NOT_STICKY
    }

    private fun promoteToForeground(alarmId: Long) {
        val placeholder = NotificationCompat.Builder(this, PAAppNotificationManager.FOCUS_ALARMS_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Focus alarm")
            .setContentText("Ringing")
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setOngoing(true)
            .build()

        val notifId = PendingIntentIds.alarmNotificationId(alarmId)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceCompat.startForeground(
                this,
                notifId,
                placeholder,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
            )
        } else {
            startForeground(notifId, placeholder)
        }
    }

    private fun updateForegroundNotification(alarm: FocusAlarm) {
        val fullScreenIntent = Intent(this, FocusAlarmRingingActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            data = Uri.parse("paapp://alarm/${alarm.id}/ringing")
            putExtra(PAAppNotificationManager.EXTRA_ALARM_ID, alarm.id)
        }
        val fullScreenPi = PendingIntent.getActivity(
            this,
            PendingIntentIds.alarmTriggerRequestCode(alarm.id),
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val snoozePi = PendingIntent.getBroadcast(
            this,
            PendingIntentIds.alarmActionRequestCode(alarm.id, 1),
            Intent(this, FocusAlarmReceiver::class.java).apply {
                action = FocusAlarmReceiver.ACTION_SNOOZE
                data = Uri.parse("paapp://alarm/${alarm.id}/snooze")
                putExtra(PAAppNotificationManager.EXTRA_ALARM_ID, alarm.id)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val dismissPi = PendingIntent.getBroadcast(
            this,
            PendingIntentIds.alarmActionRequestCode(alarm.id, 2),
            Intent(this, FocusAlarmReceiver::class.java).apply {
                action = FocusAlarmReceiver.ACTION_DISMISS
                data = Uri.parse("paapp://alarm/${alarm.id}/dismiss")
                putExtra(PAAppNotificationManager.EXTRA_ALARM_ID, alarm.id)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val timeText = FocusAlarmScheduleCalculator.formatAlarmTime(alarm.hour, alarm.minute)
        val notif = NotificationCompat.Builder(this, PAAppNotificationManager.FOCUS_ALARMS_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(alarm.label)
            .setContentText("Focus alarm · $timeText")
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setOngoing(true)
            .setContentIntent(fullScreenPi)
            .addAction(0, "Snooze ${alarm.snoozeDurationMinutes}m", snoozePi)
            .addAction(0, "Dismiss", dismissPi)
            .build()

        val notifId = PendingIntentIds.alarmNotificationId(alarm.id)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceCompat.startForeground(
                this,
                notifId,
                notif,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
            )
        } else {
            startForeground(notifId, notif)
        }
    }

    private fun startAlarmAudio(uriString: String?) {
        stopAudioAndVibration()
        val uri = uriString?.takeIf { it.isNotBlank() }?.let {
            runCatching { Uri.parse(it) }.getOrNull()
        } ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            ?: return

        runCatching {
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
                setDataSource(this@FocusAlarmRingingService, uri)
                isLooping = true
                prepare()
                start()
            }
            mediaPlayer = player
        }
    }

    private fun startVibration() {
        val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        vibrator = vib
        if (vib?.hasVibrator() == true) {
            val pattern = longArrayOf(0L, 450L, 550L)
            vib.vibrate(VibrationEffect.createWaveform(pattern, 0))
        }
    }

    private fun stopAudioAndVibration() {
        runCatching {
            mediaPlayer?.let { player ->
                if (player.isPlaying) player.stop()
                player.release()
            }
        }
        mediaPlayer = null
        runCatching { vibrator?.cancel() }
        vibrator = null
    }

    private fun stopSelfCleanly() {
        timeoutJob?.cancel()
        stopAudioAndVibration()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        timeoutJob?.cancel()
        stopAudioAndVibration()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val ACTION_STOP = "in.prashant.paapp.ACTION_STOP_ALARM_RINGING"
        private const val AUTO_SILENCE_MS = 90_000L

        fun startIntent(context: Context, alarmId: Long): Intent =
            Intent(context, FocusAlarmRingingService::class.java).apply {
                putExtra(PAAppNotificationManager.EXTRA_ALARM_ID, alarmId)
            }

        fun stop(context: Context) {
            runCatching {
                context.stopService(Intent(context, FocusAlarmRingingService::class.java))
            }
        }
    }
}
