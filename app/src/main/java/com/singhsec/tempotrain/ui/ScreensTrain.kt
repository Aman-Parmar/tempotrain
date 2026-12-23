package com.singhsec.tempotrain.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.singhsec.tempotrain.data.Routine
import com.singhsec.tempotrain.domain.OneRepMax
import com.singhsec.tempotrain.domain.Planning
import com.singhsec.tempotrain.domain.Stats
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

/** Wordmark header used on poster screens. */
@Composable
fun TempoHeader(right: String, accent: Color = Volt) {
    Row(Modifier.fillMaxWidth().padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        SlashStrip(accent, count = 3, height = 14.dp)
        Spacer(Modifier.width(10.dp))
        Text("TEMPOTRAIN", fontSize = 15.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
        Spacer(Modifier.weight(1f))
        Spacer(Modifier.width(12.dp))
        MicroLabel(right)
    }
}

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
    val (weekSessions, weekVolume) = Stats.weekStats(sessions, setLogs, System.currentTimeMillis())
    val todayLabel = LocalDate.now().format(DateTimeFormatter.ofPattern("EEE d MMM"))

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item { TempoHeader(todayLabel) }
        if (active != null) item {
            Slab(Modifier.fillMaxWidth(), accent = RestAmber,
                fill = MaterialTheme.colorScheme.surfaceVariant) {
                Column(Modifier.padding(start = 22.dp, end = 18.dp, top = 18.dp, bottom = 18.dp)) {
                    MicroLabel("Workout in progress", RestAmber)
                    Text(active!!.name.uppercase(), style = MaterialTheme.typography.headlineMedium,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(10.dp))
                    SetSegments(active!!.sets.count { it.done }, active!!.sets.size,
                        Modifier.fillMaxWidth(), RestAmber)
                    Spacer(Modifier.height(8.dp))
                    Text("${active!!.sets.count { it.done }}/${active!!.sets.size} sets done — saved on this phone.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(14.dp))
                    VoltButton("Resume workout", Modifier.fillMaxWidth(), color = RestAmber,
                        showPlay = true, onClick = onResume)
                }
            }
        }
        item {
            Column {
                MicroLabel("Next workout", MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(4.dp))
                Text((next?.name ?: "Create your first routine").uppercase(),
                    fontFamily = BarlowCondensed, fontSize = 54.sp, lineHeight = 54.sp, fontWeight = FontWeight.Black,
                    letterSpacing = (-1.5).sp, maxLines = 2)
                if (next != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(next.dayLabel.ifBlank { "Ready when you are" }.uppercase(),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.height(16.dp))
                VoltButton("Start workout", Modifier.fillMaxWidth(), height = 76.dp,
                    showPlay = true, enabled = next != null,
                    onClick = { next?.let(onStartRoutine) })
                Spacer(Modifier.height(10.dp))
                GhostButton("Intervals", Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.onSurface, height = 60.dp, onClick = onIntervals)
                Spacer(Modifier.height(10.dp))
            }
        }
        item {
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                Readout("Streak", "${settings.streak}", if (settings.streak == 1) "day" else "days",
                    Modifier.weight(1f))
                Readout("This week", "$weekSessions", "sessions", Modifier.weight(1f))
                Readout("Volume",
                    if (weekVolume >= 10000) String.format(java.util.Locale.US, "%.1fk",
                        Units.display(weekVolume, unit) / 1000)
                    else Units.format(weekVolume, unit).substringBefore(" "),
                    "${unit.label} · 7 days", Modifier.weight(1f))
            }
        }
        if (!isPro) item {
            LockCard("Progressive-overload targets",
                "Next weight/rep target from your last session, rule shown.",
                onPaywall)
        }
        item { SectionTitle("Recent training") }
        if (sessions.isEmpty()) item {
            EmptyState("No workouts yet",
                "Start above. Logs stay on this device.")
        }
        items(sessions.take(8)) { s ->
            val sets = setLogs.filter { it.sessionId == s.id && !it.warmup }
            val vol = sets.sumOf { it.weightKg * it.reps }
            val isInterval = s.source == "interval" || sets.isEmpty()
            Slab(Modifier.fillMaxWidth(), accent = Volt) {
                Row(Modifier.padding(start = 20.dp, end = 16.dp, top = 14.dp, bottom = 14.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(s.name.uppercase(), style = MaterialTheme.typography.titleMedium,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(java.time.Instant.ofEpochMilli(s.startedAt)
                                .atZone(ZoneId.systemDefault()).toLocalDate()
                                .format(DateTimeFormatter.ofPattern("EEE d MMM")).uppercase() +
                                " · ${sets.size} SETS · ${s.source.uppercase()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (vol > 0) Column(horizontalAlignment = Alignment.End) {
                        Text(Units.format(vol, unit).substringBefore(" "),
                            fontFamily = BarlowCondensed, fontSize = 24.sp, fontWeight = FontWeight.Black)
                        MicroLabel("${unit.label} volume")
                    }
                }
            }
        }
        item { Spacer(Modifier.height(20.dp)) }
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

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            TempoHeader(if (isPro) "Pro · unlimited" else "${routines.size}/${AppViewModel.FREE_ROUTINES} free")
            Spacer(Modifier.height(8.dp))
            Text("TRAIN", style = MaterialTheme.typography.displayMedium)
                        Spacer(Modifier.height(12.dp))
            GhostButton("+ New routine", Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.primary, height = 56.dp,
                onClick = { if (vm.canCreateRoutine()) showCreate = true else onPaywall() })
        }
        items(routines.withIndex().toList()) { (index, r) ->
            val items = routineExercises.filter { it.routineId == r.id }
            Slab(Modifier.fillMaxWidth(), accent = Volt, onClick = { onOpenRoutine(r) }) {
                Row(Modifier.padding(start = 20.dp, end = 14.dp, top = 16.dp, bottom = 16.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(String.format("%02d", index + 1), fontFamily = BarlowCondensed, fontSize = 30.sp,
                        fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.outline)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(r.name.uppercase(), style = MaterialTheme.typography.titleLarge,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(listOf(r.dayLabel, r.program).filter { it.isNotBlank() }
                                .joinToString(" · ").ifBlank { "${items.size} exercises" }.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                        Spacer(Modifier.height(6.dp))
                        Text(items.joinToString("  ·  ") {
                                "${it.exerciseName} ${it.sets}×${it.repBottom}–${it.repTop}" }
                                .ifBlank { "No exercises yet — tap to add some." },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2,
                            overflow = TextOverflow.Ellipsis)
                    }
                    Spacer(Modifier.width(10.dp))
                    Box(Modifier.size(56.dp).clip(SlabShape).background(Volt)
                        .clickable(role = Role.Button) { onStartRoutine(r) }
                        .semantics { contentDescription = "Start ${r.name}" },
                        contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = Ink,
                            modifier = Modifier.size(30.dp))
                    }
                }
            }
        }
        item { SectionTitle("Programs") }
        item {
        }
        items(com.singhsec.tempotrain.data.Catalog.programs.withIndex().toList()) { (index, program) ->
            val (name, days) = program
            val accent = Volt
            Slab(Modifier.fillMaxWidth(), accent = accent) {
                Row(Modifier.padding(start = 20.dp, end = 14.dp, top = 16.dp, bottom = 16.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(name.uppercase(), style = MaterialTheme.typography.titleLarge)
                            if (!isPro) { Spacer(Modifier.width(10.dp)); ProBadge() }
                        }
                        Text("${days.size} DAYS · ${days.joinToString(" / ") { it.name.uppercase() }}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    GhostButton("Add", color = accent, height = 52.dp,
                        onClick = { if (isPro) vm.applyProgram(name) else onPaywall() })
                }
            }
        }
        item { Spacer(Modifier.height(20.dp)) }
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

@Composable
fun RoutineDetailScreen(
    vm: AppViewModel, routine: Routine, onBack: () -> Unit,
    onStart: (Routine) -> Unit, onAddExercise: (Long) -> Unit, onPaywall: () -> Unit
) {
    val settings by vm.settings.collectAsState()
    val allItems by vm.routineExercises.collectAsState()
    val routines by vm.routines.collectAsState()
    val isPro by vm.isPro.collectAsState()
    val unit = unitOf(settings.unit)
    // Observe the live row so a rename shows immediately (the passed routine is a snapshot).
    val live = routines.firstOrNull { it.id == routine.id } ?: routine
    val items = allItems.filter { it.routineId == routine.id }.sortedBy { it.sort }
    var confirmDelete by remember { mutableStateOf(false) }
    var showRename by remember { mutableStateOf(false) }
    var editName by remember { mutableStateOf("") }
    var editDay by remember { mutableStateOf("") }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Spacer(Modifier.height(12.dp))
            GhostButton("← Routines", height = 48.dp, onClick = onBack)
            Spacer(Modifier.height(14.dp))
            MicroLabel(listOf(live.dayLabel, live.program).filter { it.isNotBlank() }
                .joinToString(" · ").ifBlank { "Routine" }, Volt)
            Text(live.name.uppercase(), fontFamily = BarlowCondensed, fontSize = 44.sp, lineHeight = 46.sp,
                fontWeight = FontWeight.Black, letterSpacing = (-1).sp, maxLines = 2)
            Spacer(Modifier.height(14.dp))
            VoltButton("Start workout", Modifier.fillMaxWidth(), height = 68.dp, showPlay = true,
                enabled = items.isNotEmpty(), onClick = { onStart(live) })
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GhostButton("Rename", Modifier.weight(1f), height = 54.dp,
                    onClick = { editName = live.name; editDay = live.dayLabel; showRename = true })
                GhostButton("+ Exercise", Modifier.weight(1f), color = MaterialTheme.colorScheme.primary, height = 54.dp,
                    onClick = { onAddExercise(routine.id) })
                GhostButton("Delete", Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.error, height = 54.dp,
                    onClick = { confirmDelete = true })
            }
        }
        if (items.isEmpty()) item {
            EmptyState("No exercises yet",
                "Add exercises, set targets, start.")
        }
        items(items.withIndex().toList()) { (index, re) ->
            val suggestion = if (isPro) vm.overloadFor(re) else null
            val superset = re.supersetGroup.isNotBlank()
            Slab(Modifier.fillMaxWidth(), accent = Volt) {
                Column(Modifier.padding(start = 20.dp, end = 16.dp, top = 16.dp, bottom = 16.dp)) {
                    Row(verticalAlignment = Alignment.Top) {
                        Text(String.format("%02d", index + 1), fontFamily = BarlowCondensed, fontSize = 22.sp,
                            fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.outline)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(re.exerciseName.uppercase(),
                                style = MaterialTheme.typography.titleLarge, maxLines = 2)
                            Text("${re.sets} SETS · ${re.repBottom}–${re.repTop} REPS · RPE ${re.targetRpe}" +
                                " · REST ${formatClock(re.restSec)}" +
                                if (superset) " · SUPERSET ${re.supersetGroup}" else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { vm.deleteRoutineExercise(re.id) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Remove ${re.exerciseName}")
                        }
                    }
                    if (suggestion != null) {
                        Spacer(Modifier.height(12.dp))
                        Box(Modifier.fillMaxWidth().clip(SlabShape).background(Volt)
                            .padding(14.dp)) {
                            Column {
                                MicroLabel("Next target · suggestion", Ink)
                                Text("${Units.format(suggestion.weightKg, unit)} × ${suggestion.reps}",
                                    fontFamily = BarlowCondensed, fontSize = 30.sp, fontWeight = FontWeight.Black, color = Ink)
                                Text(suggestion.reason, style = MaterialTheme.typography.bodySmall,
                                    color = Ink)
                                Text("Suggestion only — edit freely. Not medical or coaching advice.",
                                    style = MaterialTheme.typography.bodySmall, color = Ink)
                            }
                        }
                    } else if (!isPro) {
                        Spacer(Modifier.height(10.dp))
                        GhostButton("Unlock overload target · Pro", Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.primary, height = 52.dp, onClick = onPaywall)
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        NumberStepper("Sets", "${re.sets}",
                            { vm.updateRoutineExercise(re.copy(sets = maxOf(1, re.sets - 1))) },
                            { vm.updateRoutineExercise(re.copy(sets = minOf(10, re.sets + 1))) })
                        NumberStepper("Reps", "${re.repBottom}–${re.repTop}",
                            { vm.updateRoutineExercise(re.copy(
                                repBottom = maxOf(1, re.repBottom - 1),
                                repTop = maxOf(re.repBottom, re.repTop - 1))) },
                            { vm.updateRoutineExercise(re.copy(
                                repBottom = re.repBottom + 1, repTop = re.repTop + 1)) })
                        NumberStepper("Rest", formatClock(re.restSec),
                            { vm.updateRoutineExercise(re.copy(restSec = maxOf(15, re.restSec - 15))) },
                            { vm.updateRoutineExercise(re.copy(restSec = minOf(600, re.restSec + 15))) })
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        NumberStepper("Target", Units.format(re.targetWeightKg, unit),
                            { vm.updateRoutineExercise(re.copy(
                                targetWeightKg = Planning.clampWeight(re.targetWeightKg - weightStepKg(unit)))) },
                            { vm.updateRoutineExercise(re.copy(
                                targetWeightKg = Planning.clampWeight(re.targetWeightKg + weightStepKg(unit)))) })
                        NumberStepper("Target RPE", "${re.targetRpe}",
                            { vm.updateRoutineExercise(re.copy(
                                targetRpe = maxOf(1.0, re.targetRpe - 0.5))) },
                            { vm.updateRoutineExercise(re.copy(
                                targetRpe = minOf(10.0, re.targetRpe + 0.5))) })
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        MicroLabel("Superset")
                        Spacer(Modifier.width(12.dp))
                        ChipRow(listOf("None", "A", "B", "C"),
                            re.supersetGroup.ifBlank { "None" }) { g ->
                            vm.updateRoutineExercise(re.copy(
                                supersetGroup = if (g == "None") "" else g))
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(20.dp)) }
    }
    if (confirmDelete) {
        AlertDialog(onDismissRequest = { confirmDelete = false },
            title = { Text("Delete ${live.name}?") },
            text = { Text("The routine is deleted. Your logged history is never deleted with it.") },
            confirmButton = { TextButton(onClick = { vm.deleteRoutine(routine.id); onBack() }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } })
    }
    if (showRename) {
        AlertDialog(onDismissRequest = { showRename = false },
            title = { Text("Rename routine") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(editName, { editName = it },
                        label = { Text("Name") }, singleLine = true)
                    OutlinedTextField(editDay, { editDay = it },
                        label = { Text("Day label") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.renameRoutine(live, editName, editDay); showRename = false
                }, enabled = editName.isNotBlank()) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showRename = false }) { Text("Cancel") } })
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
        Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center) {
            BarbellArt(MaterialTheme.colorScheme.onSurfaceVariant,
                Modifier.fillMaxWidth(0.7f).height(64.dp), plateColor = Volt)
            Spacer(Modifier.height(16.dp))
            Text("NO ACTIVE WORKOUT", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(16.dp))
            VoltButton("Back", Modifier.fillMaxWidth(), height = 60.dp, onClick = onDone)
        }
        return
    }
    val elapsed = maxOf(0, ((now - a.startedAt) / 1000).toInt())
    val doneCount = a.sets.count { it.done }
    @Suppress("UNUSED_EXPRESSION") tick
    val currentExercise = a.sets.firstOrNull { !it.done }?.exerciseName

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    MicroLabel("Now training", MaterialTheme.colorScheme.primary)
                    Text(a.name.uppercase(), fontFamily = BarlowCondensed, fontSize = 38.sp, lineHeight = 40.sp,
                        fontWeight = FontWeight.Black, letterSpacing = (-1).sp, maxLines = 2)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(formatClock(elapsed), fontFamily = BarlowCondensed, fontSize = 30.sp, fontWeight = FontWeight.Black)
                    MicroLabel("Elapsed")
                    TextButton(onClick = { confirmDiscard = true }) {
                        Text("DISCARD", color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            SetSegments(doneCount, a.sets.size, Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
            MicroLabel("$doneCount of ${a.sets.size} sets done")
            Planning.supersetPrompt(a.sets)?.let { prompt ->
                Spacer(Modifier.height(4.dp))
                MicroLabel(prompt, MaterialTheme.colorScheme.primary)
            }
        }
        if (restLeft > 0) item {
            Slab(Modifier.fillMaxWidth(), accent = RestAmber,
                fill = MaterialTheme.colorScheme.surfaceVariant) {
                Column(Modifier.padding(vertical = 20.dp, horizontal = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    CountdownRing(formatClock(restLeft), "Rest", RestAmber,
                        fraction = if (restTotal > 0) restLeft.toFloat() / restTotal else 0f,
                        ringSize = 260.dp)
                    if (currentExercise != null) {
                        Spacer(Modifier.height(8.dp))
                        MicroLabel("Next · $currentExercise")
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        GhostButton("-15s", Modifier.weight(1f), height = 60.dp,
                            onClick = { restEndsAt -= 15_000 })
                        GhostButton("+15s", Modifier.weight(1f), height = 60.dp,
                            onClick = { restEndsAt += 15_000; restTotal += 15 })
                        VoltButton("Skip", Modifier.weight(1f), color = RestAmber, height = 60.dp,
                            onClick = { restEndsAt = 0 })
                    }
                }
            }
        }
        if (a.sets.isEmpty()) item {
            EmptyState("Empty workout", "Add your first exercise to start logging sets.")
        }
        val grouped = a.sets.groupBy { it.exerciseName }
        for ((exercise, sets) in grouped) {
            val isCurrent = exercise == currentExercise
            val superset = sets.firstOrNull { it.supersetGroup.isNotBlank() }?.supersetGroup ?: ""
            item(key = "h-$exercise") {
                Row(verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 12.dp)) {
                    Box(Modifier.width(5.dp).height(44.dp)
                        .background(if (superset.isNotBlank()) MaterialTheme.colorScheme.onSurface
                                    else if (isCurrent) Volt
                                    else MaterialTheme.colorScheme.outline))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(exercise.uppercase(),
                            fontFamily = BarlowCondensed, fontSize = if (isCurrent) 30.sp else 22.sp,
                            lineHeight = if (isCurrent) 29.sp else 22.sp,
                            fontWeight = FontWeight.Black, letterSpacing = (-0.5).sp,
                            color = if (isCurrent) MaterialTheme.colorScheme.onSurface
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2)
                        val best = sets.filter { it.done && !it.warmup }
                            .maxOfOrNull { OneRepMax.epley(it.weightKg, it.reps) }
                        Text(
                            (if (superset.isNotBlank()) "SUPERSET $superset · " else "") +
                            if (best != null && best > 0)
                                "EST. 1RM TODAY ${Units.format(best, unit).uppercase()} (ESTIMATE)"
                            else "${sets.count { it.done }}/${sets.size} SETS",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    GhostButton("Warm-up", height = 48.dp, onClick = {
                        if (sets.any { it.warmup }) return@GhostButton
                        val work = sets.firstOrNull { !it.warmup }?.weightKg ?: 20.0
                        val warm = Warmup.ramp(work,
                            if (unit == WeightUnit.KG) 20.0 else Units.lbToKg(45.0),
                            weightStepKg(unit))
                        vm.mutateActive { s ->
                            val idx = s.sets.indexOfFirst { it.exerciseName == exercise }
                            val warmSets = warm.mapIndexed { i, w ->
                                PlannedSet(exercise, i + 1, w.weightKg, w.reps,
                                    warmup = true, restSec = 45)
                            }
                            s.copy(sets = s.sets.toMutableList()
                                .apply { addAll(maxOf(0, idx), warmSets) })
                        }
                        tick++
                    })
                }
            }
            itemsIndexed(sets, key = { idx, s -> "s-$exercise-$idx-${s.warmup}" }) { _, set ->
                val bestBefore = sets.filter { it.done && !it.warmup && it !== set }
                    .maxOfOrNull { OneRepMax.epley(it.weightKg, it.reps) } ?: 0.0
                val isPr = set.done && !set.warmup &&
                    OneRepMax.epley(set.weightKg, set.reps) > bestBefore && bestBefore > 0
                SetSlab(set, unit, isCurrent, isPr,
                    onToggle = { checked ->
                        set.done = checked
                        if (checked) {
                            set.completedAt = System.currentTimeMillis()
                            // Superset partners go back-to-back: rest only
                            // once the whole round is done.
                            if (!set.warmup &&
                                Planning.supersetPartnerNext(a.sets, set) == null) {
                                restTotal = set.restSec
                                restEndsAt = System.currentTimeMillis() + set.restSec * 1000L
                            }
                            Cues.buzz(context, settings.hapticCues, longArrayOf(0, 80))
                        }
                        tick++
                    },
                    onWeight = { delta ->
                        set.weightKg = Planning.clampWeight(set.weightKg + delta); tick++
                    },
                    onReps = { delta ->
                        set.reps = Planning.clampReps(set.reps + delta); tick++
                    },
                    onRpe = {
                        set.rpe = Planning.cycleRpe(set.rpe)
                        tick++
                    })
            }
            item(key = "add-$exercise") {
                GhostButton("+ Add set", Modifier.fillMaxWidth(), height = 52.dp, onClick = {
                    val last = sets.lastOrNull()
                    vm.mutateActive { s ->
                        val idx = s.sets.indexOfLast { it.exerciseName == exercise }
                        s.copy(sets = s.sets.toMutableList().apply {
                            add(idx + 1, PlannedSet(exercise,
                                Planning.nextSetIndex(s.sets, exercise),
                                last?.weightKg ?: 20.0, last?.reps ?: 8,
                                supersetGroup = last?.supersetGroup ?: "",
                                restSec = last?.restSec ?: 90))
                        })
                    }
                    tick++
                })
            }
        }
        item {
            Spacer(Modifier.height(8.dp))
            GhostButton("+ Exercise", Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.primary, height = 60.dp,
                onClick = onAddExercise)
            Spacer(Modifier.height(10.dp))
            VoltButton("Finish workout", Modifier.fillMaxWidth(), height = 72.dp,
                onClick = { if (vm.finishSession()) onDone() })
            Spacer(Modifier.height(24.dp))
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

/** One set as a glove-sized slab: done toggle, weight + reps steppers, RPE. */
@Composable
private fun SetSlab(set: PlannedSet, unit: WeightUnit, isCurrent: Boolean, isPr: Boolean,
                    onToggle: (Boolean) -> Unit, onWeight: (Double) -> Unit,
                    onReps: (Int) -> Unit, onRpe: () -> Unit) {
    val fill by animateColorAsState(
        if (set.done) Volt.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface,
        tween(350), label = "setDone")
    Slab(Modifier.fillMaxWidth(), fill = fill,
        accent = when {
            set.done -> Volt
            set.supersetGroup.isNotBlank() -> MaterialTheme.colorScheme.onSurface
            isCurrent -> Volt
            else -> null
        }) {
        Column(Modifier.padding(start = 18.dp, end = 14.dp, top = 12.dp, bottom = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (set.warmup) "WARM-UP ${set.setIndex}" else "SET ${set.setIndex}",
                    fontSize = 15.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp,
                    color = if (set.done) Volt else MaterialTheme.colorScheme.onSurface)
                if (set.supersetGroup.isNotBlank()) {
                    Spacer(Modifier.width(10.dp))
                    MicroLabel("Superset ${set.supersetGroup}")
                }
                if (isPr) {
                    Spacer(Modifier.width(10.dp))
                    Box(Modifier.clip(RoundedCornerShape(2.dp)).background(Volt)
                        .padding(horizontal = 7.dp, vertical = 3.dp)) {
                        Text("PR", fontSize = 11.sp, fontWeight = FontWeight.Black,
                            letterSpacing = 1.5.sp, color = Ink)
                    }
                }
                Spacer(Modifier.weight(1f))
                Box(Modifier.clip(SlabShape)
                    .background(if (set.rpe != null) MaterialTheme.colorScheme.surfaceVariant
                                else Color.Transparent)
                    .clickable(role = Role.Button) { onRpe() }
                    .semantics { contentDescription = "Set RPE for set ${set.setIndex}" }
                    .padding(horizontal = 12.dp, vertical = 10.dp)) {
                    Text(set.rpe?.let { "RPE ${it.toInt()}" } ?: "RPE –",
                        fontSize = 14.sp, fontWeight = FontWeight.ExtraBold,
                        color = if (set.rpe != null) Volt
                                else MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.width(8.dp))
                Box(Modifier.size(56.dp).clip(SlabShape)
                    .background(if (set.done) Volt else MaterialTheme.colorScheme.surfaceVariant)
                    .clickable(role = Role.Checkbox) { onToggle(!set.done) }
                    .semantics {
                        contentDescription =
                            "Mark ${set.exerciseName} set ${set.setIndex} done"
                    },
                    contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Check, contentDescription = null,
                        tint = if (set.done) Ink else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(30.dp))
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                BigStepper(unit.label, Units.format(set.weightKg, unit).substringBefore(" "),
                    { onWeight(-weightStepKg(unit)) }, { onWeight(weightStepKg(unit)) },
                    Modifier.weight(1.25f))
                BigStepper("Reps", "${set.reps}", { onReps(-1) }, { onReps(1) },
                    Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun BigStepper(label: String, value: String, onMinus: () -> Unit, onPlus: () -> Unit,
                       modifier: Modifier = Modifier) {
    Column(modifier) {
        MicroLabel(label)
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            StepSlab(Icons.Filled.Remove, "Decrease $label", onMinus)
            Text(value, fontFamily = BarlowCondensed, fontSize = 34.sp, lineHeight = 36.sp, fontWeight = FontWeight.Black, maxLines = 1,
                modifier = Modifier.weight(1f).semantics {
                    contentDescription = "$label $value"
                })
            StepSlab(Icons.Filled.Add, "Increase $label", onPlus, Volt)
        }
    }
}
