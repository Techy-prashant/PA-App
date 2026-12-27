package `in`.prashant.paapp.core.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import `in`.prashant.paapp.core.data.model.ProfileAvatar
import kotlin.math.cos
import kotlin.math.sin

/**
 * Original PA-App thick-stroke vector illustration family ("Pip & Time").
 * Built natively in Compose Canvas using the approved palette with zero external assets.
 */
@Composable
fun WelcomeCompanionIllustration(
    modifier: Modifier = Modifier,
) {
    val ink = PAAppTheme.colors.illustrationInk
    Canvas(modifier = modifier.size(164.dp)) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.022f, cap = StrokeCap.Round, join = StrokeJoin.Round)

        // Organic backdrop blob
        drawCircle(
            color = PeriwinkleSoftLight,
            radius = w * 0.41f,
            center = Offset(w * 0.5f, h * 0.54f),
        )
        // Floating schedule card behind Pip
        drawRoundRect(
            color = WarmIvory,
            topLeft = Offset(w * 0.56f, h * 0.16f),
            size = Size(w * 0.30f, h * 0.24f),
            cornerRadius = CornerRadius(w * 0.05f),
        )
        drawRoundRect(
            color = ink,
            topLeft = Offset(w * 0.56f, h * 0.16f),
            size = Size(w * 0.30f, h * 0.24f),
            cornerRadius = CornerRadius(w * 0.05f),
            style = stroke,
        )
        drawLine(
            color = TealLight,
            start = Offset(w * 0.62f, h * 0.24f),
            end = Offset(w * 0.80f, h * 0.24f),
            strokeWidth = w * 0.025f,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = TangerineLight,
            start = Offset(w * 0.62f, h * 0.31f),
            end = Offset(w * 0.75f, h * 0.31f),
            strokeWidth = w * 0.025f,
            cap = StrokeCap.Round,
        )

        // Friendly sun spark top-left
        drawSparkle(center = Offset(w * 0.20f, h * 0.22f), radius = w * 0.06f, color = Lime, ink = ink, stroke = stroke)

        // Pip character body (Periwinkle rounded bean)
        drawPipBody(
            center = Offset(w * 0.46f, h * 0.58f),
            bodyWidth = w * 0.42f,
            bodyHeight = h * 0.44f,
            fill = PeriwinkleLight,
            ink = ink,
            stroke = stroke,
        )

        // Little pocket clock held by Pip
        drawCircle(
            color = Lime,
            radius = w * 0.115f,
            center = Offset(w * 0.71f, h * 0.66f),
        )
        drawCircle(
            color = ink,
            radius = w * 0.115f,
            center = Offset(w * 0.71f, h * 0.66f),
            style = stroke,
        )
        drawLine(
            color = ink,
            start = Offset(w * 0.71f, h * 0.66f),
            end = Offset(w * 0.71f, h * 0.60f),
            strokeWidth = w * 0.02f,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = ink,
            start = Offset(w * 0.71f, h * 0.66f),
            end = Offset(w * 0.76f, h * 0.69f),
            strokeWidth = w * 0.02f,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
fun ProfileMeasurementIllustration(
    modifier: Modifier = Modifier,
) {
    val ink = PAAppTheme.colors.illustrationInk
    Canvas(modifier = modifier.size(144.dp)) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.024f, cap = StrokeCap.Round, join = StrokeJoin.Round)

        drawCircle(color = TealSoftLight, radius = w * 0.40f, center = Offset(w * 0.5f, h * 0.54f))

        // Friendly vertical ruler card
        drawRoundRect(
            color = Lime,
            topLeft = Offset(w * 0.62f, h * 0.22f),
            size = Size(w * 0.17f, h * 0.56f),
            cornerRadius = CornerRadius(w * 0.05f),
        )
        drawRoundRect(
            color = ink,
            topLeft = Offset(w * 0.62f, h * 0.22f),
            size = Size(w * 0.17f, h * 0.56f),
            cornerRadius = CornerRadius(w * 0.05f),
            style = stroke,
        )
        for (i in 0..4) {
            val y = h * (0.30f + i * 0.095f)
            drawLine(
                color = ink,
                start = Offset(w * 0.62f, y),
                end = Offset(w * 0.69f, y),
                strokeWidth = w * 0.02f,
                cap = StrokeCap.Round,
            )
        }

        drawPipBody(
            center = Offset(w * 0.40f, h * 0.58f),
            bodyWidth = w * 0.40f,
            bodyHeight = h * 0.42f,
            fill = TealLight,
            ink = ink,
            stroke = stroke,
            cheeks = TangerineLight,
        )
    }
}

