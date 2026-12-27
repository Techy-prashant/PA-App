package `in`.prashant.paapp.core.design

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import `in`.prashant.paapp.core.data.model.ProfileAvatar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max

/**
 * Renders the user's locally stored profile picture when present and readable,
 * falling back smoothly to the illustrated Pip avatar badge.
 */
@Composable
fun UserAvatarView(
    avatar: ProfileAvatar,
    profilePhotoPath: String?,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier,
) {
    val photoBitmap by produceState<ImageBitmap?>(initialValue = null, key1 = profilePhotoPath) {
        value = if (profilePhotoPath.isNullOrBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                decodeDownsampledBitmap(profilePhotoPath, targetPx = 256)
            }
        }
    }

    val currentBitmap = photoBitmap
    if (currentBitmap != null) {
        Surface(
            modifier = modifier
                .size(size)
                .clip(CircleShape),
            shape = CircleShape,
            color = PAAppTheme.colors.cardSurface,
            border = BorderStroke(1.5.dp, PAAppTheme.colors.borderSubtle),
        ) {
            Image(
                bitmap = currentBitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    } else {
        Box(
            modifier = modifier.size(size),
            contentAlignment = Alignment.Center,
        ) {
            ProfileAvatarBadge(avatar = avatar, size = size)
        }
    }
}

private fun decodeDownsampledBitmap(path: String, targetPx: Int): ImageBitmap? {
    val file = File(path)
    if (!file.exists()) return null
    return runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        var sample = 1
        val largest = max(bounds.outWidth, bounds.outHeight)
        while ((largest / sample) > targetPx * 2) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        BitmapFactory.decodeFile(path, opts)?.asImageBitmap()
    }.getOrNull()
}
