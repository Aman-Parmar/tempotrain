package com.singhsec.tempotrain.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Seeded screenshot content (fictional training data) rendered by Roborazzi in CI.
 * Mirrors the real screens using the same theme/components; no real user data.
 */
@Composable
private fun Frame(content: @Composable () -> Unit) {
    TempoTheme(dark = true) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) { content() }
        }
    }
}

@Composable
fun ShotToday() = Frame {
    Text("TempoTrain", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.ExtraBold)
    Text("Watch-first strength + intervals. No account, no ads, all on-device.",
        color = MaterialTheme.colorScheme.onSurfaceVariant)
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.padding(18.dp)) {
            Text("NEXT WORKOUT", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            Text("Push Day", style = MaterialTheme.typography.headlineMedium)
            Text("Day 1 · Bench, overhead press, arms", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = {}) { Text("▶ Start workout") }
                OutlinedButton(onClick = {}) { Text("Intervals") }
            }
            Text("Tip: start it on your watch instead — sets, rest haptics and intervals run on your wrist.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 10.dp))
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        StatCard("Streak", "6 days", "keep it alive", Modifier.weight(1f))
        StatCard("This week", "4", "sessions", Modifier.weight(1f))
        StatCard("Volume", "18,420 kg", "last 7 days", Modifier.weight(1f))
    }
    SectionTitle("Recent training")
    for ((name, meta) in listOf(
        "Leg Day" to "Wed 17 Dec · 17 sets · 9,850 kg volume",
        "Pull Day" to "Mon 15 Dec · 16 sets · 7,240 kg volume",
        "Tabata Classic" to "Sun 14 Dec · interval · watch"
    )) {
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp)) {
                Text(name, style = MaterialTheme.typography.titleMedium)
                Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun ShotSession() = Frame {
    Text("Push Day", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
    Text("24:10 elapsed · 5/16 sets done", color = MaterialTheme.colorScheme.onSurfaceVariant)
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            BigCountdown("1:12", "Rest", MaterialTheme.colorScheme.secondary)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = {}) { Text("-15s") }
                OutlinedButton(onClick = {}) { Text("+15s") }
                Button(onClick = {}) { Text("Skip rest") }
            }
        }
    }
    Text("Barbell Bench Press", style = MaterialTheme.typography.titleLarge)
    Text("Est. 1RM today: 107.5 kg (estimate)", style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant)
    for ((set, weight, reps, rpe, done) in listOf(
        listOf("Set 1", "85", "8", "RPE 8", "1"),
        listOf("Set 2", "85", "8", "RPE 8", "1"),
        listOf("Set 3", "85", "7", "RPE 9", "0")
    )) {
        Card(Modifier.fillMaxWidth()) {
            Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = done == "1", onCheckedChange = {})
                Text(set, Modifier.width(56.dp), style = MaterialTheme.typography.labelLarge)
                Text("$weight kg", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                Text("$reps reps", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                Text(rpe, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedButton(onClick = {}, modifier = Modifier.weight(1f)) { Text("+ Exercise") }
        Button(onClick = {}, modifier = Modifier.weight(1f)) { Text("✓ Finish workout") }
    }
}

@Composable
fun ShotRoutineDetail() = Frame {
    Text("← Routines", color = MaterialTheme.colorScheme.primary)
    Text("Push Day", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.ExtraBold)
    Text("Day 1 · Starter PPL", color = MaterialTheme.colorScheme.onSurfaceVariant)
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(onClick = {}) { Text("▶ Start workout") }
        OutlinedButton(onClick = {}) { Text("+ Exercise") }
    }
    for ((name, meta, target) in listOf(
        Triple("Barbell Bench Press", "4 sets · 5–8 reps · RPE 8 · rest 2:30",
            "Next target (suggestion): 87.5 kg × 5 — you hit 8 reps on every set at RPE 8, so add 2.5 kg."),
        Triple("Overhead Press", "3 sets · 6–10 reps · RPE 8 · rest 2:00",
            "Next target (suggestion): 42.5 kg × 9 — same weight, one more rep than last time."),
        Triple("Lateral Raise", "3 sets · 12–20 reps · superset A · rest 1:00", "")
    )) {
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text(name, style = MaterialTheme.typography.titleMedium)
                Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (target.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                        Text(target, Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
fun ShotIntervals() = Frame {
    Text("Intervals", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.ExtraBold)
    Text("Tabata, EMOM, AMRAP and custom timers — free, offline, and on your watch too.",
        color = MaterialTheme.colorScheme.onSurfaceVariant)
    for ((name, meta) in listOf(
        "Tabata Classic" to "Work 0:20 · rest 0:10 · 8 rounds · total 4:05",
        "EMOM 10" to "Every minute × 10 · work target 0:40",
        "AMRAP 12" to "As many rounds as possible in 12:00",
        "HIIT 40/20" to "Work 0:40 · rest 0:20 · 10 rounds · total 10:05",
        "Sprint 30/30" to "Work 0:30 · rest 0:30 · 10 rounds · total 9:35"
    )) {
        Card(Modifier.fillMaxWidth()) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(name, style = MaterialTheme.typography.titleMedium)
                    Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Button(onClick = {}) { Text("▶ Start") }
            }
        }
    }
    OutlinedButton(onClick = {}, modifier = Modifier.fillMaxWidth()) { Text("+ Build custom interval") }
}

@Composable
fun ShotIntervalPlayer() = Frame {
    Spacer(Modifier.height(30.dp))
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Tabata Classic", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
        Text("Round 5 of 8", color = MaterialTheme.colorScheme.onSurfaceVariant)
        BigCountdown("0:14", "Work", MaterialTheme.colorScheme.primary)
        Text("Elapsed 2:11 · Total 4:05", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = {}, modifier = Modifier.weight(1f)) { Text("Pause") }
            OutlinedButton(onClick = {}, modifier = Modifier.weight(1f)) { Text("Skip") }
        }
        Text("Audio + haptic cues at every change. Runs the same on your watch.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun ShotProgress() = Frame {
    Text("Progress", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.ExtraBold)
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        StatCard("Streak", "6d", "current", Modifier.weight(1f))
        StatCard("Sessions", "84", "all time", Modifier.weight(1f))
        StatCard("Sets", "1,240", "work sets", Modifier.weight(1f))
    }
    SectionTitle("Training calendar")
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Heatmap(setOf(2, 4, 6, 9, 11, 13, 16, 18, 20, 23, 25, 27, 30, 32, 34, 37, 39, 41,
                44, 46, 48, 51, 53, 55, 58, 60, 62, 65, 67, 69, 72, 74, 76, 79, 81, 83))
            Spacer(Modifier.height(8.dp))
            Text("Last 12 weeks · 36 training days", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    SectionTitle("Weekly volume (kg)")
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            BarChart(listOf(9200f, 10400f, 9800f, 12100f, 13200f, 11800f, 14900f, 16200f),
                listOf("8w", "7w", "6w", "5w", "4w", "3w", "2w", "Now"))
        }
    }
    SectionTitle("PR board")
    for ((name, meta) in listOf(
        "Deadlift" to "Heaviest 180 kg · Est. 1RM 198 kg",
        "Barbell Back Squat" to "Heaviest 140 kg · Est. 1RM 154 kg",
        "Barbell Bench Press" to "Heaviest 100 kg · Est. 1RM 110 kg"
    )) {
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp)) {
                Text(name, style = MaterialTheme.typography.titleMedium)
                Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
fun ShotTools() = Frame {
    Text("Tools", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.ExtraBold)
    SectionTitle("Plate calculator")
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Target 140 kg · Bar 20 kg", style = MaterialTheme.typography.titleMedium)
            Text("Per side: 25 kg + 25 kg + 10 kg", style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary)
            Text("Loaded total 140 kg", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    SectionTitle("Estimated 1RM")
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("85 kg × 8 reps", style = MaterialTheme.typography.titleMedium)
            Text("Epley estimate: 107.5 kg · Brzycki estimate: 105.5 kg",
                style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            Text("Estimates from standard formulas — not a tested max.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            for ((pct, w) in listOf("90%" to "97.5 kg", "80%" to "85 kg", "70%" to "75 kg", "60%" to "65 kg")) {
                Row(Modifier.fillMaxWidth()) { Text(pct, Modifier.weight(1f)); Text(w) }
            }
        }
    }
    SectionTitle("Warm-up ramp")
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("For a 140 kg work set:", style = MaterialTheme.typography.titleMedium)
            for ((label, w) in listOf("Bar" to "20 kg × 10", "40%" to "55 kg × 8", "60%" to "85 kg × 5",
                "75%" to "105 kg × 3", "90%" to "125 kg × 1")) {
                Row(Modifier.fillMaxWidth()) { Text(label, Modifier.weight(1f)); Text(w) }
            }
        }
    }
}

