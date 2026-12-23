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
import androidx.wear.compose.material.Button
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.Colors
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Text

/** Seeded watch screenshot content (fictional data), rendered by Roborazzi in CI. */
private val Volt = Color(0xFFB6F09C)
private val Amber = Color(0xFFFFC857)
private val Ink = Color(0xFF0B0F0C)

@Composable
private fun WatchFrame(content: @Composable () -> Unit) {
    MaterialTheme(colors = Colors(primary = Volt, secondary = Amber, background = Ink, surface = Color(0xFF151B16))) {
        Box(Modifier.fillMaxSize().background(Ink).padding(18.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
        }
    }
}

@Composable fun ShotWatchHome() = WatchFrame {
    Text("TEMPO TRAIN", color = Volt, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    Text("Next: Push Day", fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    Text("6-day streak", color = Color(0xFFC9D4C5), fontSize = 13.sp)
    Chip(onClick = {}, label = { Text("▶ Start Push Day") },
        colors = ChipDefaults.primaryChipColors(), modifier = Modifier.fillMaxWidth(0.95f))
    Chip(onClick = {}, label = { Text("Intervals") },
        secondaryLabel = { Text("Tabata · EMOM · AMRAP") },
        colors = ChipDefaults.secondaryChipColors(), modifier = Modifier.fillMaxWidth(0.95f))
}

@Composable fun ShotWatchWorkout() = WatchFrame {
    Text("1/5 · Set 2/4", fontSize = 12.sp, color = Color(0xFFC9D4C5))
    Text("Bench Press", fontSize = 18.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    Text("Target 5–8 · Pro 87.5 kg", fontSize = 12.sp, color = Volt, textAlign = TextAlign.Center)
    Text("♥ 118 bpm", color = Color(0xFFFF7A66), fontSize = 13.sp)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = {}, modifier = Modifier.size(38.dp)) { Text("−") }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("87.5", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
            Text("kg", fontSize = 11.sp, color = Color(0xFFC9D4C5))
        }
        Button(onClick = {}, modifier = Modifier.size(38.dp)) { Text("+") }
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = {}, modifier = Modifier.size(38.dp)) { Text("−") }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("6", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
            Text("reps", fontSize = 11.sp, color = Color(0xFFC9D4C5))
        }
        Button(onClick = {}, modifier = Modifier.size(38.dp)) { Text("+") }
    }
    Chip(onClick = {}, label = { Text("✓ Log set") },
        colors = ChipDefaults.primaryChipColors(), modifier = Modifier.fillMaxWidth(0.95f))
}

@Composable fun ShotWatchRest() = WatchFrame {
    Text("REST", color = Amber, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    Text("1:12", color = Amber, fontSize = 64.sp, fontWeight = FontWeight.ExtraBold)
    Text("Next: Barbell Bench Press set 3", fontSize = 13.sp, textAlign = TextAlign.Center)
    Text("♥ 118 bpm", color = Color(0xFFFF7A66), fontSize = 14.sp)
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth(0.98f)) {
        Chip(onClick = {}, label = { Text("-15s", fontSize = 13.sp) }, colors = ChipDefaults.secondaryChipColors(), modifier = Modifier.weight(1f))
        Chip(onClick = {}, label = { Text("+15s", fontSize = 13.sp) }, colors = ChipDefaults.secondaryChipColors(), modifier = Modifier.weight(1f))
        Chip(onClick = {}, label = { Text("Skip", fontSize = 13.sp) }, colors = ChipDefaults.primaryChipColors(), modifier = Modifier.weight(1f))
    }
}

@Composable fun ShotWatchInterval() = WatchFrame {
    Text("Tabata Classic", fontSize = 15.sp, fontWeight = FontWeight.Bold)
    Text("WORK", color = Volt, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
    Text("0:14", color = Volt, fontSize = 64.sp, fontWeight = FontWeight.ExtraBold)
    Text("Round 5/8", fontSize = 13.sp, color = Color(0xFFC9D4C5))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Chip(onClick = {}, label = { Text("Pause") }, colors = ChipDefaults.primaryChipColors())
        Chip(onClick = {}, label = { Text("Skip") })
    }
}

/** Composable rendering of the Tile content (proto Tile itself renders on-device). */
@Composable fun ShotWatchTile() = WatchFrame {
    Text("TEMPO TRAIN", color = Volt, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(6.dp))
    Text("Next: Push Day", fontSize = 22.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    Text("6-day streak", color = Color(0xFFC9D4C5), fontSize = 15.sp)
    Spacer(Modifier.height(8.dp))
    Text("▶ Start", color = Volt, fontSize = 16.sp, fontWeight = FontWeight.Bold)
}
