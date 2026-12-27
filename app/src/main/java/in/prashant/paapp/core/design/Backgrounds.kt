package `in`.prashant.paapp.core.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp

/**
 * Editorial paper backdrop combining the warm base canvas with subtle dot-grid texture
 * and restrained organic washes so screens share a cohesive visual atmosphere.
 */
@Composable
fun WarmEditorialBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val backgroundColor = MaterialTheme.colorScheme.background
    val dotColor = PAAppTheme.colors.canvasDot
    val organicWash = PAAppTheme.colors.canvasOrganicWash

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(backgroundColor),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Soft organic top-right wash
            drawCircle(
                color = organicWash.copy(alpha = 0.72f),
                radius = size.width * 0.48f,
                center = Offset(x = size.width * 0.92f, y = size.height * 0.06f),
            )
            // Soft organic lower-left anchor
            drawCircle(
                color = organicWash.copy(alpha = 0.45f),
                radius = size.width * 0.36f,
                center = Offset(x = size.width * 0.08f, y = size.height * 0.78f),
            )

            // Subtle planner paper dot matrix in the upper editorial band
            val stepPx = 24.dp.toPx()
            val maxY = size.height * 0.34f
            var y = stepPx
            while (y < maxY) {
                var x = stepPx
                while (x < size.width) {
                    drawCircle(
                        color = dotColor.copy(alpha = 0.45f),
                        radius = 1.1.dp.toPx(),
                        center = Offset(x, y),
                    )
                    x += stepPx
                }
                y += stepPx
            }
        }
        content()
    }
}