@Composable
fun RoutineClockIllustration(
    modifier: Modifier = Modifier,
) {
    val ink = PAAppTheme.colors.illustrationInk
    Canvas(modifier = modifier.size(144.dp)) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.024f, cap = StrokeCap.Round, join = StrokeJoin.Round)

        drawCircle(color = TangerineSoftLight, radius = w * 0.40f, center = Offset(w * 0.5f, h * 0.54f))

        // Sun & moon split arc above
        drawCircle(
            color = TangerineLight,
            radius = w * 0.12f,
            center = Offset(w * 0.28f, h * 0.27f),
        )
        drawCircle(
            color = ink,
            radius = w * 0.12f,
            center = Offset(w * 0.28f, h * 0.27f),
            style = stroke,
        )

        // Friendly cup / break badge on right
        drawRoundRect(
            color = WarmIvory,
            topLeft = Offset(w * 0.64f, h * 0.54f),
            size = Size(w * 0.20f, h * 0.20f),
            cornerRadius = CornerRadius(w * 0.06f),
        )
        drawRoundRect(
            color = ink,
            topLeft = Offset(w * 0.64f, h * 0.54f),
            size = Size(w * 0.20f, h * 0.20f),
            cornerRadius = CornerRadius(w * 0.06f),
            style = stroke,
        )

        drawPipBody(
            center = Offset(w * 0.46f, h * 0.58f),
            bodyWidth = w * 0.40f,
            bodyHeight = h * 0.42f,
            fill = PeriwinkleLight,
            ink = ink,
            stroke = stroke,
        )
    }
}

@Composable
fun GoalsTargetIllustration(
    modifier: Modifier = Modifier,
) {
    val ink = PAAppTheme.colors.illustrationInk
    Canvas(modifier = modifier.size(144.dp)) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.024f, cap = StrokeCap.Round, join = StrokeJoin.Round)

        drawCircle(color = PeriwinkleSoftLight, radius = w * 0.40f, center = Offset(w * 0.5f, h * 0.54f))

        // Stepped milestone blocks
        val blocks = listOf(
            Triple(0.22f, 0.66f, TealLight),
            Triple(0.42f, 0.54f, PeriwinkleLight),
            Triple(0.62f, 0.42f, Lime),
        )
        blocks.forEach { (xRatio, yRatio, fill) ->
            val top = h * yRatio
            val rectSize = Size(w * 0.18f, h * 0.80f - top)
            drawRoundRect(
                color = fill,
                topLeft = Offset(w * xRatio, top),
                size = rectSize,
                cornerRadius = CornerRadius(w * 0.03f),
            )
            drawRoundRect(
                color = ink,
                topLeft = Offset(w * xRatio, top),
                size = rectSize,
                cornerRadius = CornerRadius(w * 0.03f),
                style = stroke,
            )
        }

        // Flag on highest step
        drawLine(
            color = ink,
            start = Offset(w * 0.71f, h * 0.42f),
            end = Offset(w * 0.71f, h * 0.18f),
            strokeWidth = w * 0.024f,
            cap = StrokeCap.Round,
        )
        val flag = Path().apply {
            moveTo(w * 0.71f, h * 0.19f)
            lineTo(w * 0.88f, h * 0.25f)
            lineTo(w * 0.71f, h * 0.31f)
            close()
        }
        drawPath(flag, color = TangerineLight)
        drawPath(flag, color = ink, style = stroke)
    }
}

@Composable
fun PermissionsShieldIllustration(
    modifier: Modifier = Modifier,
) {
    val ink = PAAppTheme.colors.illustrationInk
    Canvas(modifier = modifier.size(144.dp)) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.024f, cap = StrokeCap.Round, join = StrokeJoin.Round)

        drawCircle(color = TangerineSoftLight, radius = w * 0.40f, center = Offset(w * 0.5f, h * 0.54f))

        drawPipBody(
            center = Offset(w * 0.44f, h * 0.58f),
            bodyWidth = w * 0.38f,
            bodyHeight = h * 0.40f,
            fill = TealLight,
            ink = ink,
            stroke = stroke,
        )

        // Friendly bell badge on upper right
        drawCircle(
            color = TangerineLight,
            radius = w * 0.14f,
            center = Offset(w * 0.72f, h * 0.36f),
        )
        drawCircle(
            color = ink,
            radius = w * 0.14f,
            center = Offset(w * 0.72f, h * 0.36f),
            style = stroke,
        )
        drawCircle(
            color = WarmIvory,
            radius = w * 0.045f,
            center = Offset(w * 0.72f, h * 0.36f),
        )
    }
}

