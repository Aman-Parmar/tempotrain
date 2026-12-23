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
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.singhsec.tempotrain.R

/**
 * TempoTrain — "the athlete's instrument".
 * Barlow Condensed display / Barlow text (SIL OFL 1.1, bundled subset,
 * license in docs/licenses/Barlow-OFL.txt). Green-tinted carbon canvas,
 * volt is the one chrome accent, cyan is interval-phase only, amber is
 * rest only. Sharp slabs (4dp), tabular numerals everywhere.
 */
val Barlow = FontFamily(
    Font(R.font.barlow_regular, FontWeight.Normal),
    Font(R.font.barlow_semibold, FontWeight.SemiBold),
    Font(R.font.barlow_bold, FontWeight.Bold)
)
val BarlowCondensed = FontFamily(
    Font(R.font.barlow_condensed_semibold, FontWeight.SemiBold),
    Font(R.font.barlow_condensed_bold, FontWeight.Bold),
    Font(R.font.barlow_condensed_extrabold, FontWeight.ExtraBold)
)

val Volt = Color(0xFFC8FF00)
val VoltDeep = Color(0xFF4A6600)      // volt text on light, 5.8:1
val Pulse = Color(0xFF00E5FF)         // interval phase only
val PulseDeep = Color(0xFF006B7A)     // cyan text on light, 5.5:1
val RestAmber = Color(0xFFFFB300)     // rest phase only
val Coral = Color(0xFFFF5A48)
val Ink = Color(0xFF101210)           // green-tinted carbon, never pure black
val Carbon = Color(0xFF171A16)
val CarbonHi = Color(0xFF1F241E)
val LineDark = Color(0xFF2E332C)
val Chalk = Color(0xFFF2F0E6)
val MutedDark = Color(0xFFA8ADA3)     // 8.7:1 on carbon
val Paper = Color(0xFFF4F1E8)         // light chalk canvas
val PaperSlab = Color(0xFFFBF9F1)
val LineLight = Color(0xFFCFC9B4)

private val DarkColors = darkColorScheme(
    primary = Volt, onPrimary = Ink,
    secondary = Pulse, onSecondary = Ink,
    tertiary = RestAmber, onTertiary = Ink,
    background = Ink, onBackground = Chalk,
    surface = Carbon, onSurface = Chalk,
    surfaceVariant = CarbonHi, onSurfaceVariant = MutedDark,
    outline = LineDark, outlineVariant = LineDark, error = Coral,
    surfaceContainerLowest = Ink, surfaceContainerLow = Carbon,
    surfaceContainer = Carbon, surfaceContainerHigh = CarbonHi,
    surfaceContainerHighest = Color(0xFF272D26)
)
private val LightColors = lightColorScheme(
    primary = VoltDeep, onPrimary = Color.White,
    secondary = PulseDeep, onSecondary = Color.White,
    tertiary = Color(0xFF8A5C00), onTertiary = Color.White,
    background = Paper, onBackground = Color(0xFF141414),
    surface = PaperSlab, onSurface = Color(0xFF141414),
    surfaceVariant = Color(0xFFE7E3D4), onSurfaceVariant = Color(0xFF555A4E),
    outline = LineLight, outlineVariant = LineLight, error = Color(0xFFB3261E),
    surfaceContainerLowest = PaperSlab, surfaceContainerLow = Paper,
    surfaceContainer = PaperSlab, surfaceContainerHigh = Color(0xFFECE8D8),
    surfaceContainerHighest = Color(0xFFE0DAC4)
)

private fun condensed(size: Int, weight: FontWeight = FontWeight.Bold) = TextStyle(
    fontFamily = BarlowCondensed, fontSize = size.sp,
    lineHeight = (size * 0.95).sp, fontWeight = weight,
    letterSpacing = 0.sp, fontFeatureSettings = "tnum"
)
private fun text(size: Int, weight: FontWeight, lineHeight: Int, tracking: Double = 0.0) = TextStyle(
    fontFamily = Barlow, fontSize = size.sp, lineHeight = lineHeight.sp,
    fontWeight = weight, letterSpacing = tracking.sp, fontFeatureSettings = "tnum"
)

/** Type scale per TYPOGRAPHY-DESIGN-RESEARCH §6.5. No fractional sizes. */
private val Type = Typography(
    displayLarge = condensed(64),
    displayMedium = condensed(48),
    displaySmall = condensed(38),
    headlineLarge = condensed(28, FontWeight.SemiBold).copy(lineHeight = 30.sp),
    headlineMedium = condensed(24, FontWeight.SemiBold).copy(lineHeight = 26.sp),
    headlineSmall = condensed(20, FontWeight.SemiBold).copy(lineHeight = 22.sp),
    titleLarge = text(20, FontWeight.Bold, 24),
    titleMedium = text(16, FontWeight.SemiBold, 20),
    titleSmall = text(14, FontWeight.SemiBold, 18),
    bodyLarge = text(16, FontWeight.Normal, 23),
    bodyMedium = text(15, FontWeight.Normal, 22),
    bodySmall = text(13, FontWeight.Normal, 18),
    labelLarge = text(14, FontWeight.Bold, 18, 0.8),
    labelMedium = text(12, FontWeight.Bold, 16, 1.0),
    labelSmall = text(11, FontWeight.Bold, 14, 1.1)
)

private val TempoShapes = Shapes(
    extraSmall = RoundedCornerShape(2.dp),
    small = RoundedCornerShape(4.dp),
    medium = RoundedCornerShape(4.dp),
    large = RoundedCornerShape(4.dp),
    extraLarge = RoundedCornerShape(4.dp)
)

@Composable
fun TempoTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (dark) DarkColors else LightColors,
        typography = Type, shapes = TempoShapes, content = content
    )
}
