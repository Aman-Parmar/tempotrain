package com.singhsec.tempotrain.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * TempoTrain design language — "the athlete's instrument".
 * Near-black carbon, volt for strength, electric cyan for intervals, amber
 * for rest. Sharp slabs (4dp), oversized tabular numerals, uppercase
 * micro-labels, diagonal slash motif. Nothing pill-shaped, nothing pastel.
 */
val Volt = Color(0xFFC8FF00)
val VoltDeep = Color(0xFF3E6B00)
val Pulse = Color(0xFF00E5FF)
val PulseDeep = Color(0xFF00708A)
val RestAmber = Color(0xFFFFB300)
val Coral = Color(0xFFFF5A48)
val Ink = Color(0xFF060807)
val Carbon = Color(0xFF101312)
val CarbonHi = Color(0xFF1A1F1C)
val LineDark = Color(0xFF2A322C)
val Paper = Color(0xFFF1F4E9)
val PaperSlab = Color(0xFFFFFFFF)
val LineLight = Color(0xFFC9D2BC)

private val DarkColors = darkColorScheme(
    primary = Volt, onPrimary = Ink,
    secondary = Pulse, onSecondary = Ink,
    tertiary = RestAmber, onTertiary = Ink,
    background = Ink, onBackground = Color(0xFFF4F7EC),
    surface = Carbon, onSurface = Color(0xFFF4F7EC),
    surfaceVariant = CarbonHi, onSurfaceVariant = Color(0xFFA8B5A4),
    outline = LineDark, outlineVariant = LineDark, error = Coral,
    surfaceContainerLowest = Ink, surfaceContainerLow = Carbon,
    surfaceContainer = Carbon, surfaceContainerHigh = CarbonHi,
    surfaceContainerHighest = Color(0xFF232A25)
)
private val LightColors = lightColorScheme(
    primary = VoltDeep, onPrimary = Color.White,
    secondary = PulseDeep, onSecondary = Color.White,
    tertiary = Color(0xFF8A5C00), onTertiary = Color.White,
    background = Paper, onBackground = Color(0xFF10140C),
    surface = PaperSlab, onSurface = Color(0xFF10140C),
    surfaceVariant = Color(0xFFE4EBD4), onSurfaceVariant = Color(0xFF43503A),
    outline = LineLight, outlineVariant = LineLight, error = Color(0xFFB3261E),
    surfaceContainerLowest = PaperSlab, surfaceContainerLow = Paper,
    surfaceContainer = PaperSlab, surfaceContainerHigh = Color(0xFFE9EFD9),
    surfaceContainerHighest = Color(0xFFDCE6C8)
)

private fun display(size: Int, weight: FontWeight = FontWeight.Black) = TextStyle(
    fontFamily = FontFamily.SansSerif, fontSize = size.sp, lineHeight = (size * 1.02).sp,
    fontWeight = weight, letterSpacing = (size * -0.02).sp, fontFeatureSettings = "tnum"
)

private val Type = Typography(
    displayLarge = display(64),
    displayMedium = display(48),
    displaySmall = display(38),
    headlineLarge = display(34),
    headlineMedium = display(27),
    headlineSmall = display(22),
    titleLarge = TextStyle(fontFeatureSettings = "tnum", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.3).sp),
    titleMedium = TextStyle(fontFeatureSettings = "tnum", fontSize = 16.sp, fontWeight = FontWeight.Bold),
    titleSmall = TextStyle(fontFeatureSettings = "tnum", fontSize = 14.sp, fontWeight = FontWeight.Bold),
    bodyLarge = TextStyle(fontFeatureSettings = "tnum", fontSize = 16.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontFeatureSettings = "tnum", fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontFeatureSettings = "tnum", fontSize = 12.5.sp, lineHeight = 17.sp),
    labelLarge = TextStyle(fontFeatureSettings = "tnum", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.8.sp),
    labelMedium = TextStyle(fontFeatureSettings = "tnum", fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp),
    labelSmall = TextStyle(fontFeatureSettings = "tnum", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.6.sp)
)

private val TempoShapes = Shapes(
    extraSmall = RoundedCornerShape(2.dp),
    small = RoundedCornerShape(4.dp),
    medium = RoundedCornerShape(4.dp),
    large = RoundedCornerShape(6.dp),
    extraLarge = RoundedCornerShape(8.dp)
)

@Composable
fun TempoTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (dark) DarkColors else LightColors,
        typography = Type, shapes = TempoShapes, content = content
    )
}