@Composable
fun PlannerEmptyIllustration(
    modifier: Modifier = Modifier,
) {
    val ink = PAAppTheme.colors.illustrationInk
    Canvas(modifier = modifier.size(132.dp)) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.024f, cap = StrokeCap.Round, join = StrokeJoin.Round)

        drawCircle(color = PeriwinkleSoftLight, radius = w * 0.41f, center = Offset(w * 0.5f, h * 0.52f))

        // Folder back tab
        drawRoundRect(
            color = Lime,
            topLeft = Offset(w * 0.22f, h * 0.28f),
            size = Size(w * 0.30f, h * 0.16f),
            cornerRadius = CornerRadius(w * 0.05f),
        )
        drawRoundRect(
            color = ink,
            topLeft = Offset(w * 0.22f, h * 0.28f),
            size = Size(w * 0.30f, h * 0.16f),
            cornerRadius = CornerRadius(w * 0.05f),
            style = stroke,
        )

        // Front schedule folder
        drawRoundRect(
            color = WarmIvory,
            topLeft = Offset(w * 0.20f, h * 0.36f),
            size = Size(w * 0.60f, h * 0.42f),
            cornerRadius = CornerRadius(w * 0.08f),
        )
        drawRoundRect(
            color = ink,
            topLeft = Offset(w * 0.20f, h * 0.36f),
            size = Size(w * 0.60f, h * 0.42f),
            cornerRadius = CornerRadius(w * 0.08f),
            style = stroke,
        )

        // Calm happy eyes on the folder
        drawCircle(color = ink, radius = w * 0.026f, center = Offset(w * 0.42f, h * 0.55f))
        drawCircle(color = ink, radius = w * 0.026f, center = Offset(w * 0.58f, h * 0.55f))
        val smile = Path().apply {
            moveTo(w * 0.46f, h * 0.62f)
            quadraticTo(w * 0.50f, h * 0.66f, w * 0.54f, h * 0.62f)
        }
        drawPath(smile, color = ink, style = stroke)
    }
}

@Composable
fun ActivityTrailIllustration(
    modifier: Modifier = Modifier,
) {
    val ink = PAAppTheme.colors.illustrationInk
    Canvas(modifier = modifier.size(132.dp)) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.024f, cap = StrokeCap.Round, join = StrokeJoin.Round)

        drawCircle(color = TealSoftLight, radius = w * 0.41f, center = Offset(w * 0.5f, h * 0.52f))

        // Winding dashed path
        val trail = Path().apply {
            moveTo(w * 0.20f, h * 0.72f)
            cubicTo(w * 0.38f, h * 0.72f, w * 0.36f, h * 0.44f, w * 0.56f, h * 0.44f)
            cubicTo(w * 0.72f, h * 0.44f, w * 0.68f, h * 0.26f, w * 0.80f, h * 0.26f)
        }
        drawPath(
            path = trail,
            color = TealLight,
            style = Stroke(
                width = w * 0.03f,
                cap = StrokeCap.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(w * 0.06f, w * 0.05f), 0f),
            ),
        )

        // Start & destination pins
        drawCircle(color = Lime, radius = w * 0.07f, center = Offset(w * 0.22f, h * 0.72f))
        drawCircle(color = ink, radius = w * 0.07f, center = Offset(w * 0.22f, h * 0.72f), style = stroke)

        drawCircle(color = TangerineLight, radius = w * 0.08f, center = Offset(w * 0.78f, h * 0.28f))
        drawCircle(color = ink, radius = w * 0.08f, center = Offset(w * 0.78f, h * 0.28f), style = stroke)
    }
}

@Composable
fun CelebrationSparkIllustration(
    modifier: Modifier = Modifier,
) {
    val ink = PAAppTheme.colors.illustrationInk
    Canvas(modifier = modifier.size(164.dp)) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.022f, cap = StrokeCap.Round, join = StrokeJoin.Round)

        drawCircle(color = Lime.copy(alpha = 0.45f), radius = w * 0.42f, center = Offset(w * 0.5f, h * 0.52f))
        drawSparkle(Offset(w * 0.20f, h * 0.24f), w * 0.055f, TangerineLight, ink, stroke)
        drawSparkle(Offset(w * 0.82f, h * 0.28f), w * 0.05f, PeriwinkleLight, ink, stroke)

        drawPipBody(
            center = Offset(w * 0.50f, h * 0.56f),
            bodyWidth = w * 0.44f,
            bodyHeight = h * 0.44f,
            fill = Lime,
            ink = ink,
            stroke = stroke,
            cheeks = TangerineLight,
        )
    }
}

