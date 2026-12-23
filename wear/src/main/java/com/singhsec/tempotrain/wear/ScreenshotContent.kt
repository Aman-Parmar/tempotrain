package com.singhsec.tempotrain.wear

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextOverflow
import androidx.wear.compose.material.Button
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.Colors
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Text

/** Seeded watch screenshot content (fictional data), rendered by Roborazzi in CI. */
private val Volt = Color(0xFFC8FF00)
private val Amber = Color(0xFFFFB300)
private val Pulse = Color(0xFF00E5FF)
private val Ink = Color(0xFF101210)

@Composable
private fun WatchFrame(content: @Composable () -> Unit) {
    MaterialTheme(colors = Colors(primary = Volt, secondary = Amber, background = Ink, surface = Color(0xFF171A16)), typography = WearTypography) {
        Box(Modifier.fillMaxSize().background(Ink).padding(18.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
        }
    }
}

@Composable fun ShotWatchHome() = WatchFrame {
    Text("TEMPOTRAIN", color = Volt, fontSize = 13.sp, fontWeight = FontWeight.Black,
        letterSpacing = 2.sp)
    Text("NEXT", color = Color(0xFFA8ADA3), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold,
        letterSpacing = 2.sp)
    Text("PUSH DAY", fontFamily = BarlowCondensed, fontSize = 25.sp, lineHeight = 27.sp, fontWeight = FontWeight.Black,
        textAlign = TextAlign.Center)
    Text("6-DAY STREAK", color = Volt, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold,
        letterSpacing = 1.sp)
    Chip(onClick = {}, label = { Text("Start Push Day") },
        colors = ChipDefaults.primaryChipColors(), modifier = Modifier.fillMaxWidth(0.95f))
    Chip(onClick = {}, label = { Text("Intervals") },
        secondaryLabel = { Text("Tabata · EMOM · AMRAP") },
        colors = ChipDefaults.secondaryChipColors(), modifier = Modifier.fillMaxWidth(0.95f))
}

@Composable fun ShotWatchWorkout() = WatchFrame {
    Text("1/5 · Set 2/4", fontSize = 12.sp, color = Color(0xFFA8ADA3))
    Text("BENCH PRESS", fontFamily = BarlowCondensed, fontSize = 22.sp, lineHeight = 24.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
    Text("Target 5–8 · Pro 87.5 kg", fontSize = 12.sp, color = Volt, textAlign = TextAlign.Center)
    Text("HR 118 bpm", color = Color(0xFFFF5A48), fontSize = 13.sp)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = {}, modifier = Modifier.size(42.dp)) { Text("−") }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("87.5", fontFamily = BarlowCondensed, fontSize = 32.sp, fontWeight = FontWeight.Black)
            Text("kg", fontSize = 11.sp, color = Color(0xFFA8ADA3))
        }
        Button(onClick = {}, modifier = Modifier.size(42.dp)) { Text("+") }
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = {}, modifier = Modifier.size(42.dp)) { Text("−") }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("6", fontFamily = BarlowCondensed, fontSize = 32.sp, fontWeight = FontWeight.Black)
            Text("reps", fontSize = 11.sp, color = Color(0xFFA8ADA3))
        }
        Button(onClick = {}, modifier = Modifier.size(42.dp)) { Text("+") }
    }
    Chip(onClick = {}, label = { Text("✓ Log set") },
        colors = ChipDefaults.primaryChipColors(), modifier = Modifier.fillMaxWidth(0.95f))
}

@Composable fun ShotWatchRest() = WatchFrame {
    Text("REST", color = Amber, fontSize = 15.sp, fontWeight = FontWeight.Black, letterSpacing = 3.sp)
    Text("1:12", color = Amber, fontFamily = BarlowCondensed, fontSize = 68.sp, lineHeight = 70.sp, fontWeight = FontWeight.Black)
    Text("Next: Barbell Bench Press set 3", fontSize = 13.sp, textAlign = TextAlign.Center)
    Text("HR 118 bpm", color = Color(0xFFFF5A48), fontSize = 14.sp)
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth(0.98f)) {
        Chip(onClick = {}, label = { Text("-15s", fontSize = 13.sp) }, colors = ChipDefaults.secondaryChipColors(), modifier = Modifier.weight(1f))
        Chip(onClick = {}, label = { Text("+15s", fontSize = 13.sp) }, colors = ChipDefaults.secondaryChipColors(), modifier = Modifier.weight(1f))
        Chip(onClick = {}, label = { Text("Skip", fontSize = 13.sp) }, colors = ChipDefaults.primaryChipColors(), modifier = Modifier.weight(1f))
    }
}

@Composable fun ShotWatchInterval() {
    MaterialTheme(colors = Colors(primary = Volt, secondary = Amber, background = Pulse,
        surface = Pulse), typography = WearTypography) {
        Box(Modifier.fillMaxSize().background(Pulse).padding(18.dp),
            contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text("TABATA CLASSIC", fontSize = 14.sp, fontWeight = FontWeight.Black, color = Ink)
    Text("WORK", color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Black, letterSpacing = 3.sp)
    Text("0:14", color = Ink, fontFamily = BarlowCondensed, fontSize = 68.sp, lineHeight = 70.sp, fontWeight = FontWeight.Black)
    Text("ROUND 5/8", fontSize = 13.sp, color = Ink.copy(alpha = 0.8f),
        fontWeight = FontWeight.Bold)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Chip(onClick = {}, label = { Text("Pause") }, colors = ChipDefaults.primaryChipColors())
        Chip(onClick = {}, label = { Text("Skip") })
    }
            }
        }
    }
}

/** Composable rendering of the Tile content (proto Tile itself renders on-device). */
@Composable fun ShotWatchTile() = WatchFrame {
    Text("TEMPOTRAIN", color = Volt, fontSize = 13.sp, fontWeight = FontWeight.Black,
        letterSpacing = 2.sp)
    Spacer(Modifier.height(6.dp))
    Text("NEXT", color = Color(0xFFA8ADA3), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold,
        letterSpacing = 2.sp)
    Text("PUSH DAY", fontFamily = BarlowCondensed, fontSize = 30.sp, lineHeight = 32.sp, fontWeight = FontWeight.Black,
        textAlign = TextAlign.Center)
    Text("6-DAY STREAK", color = Volt, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold,
        letterSpacing = 1.sp)
    Spacer(Modifier.height(8.dp))
    Text("START", color = Volt, fontSize = 18.sp, fontWeight = FontWeight.Black,
        letterSpacing = 1.sp)
}
