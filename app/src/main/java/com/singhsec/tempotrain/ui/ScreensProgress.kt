package com.singhsec.tempotrain.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.singhsec.tempotrain.domain.OneRepMax
import com.singhsec.tempotrain.domain.Units
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun ProgressScreen(vm: AppViewModel, onPaywall: () -> Unit) {
    val settings by vm.settings.collectAsState()
    val sessions by vm.sessions.collectAsState()
    val setLogs by vm.setLogs.collectAsState()
    val isPro by vm.isPro.collectAsState()
    val unit = unitOf(settings.unit)
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)

    // Weekly volume, last 8 weeks (oldest first)
    val weekly = (7 downTo 0).map { weeksAgo ->
        val start = today.minusDays((weeksAgo * 7 + 6).toLong()).atStartOfDay(zone).toInstant().toEpochMilli()
        val end = today.minusDays((weeksAgo * 7).toLong()).plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        setLogs.filter { !it.warmup && it.completedAt in start until end }
            .sumOf { it.weightKg * it.reps }.toFloat()
    }
    // Heatmap last 84 days
    val trainingDays = sessions.map {
        java.time.Instant.ofEpochMilli(it.startedAt).atZone(zone).toLocalDate().toEpochDay()
    }.toSet()
    val heat = (0 until 84).filter { idx ->
        val day = today.toEpochDay() - (83 - idx)
        day in trainingDays
    }.toSet()
    // PRs: best e1RM + heaviest set per exercise
    val work = setLogs.filter { !it.warmup && it.weightKg > 0 }
    val prs = work.groupBy { it.exerciseName }.map { (name, logs) ->
        Triple(name, logs.maxOf { it.weightKg }, logs.maxOf { OneRepMax.epley(it.weightKg, it.reps) })
    }.sortedByDescending { it.third }
    var selectedExercise by remember { mutableStateOf<String?>(null) }
    val chartExercise = selectedExercise ?: prs.firstOrNull()?.first
    val progression = if (chartExercise == null) emptyList() else
        work.filter { it.exerciseName == chartExercise }
            .groupBy { it.sessionId }
            .values.map { logs -> logs.maxOf { OneRepMax.epley(it.weightKg, it.reps) }.toFloat() }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Spacer(Modifier.height(8.dp))
            Text("Progress", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.ExtraBold)
            Text("Your history is always yours — free to view and export, Pro or not.",
                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard("Streak", "${settings.streak}d", "current", Modifier.weight(1f))
                StatCard("Sessions", "${sessions.size}", "all time", Modifier.weight(1f))
                StatCard("Sets", "${work.size}", "work sets", Modifier.weight(1f))
            }
        }
        item { SectionTitle("Training calendar") }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Heatmap(heat)
                    Spacer(Modifier.height(8.dp))
                    Text("Last 12 weeks · ${heat.size} training days",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (!isPro) {
            item {
                LockCard("Charts & PRs",
                    "Pro adds weekly volume charts, per-exercise estimated-1RM progression and your full PR board.",
                    onPaywall)
            }
        } else {
            item { SectionTitle("Weekly volume (${unit.label})") }
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        BarChart(weekly.map { Units.display(it.toDouble(), unit).toFloat() },
                            listOf("8w", "7w", "6w", "5w", "4w", "3w", "2w", "Now"))
                    }
                }
            }
            if (prs.isNotEmpty()) {
                item { SectionTitle("Estimated 1RM progression") }
                item {
                    Column {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(prs.take(6)) { p ->
                                FilterChip(selected = chartExercise == p.first,
                                    onClick = { selectedExercise = p.first }, label = { Text(p.first) })
                            }
                        }
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp)) {
                                Text(chartExercise ?: "", style = MaterialTheme.typography.titleMedium)
                                if (progression.size >= 2) LineChart(progression)
                                else Text("Log this exercise in 2+ sessions to see the trend.",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("Estimated 1RM (Epley formula) — an estimate, not a tested max.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                item { SectionTitle("PR board") }
                items(prs) { (name, heaviest, e1rm) ->
                    Card(Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Heaviest ${Units.format(heaviest, unit)}", style = MaterialTheme.typography.bodyMedium)
                                Text("Est. 1RM ${Units.format(e1rm, unit)}", style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }
        item { SectionTitle("History") }
        if (sessions.isEmpty()) item {
            EmptyState("No history yet", "Finished workouts and interval sessions will appear here.")
        }
        items(sessions) { s ->
            val sets = setLogs.filter { it.sessionId == s.id }
            var confirmDelete by remember(s.id) { mutableStateOf(false) }
            if (confirmDelete) {
                androidx.compose.material3.AlertDialog(
                    onDismissRequest = { confirmDelete = false },
                    title = { Text("Delete this session?") },
                    text = { Text("${s.name} and its ${sets.size} logged sets will be deleted. This cannot be undone.") },
                    confirmButton = {
                        androidx.compose.material3.TextButton(onClick = {
                            vm.deleteSession(s.id); confirmDelete = false
                        }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                    },
                    dismissButton = {
                        androidx.compose.material3.TextButton(onClick = { confirmDelete = false }) { Text("Cancel") }
                    })
            }
            val vol = sets.filter { !it.warmup }.sumOf { it.weightKg * it.reps }
            Card(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(s.name, style = MaterialTheme.typography.titleMedium)
                        Text(java.time.Instant.ofEpochMilli(s.startedAt).atZone(zone).toLocalDate()
                            .format(DateTimeFormatter.ofPattern("EEE d MMM yyyy")) +
                            " · ${sets.size} sets" + if (vol > 0) " · ${Units.format(vol, unit)}" else "" +
                            " · ${s.source}",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        val summary = sets.filter { !it.warmup }.groupBy { it.exerciseName }
                            .entries.joinToString("  ·  ") { (ex, ls) ->
                                "$ex ${ls.maxOf { it.weightKg }.let { Units.format(it, unit) }}×${ls.maxOf { it.reps }}"
                            }
                        if (summary.isNotBlank()) Text(summary, style = MaterialTheme.typography.bodySmall)
                    }
                    IconButton(onClick = { confirmDelete = true }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete ${s.name} session")
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
fun LibraryScreen(
    vm: AppViewModel,
    onPick: ((com.singhsec.tempotrain.data.Exercise) -> Unit)?,
    onPaywall: () -> Unit
) {
    val exercises by vm.exercises.collectAsState()
    val isPro by vm.isPro.collectAsState()
    var query by remember { mutableStateOf("") }
    var muscle by remember { mutableStateOf("All") }
    var showAdd by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var newMuscle by remember { mutableStateOf("Chest") }
    var newEquipment by remember { mutableStateOf("Dumbbell") }
    val muscles = listOf("All") + exercises.map { it.muscle }.distinct().sorted()
    val filtered = exercises.filter {
        (muscle == "All" || it.muscle == muscle) &&
            (query.isBlank() || it.name.contains(query, ignoreCase = true))
    }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Exercise library", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
                    Text("${exercises.size} exercises · ${exercises.count { it.custom }} custom" +
                        if (isPro) "" else " (free: ${AppViewModel.FREE_CUSTOM_EXERCISES} custom)",
                        color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
                androidx.compose.material3.Button(onClick = {
                    if (vm.canCreateCustomExercise()) showAdd = true else onPaywall()
                }) { Text("Custom") }
            }
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(query, { query = it }, label = { Text("Search exercises") },
                singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()) {
                items(muscles) { m ->
                    FilterChip(selected = muscle == m, onClick = { muscle = m }, label = { Text(m) })
                }
            }
        }
        items(filtered) { e ->
            Card(onClick = { onPick?.invoke(e) }, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(e.name, style = MaterialTheme.typography.titleMedium)
                        Text("${e.muscle} · ${e.equipment}" + if (e.custom) " · custom" else "",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (e.custom) IconButton(onClick = { vm.deleteCustomExercise(e.id) }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete ${e.name}")
                    }
                    if (onPick != null) Text("Add", color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
    if (showAdd) {
        androidx.compose.material3.AlertDialog(onDismissRequest = { showAdd = false },
            title = { Text("Custom exercise") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(newName, { newName = it }, label = { Text("Name") }, singleLine = true)
                    OutlinedTextField(newMuscle, { newMuscle = it }, label = { Text("Muscle group") }, singleLine = true)
                    OutlinedTextField(newEquipment, { newEquipment = it }, label = { Text("Equipment") }, singleLine = true)
                }
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    if (newName.isNotBlank()) vm.addCustomExercise(newName, newMuscle, newEquipment)
                    newName = ""; showAdd = false
                }) { Text("Add") }
            },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { showAdd = false }) { Text("Cancel") } })
    }
}
