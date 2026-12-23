package com.singhsec.tempotrain.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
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
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Seeded screenshot content (fictional training data) rendered by Roborazzi
 * in CI. Built from the same signature components as the real screens so
 * the Play screenshots match the shipped design exactly.
 */
@Composable
private fun Frame(dark: Boolean = true, content: @Composable () -> Unit) {
    TempoTheme(dark = dark) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) { content() }
        }
    }
}

@Composable
private fun TodayContent() {
    TempoHeader("Wed 17 Dec")
    Column {
        MicroLabel("Next workout", MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(4.dp))
        Text("PUSH DAY", fontSize = 54.sp, lineHeight = 54.sp, fontWeight = FontWeight.Black,
            letterSpacing = (-1.5).sp)
        Spacer(Modifier.height(6.dp))
        Text("DAY 1 · BENCH, OVERHEAD PRESS, ARMS",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(16.dp))
        VoltButton("Start workout", Modifier.fillMaxWidth(), height = 76.dp,
            showPlay = true, onClick = {})
        Spacer(Modifier.height(10.dp))
        GhostButton("Intervals", Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.secondary, height = 60.dp, onClick = {})
        Spacer(Modifier.height(10.dp))
    }
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Readout("Streak", "6", "days", Modifier.weight(1f))
        Readout("This week", "4", "sessions", Modifier.weight(1f))
        Readout("Volume", "18.4k", "kg · 7 days", Modifier.weight(1f))
    }
    SectionTitle("Recent training")
    for ((name, meta, vol, accent) in listOf(
        listOf("LEG DAY", "TUE 16 DEC · 17 SETS · PHONE", "9,850", "v"),
        listOf("PULL DAY", "MON 15 DEC · 16 SETS · PHONE", "7,240", "v")
    )) {
        Slab(Modifier.fillMaxWidth(), accent = if (accent == "p") Pulse else Volt) {
            Row(Modifier.padding(start = 20.dp, end = 16.dp, top = 14.dp, bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(name, style = MaterialTheme.typography.titleMedium)
                    Text(meta, style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (vol.isNotEmpty()) Column(horizontalAlignment = Alignment.End) {
                    Text(vol, fontSize = 24.sp, fontWeight = FontWeight.Black)
                    MicroLabel("kg volume")
                }
            }
        }
    }
}

@Composable fun ShotToday() = Frame { TodayContent() }
@Composable fun ShotTodayLight() = Frame(dark = false) { TodayContent() }

@Composable
fun ShotOnboarding() = Frame {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        SlashStrip(Volt, count = 5, height = 14.dp)
        Spacer(Modifier.weight(1f))
        GhostButton("Skip", height = 48.dp, onClick = {})
    }
    Text("TEMPO TRAIN", fontSize = 44.sp, lineHeight = 46.sp, fontWeight = FontWeight.Black, letterSpacing = (-1).sp)
    Text("Strength + intervals. Watch-first.",
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant)
    BarbellArt(MaterialTheme.colorScheme.onSurfaceVariant,
        Modifier.fillMaxWidth().height(44.dp), plateColor = Volt)
    MicroLabel("Pick your path", MaterialTheme.colorScheme.primary)
    for ((goal, sel) in listOf("Build strength" to true, "Build muscle" to false,
                               "Conditioning" to false)) {
        Slab(Modifier.fillMaxWidth(), accent = if (sel) Volt else null,
            fill = if (sel) MaterialTheme.colorScheme.surfaceVariant
                   else MaterialTheme.colorScheme.surface) {
            Row(Modifier.padding(start = 22.dp, end = 18.dp, top = 13.dp, bottom = 13.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text(goal.uppercase(), style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f))
                if (sel) Text("●", color = Volt, fontSize = 18.sp)
            }
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        MicroLabel("Units")
        Spacer(Modifier.width(16.dp))
        ChipRow(listOf("kg", "lb"), "kg") {}
    }
    VoltButton("Start training", Modifier.fillMaxWidth(), showPlay = true, onClick = {})
    Text(DISCLAIMER, style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
fun ShotSession() = Frame {
    Row(verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f)) {
            MicroLabel("Now training", MaterialTheme.colorScheme.primary)
            Text("PUSH DAY", fontSize = 38.sp, lineHeight = 40.sp,
                fontWeight = FontWeight.Black, letterSpacing = (-1).sp)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text("24:10", fontSize = 30.sp, fontWeight = FontWeight.Black)
            MicroLabel("Elapsed")
        }
    }
    SetSegments(5, 16, Modifier.fillMaxWidth())
    MicroLabel("5 of 16 sets done")
    Slab(Modifier.fillMaxWidth(), accent = RestAmber,
        fill = MaterialTheme.colorScheme.surfaceVariant) {
        Column(Modifier.padding(vertical = 12.dp, horizontal = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            CountdownRing("1:12", "Rest", RestAmber, fraction = 0.48f, ringSize = 124.dp)
            Spacer(Modifier.height(8.dp))
            MicroLabel("Next · Barbell Bench Press")
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GhostButton("-15s", Modifier.weight(1f), height = 56.dp, onClick = {})
                GhostButton("+15s", Modifier.weight(1f), height = 56.dp, onClick = {})
                VoltButton("Skip", Modifier.weight(1f), color = RestAmber, height = 56.dp,
                    onClick = {})
            }
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(5.dp).height(44.dp).background(Volt))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("BARBELL BENCH PRESS", fontSize = 24.sp, lineHeight = 26.sp,
                fontWeight = FontWeight.Black, letterSpacing = (-0.5).sp)
            Text("EST. 1RM TODAY 107.5 KG (ESTIMATE)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        GhostButton("Warm-up", height = 48.dp, onClick = {})
    }
    for ((set, reps, rpe, done) in listOf(
        listOf("SET 1", "8", "RPE 8", "1"),
        listOf("SET 2", "8", "RPE 8", "1")
    )) {
        val isDone = done == "1"
        Slab(Modifier.fillMaxWidth(),
            fill = if (isDone) Volt.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface,
            accent = Volt) {
            Column(Modifier.padding(start = 18.dp, end = 14.dp, top = 12.dp, bottom = 14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(set, fontSize = 15.sp, fontWeight = FontWeight.Black,
                        letterSpacing = 1.sp, color = if (isDone) Volt
                        else MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.weight(1f))
                    Text(rpe, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = Volt,
                        modifier = Modifier.padding(horizontal = 12.dp))
                    Box(Modifier.size(56.dp).clip(SlabShape)
                        .background(if (isDone) Volt
                                    else MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Check, contentDescription = null,
                            tint = if (isDone) Ink
                                   else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(30.dp))
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Column(Modifier.weight(1.25f)) {
                        MicroLabel("kg")
                        Text("85", fontSize = 30.sp, lineHeight = 32.sp,
                            fontWeight = FontWeight.Black)
                    }
                    Column(Modifier.weight(1f)) {
                        MicroLabel("Reps")
                        Text(reps, fontSize = 30.sp, lineHeight = 32.sp,
                            fontWeight = FontWeight.Black)
                    }
                }
            }
        }
    }
}

@Composable
fun ShotRoutineDetail() = Frame {
    GhostButton("← Routines", height = 48.dp, onClick = {})
    Column {
        MicroLabel("Day 1 · Starter PPL", MaterialTheme.colorScheme.primary)
        Text("PUSH DAY", fontSize = 44.sp, lineHeight = 46.sp, fontWeight = FontWeight.Black,
            letterSpacing = (-1).sp)
    }
    VoltButton("Start workout", Modifier.fillMaxWidth(), height = 68.dp, showPlay = true,
        onClick = {})
    for ((index, name, meta, target) in listOf(
        listOf("01", "BARBELL BENCH PRESS", "4 SETS · 5–8 REPS · RPE 8 · REST 2:30",
            "87.5 kg × 5"),
        listOf("02", "OVERHEAD PRESS", "3 SETS · 6–10 REPS · RPE 8 · REST 2:00",
            "42.5 kg × 9")
    )) {
        Slab(Modifier.fillMaxWidth(), accent = if (index == "03") Pulse else Volt) {
            Column(Modifier.padding(start = 20.dp, end = 16.dp, top = 16.dp, bottom = 16.dp)) {
                Row {
                    Text(index, fontSize = 22.sp, fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.outline)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(name, style = MaterialTheme.typography.titleLarge)
                        Text(meta, style = MaterialTheme.typography.labelSmall,
                            color = if (index == "03") MaterialTheme.colorScheme.secondary
                                    else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (target.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Box(Modifier.fillMaxWidth().clip(SlabShape).background(Volt).padding(14.dp)) {
                        Column {
                            MicroLabel("Next target · suggestion", Ink)
                            Text(target, fontSize = 30.sp, fontWeight = FontWeight.Black,
                                color = Ink)
                            Text("You hit 8 reps on every set at RPE 8, so add 2.5 kg. " +
                                "Suggestion only — not medical or coaching advice.",
                                style = MaterialTheme.typography.bodySmall, color = Ink)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ShotIntervals() = Frame {
    TempoHeader("Free · offline", Pulse)
    Text("INTERVALS", style = MaterialTheme.typography.displayMedium, color = MaterialTheme.colorScheme.secondary)
    for ((mode, name, meta, total) in listOf(
        listOf("TABATA", "TABATA CLASSIC", "WORK 0:20 / REST 0:10 × 8", "4:05"),
        listOf("EMOM", "EMOM 10", "EVERY MINUTE × 10 · WORK 0:40", "10:05"),
        listOf("AMRAP", "AMRAP 12", "AS MANY ROUNDS AS POSSIBLE", "12:05"),
        listOf("CUSTOM", "HIIT 40/20", "WORK 0:40 / REST 0:20 × 10", "10:05"),
        listOf("CUSTOM", "SPRINT 30/30", "WORK 0:30 / REST 0:30 × 10", "9:35")
    )) {
        Slab(Modifier.fillMaxWidth(), accent = Pulse) {
            Row(Modifier.padding(start = 20.dp, end = 14.dp, top = 16.dp, bottom = 16.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    MicroLabel(mode, MaterialTheme.colorScheme.secondary)
                    Text(name, style = MaterialTheme.typography.titleLarge)
                    Text(meta, style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(total, fontSize = 26.sp, fontWeight = FontWeight.Black)
                    MicroLabel("Total")
                }
                Spacer(Modifier.width(12.dp))
                Box(Modifier.size(60.dp).clip(SlabShape).background(Pulse),
                    contentAlignment = Alignment.Center) {
                    Text("▶", color = Ink, fontSize = 24.sp, fontWeight = FontWeight.Black)
                }
            }
        }
    }
    GhostButton("+ Build custom interval", Modifier.fillMaxWidth(), color = Pulse,
        height = 60.dp, onClick = {})
}

@Composable
fun ShotIntervalPlayer() {
    TempoTheme(dark = true) {
        Column(Modifier.fillMaxSize().background(Pulse)
            .padding(horizontal = 20.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("TABATA CLASSIC", fontSize = 20.sp, fontWeight = FontWeight.Black,
                        color = Ink)
                    Text("ROUND 5 OF 8", style = MaterialTheme.typography.labelSmall,
                        color = Ink.copy(alpha = 0.75f))
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("2:11", fontSize = 24.sp, fontWeight = FontWeight.Black, color = Ink)
                    Text("OF 4:05", style = MaterialTheme.typography.labelSmall,
                        color = Ink.copy(alpha = 0.75f))
                }
            }
            Spacer(Modifier.height(14.dp))
            RoundPips(8, 5, Ink, trackColor = Ink.copy(alpha = 0.3f))
            Spacer(Modifier.weight(1f))
            MicroLabel("Work", Ink)
            Text("0:14", fontSize = 150.sp, lineHeight = 152.sp, fontWeight = FontWeight.Black,
                letterSpacing = (-4).sp, color = Ink)
            Spacer(Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                VoltButton("Pause", Modifier.weight(1.4f), color = Ink, contentColor = Pulse,
                    height = 72.dp, onClick = {})
                GhostButton("Skip", Modifier.weight(1f), color = Ink, height = 72.dp,
                    onClick = {})
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GhostButton("Reset", Modifier.weight(1f), color = Ink, height = 56.dp,
                    onClick = {})
                GhostButton("Close", Modifier.weight(1f), color = Ink, height = 56.dp,
                    onClick = {})
            }
        }
    }
}

@Composable
fun ShotProgress() = Frame {
    TempoHeader("Always yours")
    Text("PROGRESS", style = MaterialTheme.typography.displayMedium)
    Row(Modifier.fillMaxWidth()) {
        Readout("Streak", "6", "days", Modifier.weight(1f))
        Readout("Sessions", "84", "all time", Modifier.weight(1f))
        Readout("Work sets", "1,240", "logged", Modifier.weight(1f))
    }
    SectionTitle("Training calendar")
    Slab(Modifier.fillMaxWidth(), accent = Volt) {
        Column(Modifier.padding(start = 20.dp, end = 16.dp, top = 18.dp, bottom = 18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Readout("Training days", "36", "last 12 weeks", valueSize = 40)
                Spacer(Modifier.weight(1f))
                MicroLabel("Today ringed")
            }
            Spacer(Modifier.height(14.dp))
            Heatmap(setOf(0, 2, 4, 7, 9, 13, 15, 16, 19, 21, 24, 27, 28, 31, 33, 36, 38, 41,
                42, 45, 47, 50, 52, 54, 57, 59, 62, 64, 66, 69, 71, 74, 75, 78, 80, 83))
        }
    }
    SectionTitle("Weekly volume")
    Slab(Modifier.fillMaxWidth(), accent = Volt) {
        Column(Modifier.padding(start = 20.dp, end = 16.dp, top = 14.dp, bottom = 14.dp)) {
            BarChart(listOf(9200f, 10400f, 9800f, 12100f, 13200f, 11800f, 14900f, 16200f),
                listOf("8w", "7w", "6w", "5w", "4w", "3w", "2w", "Now"))
        }
    }
}

@Composable
fun ShotTools() = Frame {
    TempoHeader("Instruments")
    Text("TOOLS", style = MaterialTheme.typography.displayMedium)
    SectionTitle("Plate calculator")
    Slab(Modifier.fillMaxWidth(), accent = Volt) {
        Column(Modifier.padding(start = 20.dp, end = 16.dp, top = 18.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            BarbellArt(MaterialTheme.colorScheme.onSurfaceVariant,
                Modifier.fillMaxWidth().height(60.dp), plateColor = Volt)
            Row(Modifier.fillMaxWidth()) {
                Readout("Target", "140", "kg", Modifier.weight(1f))
                Readout("Bar", "20", "kg", Modifier.weight(1f))
            }
            MicroLabel("Per side", MaterialTheme.colorScheme.primary)
            Text("25 + 25 + 10 kg", fontSize = 28.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary)
            Text("Loaded total 140 kg", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    SectionTitle("Estimated 1RM")
    Slab(Modifier.fillMaxWidth(), accent = Volt) {
        Column(Modifier.padding(start = 20.dp, end = 16.dp, top = 18.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("85 KG × 8 REPS", style = MaterialTheme.typography.titleMedium)
            Row(Modifier.fillMaxWidth()) {
                Readout("Epley est.", "107.5", "kg", Modifier.weight(1f), valueSize = 44)
                Readout("Brzycki est.", "105.5", "kg", Modifier.weight(1f), valueSize = 44)
            }
            Text("Estimates from standard formulas — not a tested max.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            for ((pct, w) in listOf(90 to "97.5 kg", 80 to "85 kg", 70 to "75 kg")) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("$pct%", Modifier.width(52.dp), fontWeight = FontWeight.ExtraBold)
                    Box(Modifier.weight(1f).height(10.dp).clip(SlabShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)) {
                        Box(Modifier.fillMaxWidth(pct / 100f).height(10.dp)
                            .background(if (pct >= 85) Volt else Volt.copy(alpha = 0.45f)))
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(w, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun ShotPaywall() = Frame {
    Row(Modifier.fillMaxWidth()) { Spacer(Modifier.weight(1f)); GhostButton("Close ✕", height = 48.dp, onClick = {}) }
    SlashStrip(Volt, count = 5, height = 14.dp)
    Text("TRAIN SMARTER.", fontSize = 40.sp, lineHeight = 42.sp,
        fontWeight = FontWeight.Black, letterSpacing = (-1.5).sp)
    Text("Targets, charts, tools. Data stays on your devices either way.",
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyLarge)
    Slab(Modifier.fillMaxWidth(), accent = Volt) {
        Column(Modifier.padding(start = 20.dp, end = 16.dp, top = 18.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row {
                MicroLabel("Included", MaterialTheme.colorScheme.primary)
                Spacer(Modifier.weight(1f))
                MicroLabel("Free")
                Spacer(Modifier.width(28.dp))
                MicroLabel("Pro", MaterialTheme.colorScheme.primary)
            }
            for ((feature, free) in listOf(
                "Interval timers (Tabata / EMOM / AMRAP)" to true,
                "Set logging + rest timer" to true,
                "History + CSV/JSON export & import" to true,
                "Watch logging + rest haptics" to true,
                "4 routines" to true,
                "Unlimited routines + custom exercises" to false,
                "Progressive-overload targets" to false,
                "Volume / PR charts + PR board" to false,
                "Plate, 1RM + warm-up tools" to false,
            )) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(feature, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Text(if (free) "✓" else "—", Modifier.width(44.dp),
                        fontWeight = FontWeight.Black,
                        color = if (free) MaterialTheme.colorScheme.onSurface
                                else MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("✓", Modifier.width(36.dp), fontWeight = FontWeight.Black, color = Volt)
                }
            }
        }
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
        for ((step, label) in listOf("TODAY" to "Free trial starts",
            "DAY 5" to "Decide", "DAY 7" to "Billed unless cancelled")) {
            Column(Modifier.weight(1f)) {
                MicroLabel(step, Volt)
                Text(label, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    for ((title, price, sub, highlight) in listOf(
        listOf("ANNUAL", "$34.99/yr", "$2.92/mo billed yearly after trial.", "1"),
        listOf("MONTHLY", "$5.99/mo", "Billed monthly. Cancel anytime.", "0")
    )) {
        val hl = highlight == "1"
        Slab(Modifier.fillMaxWidth(), accent = if (hl) Volt else null,
            fill = if (hl) MaterialTheme.colorScheme.surfaceVariant
                   else MaterialTheme.colorScheme.surface) {
            Row(Modifier.padding(start = 20.dp, end = 16.dp, top = 18.dp, bottom = 18.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(title, style = MaterialTheme.typography.titleLarge)
                        if (hl) {
                            Spacer(Modifier.width(10.dp))
                            Box(Modifier.clip(SlabShape).background(Volt)
                                .padding(horizontal = 8.dp, vertical = 3.dp)) {
                                Text("BEST VALUE", fontSize = 10.sp,
                                    fontWeight = FontWeight.Black, letterSpacing = 1.sp,
                                    color = Ink)
                            }
                        }
                    }
                    Text(sub, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(price, fontSize = 28.sp, fontWeight = FontWeight.Black,
                    color = if (hl) Volt else MaterialTheme.colorScheme.onSurface)
            }
        }
    }
    VoltButton("Start 7-day free trial", Modifier.fillMaxWidth(), height = 64.dp, onClick = {})
    GhostButton("Restore purchases", Modifier.fillMaxWidth(), height = 52.dp, onClick = {})
    Text("No weekly plans, no hard paywall, no ads. History and export are never locked.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
fun ShotDataTrust() = Frame {
    TempoHeader("Data · about")
    Text("MORE", style = MaterialTheme.typography.displayMedium)
    SectionTitle("Your data")
    Slab(Modifier.fillMaxWidth(), accent = Volt) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Always free. No server, no account — files go where you choose.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GhostButton("Export CSV", Modifier.weight(1f), height = 56.dp, onClick = {})
                GhostButton("Export JSON", Modifier.weight(1f), height = 56.dp, onClick = {})
            }
            VoltButton("Import JSON backup", Modifier.fillMaxWidth(), height = 56.dp,
                onClick = {})
        }
    }
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Readout("Account", "NONE", "ever", Modifier.weight(1f), valueSize = 28)
        Readout("Server", "NONE", "on-device", Modifier.weight(1f), valueSize = 28)
        Readout("Internet", "NONE", "no permission", Modifier.weight(1f), valueSize = 28)
    }
    SectionTitle("About")
    Slab(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("TEMPOTRAIN 1.0.0", style = MaterialTheme.typography.titleMedium)
            Text("General fitness tracking only — not medical advice. " +
                "Estimated 1RM and overload suggestions are estimates, not prescriptions.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            GhostButton("Privacy policy", Modifier.fillMaxWidth(), height = 52.dp, onClick = {})
            GhostButton("Email support@singhsec.com", Modifier.fillMaxWidth(), height = 52.dp,
                onClick = {})
        }
    }
}

/** Watch set-logging shown large on a phone canvas (Play phone slot 06). */
@Composable
fun ShotWatchOnPhone() = Frame {
    TempoHeader("On your wrist")
    Text("LOG FROM\nTHE WATCH", fontSize = 44.sp, lineHeight = 46.sp,
        fontWeight = FontWeight.Black, letterSpacing = (-1).sp)
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Column(
            Modifier.size(300.dp).clip(CircleShape)
                .background(MaterialTheme.colorScheme.surface)
                .border(6.dp, MaterialTheme.colorScheme.surfaceVariant, CircleShape)
                .padding(34.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            MicroLabel("Bench press · set 3", Volt)
            Spacer(Modifier.height(6.dp))
            Text("85 kg × 8", fontSize = 40.sp, fontWeight = FontWeight.Black)
            Spacer(Modifier.height(4.dp))
            Text("REST 1:12", fontSize = 20.sp, fontWeight = FontWeight.Black,
                color = RestAmber)
            Spacer(Modifier.height(14.dp))
            Box(Modifier.size(64.dp).clip(CircleShape).background(Volt),
                contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Check, contentDescription = null, tint = Ink,
                    modifier = Modifier.size(36.dp))
            }
        }
    }
    Row(Modifier.fillMaxWidth()) {
        Readout("Tile", "1 TAP", "start", Modifier.weight(1f), valueSize = 28)
        Readout("Rest", "BUZZ", "on your wrist", Modifier.weight(1f), valueSize = 28)
        Readout("Sync", "AUTO", "phone + watch", Modifier.weight(1f), valueSize = 28)
    }
}

/** PR celebration + streak (Play phone slot 08, replaces paywall). */
@Composable
fun ShotPrStreak() = Frame {
    TempoHeader("PR board")
    Slab(Modifier.fillMaxWidth(), accent = Volt,
        fill = MaterialTheme.colorScheme.surfaceVariant) {
        Column(Modifier.padding(20.dp)) {
            MicroLabel("New PR · Deadlift", Volt)
            Text("180 kg", fontSize = 64.sp, lineHeight = 66.sp,
                fontWeight = FontWeight.Black, color = Volt)
            Text("EST. 1RM 198 KG (ESTIMATE)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    Row(Modifier.fillMaxWidth()) {
        Readout("Streak", "6", "days", Modifier.weight(1f), valueSize = 44)
        Readout("This week", "4", "sessions", Modifier.weight(1f), valueSize = 44)
        Readout("PRs", "12", "all time", Modifier.weight(1f), valueSize = 44)
    }
    SectionTitle("Top lifts")
    for ((rank, name, heavy, e1rm) in listOf(
        listOf("01", "DEADLIFT", "180 kg", "198"),
        listOf("02", "BACK SQUAT", "150 kg", "165"),
        listOf("03", "BENCH PRESS", "100 kg", "112")
    )) {
        val top = rank == "01"
        Slab(Modifier.fillMaxWidth(), accent = if (top) Volt else null) {
            Row(Modifier.padding(start = 20.dp, end = 16.dp, top = 14.dp, bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text(rank, fontSize = 24.sp, fontWeight = FontWeight.Black,
                    color = if (top) Volt else MaterialTheme.colorScheme.outline)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(name, style = MaterialTheme.typography.titleMedium)
                    MicroLabel("Heaviest $heavy")
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(e1rm, fontSize = 32.sp, fontWeight = FontWeight.Black,
                        color = if (top) Volt else MaterialTheme.colorScheme.onSurface)
                    MicroLabel("Est. 1RM kg")
                }
            }
        }
    }
}

/** Large-text (1.3x) pass capture. */
@Composable
fun ShotTodayLargeText() {
    val density = LocalDensity.current
    CompositionLocalProvider(
        LocalDensity provides Density(density.density, fontScale = 1.3f)
    ) { ShotToday() }
}
