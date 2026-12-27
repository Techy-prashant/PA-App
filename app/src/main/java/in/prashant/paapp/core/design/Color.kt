package `in`.prashant.paapp.core.design

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Brand Palette
val WarmCream = Color(0xFFF8F5EC)
val WarmIvory = Color(0xFFFFFDF8)
val WarmSand = Color(0xFFF1EDE2)
val WarmBorderLight = Color(0xFFDDD8CA)

val WarmObsidian = Color(0xFF151412)
val WarmCharcoalSurface = Color(0xFF201F1C)
val WarmCharcoalContainer = Color(0xFF2A2925)
val WarmBorderDark = Color(0xFF3A3832)

val InkPrimaryLight = Color(0xFF1B1C1E)
val InkSecondaryLight = Color(0xFF5E5C54)
val InkPrimaryDark = Color(0xFFF4F1E8)
val InkSecondaryDark = Color(0xFFB8B4A7)

val PeriwinkleLight = Color(0xFF777DE8)
val PeriwinkleDark = Color(0xFF9297F2)
val PeriwinkleSoftLight = Color(0xFFECEEFE)
val PeriwinkleSoftDark = Color(0xFF292B45)

val Lime = Color(0xFFD8F16A)
val LimeMutedDark = Color(0xFFC8E25A)

val TealLight = Color(0xFF247E78)
val TealDark = Color(0xFF4DB6AE)
val TealSoftLight = Color(0xFFE3F2F0)
val TealSoftDark = Color(0xFF1A3331)

val TangerineLight = Color(0xFFF16A43)
val TangerineDark = Color(0xFFFF8A67)
val TangerineSoftLight = Color(0xFFFDECE7)
val TangerineSoftDark = Color(0xFF3D241C)

val CoralLight = Color(0xFFC64E49)
val CoralDark = Color(0xFFE5736E)

@Immutable
data class PAAppExtendedColors(
    val highlight: Color,
    val onHighlight: Color,
    val alarmAccent: Color,
    val onAlarmAccent: Color,
    val alarmContainer: Color,
    val onAlarmContainer: Color,
    val reminderContainer: Color,
    val onReminderContainer: Color,
    val activityContainer: Color,
    val onActivityContainer: Color,
    val cardSurface: Color,
    val subtleSurface: Color,
    val borderSubtle: Color,
    val canvasDot: Color,
    val canvasOrganicWash: Color,
    val illustrationInk: Color,
    val heroBanner: Color,
    val onHeroBanner: Color,
)

val LightExtendedColors = PAAppExtendedColors(
    highlight = Lime,
    onHighlight = InkPrimaryLight,
    alarmAccent = TangerineLight,
    onAlarmAccent = Color.White,
    alarmContainer = TangerineSoftLight,
    onAlarmContainer = Color(0xFF7A2812),
    reminderContainer = PeriwinkleSoftLight,
    onReminderContainer = Color(0xFF2C317D),
    activityContainer = TealSoftLight,
    onActivityContainer = Color(0xFF114743),
    cardSurface = WarmIvory,
    subtleSurface = WarmSand,
    borderSubtle = WarmBorderLight,
    canvasDot = Color(0xFFE0DACB),
    canvasOrganicWash = Color(0xFFEDE8D9),
    illustrationInk = InkPrimaryLight,
    heroBanner = Color(0xFF22243A),
    onHeroBanner = Color(0xFFF8F5EC),
)

val DarkExtendedColors = PAAppExtendedColors(
    highlight = LimeMutedDark,
    onHighlight = InkPrimaryLight,
    alarmAccent = TangerineDark,
    onAlarmAccent = Color(0xFF2E0D04),
    alarmContainer = TangerineSoftDark,
    onAlarmContainer = Color(0xFFFFB9A4),
    reminderContainer = PeriwinkleSoftDark,
    onReminderContainer = Color(0xFFD2D5FF),
    activityContainer = TealSoftDark,
    onActivityContainer = Color(0xFF9CE2DC),
    cardSurface = WarmCharcoalSurface,
    subtleSurface = WarmCharcoalContainer,
    borderSubtle = WarmBorderDark,
    canvasDot = Color(0xFF2C2B26),
    canvasOrganicWash = Color(0xFF1E1D19),
    illustrationInk = InkPrimaryLight,
    heroBanner = Color(0xFF25263D),
    onHeroBanner = Color(0xFFF4F1E8),
)

val LocalPAAppColors = staticCompositionLocalOf { LightExtendedColors }
