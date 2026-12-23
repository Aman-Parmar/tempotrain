package com.singhsec.tempotrain.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Gym-friendly high contrast: near-black green-tinted surfaces, volt accent.
val Volt = Color(0xFFB6F09C)
val VoltDeep = Color(0xFF2E7D32)
val Ink = Color(0xFF0B0F0C)
val Panel = Color(0xFF151B16)
val PanelLight = Color(0xFFF4F7F0)
val Amber = Color(0xFFFFC857)
val Coral = Color(0xFFFF7A66)

private val DarkColors = darkColorScheme(
    primary = Volt, onPrimary = Ink, secondary = Amber, onSecondary = Ink,
    tertiary = Coral, background = Ink, onBackground = Color(0xFFF2F5EE),
    surface = Panel, onSurface = Color(0xFFF2F5EE),
    surfaceVariant = Color(0xFF1E2620), onSurfaceVariant = Color(0xFFC9D4C5),
    outline = Color(0xFF3A463C), error = Coral,
    surfaceContainerLowest = Ink, surfaceContainerLow = Panel,
    surfaceContainer = Panel, surfaceContainerHigh = Color(0xFF1E2620),
    surfaceContainerHighest = Color(0xFF26302A)
)
private val LightColors = lightColorScheme(
    primary = VoltDeep, onPrimary = Color.White, secondary = Color(0xFF8A6100),
    tertiary = Color(0xFFB3402A), background = PanelLight, onBackground = Ink,
    surface = Color.White, onSurface = Ink,
    surfaceVariant = Color(0xFFE3EBDD), onSurfaceVariant = Color(0xFF33402F),
    outline = Color(0xFF8A978A),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF4F7F0),
    surfaceContainer = Color(0xFFEDF2E6), surfaceContainerHigh = Color(0xFFE3EBDD),
    surfaceContainerHighest = Color(0xFFD8E2CF)
)

private val Type = Typography(
    displayLarge = TextStyle(fontSize = 57.sp, fontWeight = FontWeight.ExtraBold),
    headlineLarge = TextStyle(fontSize = 32.sp, fontWeight = FontWeight.Bold),
    headlineMedium = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.Bold),
    titleLarge = TextStyle(fontSize = 21.sp, fontWeight = FontWeight.Bold),
    titleMedium = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 16.sp),
    bodyMedium = TextStyle(fontSize = 14.sp),
    labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold)
)

@Composable
fun TempoTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (dark) DarkColors else LightColors, typography = Type, content = content)
}
