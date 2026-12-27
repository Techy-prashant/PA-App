package `in`.prashant.paapp.core.design

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import `in`.prashant.paapp.R
import `in`.prashant.paapp.core.data.model.AvatarCategory
import `in`.prashant.paapp.core.data.model.ProfileAvatar

private val BackdropMint = Color(0xFFD6EFE6)
private val BackdropPeach = Color(0xFFFDE3D6)
private val BackdropSky = Color(0xFFD9ECFC)
private val BackdropLavender = Color(0xFFE5E6FD)
private val BackdropSunlit = Color(0xFFF6F6C4)
private val BackdropSage = Color(0xFFD8ECD2)
private val BackdropSpace = Color(0xFF1F2447)

/**
 * Renders original Gmail-inspired vector human portraits (`People`) edge-to-edge
 * inside circular frames, alongside existing Animal and World illustrations.
 */
@Composable
fun IllustratedAvatarCanvas(
    avatar: ProfileAvatar,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier,
) {
    val isHumanPortrait = avatar.category == AvatarCategory.COMPANIONS
    Surface(
        modifier = modifier
            .size(size)
            .clip(CircleShape),
        shape = CircleShape,
        color = avatarBackdrop(avatar),
        border = BorderStroke(1.dp, PAAppTheme.colors.borderSubtle),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (isHumanPortrait) Modifier else Modifier.padding(size * 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(id = avatarDrawableRes(avatar)),
                contentDescription = null,
                contentScale = if (isHumanPortrait) ContentScale.Crop else ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AvatarGalleryDialog(
    selectedAvatar: ProfileAvatar,
    hasCustomPhoto: Boolean,
    onSelectAvatar: (ProfileAvatar) -> Unit,
    onUploadCustomPhoto: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    var selectedCategory by remember { mutableStateOf<AvatarCategory?>(null) }
    val filteredAvatars = remember(selectedCategory) {
        if (selectedCategory == null) {
            ProfileAvatar.entries
        } else {
            ProfileAvatar.entries.filter { it.category == selectedCategory }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp),
            shape = MaterialTheme.shapes.extraLarge,
            color = PAAppTheme.colors.cardSurface,
            border = BorderStroke(1.dp, PAAppTheme.colors.borderSubtle),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(PAAppTheme.spacing.lg),
                verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.sm),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "Avatar gallery",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.semantics { heading() },
                        )
                        Text(
                            text = "${ProfileAvatar.entries.size} illustrated portraits & companions",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close gallery",
                        )
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    GalleryFilterPill(
                        label = "All (${ProfileAvatar.entries.size})",
                        selected = selectedCategory == null,
                        onClick = { selectedCategory = null },
                    )
                    AvatarCategory.entries.forEach { category ->
                        GalleryFilterPill(
                            label = category.label,
                            selected = selectedCategory == category,
                            onClick = { selectedCategory = category },
                        )
                    }
                }

                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 430.dp),
                    contentPadding = PaddingValues(vertical = PAAppTheme.spacing.xs),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (onUploadCustomPhoto != null) {
                        item(span = { GridItemSpan(3) }, key = "upload_pfp_tile") {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(MaterialTheme.shapes.large)
                                    .clickable {
                                        onUploadCustomPhoto()
                                        onDismiss()
                                    },
                                shape = MaterialTheme.shapes.large,
                                color = PAAppTheme.colors.reminderContainer,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AddPhotoAlternate,
                                        contentDescription = null,
                                        tint = PAAppTheme.colors.onReminderContainer,
                                    )
                                    Column {
                                        Text(
                                            text = "Upload your own photo",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = PAAppTheme.colors.onReminderContainer,
                                        )
                                        Text(
                                            text = "Stored strictly on-device in app files",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = PAAppTheme.colors.onReminderContainer.copy(alpha = 0.8f),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    items(
                        items = filteredAvatars,
                        key = { it.name },
                    ) { avatar ->
                        val isSelected = !hasCustomPhoto && avatar == selectedAvatar
                        val cardBg by animateColorAsState(
                            targetValue = if (isSelected) PAAppTheme.colors.highlight.copy(alpha = 0.35f) else PAAppTheme.colors.subtleSurface,
                            label = "avatar_tile_bg",
                        )
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.large)
                                .clickable {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectAvatar(avatar)
                                    onDismiss()
                                },
                            shape = MaterialTheme.shapes.large,
                            color = cardBg,
                            border = BorderStroke(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else PAAppTheme.colors.borderSubtle,
                            ),
                        ) {
                            Box(modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp)) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = "Selected",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .size(16.dp),
                                    )
                                }
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    IllustratedAvatarCanvas(avatar = avatar, size = 60.dp)
                                    Text(
                                        text = avatar.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GalleryFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .clip(CircleShape)
            .clickable(onClick = onClick),
        shape = CircleShape,
        color = if (selected) PAAppTheme.colors.highlight else PAAppTheme.colors.subtleSurface,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) PAAppTheme.colors.illustrationInk else PAAppTheme.colors.borderSubtle,
        ),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) PAAppTheme.colors.onHighlight else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}

