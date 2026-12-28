package `in`.prashant.paapp.core.design

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class PAAppWidthClass {
    COMPACT,
    MEDIUM,
    EXPANDED,
}

data class PAAppAdaptiveSpec(
    val widthClass: PAAppWidthClass,
    val maxWidth: Dp,
    val maxHeight: Dp,
    val isShortLandscape: Boolean,
    val maxContentWidth: Dp,
    val dockMaxWidth: Dp,
    val isTwoPane: Boolean,
)

fun computeAdaptiveSpec(
    maxWidth: Dp,
    maxHeight: Dp,
): PAAppAdaptiveSpec {
    val widthClass = when {
        maxWidth >= 840.dp -> PAAppWidthClass.EXPANDED
        maxWidth >= 600.dp -> PAAppWidthClass.MEDIUM
        else -> PAAppWidthClass.COMPACT
    }
    val shortLandscape = maxHeight < 480.dp && maxWidth >= 560.dp
    val maxContent = when (widthClass) {
        PAAppWidthClass.COMPACT -> Dp.Infinity
        PAAppWidthClass.MEDIUM -> 760.dp
        PAAppWidthClass.EXPANDED -> 1120.dp
    }
    val dockWidth = when (widthClass) {
        PAAppWidthClass.COMPACT -> Dp.Infinity
        PAAppWidthClass.MEDIUM,
        PAAppWidthClass.EXPANDED,
        -> 460.dp
    }
    val twoPane = widthClass == PAAppWidthClass.EXPANDED ||
        (widthClass == PAAppWidthClass.MEDIUM && maxWidth >= 700.dp)

    return PAAppAdaptiveSpec(
        widthClass = widthClass,
        maxWidth = maxWidth,
        maxHeight = maxHeight,
        isShortLandscape = shortLandscape,
        maxContentWidth = maxContent,
        dockMaxWidth = dockWidth,
        isTwoPane = twoPane,
    )
}

@Composable
fun AdaptiveLayoutContainer(
    modifier: Modifier = Modifier,
    content: @Composable BoxWithConstraintsScope.(PAAppAdaptiveSpec) -> Unit,
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val spec = computeAdaptiveSpec(maxWidth = maxWidth, maxHeight = maxHeight)
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter,
        ) {
            BoxWithConstraints(
                modifier = (
                    if (spec.maxContentWidth != Dp.Infinity) {
                        Modifier.widthIn(max = spec.maxContentWidth)
                    } else {
                        Modifier
                    }
                    ).fillMaxWidth(),
            ) {
                content(spec)
            }
        }
    }
}
