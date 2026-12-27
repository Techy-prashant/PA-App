package `in`.prashant.paapp.core.design

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import `in`.prashant.paapp.core.data.model.AvatarCategory
import `in`.prashant.paapp.core.data.model.ProfileAvatar
import kotlin.math.cos
import kotlin.math.sin

private val CharcoalInk = Color(0xFF1F2329)
private val SoftCream = Color(0xFFFFFDF7)
private val FoxOrange = Color(0xFFEA6E3A)
private val FoxCream = Color(0xFFFFF1E4)
private val ShibaAmber = Color(0xFFEBA83A)
private val CatNavy = Color(0xFF282E46)
private val KoalaGrey = Color(0xFFA7B3BE)
private val SpaceIndigo = Color(0xFF202548)
private val MintBackdrop = Color(0xFFCDE9E0)
private val PeachBackdrop = Color(0xFFFCE2D6)
private val SkyBackdrop = Color(0xFFD9ECFC)
private val LavenderBackdrop = Color(0xFFE3E5FD)
private val SunlitBackdrop = Color(0xFFF7F8C8)
private val SageBackdrop = Color(0xFFD7EBD3)

/**
 * Draws layered flat-geometric Google-Material-style illustrated avatars cleanly at any DPI.
 */
@Composable
fun IllustratedAvatarCanvas(
    avatar: ProfileAvatar,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier,
) {
    val borderColor = PAAppTheme.colors.illustrationInk
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val stroke = Stroke(width = (w * 0.042f).coerceAtLeast(1.4f), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val r = w * 0.46f
        val c = Offset(w * 0.5f, w * 0.5f)

        val bg = avatarBackdrop(avatar)
        drawCircle(color = bg, radius = r, center = c)

        when (avatar) {
            ProfileAvatar.SUNNY_PIP -> drawSunnyPip(w, stroke)
            ProfileAvatar.PLANNER_PIP -> drawPlannerPip(w, stroke)
            ProfileAvatar.RUNNER_PIP -> drawRunnerPip(w, stroke)
            ProfileAvatar.ASTRO_EXPLORER -> drawAstroExplorer(w, stroke)
            ProfileAvatar.MUSIC_BEATS -> drawMusicBeats(w, stroke)
            ProfileAvatar.COZY_SCHOLAR -> drawCozyScholar(w, stroke)
            ProfileAvatar.FOREST_FOX -> drawForestFox(w, stroke)
            ProfileAvatar.SHIBA_PUP -> drawShibaPup(w, stroke)
            ProfileAvatar.CALM_CAT -> drawCalmCat(w, stroke)
            ProfileAvatar.KOALA_PAL -> drawKoalaPal(w, stroke)
            ProfileAvatar.FOCUS_OWL -> drawFocusOwl(w, stroke)
            ProfileAvatar.PANDA_ZEN -> drawPandaZen(w, stroke)
            ProfileAvatar.BONSAI_LEAF -> drawBonsaiLeaf(w, stroke)
            ProfileAvatar.MORNING_CUP -> drawMorningCup(w, stroke)
            ProfileAvatar.SPARK_STAR -> drawCosmosPlanet(w, stroke)
            ProfileAvatar.SUMMIT_PEAK -> drawSummitPeak(w, stroke)
            ProfileAvatar.CLOUD_NIMBUS -> drawCloudNimbus(w, stroke)
            ProfileAvatar.CYCLIST_WHEEL -> drawCyclistWheel(w, stroke)
        }

        drawCircle(color = borderColor.copy(alpha = 0.88f), radius = r, center = c, style = stroke)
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
                            text = "${ProfileAvatar.entries.size} illustrated badges · Offline vector art",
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

                // Category filter chips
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
                        .heightIn(max = 420.dp),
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
                                    IllustratedAvatarCanvas(avatar = avatar, size = 56.dp)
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

private fun avatarBackdrop(avatar: ProfileAvatar): Color = when (avatar) {
    ProfileAvatar.SUNNY_PIP -> SunlitBackdrop
    ProfileAvatar.PLANNER_PIP -> LavenderBackdrop
    ProfileAvatar.RUNNER_PIP -> MintBackdrop
    ProfileAvatar.ASTRO_EXPLORER -> SpaceIndigo
    ProfileAvatar.MUSIC_BEATS -> PeachBackdrop
    ProfileAvatar.COZY_SCHOLAR -> WarmSand
    ProfileAvatar.FOREST_FOX -> SageBackdrop
    ProfileAvatar.SHIBA_PUP -> SkyBackdrop
    ProfileAvatar.CALM_CAT -> SunlitBackdrop
    ProfileAvatar.KOALA_PAL -> MintBackdrop
    ProfileAvatar.FOCUS_OWL -> LavenderBackdrop
    ProfileAvatar.PANDA_ZEN -> SageBackdrop
    ProfileAvatar.BONSAI_LEAF -> SkyBackdrop
    ProfileAvatar.MORNING_CUP -> PeachBackdrop
    ProfileAvatar.SPARK_STAR -> SpaceIndigo
    ProfileAvatar.SUMMIT_PEAK -> SkyBackdrop
    ProfileAvatar.CLOUD_NIMBUS -> LavenderBackdrop
    ProfileAvatar.CYCLIST_WHEEL -> SunlitBackdrop
}

private fun DrawScope.drawSunnyPip(w: Float, stroke: Stroke) {
    // Radiating warm crest rays
    drawCircle(color = TangerineLight.copy(alpha = 0.25f), radius = w * 0.34f, center = Offset(w * 0.5f, w * 0.54f))
    // Sprout leaf on top
    val leaf = Path().apply {
        moveTo(w * 0.5f, w * 0.28f)
        quadraticTo(w * 0.62f, w * 0.14f, w * 0.68f, w * 0.22f)
        quadraticTo(w * 0.58f, w * 0.30f, w * 0.5f, w * 0.28f)
    }
    drawPath(leaf, color = TealLight)
    drawPath(leaf, color = CharcoalInk, style = Stroke(width = w * 0.025f))
    // Pip rounded character
    drawCircle(color = Lime, radius = w * 0.26f, center = Offset(w * 0.5f, w * 0.54f))
    drawCircle(color = CharcoalInk, radius = w * 0.26f, center = Offset(w * 0.5f, w * 0.54f), style = stroke)
    drawHappyEyesAndSmile(w, w * 0.54f, CharcoalInk, TangerineLight)
}

private fun DrawScope.drawPlannerPip(w: Float, stroke: Stroke) {
    // Shoulders
    drawArc(
        color = TealLight,
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = true,
        topLeft = Offset(w * 0.22f, w * 0.66f),
        size = Size(w * 0.56f, w * 0.52f),
    )
    // Face
    drawCircle(color = PeriwinkleLight, radius = w * 0.24f, center = Offset(w * 0.5f, w * 0.50f))
    drawCircle(color = CharcoalInk, radius = w * 0.24f, center = Offset(w * 0.5f, w * 0.50f), style = stroke)
    // Round glasses frames
    val glassStroke = Stroke(width = (w * 0.03f).coerceAtLeast(1.2f))
    drawCircle(color = SoftCream, radius = w * 0.08f, center = Offset(w * 0.41f, w * 0.49f))
    drawCircle(color = SoftCream, radius = w * 0.08f, center = Offset(w * 0.59f, w * 0.49f))
    drawCircle(color = CharcoalInk, radius = w * 0.08f, center = Offset(w * 0.41f, w * 0.49f), style = glassStroke)
    drawCircle(color = CharcoalInk, radius = w * 0.08f, center = Offset(w * 0.59f, w * 0.49f), style = glassStroke)
    drawLine(CharcoalInk, Offset(w * 0.49f, w * 0.49f), Offset(w * 0.51f, w * 0.49f), strokeWidth = w * 0.025f)
    drawCircle(color = CharcoalInk, radius = w * 0.028f, center = Offset(w * 0.41f, w * 0.49f))
    drawCircle(color = CharcoalInk, radius = w * 0.028f, center = Offset(w * 0.59f, w * 0.49f))
    val smile = Path().apply {
        moveTo(w * 0.44f, w * 0.61f)
        quadraticTo(w * 0.50f, w * 0.67f, w * 0.56f, w * 0.61f)
    }
    drawPath(smile, color = SoftCream, style = Stroke(width = w * 0.032f, cap = StrokeCap.Round))
}

private fun DrawScope.drawRunnerPip(w: Float, stroke: Stroke) {
    // Wind streak lines
    drawLine(Lime, Offset(w * 0.14f, w * 0.40f), Offset(w * 0.25f, w * 0.40f), strokeWidth = w * 0.04f, cap = StrokeCap.Round)
    drawLine(TangerineLight, Offset(w * 0.16f, w * 0.52f), Offset(w * 0.24f, w * 0.52f), strokeWidth = w * 0.035f, cap = StrokeCap.Round)
    // Character head
    drawCircle(color = SoftCream, radius = w * 0.25f, center = Offset(w * 0.53f, w * 0.52f))
    drawCircle(color = CharcoalInk, radius = w * 0.25f, center = Offset(w * 0.53f, w * 0.52f), style = stroke)
    // Sporty Lime headband
    drawRoundRect(
        color = Lime,
        topLeft = Offset(w * 0.28f, w * 0.36f),
        size = Size(w * 0.50f, w * 0.10f),
        cornerRadius = CornerRadius(w * 0.05f),
    )
    drawRoundRect(
        color = CharcoalInk,
        topLeft = Offset(w * 0.28f, w * 0.36f),
        size = Size(w * 0.50f, w * 0.10f),
        cornerRadius = CornerRadius(w * 0.05f),
        style = Stroke(width = w * 0.025f),
    )
    // Teal cap visor peak
    drawLine(TealLight, Offset(w * 0.66f, w * 0.42f), Offset(w * 0.84f, w * 0.39f), strokeWidth = w * 0.055f, cap = StrokeCap.Round)
    drawHappyEyesAndSmile(w, w * 0.57f, CharcoalInk, TangerineLight, offsetX = w * 0.03f)
}

private fun DrawScope.drawAstroExplorer(w: Float, stroke: Stroke) {
    // Twinkling backdrop stars
    drawCircle(color = Lime, radius = w * 0.028f, center = Offset(w * 0.22f, w * 0.25f))
    drawCircle(color = SoftCream, radius = w * 0.022f, center = Offset(w * 0.78f, w * 0.28f))
    // Helmet shell
    drawCircle(color = SoftCream, radius = w * 0.31f, center = Offset(w * 0.5f, w * 0.53f))
    drawCircle(color = CharcoalInk, radius = w * 0.31f, center = Offset(w * 0.5f, w * 0.53f), style = stroke)
    // Antenna nub
    drawLine(TangerineLight, Offset(w * 0.5f, w * 0.22f), Offset(w * 0.5f, w * 0.14f), strokeWidth = w * 0.04f, cap = StrokeCap.Round)
    drawCircle(color = TangerineLight, radius = w * 0.045f, center = Offset(w * 0.5f, w * 0.13f))
    // Visor
    drawRoundRect(
        color = TealLight,
        topLeft = Offset(w * 0.28f, w * 0.37f),
        size = Size(w * 0.44f, w * 0.29f),
        cornerRadius = CornerRadius(w * 0.14f),
    )
    // Visor reflection gleam + eyes inside visor
    drawLine(SoftCream.copy(alpha = 0.5f), Offset(w * 0.33f, w * 0.42f), Offset(w * 0.40f, w * 0.42f), strokeWidth = w * 0.03f, cap = StrokeCap.Round)
    drawCircle(color = Lime, radius = w * 0.038f, center = Offset(w * 0.42f, w * 0.52f))
    drawCircle(color = Lime, radius = w * 0.038f, center = Offset(w * 0.58f, w * 0.52f))
}

private fun DrawScope.drawMusicBeats(w: Float, stroke: Stroke) {
    // Headphone band
    drawArc(
        color = TangerineLight,
        startAngle = 190f,
        sweepAngle = 160f,
        useCenter = false,
        topLeft = Offset(w * 0.21f, w * 0.22f),
        size = Size(w * 0.58f, w * 0.52f),
        style = Stroke(width = w * 0.065f, cap = StrokeCap.Round),
    )
    // Inner face
    drawCircle(color = SoftCream, radius = w * 0.24f, center = Offset(w * 0.5f, w * 0.54f))
    drawCircle(color = CharcoalInk, radius = w * 0.24f, center = Offset(w * 0.5f, w * 0.54f), style = stroke)
    // Ear cups
    drawRoundRect(color = PeriwinkleLight, topLeft = Offset(w * 0.18f, w * 0.43f), size = Size(w * 0.11f, w * 0.22f), cornerRadius = CornerRadius(w * 0.05f))
    drawRoundRect(color = PeriwinkleLight, topLeft = Offset(w * 0.71f, w * 0.43f), size = Size(w * 0.11f, w * 0.22f), cornerRadius = CornerRadius(w * 0.05f))
    drawHappyEyesAndSmile(w, w * 0.54f, CharcoalInk, TangerineLight)
}

private fun DrawScope.drawCozyScholar(w: Float, stroke: Stroke) {
    // Scarf
    drawRoundRect(
        color = TealLight,
        topLeft = Offset(w * 0.30f, w * 0.69f),
        size = Size(w * 0.40f, w * 0.14f),
        cornerRadius = CornerRadius(w * 0.07f),
    )
    // Head
    drawCircle(color = FoxCream, radius = w * 0.23f, center = Offset(w * 0.5f, w * 0.54f))
    drawCircle(color = CharcoalInk, radius = w * 0.23f, center = Offset(w * 0.5f, w * 0.54f), style = stroke)
    // Beret
    val beret = Path().apply {
        moveTo(w * 0.24f, w * 0.40f)
        quadraticTo(w * 0.48f, w * 0.16f, w * 0.76f, w * 0.36f)
        quadraticTo(w * 0.52f, w * 0.45f, w * 0.24f, w * 0.40f)
        close()
    }
    drawPath(beret, color = CoralLight)
    drawPath(beret, color = CharcoalInk, style = Stroke(width = w * 0.025f))
    drawHappyEyesAndSmile(w, w * 0.54f, CharcoalInk, TangerineLight)
}

private fun DrawScope.drawForestFox(w: Float, stroke: Stroke) {
    // Fox ears
    val leftEar = Path().apply {
        moveTo(w * 0.26f, w * 0.44f); lineTo(w * 0.24f, w * 0.20f); lineTo(w * 0.44f, w * 0.33f); close()
    }
    val rightEar = Path().apply {
        moveTo(w * 0.74f, w * 0.44f); lineTo(w * 0.76f, w * 0.20f); lineTo(w * 0.56f, w * 0.33f); close()
    }
    drawPath(leftEar, color = FoxOrange)
    drawPath(rightEar, color = FoxOrange)
    drawPath(leftEar, color = CharcoalInk, style = Stroke(width = w * 0.025f))
    drawPath(rightEar, color = CharcoalInk, style = Stroke(width = w * 0.025f))
    // Head
    drawOval(color = FoxOrange, topLeft = Offset(w * 0.24f, w * 0.32f), size = Size(w * 0.52f, w * 0.44f))
    // White fox cheek tufts
    val cheeks = Path().apply {
        moveTo(w * 0.25f, w * 0.55f)
        quadraticTo(w * 0.38f, w * 0.56f, w * 0.50f, w * 0.76f)
        quadraticTo(w * 0.28f, w * 0.74f, w * 0.25f, w * 0.55f)
        moveTo(w * 0.75f, w * 0.55f)
        quadraticTo(w * 0.62f, w * 0.56f, w * 0.50f, w * 0.76f)
        quadraticTo(w * 0.72f, w * 0.74f, w * 0.75f, w * 0.55f)
    }
    drawPath(cheeks, color = FoxCream)
    drawOval(color = CharcoalInk, topLeft = Offset(w * 0.24f, w * 0.32f), size = Size(w * 0.52f, w * 0.44f), style = stroke)
    // Eyes & button nose
    drawCircle(color = CharcoalInk, radius = w * 0.036f, center = Offset(w * 0.40f, w * 0.51f))
    drawCircle(color = CharcoalInk, radius = w * 0.036f, center = Offset(w * 0.60f, w * 0.51f))
    drawCircle(color = CharcoalInk, radius = w * 0.045f, center = Offset(w * 0.50f, w * 0.66f))
}

private fun DrawScope.drawShibaPup(w: Float, stroke: Stroke) {
    // Ears
    val lEar = Path().apply { moveTo(w * 0.28f, w * 0.40f); lineTo(w * 0.26f, w * 0.21f); lineTo(w * 0.42f, w * 0.32f); close() }
    val rEar = Path().apply { moveTo(w * 0.72f, w * 0.40f); lineTo(w * 0.74f, w * 0.21f); lineTo(w * 0.58f, w * 0.32f); close() }
    drawPath(lEar, color = ShibaAmber)
    drawPath(rEar, color = ShibaAmber)
    drawCircle(color = ShibaAmber, radius = w * 0.26f, center = Offset(w * 0.5f, w * 0.55f))
    drawOval(color = FoxCream, topLeft = Offset(w * 0.31f, w * 0.50f), size = Size(w * 0.38f, w * 0.30f))
    drawCircle(color = CharcoalInk, radius = w * 0.26f, center = Offset(w * 0.5f, w * 0.55f), style = stroke)
    // Shiba cream eyebrows
    drawCircle(color = FoxCream, radius = w * 0.032f, center = Offset(w * 0.40f, w * 0.43f))
    drawCircle(color = FoxCream, radius = w * 0.032f, center = Offset(w * 0.60f, w * 0.43f))
    // Eyes, nose & smile
    drawCircle(color = CharcoalInk, radius = w * 0.035f, center = Offset(w * 0.40f, w * 0.51f))
    drawCircle(color = CharcoalInk, radius = w * 0.035f, center = Offset(w * 0.60f, w * 0.51f))
    drawCircle(color = CharcoalInk, radius = w * 0.04f, center = Offset(w * 0.50f, w * 0.60f))
}

private fun DrawScope.drawCalmCat(w: Float, stroke: Stroke) {
    val lEar = Path().apply { moveTo(w * 0.28f, w * 0.44f); lineTo(w * 0.26f, w * 0.22f); lineTo(w * 0.44f, w * 0.34f); close() }
    val rEar = Path().apply { moveTo(w * 0.72f, w * 0.44f); lineTo(w * 0.74f, w * 0.22f); lineTo(w * 0.56f, w * 0.34f); close() }
    drawPath(lEar, color = CatNavy)
    drawPath(rEar, color = CatNavy)
    drawCircle(color = CatNavy, radius = w * 0.25f, center = Offset(w * 0.5f, w * 0.55f))
    // Glowing lime eyes + pink nose + whiskers
    drawCircle(color = Lime, radius = w * 0.048f, center = Offset(w * 0.40f, w * 0.52f))
    drawCircle(color = Lime, radius = w * 0.048f, center = Offset(w * 0.60f, w * 0.52f))
    drawCircle(color = CatNavy, radius = w * 0.02f, center = Offset(w * 0.40f, w * 0.52f))
    drawCircle(color = CatNavy, radius = w * 0.02f, center = Offset(w * 0.60f, w * 0.52f))
    drawCircle(color = TangerineLight, radius = w * 0.032f, center = Offset(w * 0.50f, w * 0.61f))
    // Whiskers
    drawLine(SoftCream.copy(alpha = 0.7f), Offset(w * 0.21f, w * 0.58f), Offset(w * 0.33f, w * 0.60f), strokeWidth = w * 0.02f, cap = StrokeCap.Round)
    drawLine(SoftCream.copy(alpha = 0.7f), Offset(w * 0.67f, w * 0.60f), Offset(w * 0.79f, w * 0.58f), strokeWidth = w * 0.02f, cap = StrokeCap.Round)
    drawCircle(color = CharcoalInk, radius = w * 0.25f, center = Offset(w * 0.5f, w * 0.55f), style = stroke)
}

private fun DrawScope.drawKoalaPal(w: Float, stroke: Stroke) {
    // Big fluffy ears
    drawCircle(color = KoalaGrey, radius = w * 0.14f, center = Offset(w * 0.25f, w * 0.40f))
    drawCircle(color = FoxCream, radius = w * 0.075f, center = Offset(w * 0.25f, w * 0.40f))
    drawCircle(color = KoalaGrey, radius = w * 0.14f, center = Offset(w * 0.75f, w * 0.40f))
    drawCircle(color = FoxCream, radius = w * 0.075f, center = Offset(w * 0.75f, w * 0.40f))
    // Head
    drawCircle(color = KoalaGrey, radius = w * 0.24f, center = Offset(w * 0.5f, w * 0.55f))
    drawCircle(color = CharcoalInk, radius = w * 0.24f, center = Offset(w * 0.5f, w * 0.55f), style = stroke)
    // Eyes + characteristic koala oval nose
    drawCircle(color = CharcoalInk, radius = w * 0.032f, center = Offset(w * 0.39f, w * 0.51f))
    drawCircle(color = CharcoalInk, radius = w * 0.032f, center = Offset(w * 0.61f, w * 0.51f))
    drawOval(color = CharcoalInk, topLeft = Offset(w * 0.45f, w * 0.52f), size = Size(w * 0.10f, w * 0.14f))
}

private fun DrawScope.drawFocusOwl(w: Float, stroke: Stroke) {
    // Feather body/head
    drawCircle(color = PeriwinkleLight, radius = w * 0.26f, center = Offset(w * 0.5f, w * 0.54f))
    // Wide cream eye circles
    drawCircle(color = SoftCream, radius = w * 0.11f, center = Offset(w * 0.39f, w * 0.49f))
    drawCircle(color = SoftCream, radius = w * 0.11f, center = Offset(w * 0.61f, w * 0.49f))
    drawCircle(color = CharcoalInk, radius = w * 0.045f, center = Offset(w * 0.39f, w * 0.49f))
    drawCircle(color = CharcoalInk, radius = w * 0.045f, center = Offset(w * 0.61f, w * 0.49f))
    // Golden beak
    val beak = Path().apply {
        moveTo(w * 0.45f, w * 0.55f); lineTo(w * 0.55f, w * 0.55f); lineTo(w * 0.50f, w * 0.65f); close()
    }
    drawPath(beak, color = TangerineLight)
    drawCircle(color = CharcoalInk, radius = w * 0.26f, center = Offset(w * 0.5f, w * 0.54f), style = stroke)
}

private fun DrawScope.drawPandaZen(w: Float, stroke: Stroke) {
    // Black panda ears
    drawCircle(color = CharcoalInk, radius = w * 0.10f, center = Offset(w * 0.29f, w * 0.33f))
    drawCircle(color = CharcoalInk, radius = w * 0.10f, center = Offset(w * 0.71f, w * 0.33f))
    // Ivory face
    drawCircle(color = SoftCream, radius = w * 0.25f, center = Offset(w * 0.5f, w * 0.54f))
    drawCircle(color = CharcoalInk, radius = w * 0.25f, center = Offset(w * 0.5f, w * 0.54f), style = stroke)
    // Dark eye patches
    drawOval(color = CharcoalInk, topLeft = Offset(w * 0.33f, w * 0.45f), size = Size(w * 0.13f, w * 0.16f))
    drawOval(color = CharcoalInk, topLeft = Offset(w * 0.54f, w * 0.45f), size = Size(w * 0.13f, w * 0.16f))
    drawCircle(color = SoftCream, radius = w * 0.028f, center = Offset(w * 0.40f, w * 0.52f))
    drawCircle(color = SoftCream, radius = w * 0.028f, center = Offset(w * 0.60f, w * 0.52f))
    drawCircle(color = CharcoalInk, radius = w * 0.035f, center = Offset(w * 0.50f, w * 0.62f))
}

private fun DrawScope.drawBonsaiLeaf(w: Float, stroke: Stroke) {
    // Minimal terracotta pot
    val pot = Path().apply {
        moveTo(w * 0.33f, w * 0.58f); lineTo(w * 0.67f, w * 0.58f)
        lineTo(w * 0.61f, w * 0.79f); lineTo(w * 0.39f, w * 0.79f); close()
    }
    drawPath(pot, color = FoxOrange)
    drawPath(pot, color = CharcoalInk, style = Stroke(width = w * 0.028f, join = StrokeJoin.Round))
    // Stem + two leaves
    drawLine(TealLight, Offset(w * 0.50f, w * 0.58f), Offset(w * 0.50f, w * 0.34f), strokeWidth = w * 0.045f, cap = StrokeCap.Round)
    drawOval(color = Lime, topLeft = Offset(w * 0.25f, w * 0.30f), size = Size(w * 0.24f, w * 0.16f))
    drawOval(color = TealLight, topLeft = Offset(w * 0.51f, w * 0.26f), size = Size(w * 0.24f, w * 0.17f))
    drawOval(color = CharcoalInk, topLeft = Offset(w * 0.25f, w * 0.30f), size = Size(w * 0.24f, w * 0.16f), style = Stroke(width = w * 0.022f))
}

private fun DrawScope.drawMorningCup(w: Float, stroke: Stroke) {
    // Steam swirls
    drawArc(color = TealLight, startAngle = 120f, sweepAngle = 160f, useCenter = false, topLeft = Offset(w * 0.38f, w * 0.21f), size = Size(w * 0.08f, w * 0.14f), style = Stroke(width = w * 0.028f, cap = StrokeCap.Round))
    drawArc(color = TangerineLight, startAngle = 120f, sweepAngle = 160f, useCenter = false, topLeft = Offset(w * 0.52f, w * 0.19f), size = Size(w * 0.08f, w * 0.14f), style = Stroke(width = w * 0.028f, cap = StrokeCap.Round))
    // Mug handle & body
    drawArc(color = CharcoalInk, startAngle = -70f, sweepAngle = 140f, useCenter = false, topLeft = Offset(w * 0.60f, w * 0.44f), size = Size(w * 0.16f, w * 0.18f), style = stroke)
    drawRoundRect(color = SoftCream, topLeft = Offset(w * 0.30f, w * 0.39f), size = Size(w * 0.36f, w * 0.34f), cornerRadius = CornerRadius(w * 0.09f))
    // Matcha band
    drawRoundRect(color = Lime, topLeft = Offset(w * 0.34f, w * 0.43f), size = Size(w * 0.28f, w * 0.10f), cornerRadius = CornerRadius(w * 0.04f))
    drawRoundRect(color = CharcoalInk, topLeft = Offset(w * 0.30f, w * 0.39f), size = Size(w * 0.36f, w * 0.34f), cornerRadius = CornerRadius(w * 0.09f), style = stroke)
}

private fun DrawScope.drawCosmosPlanet(w: Float, stroke: Stroke) {
    // Orbiting ring back & front + radiant star
    drawCircle(color = PeriwinkleLight, radius = w * 0.20f, center = Offset(w * 0.50f, w * 0.50f))
    drawArc(
        color = Lime,
        startAngle = 335f,
        sweepAngle = 210f,
        useCenter = false,
        topLeft = Offset(w * 0.16f, w * 0.40f),
        size = Size(w * 0.68f, w * 0.20f),
        style = Stroke(width = w * 0.055f, cap = StrokeCap.Round),
    )
    // Crisp 4-point sparkle
    val sp = Path().apply {
        val cx = w * 0.72f; val cy = w * 0.28f; val r = w * 0.09f
        for (i in 0 until 8) {
            val rad = if (i % 2 == 0) r else r * 0.36f
            val a = Math.toRadians(i * 45.0)
            val x = cx + (rad * cos(a)).toFloat()
            val y = cy + (rad * sin(a)).toFloat()
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }
    drawPath(sp, color = TangerineLight)
    drawCircle(color = SoftCream.copy(alpha = 0.45f), radius = w * 0.06f, center = Offset(w * 0.44f, w * 0.44f))
}

private fun DrawScope.drawSummitPeak(w: Float, stroke: Stroke) {
    // Setting warm sun
    drawCircle(color = TangerineLight, radius = w * 0.13f, center = Offset(w * 0.64f, w * 0.34f))
    // Far & near geometric peaks
    val backPeak = Path().apply {
        moveTo(w * 0.14f, w * 0.74f); lineTo(w * 0.42f, w * 0.36f); lineTo(w * 0.70f, w * 0.74f); close()
    }
    val frontPeak = Path().apply {
        moveTo(w * 0.36f, w * 0.74f); lineTo(w * 0.64f, w * 0.44f); lineTo(w * 0.86f, w * 0.74f); close()
    }
    drawPath(backPeak, color = TealLight)
    drawPath(frontPeak, color = PeriwinkleLight)
    drawPath(backPeak, color = CharcoalInk, style = Stroke(width = w * 0.025f, join = StrokeJoin.Round))
}

private fun DrawScope.drawCloudNimbus(w: Float, stroke: Stroke) {
    // Cheerful Lime & Tangerine rainbow arc behind cloud
    drawArc(
        color = TangerineLight,
        startAngle = 190f,
        sweepAngle = 160f,
        useCenter = false,
        topLeft = Offset(w * 0.24f, w * 0.24f),
        size = Size(w * 0.52f, w * 0.42f),
        style = Stroke(width = w * 0.055f, cap = StrokeCap.Round),
    )
    drawArc(
        color = Lime,
        startAngle = 190f,
        sweepAngle = 160f,
        useCenter = false,
        topLeft = Offset(w * 0.30f, w * 0.30f),
        size = Size(w * 0.40f, w * 0.32f),
        style = Stroke(width = w * 0.045f, cap = StrokeCap.Round),
    )
    // Fluffy nimbus cloud base
    drawCircle(color = SoftCream, radius = w * 0.13f, center = Offset(w * 0.35f, w * 0.57f))
    drawCircle(color = SoftCream, radius = w * 0.16f, center = Offset(w * 0.50f, w * 0.52f))
    drawCircle(color = SoftCream, radius = w * 0.12f, center = Offset(w * 0.66f, w * 0.58f))
    drawRoundRect(color = SoftCream, topLeft = Offset(w * 0.25f, w * 0.56f), size = Size(w * 0.50f, w * 0.15f), cornerRadius = CornerRadius(w * 0.07f))
    drawCircle(color = CharcoalInk, radius = w * 0.025f, center = Offset(w * 0.43f, w * 0.58f))
    drawCircle(color = CharcoalInk, radius = w * 0.025f, center = Offset(w * 0.57f, w * 0.58f))
}

private fun DrawScope.drawCyclistWheel(w: Float, stroke: Stroke) {
    val c = Offset(w * 0.5f, w * 0.54f)
    // Aero helmet crest top
    drawArc(
        color = TangerineLight,
        startAngle = 190f,
        sweepAngle = 160f,
        useCenter = true,
        topLeft = Offset(w * 0.26f, w * 0.18f),
        size = Size(w * 0.48f, w * 0.26f),
    )
    // Road wheel rim + spokes + teal hub
    drawCircle(color = CharcoalInk, radius = w * 0.23f, center = c, style = Stroke(width = w * 0.055f))
    for (i in 0 until 6) {
        val a = Math.toRadians(i * 60.0)
        drawLine(
            color = PeriwinkleLight,
            start = c,
            end = Offset(c.x + (w * 0.20f * cos(a)).toFloat(), c.y + (w * 0.20f * sin(a)).toFloat()),
            strokeWidth = w * 0.025f,
        )
    }
    drawCircle(color = TealLight, radius = w * 0.075f, center = c)
    drawCircle(color = Lime, radius = w * 0.032f, center = c)
}

private fun DrawScope.drawHappyEyesAndSmile(
    w: Float,
    centerY: Float,
    ink: Color,
    cheek: Color,
    offsetX: Float = 0f,
) {
    drawCircle(color = ink, radius = w * 0.034f, center = Offset(w * 0.41f + offsetX, centerY - w * 0.03f))
    drawCircle(color = ink, radius = w * 0.034f, center = Offset(w * 0.59f + offsetX, centerY - w * 0.03f))
    drawCircle(color = cheek.copy(alpha = 0.72f), radius = w * 0.038f, center = Offset(w * 0.35f + offsetX, centerY + w * 0.04f))
    drawCircle(color = cheek.copy(alpha = 0.72f), radius = w * 0.038f, center = Offset(w * 0.65f + offsetX, centerY + w * 0.04f))
    val smile = Path().apply {
        moveTo(w * 0.43f + offsetX, centerY + w * 0.06f)
        quadraticTo(w * 0.50f + offsetX, centerY + w * 0.13f, w * 0.57f + offsetX, centerY + w * 0.06f)
    }
    drawPath(smile, color = ink, style = Stroke(width = (w * 0.032f).coerceAtLeast(1.3f), cap = StrokeCap.Round))
}
