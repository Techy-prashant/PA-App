package `in`.prashant.paapp.core.scheduling

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.text.format.DateFormat
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import `in`.prashant.paapp.PAApp
import `in`.prashant.paapp.R
import `in`.prashant.paapp.core.data.model.FocusAlarm
import `in`.prashant.paapp.core.data.model.PendingIntentIds
import `in`.prashant.paapp.core.notifications.PAAppNotificationManager
import `in`.prashant.paapp.core.permissions.RingtonePickerHelper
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
 * Respects user alarm sound, volume, vibration, notification preferences, and Android DND
 * rules without bypassing Total Silence or device alarm mute, and stops cleanly on Snooze,
 * Dismiss, or the 90-second safety timeout.
 */
class FocusAlarmRingingService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaPlayer: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var timeoutJob: Job? = null
    private var fadeJob: Job? = null
    private var audioFocusRequest: AudioFocusRequest? = null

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

            val is24Hour = profile?.timeFormatPreference?.resolveIs24Hour(
                DateFormat.is24HourFormat(this@FocusAlarmRingingService),
            ) ?: DateFormat.is24HourFormat(this@FocusAlarmRingingService)

            updateForegroundNotification(alarm, is24Hour)

            val decision = FocusAlarmAudioPolicy.evaluateForDevice(
                context = this@FocusAlarmRingingService,
                profile = profile,
            )

            if (decision.shouldPlaySound) {
                startAlarmAudio(
                    uriString = alarm.soundUri ?: profile?.alarmSoundUri,
                    targetGain = decision.effectiveGain,
                )
            }
            if (decision.shouldVibrate) {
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
            .setSmallIcon(R.drawable.ic_stat_paapp)
            .setContentTitle("Focus alarm")
            .setContentText("Ringing")
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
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

    private fun updateForegroundNotification(
        alarm: FocusAlarm,
        is24Hour: Boolean,
    ) {
        val notif = PAAppNotificationManager.buildFocusAlarmNotification(
            context = this,
            alarm = alarm,
            is24Hour = is24Hour,
        )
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

    private fun startAlarmAudio(
        uriString: String?,
        targetGain: Float,
    ) {
        stopAudioAndVibration()
        val requestedUri = RingtonePickerHelper.resolvePlaybackUri(
            context = this,
            uriString = uriString,
            fallbackType = RingtoneManager.TYPE_ALARM,
        ) ?: return

        val alarmAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val am = getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        if (am != null) {
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(alarmAttrs)
                .build()
            audioFocusRequest = req
            am.requestAudioFocus(req)
        }

        val fallbackUri = RingtonePickerHelper.rawResourceUri(
            this,
            RingtonePickerHelper.builtInTones.first().rawResId,
        )

        val player = startMediaPlayerWithUri(requestedUri, alarmAttrs, targetGain)
            ?: if (requestedUri != fallbackUri) {
                startMediaPlayerWithUri(fallbackUri, alarmAttrs, targetGain)
            } else {
                null
            }

        mediaPlayer = player
        if (player == null) {
            abandonAudioFocus()
        } else {
            fadeJob?.cancel()
            fadeJob = serviceScope.launch {
                val steps = 6
                val startGain = (targetGain * 0.25f).coerceAtMost(targetGain)
                for (step in 1..steps) {
                    val activePlayer = mediaPlayer ?: break
                    val frac = step / steps.toFloat()
                    val v = startGain + (targetGain - startGain) * frac
                    runCatching { activePlayer.setVolume(v, v) }
                    delay(250L)
                }
            }
        }
    }

    private fun startMediaPlayerWithUri(
        uri: android.net.Uri,
        attributes: AudioAttributes,
        targetGain: Float,
    ): MediaPlayer? = runCatching {
        val initialVol = (targetGain * 0.25f).coerceAtMost(targetGain)
        MediaPlayer().apply {
            setAudioAttributes(attributes)
            setDataSource(this@FocusAlarmRingingService, uri)
            setVolume(initialVol, initialVol)
            isLooping = true
            prepare()
            start()
        }
    }.getOrNull()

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

    private fun abandonAudioFocus() {
        val req = audioFocusRequest ?: return
        audioFocusRequest = null
        val am = getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        runCatching { am?.abandonAudioFocusRequest(req) }
    }

    private fun stopAudioAndVibration() {
        fadeJob?.cancel()
        fadeJob = null
        runCatching {
            mediaPlayer?.let { player ->
                if (player.isPlaying) player.stop()
                player.release()
            }
        }
        mediaPlayer = null
        abandonAudioFocus()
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