@Composable
fun ProfileAvatarBadge(
    avatar: ProfileAvatar,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier,
) {
    val ink = PAAppTheme.colors.illustrationInk
    val fill = when (avatar) {
        ProfileAvatar.SUNNY_PIP -> Lime
        ProfileAvatar.PLANNER_PIP -> PeriwinkleLight
        ProfileAvatar.RUNNER_PIP -> TealLight
        ProfileAvatar.FOCUS_OWL -> TangerineLight
        ProfileAvatar.MORNING_CUP -> WarmSand
        ProfileAvatar.SPARK_STAR -> PeriwinkleSoftLight
    }

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val stroke = Stroke(width = w * 0.05f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawCircle(color = fill, radius = w * 0.45f)
        drawCircle(color = ink, radius = w * 0.45f, style = stroke)

        // Minimal friendly face inside avatar badge
        val eyeColor = if (fill == PeriwinkleLight || fill == TealLight) WarmIvory else ink
        drawCircle(color = eyeColor, radius = w * 0.055f, center = Offset(w * 0.38f, w * 0.45f))
        drawCircle(color = eyeColor, radius = w * 0.055f, center = Offset(w * 0.62f, w * 0.45f))
        val smile = Path().apply {
            moveTo(w * 0.40f, w * 0.58f)
            quadraticTo(w * 0.50f, w * 0.68f, w * 0.60f, w * 0.58f)
        }
        drawPath(smile, color = eyeColor, style = stroke)
    }
}

private fun DrawScope.drawPipBody(
    center: Offset,
    bodyWidth: Float,
    bodyHeight: Float,
    fill: Color,
    ink: Color,
    stroke: Stroke,
    cheeks: Color = Lime,
) {
    val left = center.x - bodyWidth / 2f
    val top = center.y - bodyHeight / 2f
    drawRoundRect(
        color = fill,
        topLeft = Offset(left, top),
        size = Size(bodyWidth, bodyHeight),
        cornerRadius = CornerRadius(bodyWidth * 0.46f),
    )
    drawRoundRect(
        color = ink,
        topLeft = Offset(left, top),
        size = Size(bodyWidth, bodyHeight),
        cornerRadius = CornerRadius(bodyWidth * 0.46f),
        style = stroke,
    )

    // Expressive eyes
    val eyeY = center.y - bodyHeight * 0.08f
    drawCircle(color = ink, radius = bodyWidth * 0.055f, center = Offset(center.x - bodyWidth * 0.16f, eyeY))
    drawCircle(color = ink, radius = bodyWidth * 0.055f, center = Offset(center.x + bodyWidth * 0.16f, eyeY))

    // Warm cheek dots
    val cheekY = center.y + bodyHeight * 0.03f
    drawCircle(color = cheeks.copy(alpha = 0.85f), radius = bodyWidth * 0.06f, center = Offset(center.x - bodyWidth * 0.25f, cheekY))
    drawCircle(color = cheeks.copy(alpha = 0.85f), radius = bodyWidth * 0.06f, center = Offset(center.x + bodyWidth * 0.25f, cheekY))

    // Friendly smile
    val smile = Path().apply {
        moveTo(center.x - bodyWidth * 0.11f, center.y + bodyHeight * 0.06f)
        quadraticTo(center.x, center.y + bodyHeight * 0.16f, center.x + bodyWidth * 0.11f, center.y + bodyHeight * 0.06f)
    }
    drawPath(smile, color = ink, style = stroke)
}

private fun DrawScope.drawSparkle(
    center: Offset,
    radius: Float,
    color: Color,
    ink: Color,
    stroke: Stroke,
) {
    val path = Path().apply {
        for (i in 0 until 8) {
            val r = if (i % 2 == 0) radius else radius * 0.42f
            val angle = Math.toRadians((i * 45.0) - 90.0)
            val x = center.x + (r * cos(angle)).toFloat()
            val y = center.y + (r * sin(angle)).toFloat()
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }
    drawPath(path, color = color)
    drawPath(path, color = ink, style = stroke)
}
