package `in`.prashant.paapp.core.design

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color

val LocalUse24HourFormat = compositionLocalOf { false }

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
}

private val LightColorScheme = lightColorScheme(
    primary = PeriwinkleLight,
    onPrimary = Color.White,
    primaryContainer = PeriwinkleSoftLight,
    onPrimaryContainer = Color(0xFF23276B),
    secondary = TealLight,
    onSecondary = Color.White,
    secondaryContainer = TealSoftLight,
    onSecondaryContainer = Color(0xFF0E3936),
    tertiary = Lime,
    onTertiary = InkPrimaryLight,
    background = WarmCream,
    onBackground = InkPrimaryLight,
    surface = WarmIvory,
    onSurface = InkPrimaryLight,
    surfaceVariant = WarmSand,
    onSurfaceVariant = InkSecondaryLight,
    outline = WarmBorderLight,
    outlineVariant = WarmBorderLight,
    error = CoralLight,
    onError = Color.White,
)

private val DarkColorScheme = darkColorScheme(
    primary = PeriwinkleDark,
    onPrimary = Color(0xFF141526),
    primaryContainer = PeriwinkleSoftDark,
    onPrimaryContainer = Color(0xFFD9DCFF),
    secondary = TealDark,
    onSecondary = Color(0xFF0D2624),
    secondaryContainer = TealSoftDark,
    onSecondaryContainer = Color(0xFFA2E6E0),
    tertiary = Lime,
    onTertiary = InkPrimaryLight,
    background = WarmObsidian,
    onBackground = InkPrimaryDark,
    surface = WarmCharcoalSurface,
    onSurface = InkPrimaryDark,
    surfaceVariant = WarmCharcoalContainer,
    onSurfaceVariant = InkSecondaryDark,
    outline = WarmBorderDark,
    outlineVariant = WarmBorderDark,
    error = CoralDark,
    onError = Color(0xFF2A0B0A),
)

object PAAppTheme {
    val colors: PAAppExtendedColors
        @Composable
        @ReadOnlyComposable
        get() = LocalPAAppColors.current

    val spacing: PAAppSpacing
        @Composable
        @ReadOnlyComposable
        get() = LocalPAAppSpacing.current
}

@Composable
fun PAAppTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val useDarkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = if (useDarkTheme) DarkColorScheme else LightColorScheme
    val extendedColors = if (useDarkTheme) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(
        LocalPAAppColors provides extendedColors,
        LocalPAAppSpacing provides PAAppSpacing(),
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = PAAppTypography,
            shapes = PAAppShapes,
            content = content,
        )
    }
}
