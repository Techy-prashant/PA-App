package `in`.prashant.paapp.core.permissions

import android.content.Context
import android.content.Intent
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build

object RingtonePickerHelper {

    fun createPickerIntent(
        type: Int,
        title: String,
        existingUriString: String?,
    ): Intent {
        val defaultUri = RingtoneManager.getDefaultUri(type)
        val currentUri = existingUriString?.let { runCatching { Uri.parse(it) }.getOrNull() } ?: defaultUri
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
        return runCatching {
            val ringtone = RingtoneManager.getRingtone(context, uri)
            val title = ringtone?.getTitle(context)?.trim()
            if (title.isNullOrEmpty()) fallbackTitle else title
        }.getOrDefault(fallbackTitle)
    }

    fun playPreview(
        context: Context,
        uriString: String?,
        type: Int,
    ): Ringtone? {
        val uri = when {
            uriString == SILENT_SENTINEL -> return null
            !uriString.isNullOrBlank() -> runCatching { Uri.parse(uriString) }.getOrNull()
            else -> RingtoneManager.getDefaultUri(type)
        } ?: return null

        return runCatching {
            RingtoneManager.getRingtone(context, uri)?.apply {
                play()
            }
        }.getOrNull()
    }

    const val SILENT_SENTINEL = "silent"
}
