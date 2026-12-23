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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.singhsec.tempotrain.data.Routine
import com.singhsec.tempotrain.domain.OneRepMax
import com.singhsec.tempotrain.domain.Units
import com.singhsec.tempotrain.domain.Warmup
import com.singhsec.tempotrain.domain.WeightUnit
import com.singhsec.tempotrain.domain.formatClock
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

fun unitOf(s: String) = if (s == "lb") WeightUnit.LB else WeightUnit.KG
fun weightStepKg(unit: WeightUnit) = if (unit == WeightUnit.KG) 2.5 else Units.lbToKg(5.0)

@Composable
fun TodayScreen(vm: AppViewModel, onStartRoutine: (Routine) -> Unit, onIntervals: () -> Unit,
                onPaywall: () -> Unit, onResume: () -> Unit = {}) {
    val settings by vm.settings.collectAsState()
    val routines by vm.routines.collectAsState()
    val sessions by vm.sessions.collectAsState()
    val setLogs by vm.setLogs.collectAsState()
    val isPro by vm.isPro.collectAsState()
    val active by vm.active.collectAsState()
    val unit = unitOf(settings.unit)
    val next = routines.firstOrNull { it.name == settings.nextWorkoutName } ?: routines.firstOrNull()
    val weekAgo = System.currentTimeMillis() - 7L * 24 * 3600 * 1000
    val weekSessions = sessions.count { it.startedAt >= weekAgo }
    val weekVolume = setLogs.filter { it.completedAt >= weekAgo && !it.warmup }.sumOf { it.weightKg * it.reps }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Spacer(Modifier.height(8.dp))
            Text("TempoTrain", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.ExtraBold)
            Text("Watch-first strength + intervals. No account, no ads, all on-device.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (active != null) item {
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(18.dp)) {
                    Text("WORKOUT IN PROGRESS", style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary)
                    Text(active!!.name, style = MaterialTheme.typography.headlineMedium)
                    Text("${active!!.sets.count { it.done }}/${active!!.sets.size} sets done — " +
                        "your logged sets are saved on this phone.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(10.dp))
                    Button(onClick = onResume) { Text("Resume workout") }
                }
            }
        }
        item {
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(18.dp)) {
                    Text("NEXT WORKOUT", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    Text(next?.name ?: "Create your first routine", style = MaterialTheme.typography.headlineMedium)
                    if (next != null) Text(next.dayLabel.ifBlank { "Ready when you are" },
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = { next?.let(onStartRoutine) }, enabled = next != null) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp)); Text("Start workout")
                        }
                        OutlinedButton(onClick = onIntervals) { Text("Intervals") }
                    }
                    Text("Tip: start it on your watch instead — sets, rest haptics and intervals run on your wrist.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 10.dp))
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard("Streak", "${settings.streak} day${if (settings.streak == 1) "" else "s"}", "keep it alive", Modifier.weight(1f))
                StatCard("This week", "$weekSessions", "sessions", Modifier.weight(1f))
                StatCard("Volume", if (weekVolume >= 10000) String.format(java.util.Locale.US, "%.1fk %s", Units.display(weekVolume, unit) / 1000, unit.label) else Units.format(weekVolume, unit), "last 7 days", Modifier.weight(1f))
            }
        }
        if (!isPro) item {
            LockCard("Progressive-overload targets",
                "Pro turns your last session into a clear next weight/rep target on phone and watch, with the rule shown — never a black box.",
                onPaywall)
        }
        item { SectionTitle("Recent training") }
        if (sessions.isEmpty()) item {
            EmptyState("No workouts yet", "Start your next workout above, or run an interval session. Everything you log stays on this device.")
        }
        items(sessions.take(8)) { s ->
            val sets = setLogs.filter { it.sessionId == s.id && !it.warmup }
            val vol = sets.sumOf { it.weightKg * it.reps }
            Card(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(s.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            java.time.Instant.ofEpochMilli(s.startedAt).atZone(ZoneId.systemDefault()).toLocalDate()
                                .format(DateTimeFormatter.ofPattern("EEE d MMM")) +
                                " · ${sets.size} sets" + if (vol > 0) " · ${Units.format(vol, unit)} volume" else "",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(s.source.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary)
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
fun TrainScreen(
    vm: AppViewModel, onOpenRoutine: (Routine) -> Unit, onStartRoutine: (Routine) -> Unit,
    onPaywall: () -> Unit
) {
    val routines by vm.routines.collectAsState()
    val routineExercises by vm.routineExercises.collectAsState()
    val isPro by vm.isPro.collectAsState()
    var showCreate by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Routines", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.ExtraBold)
                    Text(if (isPro) "Unlimited routines with Pro" else "${routines.size} of ${AppViewModel.FREE_ROUTINES} free routines",
                        color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                }
                Button(onClick = {
                    if (vm.canCreateRoutine()) showCreate = true else onPaywall()
                }) { Icon(Icons.Filled.Add, contentDescription = null); Text("New") }
            }
        }
        items(routines) { r ->
            val items = routineExercises.filter { it.routineId == r.id }
            Card(onClick = { onOpenRoutine(r) }, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(r.name, style = MaterialTheme.typography.titleLarge)
                            Text(listOf(r.dayLabel, r.program).filter { it.isNotBlank() }.joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Button(onClick = { onStartRoutine(r) }) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = "Start ${r.name}"); Text("Start")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(items.joinToString("  ·  ") { "${it.exerciseName} ${it.sets}×${it.repBottom}–${it.repTop}" }
                        .ifBlank { "No exercises yet — tap to add some." },
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item { SectionTitle("Programs") }
        item {
            Text("One tap builds every day of the program as routines you can edit.",
                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        }
        items(com.singhsec.tempotrain.data.Catalog.programs) { (name, days) ->
            Card(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(name, style = MaterialTheme.typography.titleMedium)
                            if (!isPro) { Spacer(Modifier.width(8.dp)); ProBadge() }
                        }
                        Text("${days.size} days · ${days.joinToString(", ") { it.name }}",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    OutlinedButton(onClick = { if (isPro) vm.applyProgram(name) else onPaywall() }) { Text("Add") }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
    if (showCreate) {
        AlertDialog(onDismissRequest = { showCreate = false },
            title = { Text("New routine") },
            text = { OutlinedTextField(newName, { newName = it }, label = { Text("Name") }, singleLine = true) },
            confirmButton = {
                TextButton(onClick = { vm.createRoutine(newName, ""); newName = ""; showCreate = false }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text("Cancel") } })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoutineDetailScreen(
    vm: AppViewModel, routine: Routine, onBack: () -> Unit,
    onStart: (Routine) -> Unit, onAddExercise: (Long) -> Unit, onPaywall: () -> Unit
) {
    val settings by vm.settings.collectAsState()
    val allItems by vm.routineExercises.collectAsState()
    val isPro by vm.isPro.collectAsState()
    val unit = unitOf(settings.unit)
    val items = allItems.filter { it.routineId == routine.id }.sortedBy { it.sort }
    var confirmDelete by remember { mutableStateOf(false) }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onBack) { Text("← Routines") }
            Text(routine.name, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.ExtraBold)
            Text(listOf(routine.dayLabel, routine.program).filter { it.isNotBlank() }.joinToString(" · "),
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = { onStart(routine) }, enabled = items.isNotEmpty()) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null); Text("Start workout")
                }
                OutlinedButton(onClick = { onAddExercise(routine.id) }) {
                    Icon(Icons.Filled.Add, contentDescription = null); Text("Exercise")
                }
                IconButton(onClick = { confirmDelete = true }) {
                    Icon(Icons.Filled.Delete, contentDescription = "Delete routine")
                }
            }
        }
        if (items.isEmpty()) item {
            EmptyState("No exercises yet", "Add exercises from the library, set your targets, then start from phone or watch.")
        }
        items(items) { re ->
            val suggestion = if (isPro) vm.overloadFor(re) else null
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(re.exerciseName, style = MaterialTheme.typography.titleMedium)
                            Text("${re.sets} sets · ${re.repBottom}–${re.repTop} reps · RPE ${re.targetRpe} · rest ${formatClock(re.restSec)}" +
                                if (re.supersetGroup.isNotBlank()) " · superset ${re.supersetGroup}" else "",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { vm.deleteRoutineExercise(re.id) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Remove ${re.exerciseName}")
                        }
                    }
                    if (suggestion != null) {
                        Spacer(Modifier.height(8.dp))
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                            Column(Modifier.padding(12.dp)) {
                                Text("Next target (suggestion): ${Units.format(suggestion.weightKg, unit)} × ${suggestion.reps}",
                                    style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                                Text(suggestion.reason, style = MaterialTheme.typography.bodySmall)
                                Text("Suggestion only — edit freely. Not medical or coaching advice.",
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    } else if (!isPro) {
                        Spacer(Modifier.height(8.dp))
                        TextButton(onClick = onPaywall) { Text("Unlock overload target for this exercise (Pro)") }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        NumberStepper("Sets", "${re.sets}",
                            { vm.updateRoutineExercise(re.copy(sets = maxOf(1, re.sets - 1))) },
                            { vm.updateRoutineExercise(re.copy(sets = minOf(10, re.sets + 1))) })
                        NumberStepper("Reps", "${re.repBottom}–${re.repTop}",
                            { vm.updateRoutineExercise(re.copy(repBottom = maxOf(1, re.repBottom - 1), repTop = maxOf(re.repBottom, re.repTop - 1))) },
                            { vm.updateRoutineExercise(re.copy(repBottom = re.repBottom + 1, repTop = re.repTop + 1)) })
                        NumberStepper("Rest", formatClock(re.restSec),
                            { vm.updateRoutineExercise(re.copy(restSec = maxOf(15, re.restSec - 15))) },
                            { vm.updateRoutineExercise(re.copy(restSec = minOf(600, re.restSec + 15))) })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Superset group:", style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.width(8.dp))
                        for (g in listOf("", "A", "B", "C")) {
                            TextButton(onClick = { vm.updateRoutineExercise(re.copy(supersetGroup = g)) }) {
                                Text(if (g.isEmpty()) "None" else g,
                                    fontWeight = if (re.supersetGroup == g) FontWeight.ExtraBold else FontWeight.Normal,
                                    color = if (re.supersetGroup == g) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
    if (confirmDelete) {
        AlertDialog(onDismissRequest = { confirmDelete = false },
            title = { Text("Delete ${routine.name}?") },
            text = { Text("The routine is deleted. Your logged history is never deleted with it.") },
            confirmButton = { TextButton(onClick = { vm.deleteRoutine(routine.id); onBack() }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } })
    }
}

@Composable
fun SessionScreen(vm: AppViewModel, onAddExercise: () -> Unit, onDone: () -> Unit) {
    val active by vm.active.collectAsState()
    KeepScreenOn()
    val settings by vm.settings.collectAsState()
    val unit = unitOf(settings.unit)
    val context = LocalContext.current
    var restEndsAt by androidx.compose.runtime.saveable.rememberSaveable { mutableLongStateOf(0L) }
    var restTotal by remember { mutableStateOf(0) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var confirmDiscard by remember { mutableStateOf(false) }
    var tick by remember { mutableStateOf(0) }

    LaunchedEffect(Unit) {
        while (true) { delay(500); now = System.currentTimeMillis() }
    }
    LaunchedEffect(tick) { if (tick > 0) vm.persistActive() }
    val restLeft = if (restEndsAt > now) ((restEndsAt - now + 999) / 1000).toInt() else 0
    LaunchedEffect(restLeft) {
        if (restEndsAt > 0 && restLeft == 0) {
            Cues.finish(context, settings.soundCues, settings.hapticCues)
            restEndsAt = 0
        } else if (restLeft in 1..3) {
            Cues.countdown(context, settings.soundCues, settings.hapticCues)
        }
    }

    val a = active
    if (a == null) {
        Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("No active workout", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(12.dp)); Button(onClick = onDone) { Text("Back") }
        }
        return
    }
    val elapsed = maxOf(0, ((now - a.startedAt) / 1000).toInt())
    val doneCount = a.sets.count { it.done }
    // tick read to force recomposition after in-place PlannedSet edits
    @Suppress("UNUSED_EXPRESSION") tick

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(a.name, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
                    Text("${formatClock(elapsed)} elapsed · $doneCount/${a.sets.size} sets done",
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TextButton(onClick = { confirmDiscard = true }) { Text("Discard") }
            }
        }
        if (restLeft > 0) item {
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    BigCountdown(formatClock(restLeft), "Rest", MaterialTheme.colorScheme.secondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(onClick = { restEndsAt -= 15_000 }) { Text("-15s") }
                        OutlinedButton(onClick = { restEndsAt += 15_000; restTotal += 15 }) { Text("+15s") }
                        Button(onClick = { restEndsAt = 0 }) { Text("Skip rest") }
                    }
                }
            }
        }
        if (a.sets.isEmpty()) item {
            EmptyState("Empty workout", "Add your first exercise to start logging sets.")
        }
        val grouped = a.sets.groupBy { it.exerciseName }
        for ((exercise, sets) in grouped) {
            item(key = "h-$exercise") {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(exercise, style = MaterialTheme.typography.titleLarge)
                        val best = sets.filter { it.done && !it.warmup }
                            .maxOfOrNull { OneRepMax.epley(it.weightKg, it.reps) }
                        if (best != null && best > 0) Text("Est. 1RM today: ${Units.format(best, unit)} (estimate)",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick = {
                        if (sets.any { it.warmup }) return@TextButton // already added
                        val work = sets.firstOrNull { !it.warmup }?.weightKg ?: 20.0
                        val warm = Warmup.ramp(work, if (unit == WeightUnit.KG) 20.0 else Units.lbToKg(45.0),
                            weightStepKg(unit))
                        vm.mutateActive { s ->
                            val idx = s.sets.indexOfFirst { it.exerciseName == exercise }
                            val warmSets = warm.mapIndexed { i, w ->
                                PlannedSet(exercise, i + 1, w.weightKg, w.reps, warmup = true, restSec = 45)
                            }
                            s.copy(sets = s.sets.toMutableList().apply { addAll(maxOf(0, idx), warmSets) })
                        }
                        tick++
                    }) { Text("Warm-up sets") }
                }
            }
            itemsIndexed(sets, key = { idx, s -> "s-$exercise-$idx-${s.warmup}" }) { _, set ->
                Card(Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = if (set.done) MaterialTheme.colorScheme.surfaceVariant
                                         else MaterialTheme.colorScheme.surface)) {
                    Row(Modifier.padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = set.done, modifier = Modifier.semantics {
                            contentDescription = "Mark ${set.exerciseName} set ${set.setIndex} done"
                        }, onCheckedChange = { checked ->
                            set.done = checked
                            if (checked) {
                                set.completedAt = System.currentTimeMillis()
                                if (!set.warmup) {
                                    restTotal = set.restSec
                                    restEndsAt = System.currentTimeMillis() + set.restSec * 1000L
                                }
                                Cues.buzz(context, settings.hapticCues, longArrayOf(0, 80))
                            }
                            tick++
                        })
                        Column(Modifier.width(64.dp)) {
                            Text(if (set.warmup) "W${set.setIndex}" else "Set ${set.setIndex}",
                                style = MaterialTheme.typography.labelLarge)
                            if (set.supersetGroup.isNotBlank()) Text("Superset ${set.supersetGroup}",
                                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                        }
                        NumberStepper(unit.label, Units.format(set.weightKg, unit).substringBefore(" "),
                            { set.weightKg = maxOf(0.0, set.weightKg - weightStepKg(unit)); tick++ },
                            { set.weightKg = minOf(2000.0, set.weightKg + weightStepKg(unit)); tick++ }, Modifier.weight(1f))
                        NumberStepper("Reps", "${set.reps}",
                            { set.reps = maxOf(0, set.reps - 1); tick++ },
                            { set.reps = minOf(1000, set.reps + 1); tick++ }, Modifier.weight(1f))
                        TextButton(onClick = {
                            set.rpe = when (set.rpe) { null -> 7.0; 7.0 -> 8.0; 8.0 -> 9.0; 9.0 -> 10.0; else -> null }
                            tick++
                        }) { Text(set.rpe?.let { "RPE ${it.toInt()}" } ?: "RPE –") }
                    }
                }
            }
            item(key = "add-$exercise") {
                TextButton(onClick = {
                    val last = sets.lastOrNull()
                    vm.mutateActive { s ->
                        val idx = s.sets.indexOfLast { it.exerciseName == exercise }
                        s.copy(sets = s.sets.toMutableList().apply {
                            add(idx + 1, PlannedSet(exercise, sets.count { !it.warmup } + 1,
                                last?.weightKg ?: 20.0, last?.reps ?: 8,
                                supersetGroup = last?.supersetGroup ?: "", restSec = last?.restSec ?: 90))
                        })
                    }
                    tick++
                }) { Icon(Icons.Filled.Add, contentDescription = null); Text("Add set") }
            }
        }
        item {
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = onAddExercise, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.Add, contentDescription = null); Text("Exercise")
                }
                Button(onClick = { if (vm.finishSession()) onDone() }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.Check, contentDescription = null); Text("Finish workout")
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
    if (confirmDiscard) {
        AlertDialog(onDismissRequest = { confirmDiscard = false },
            title = { Text("Discard workout?") },
            text = { Text("Sets logged in this session will not be saved.") },
            confirmButton = { TextButton(onClick = { vm.discardSession(); onDone() }) { Text("Discard") } },
            dismissButton = { TextButton(onClick = { confirmDiscard = false }) { Text("Keep training") } })
    }
}