@Composable
fun ShotPaywall() = Frame {
    Text("TempoTrain Pro", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.ExtraBold)
    Text("The watch runs the workout. Pro makes it smarter — and your data stays on your devices either way.",
        color = MaterialTheme.colorScheme.onSurfaceVariant)
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Free forever", style = MaterialTheme.typography.titleMedium)
            Text("• Interval timer core (Tabata / EMOM / AMRAP / custom)\n" +
                "• 3 routines, full set logging, rest timer\n" +
                "• Full history + CSV/JSON export & import\n" +
                "• Watch: start routines/intervals, log sets, rest haptics")
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Pro adds", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.width(8.dp)); ProBadge()
            }
            Text("• Unlimited routines + custom exercises\n" +
                "• Progressive-overload targets (phone + watch)\n" +
                "• Volume/PR charts and PR board\n" +
                "• Plate, estimated-1RM and warm-up tools\n" +
                "• Program templates (5×5, Upper/Lower, Full Body, HIIT)")
        }
    }
    for ((title, price, sub) in listOf(
        Triple("Annual — best value", "$34.99/yr", "7-day free trial, then billed yearly."),
        Triple("Monthly", "$5.99/mo", "Billed monthly. Cancel anytime."),
        Triple("Lifetime", "$69.99 once", "One payment, Pro forever.")
    )) {
        Card(Modifier.fillMaxWidth()) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(price, style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.ExtraBold)
            }
        }
    }
    OutlinedButton(onClick = {}, modifier = Modifier.fillMaxWidth()) { Text("Restore purchases") }
    Text("No weekly plans, no hard paywall, no ads. History and export are never locked.",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
