package `in`.prashant.paapp.core.scheduling

import android.app.NotificationManager
import android.content.Context
import android.media.AudioManager
import android.os.Build
import `in`.prashant.paapp.core.data.model.UserProfile
import `in`.prashant.paapp.core.permissions.RingtonePickerHelper

data class AlarmPlaybackDecision(
    val shouldPlaySound: Boolean,
    val shouldVibrate: Boolean,
    val effectiveGain: Float,
    val suppressionReason: String? = null,
)

/**
 * Pure audio & Do Not Disturb evaluation for Focus Alarms.
 * Never bypasses Android Total Silence, Priority DND disallows-alarms, or muted alarm stream.
 */
object FocusAlarmAudioPolicy {

    fun evaluate(
        notificationsEnabled: Boolean,
        alarmNotificationsEnabled: Boolean,
        soundUriString: String?,
        volumePercent: Int,
        vibrationEnabled: Boolean,
        interruptionFilter: Int,
        priorityPolicyAllowsAlarms: Boolean,
        alarmStreamVolume: Int,
    ): AlarmPlaybackDecision {
        if (!notificationsEnabled || !alarmNotificationsEnabled) {
            return AlarmPlaybackDecision(
                shouldPlaySound = false,
                shouldVibrate = false,
                effectiveGain = 0f,
                suppressionReason = "Muted by app alarm/notification preference",
            )
        }

        if (interruptionFilter == NotificationManager.INTERRUPTION_FILTER_NONE) {
            return AlarmPlaybackDecision(
                shouldPlaySound = false,
                shouldVibrate = false,
                effectiveGain = 0f,
                suppressionReason = "Paused for Android Total Silence DND",
            )
        }

        if (interruptionFilter == NotificationManager.INTERRUPTION_FILTER_PRIORITY && !priorityPolicyAllowsAlarms) {
            return AlarmPlaybackDecision(
                shouldPlaySound = false,
                shouldVibrate = false,
                effectiveGain = 0f,
                suppressionReason = "Paused for Android Priority DND",
            )
        }

        val clampedPercent = volumePercent.coerceIn(
            UserProfile.MIN_ALARM_VOLUME_PERCENT,
            UserProfile.MAX_ALARM_VOLUME_PERCENT,
        )
        val gain = clampedPercent / 100f

        if (alarmStreamVolume <= 0) {
            return AlarmPlaybackDecision(
                shouldPlaySound = false,
                shouldVibrate = vibrationEnabled,
                effectiveGain = 0f,
                suppressionReason = "Device alarm stream volume is 0",
            )
        }

        if (soundUriString == RingtonePickerHelper.SILENT_SENTINEL) {
            return AlarmPlaybackDecision(
                shouldPlaySound = false,
                shouldVibrate = vibrationEnabled,
                effectiveGain = 0f,
                suppressionReason = "Alarm tone set to Silent",
            )
        }

        return AlarmPlaybackDecision(
            shouldPlaySound = true,
            shouldVibrate = vibrationEnabled,
            effectiveGain = gain,
            suppressionReason = null,
        )
    }

    fun evaluateForDevice(
        context: Context,
        profile: UserProfile?,
    ): AlarmPlaybackDecision {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

        val filter = nm?.currentInterruptionFilter ?: NotificationManager.INTERRUPTION_FILTER_ALL
        val priorityAllowsAlarms = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val policy = runCatching { nm?.notificationPolicy }.getOrNull()
            policy == null ||
                (policy.priorityCategories and NotificationManager.Policy.PRIORITY_CATEGORY_ALARMS) != 0
        } else {
            true
        }

        val streamVol = am?.getStreamVolume(AudioManager.STREAM_ALARM) ?: 1

        return evaluate(
            notificationsEnabled = profile?.notificationsEnabled ?: true,
            alarmNotificationsEnabled = profile?.alarmNotificationsEnabled ?: true,
            soundUriString = profile?.alarmSoundUri,
            volumePercent = profile?.alarmVolumePercent ?: UserProfile.DEFAULT_ALARM_VOLUME_PERCENT,
            vibrationEnabled = profile?.alarmVibrationEnabled ?: true,
            interruptionFilter = filter,
            priorityPolicyAllowsAlarms = priorityAllowsAlarms,
            alarmStreamVolume = streamVol,
        )
    }
}
