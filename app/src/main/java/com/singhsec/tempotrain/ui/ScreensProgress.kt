package com.singhsec.tempotrain.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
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

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            TempoHeader("History is always yours")
            Spacer(Modifier.height(8.dp))
            Text("PROGRESS", style = MaterialTheme.typography.displayMedium)
            Text("Free to view and export, Pro or not. No account, no server.",
                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        }
        item {
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                Readout("Streak", "${settings.streak}", "days", Modifier.weight(1f))
                Readout("Sessions", "${sessions.size}", "all time", Modifier.weight(1f))
                Readout("Work sets", "${work.size}", "logged", Modifier.weight(1f))
            }
        }
        item { SectionTitle("Training calendar") }
        item {
            Slab(Modifier.fillMaxWidth(), accent = Volt) {
                Column(Modifier.padding(start = 20.dp, end = 16.dp, top = 18.dp, bottom = 18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Readout("Training days", "${heat.size}", "last 12 weeks", valueSize = 40)
                        Spacer(Modifier.weight(1f))
                        MicroLabel("Today ringed")
                    }
                    Spacer(Modifier.height(14.dp))
                    Heatmap(heat)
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
                Slab(Modifier.fillMaxWidth(), accent = Volt) {
                    Column(Modifier.padding(start = 20.dp, end = 16.dp, top = 18.dp, bottom = 18.dp)) {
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
                        Slab(Modifier.fillMaxWidth(), accent = Volt) {
                            Column(Modifier.padding(start = 20.dp, end = 16.dp, top = 18.dp, bottom = 18.dp)) {
                                Text((chartExercise ?: "").uppercase(),
                                    style = MaterialTheme.typography.titleLarge)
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
                items(prs.withIndex().toList()) { (rank, pr) ->
                    val (name, heaviest, e1rm) = pr
                    Slab(Modifier.fillMaxWidth(),
                        accent = if (rank == 0) Volt else null,
                        fill = if (rank == 0) MaterialTheme.colorScheme.surfaceVariant
                               else MaterialTheme.colorScheme.surface) {
                        Row(Modifier.padding(start = 20.dp, end = 16.dp, top = 14.dp, bottom = 14.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Text(String.format("%02d", rank + 1), fontSize = 24.sp,
                                fontWeight = FontWeight.Black, fontFeatureSettings = "tnum",
                                color = if (rank == 0) Volt else MaterialTheme.colorScheme.outline)
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(name.uppercase(), style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                                MicroLabel("Heaviest ${Units.format(heaviest, unit)}")
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(Units.format(e1rm, unit).substringBefore(" "),
                                    fontSize = 32.sp, fontWeight = FontWeight.Black,
                                    fontFeatureSettings = "tnum",
                                    color = if (rank == 0) Volt
                                            else MaterialTheme.colorScheme.onSurface)
                                MicroLabel("Est. 1RM ${unit.label}")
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
            Slab(Modifier.fillMaxWidth(),
                accent = if (s.source == "interval") Pulse else Volt) {
                Row(Modifier.padding(start = 20.dp, end = 8.dp, top = 14.dp, bottom = 14.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(s.name.uppercase(), style = MaterialTheme.typography.titleMedium,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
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

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            TempoHeader("${exercises.size} exercises")
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("LIBRARY", style = MaterialTheme.typography.displaySmall)
                    Text("${exercises.size} exercises · ${exercises.count { it.custom }} custom" +
                        if (isPro) "" else " (free: ${AppViewModel.FREE_CUSTOM_EXERCISES} custom)",
                        color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
                VoltButton("+ Custom", height = 54.dp, onClick = {
                    if (vm.canCreateCustomExercise()) showAdd = true else onPaywall()
                })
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
            Slab(Modifier.fillMaxWidth(), accent = if (e.custom) Pulse else null,
                onClick = if (onPick != null) ({ onPick.invoke(e) }) else null) {
                Row(Modifier.padding(start = 18.dp, end = 12.dp, top = 13.dp, bottom = 13.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(e.name.uppercase(), style = MaterialTheme.typography.titleMedium,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        MicroLabel("${e.muscle} · ${e.equipment}" + if (e.custom) " · custom" else "")
                    }
                    if (e.custom) IconButton(onClick = { vm.deleteCustomExercise(e.id) }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete ${e.name}")
                    }
                    if (onPick != null) Box(Modifier.size(48.dp).clip(SlabShape).background(Volt)
                        .semantics { contentDescription = "Add ${e.name}" },
                        contentAlignment = Alignment.Center) {
                        Text("+", color = Ink, fontSize = 26.sp, fontWeight = FontWeight.Black)
                    }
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
