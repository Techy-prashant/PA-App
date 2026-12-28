package `in`.prashant.paapp.core.permissions

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import `in`.prashant.paapp.R
import `in`.prashant.paapp.core.data.model.UserProfile

data class BuiltInSoundTone(
    val id: String,
    val title: String,
    val rawResId: Int,
    val isLoudAlarm: Boolean = false,
) {
    val uriString: String get() = "${RingtonePickerHelper.BUILT_IN_SCHEME}$id"
}

interface SoundPreviewHandle {
    fun stop()
}

object RingtonePickerHelper {

    const val SILENT_SENTINEL = "silent"
    const val BUILT_IN_SCHEME = "pa_raw://"

    val builtInTones: List<BuiltInSoundTone> = listOf(
        BuiltInSoundTone(
            id = "pa_alarm_classic_loud",
            title = "Classic Bell (Loud)",
            rawResId = R.raw.pa_alarm_classic_loud,
            isLoudAlarm = true,
        ),
        BuiltInSoundTone(
            id = "pa_alarm_phonk_pulse",
            title = "Phonk Pulse (Loud)",
            rawResId = R.raw.pa_alarm_phonk_pulse,
            isLoudAlarm = true,
        ),
        BuiltInSoundTone(
            id = "pa_alarm_dhol_beat",
            title = "Dhol Beat (Loud)",
            rawResId = R.raw.pa_alarm_dhol_beat,
            isLoudAlarm = true,
        ),
        BuiltInSoundTone(
            id = "pa_alarm_urgent_beep",
            title = "Urgent Beep (Loud)",
            rawResId = R.raw.pa_alarm_urgent_beep,
            isLoudAlarm = true,
        ),
        BuiltInSoundTone(
            id = "pa_alarm_raga_wake",
            title = "Morning Raga (Loud)",
            rawResId = R.raw.pa_alarm_raga_wake,
            isLoudAlarm = true,
        ),
        BuiltInSoundTone(
            id = "pa_chime_calm",
            title = "Calm Chime (Built-in)",
            rawResId = R.raw.pa_chime_calm,
        ),
        BuiltInSoundTone(
            id = "pa_chime_bright",
            title = "Morning Bell (Built-in)",
            rawResId = R.raw.pa_chime_bright,
        ),
        BuiltInSoundTone(
            id = "pa_pulse_focus",
            title = "Focus Pulse (Built-in)",
            rawResId = R.raw.pa_pulse_focus,
        ),
    )

    fun createPickerIntent(
        type: Int,
        title: String,
        existingUriString: String?,
    ): Intent {
        val defaultUri = RingtoneManager.getDefaultUri(type)
        val currentUri = existingUriString
            ?.takeIf { !it.startsWith(BUILT_IN_SCHEME) && it != SILENT_SENTINEL }
            ?.let { runCatching { Uri.parse(it) }.getOrNull() }
            ?: defaultUri
        return Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
            putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, type)
            putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, title)
            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, true)
            putExtra(RingtoneManager.EXTRA_RINGTONE_DEFAULT_URI, defaultUri)
            putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, currentUri)
        }
    }

    fun extractPickedUri(intent: Intent?): Uri? {
        if (intent == null) return null
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
        }
    }

    fun resolveTitle(
        context: Context,
        uri: Uri?,
        fallbackTitle: String,
    ): String {
        if (uri == null) return "Silent"
        val rawStr = uri.toString()
        builtInTones.find { it.uriString == rawStr }?.let { return it.title }
        return runCatching {
            val ringtone = RingtoneManager.getRingtone(context, uri)
            val title = ringtone?.getTitle(context)?.trim()
            if (title.isNullOrEmpty()) fallbackTitle else title
        }.getOrDefault(fallbackTitle)
    }

    fun rawResourceUri(context: Context, rawResId: Int): Uri =
        Uri.parse("${ContentResolver.SCHEME_ANDROID_RESOURCE}://${context.packageName}/$rawResId")

    fun resolvePlaybackUri(
        context: Context,
        uriString: String?,
        fallbackType: Int,
    ): Uri? {
        if (uriString == SILENT_SENTINEL) return null
        if (!uriString.isNullOrBlank()) {
            if (uriString.startsWith(BUILT_IN_SCHEME)) {
                val id = uriString.removePrefix(BUILT_IN_SCHEME)
                val tone = builtInTones.find { it.id == id } ?: builtInTones.first()
                return rawResourceUri(context, tone.rawResId)
            }
            return runCatching { Uri.parse(uriString) }.getOrNull()
        }
        return if (fallbackType == RingtoneManager.TYPE_ALARM) {
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: rawResourceUri(context, builtInTones.first().rawResId)
        } else {
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                ?: rawResourceUri(context, builtInTones.first().rawResId)
        }
    }

    fun playPreview(
        context: Context,
        uriString: String?,
        type: Int,
        volumePercent: Int = UserProfile.DEFAULT_ALARM_VOLUME_PERCENT,
        onCompleted: () -> Unit = {},
    ): SoundPreviewHandle? {
        val uri = resolvePlaybackUri(context, uriString, type) ?: return null
        val gain = (volumePercent.coerceIn(
            UserProfile.MIN_ALARM_VOLUME_PERCENT,
            UserProfile.MAX_ALARM_VOLUME_PERCENT,
        ) / 100f)
        val usage = if (type == RingtoneManager.TYPE_ALARM) {
            AudioAttributes.USAGE_ALARM
        } else {
            AudioAttributes.USAGE_NOTIFICATION
        }

        val player = runCatching {
            MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(usage)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
                setDataSource(context, uri)
                setVolume(gain, gain)
                isLooping = false
                setOnCompletionListener { mp ->
                    runCatching { mp.release() }
                    onCompleted()
                }
                prepare()
                start()
            }
        }.getOrNull() ?: return null

        return object : SoundPreviewHandle {
            override fun stop() {
                runCatching {
                    if (player.isPlaying) player.stop()
                    player.release()
                }
            }
        }
    }
}
