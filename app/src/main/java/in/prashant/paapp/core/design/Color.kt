package `in`.prashant.paapp.core.design

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Brand Palette
val WarmCream = Color(0xFFF8F5EC)
val WarmIvory = Color(0xFFFFFDF8)
val WarmSand = Color(0xFFF1EDE2)
val WarmBorderLight = Color(0xFFDDD8CA)

val WarmObsidian = Color(0xFF161614)
val WarmCharcoalSurface = Color(0xFF20201D)
val WarmCharcoalContainer = Color(0xFF2B2A26)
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
val LimeSoftDark = Color(0xFF333B1A)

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
)

val DarkExtendedColors = PAAppExtendedColors(
    highlight = Lime,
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
)

val LocalPAAppColors = staticCompositionLocalOf { LightExtendedColors }