@DrawableRes
private fun avatarDrawableRes(avatar: ProfileAvatar): Int = when (avatar) {
    ProfileAvatar.PLANNER_PIP -> R.drawable.portrait_aria
    ProfileAvatar.RUNNER_PIP -> R.drawable.portrait_kai
    ProfileAvatar.ASTRO_EXPLORER -> R.drawable.portrait_astro
    ProfileAvatar.MUSIC_BEATS -> R.drawable.portrait_vibe
    ProfileAvatar.COZY_SCHOLAR -> R.drawable.portrait_artist
    ProfileAvatar.ZEN_MIND -> R.drawable.portrait_zen
    ProfileAvatar.MAYA_PORTRAIT -> R.drawable.portrait_maya
    ProfileAvatar.DEV_PORTRAIT -> R.drawable.portrait_dev
    ProfileAvatar.HANA_PORTRAIT -> R.drawable.portrait_hana
    ProfileAvatar.SAM_PORTRAIT -> R.drawable.portrait_sam
    ProfileAvatar.SUNNY_PIP -> R.drawable.avatar_sunny
    ProfileAvatar.BOT_BUDDY -> R.drawable.avatar_bot
    ProfileAvatar.FOREST_FOX -> R.drawable.avatar_fox
    ProfileAvatar.SHIBA_PUP -> R.drawable.avatar_shiba
    ProfileAvatar.CALM_CAT -> R.drawable.avatar_cat
    ProfileAvatar.KOALA_PAL -> R.drawable.avatar_koala
    ProfileAvatar.FOCUS_OWL -> R.drawable.avatar_owl
    ProfileAvatar.PANDA_ZEN -> R.drawable.avatar_panda
    ProfileAvatar.LION_HEART -> R.drawable.avatar_lion
    ProfileAvatar.BUNNY_HOP -> R.drawable.avatar_bunny
    ProfileAvatar.RACCOON_PAL -> R.drawable.avatar_raccoon
    ProfileAvatar.FROG_BUDDY -> R.drawable.avatar_frog
    ProfileAvatar.BONSAI_LEAF -> R.drawable.avatar_sprout
    ProfileAvatar.MORNING_CUP -> R.drawable.avatar_matcha
    ProfileAvatar.SPARK_STAR -> R.drawable.avatar_cosmos
    ProfileAvatar.SUMMIT_PEAK -> R.drawable.avatar_peak
    ProfileAvatar.CLOUD_NIMBUS -> R.drawable.avatar_rainbow
    ProfileAvatar.CYCLIST_WHEEL -> R.drawable.avatar_cyclist
}

private fun avatarBackdrop(avatar: ProfileAvatar): Color = when (avatar) {
    ProfileAvatar.PLANNER_PIP -> BackdropLavender
    ProfileAvatar.RUNNER_PIP -> BackdropMint
    ProfileAvatar.ASTRO_EXPLORER -> BackdropSpace
    ProfileAvatar.MUSIC_BEATS -> BackdropPeach
    ProfileAvatar.COZY_SCHOLAR -> BackdropSky
    ProfileAvatar.ZEN_MIND -> BackdropMint
    ProfileAvatar.MAYA_PORTRAIT -> BackdropSunlit
    ProfileAvatar.DEV_PORTRAIT -> BackdropSky
    ProfileAvatar.HANA_PORTRAIT -> BackdropPeach
    ProfileAvatar.SAM_PORTRAIT -> BackdropSage
    ProfileAvatar.SUNNY_PIP -> BackdropSunlit
    ProfileAvatar.BOT_BUDDY -> BackdropLavender
    ProfileAvatar.FOREST_FOX -> BackdropSage
    ProfileAvatar.SHIBA_PUP -> BackdropSky
    ProfileAvatar.CALM_CAT -> BackdropPeach
    ProfileAvatar.KOALA_PAL -> BackdropMint
    ProfileAvatar.FOCUS_OWL -> BackdropLavender
    ProfileAvatar.PANDA_ZEN -> BackdropSage
    ProfileAvatar.LION_HEART -> BackdropSunlit
    ProfileAvatar.BUNNY_HOP -> BackdropPeach
    ProfileAvatar.RACCOON_PAL -> BackdropSky
    ProfileAvatar.FROG_BUDDY -> BackdropMint
    ProfileAvatar.BONSAI_LEAF -> BackdropSage
    ProfileAvatar.MORNING_CUP -> BackdropPeach
    ProfileAvatar.SPARK_STAR -> BackdropSpace
    ProfileAvatar.SUMMIT_PEAK -> BackdropSky
    ProfileAvatar.CLOUD_NIMBUS -> BackdropLavender
    ProfileAvatar.CYCLIST_WHEEL -> BackdropSunlit
}
