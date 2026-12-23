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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.singhsec.tempotrain.data.IntervalPreset
import com.singhsec.tempotrain.domain.IntervalConfig
import com.singhsec.tempotrain.domain.IntervalEngine
import com.singhsec.tempotrain.domain.IntervalMode
import com.singhsec.tempotrain.domain.Phase
import com.singhsec.tempotrain.domain.formatClock
import kotlinx.coroutines.delay

fun presetToConfig(p: IntervalPreset): IntervalConfig = IntervalConfig(
    mode = runCatching { IntervalMode.valueOf(p.mode) }.getOrDefault(IntervalMode.CUSTOM),
    workSec = p.workSec, restSec = p.restSec, rounds = p.rounds,
    sets = p.sets, setRestSec = p.setRestSec
).normalized()

@Composable
fun IntervalsScreen(vm: AppViewModel, onPlay: (String, IntervalConfig) -> Unit) {
    val presets by vm.presets.collectAsState()
    var showCustom by remember { mutableStateOf(false) }
    var mode by remember { mutableStateOf(IntervalMode.CUSTOM) }
    var work by remember { mutableStateOf(40) }
    var rest by remember { mutableStateOf(20) }
    var rounds by remember { mutableStateOf(8) }
    var sets by remember { mutableStateOf(1) }
    var setRest by remember { mutableStateOf(60) }
    var customName by remember { mutableStateOf("") }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Spacer(Modifier.height(8.dp))
            Text("Intervals", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.ExtraBold)
            Text("Tabata, EMOM, AMRAP and custom timers — free, offline, and on your watch too. Big countdown, audio + haptic cues.",
                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        }
        items(presets) { p ->
            val config = presetToConfig(p)
            Card(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(p.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            when (config.mode) {
                                IntervalMode.AMRAP -> "As many rounds as possible in ${formatClock(p.workSec)}"
                                IntervalMode.EMOM -> "Every minute × ${p.rounds} · work target ${formatClock(p.workSec)}"
                                else -> "Work ${formatClock(p.workSec)} · rest ${formatClock(p.restSec)} · ${p.rounds} rounds" +
                                    if (p.sets > 1) " · ${p.sets} sets" else ""
                            } + " · total ${formatClock(config.totalSec())}",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (p.custom) IconButton(onClick = { vm.deletePreset(p.id) }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete ${p.name}")
                    }
                    Button(onClick = { onPlay(p.name, config) }) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = "Start ${p.name}"); Text("Start")
                    }
                }
            }
        }
        item {
            OutlinedButton(onClick = { showCustom = !showCustom }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Text(if (showCustom) "Hide custom builder" else "Build custom interval")
            }
        }
        if (showCustom) item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Custom interval", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (m in IntervalMode.values()) {
                            FilterChip(selected = mode == m, onClick = {
                                mode = m
                                when (m) {
                                    IntervalMode.TABATA -> { work = 20; rest = 10; rounds = 8 }
                                    IntervalMode.EMOM -> { work = 40; rest = 20; rounds = 10 }
                                    IntervalMode.AMRAP -> { work = 720; rest = 0; rounds = 1 }
                                    IntervalMode.CUSTOM -> { work = 40; rest = 20; rounds = 8 }
                                }
                            }, label = { Text(m.name) })
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        NumberStepper("Work", formatClock(work), { work = maxOf(5, work - 5) }, { work = minOf(3600, work + 5) })
                        NumberStepper("Rest", formatClock(rest), { rest = maxOf(0, rest - 5) }, { rest = minOf(1800, rest + 5) })
                        NumberStepper("Rounds", "$rounds", { rounds = maxOf(1, rounds - 1) }, { rounds = minOf(100, rounds + 1) })
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        NumberStepper("Sets", "$sets", { sets = maxOf(1, sets - 1) }, { sets = minOf(10, sets + 1) })
                        NumberStepper("Set rest", formatClock(setRest),
                            { setRest = maxOf(0, setRest - 15) }, { setRest = minOf(1800, setRest + 15) })
                    }
                    val config = IntervalConfig(mode, work, rest, rounds, sets, setRest).normalized()
                    Text("Total ${formatClock(config.totalSec())} including 5s get-ready",
                        color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(customName, { customName = it },
                        label = { Text("Preset name (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(onClick = {
                            vm.addPreset(IntervalPreset(
                                name = customName.ifBlank { "${mode.name} ${formatClock(work)}/${formatClock(rest)} ×$rounds" },
                                mode = mode.name, workSec = work, restSec = rest, rounds = rounds,
                                sets = sets, setRestSec = setRest, custom = true))
                            customName = ""
                        }, modifier = Modifier.weight(1f)) { Text("Save preset") }
                        Button(onClick = { onPlay(customName.ifBlank { "Custom interval" }, config) },
                            modifier = Modifier.weight(1f)) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null); Text("Start")
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
fun IntervalPlayerScreen(
    vm: AppViewModel, name: String, config: IntervalConfig, onDone: () -> Unit
) {
    val settings by vm.settings.collectAsState()
    KeepScreenOn()
    val context = LocalContext.current
    val engine = remember { IntervalEngine(config.normalized()) }
    var state by remember { mutableStateOf(engine.state) }
    var startedAt by remember { mutableStateOf(0L) }
    var logged by remember { mutableStateOf(false) }
    // Wall-clock (monotonic) accounting: delay() loops drift and stall in the
    // background; elapsed running time is the source of truth, engine catches up.
    var accumulatedMs by remember { mutableStateOf(0L) }
    var runningSinceMs by remember { mutableStateOf(0L) }

    fun logIfDone() {
        if (engine.state.phase == Phase.DONE && !logged) {
            logged = true
            vm.logIntervalSession(name, if (startedAt > 0) startedAt else System.currentTimeMillis(),
                "${config.mode.name} work ${formatClock(config.workSec)} rest ${formatClock(config.restSec)} " +
                    "rounds ${config.rounds} sets ${config.sets}" +
                    if (config.mode == IntervalMode.AMRAP) " · ${engine.state.amrapRounds} rounds completed" else "")
        }
    }
    fun playCues(cues: List<IntervalEngine.Cue>) {
        // After a long background catch-up, only the most important cue matters.
        when {
            IntervalEngine.Cue.FINISH in cues ->
                Cues.finish(context, settings.soundCues, settings.hapticCues)
            IntervalEngine.Cue.PHASE_CHANGE in cues ->
                Cues.phaseChange(context, settings.soundCues, settings.hapticCues)
            IntervalEngine.Cue.COUNTDOWN_BEEP in cues ->
                Cues.countdown(context, settings.soundCues, settings.hapticCues)
        }
    }

    LaunchedEffect(state.running) {
        while (state.running) {
            delay(200)
            val runningMs = accumulatedMs +
                (android.os.SystemClock.elapsedRealtime() - runningSinceMs)
            val dueTicks = (runningMs / 1000).toInt() - engine.state.elapsedSec
            if (dueTicks > 0) {
                playCues(engine.advance(dueTicks))
                state = engine.state
                logIfDone()
            }
        }
    }

    val (label, color) = when (state.phase) {
        Phase.READY -> "Get ready" to MaterialTheme.colorScheme.secondary
        Phase.WORK -> (if (config.mode == IntervalMode.AMRAP) "AMRAP" else "Work") to MaterialTheme.colorScheme.primary
        Phase.REST -> "Rest" to MaterialTheme.colorScheme.secondary
        Phase.SET_REST -> "Set rest" to MaterialTheme.colorScheme.secondary
        Phase.DONE -> "Done" to MaterialTheme.colorScheme.primary
    }

    Column(Modifier.fillMaxSize().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Spacer(Modifier.height(12.dp))
        Text(name, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
        Text(
            when (config.mode) {
                IntervalMode.AMRAP -> "Tap + Round each time you finish a round"
                IntervalMode.EMOM -> "Minute ${state.round} of ${config.rounds}"
                else -> "Round ${state.round} of ${config.rounds}" +
                    if (config.sets > 1) " · Set ${state.set} of ${config.sets}" else ""
            },
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        BigCountdown(
            if (state.phase == Phase.DONE) "✓" else formatClock(state.secondsLeftInPhase), label, color)
        Text("Elapsed ${formatClock(state.elapsedSec)} · Total ${formatClock(config.totalSec())}",
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (config.mode == IntervalMode.AMRAP) {
            Text("Rounds completed: ${state.amrapRounds}", style = MaterialTheme.typography.titleLarge)
            Button(onClick = { engine.addAmrapRound(); state = engine.state }) { Text("+ Round") }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (state.phase != Phase.DONE) {
                Button(onClick = {
                    if (state.running) {
                        accumulatedMs += android.os.SystemClock.elapsedRealtime() - runningSinceMs
                        engine.pause()
                    } else {
                        if (startedAt == 0L) startedAt = System.currentTimeMillis()
                        runningSinceMs = android.os.SystemClock.elapsedRealtime()
                        engine.start()
                    }
                    state = engine.state
                }, modifier = Modifier.weight(1f)) {
                    Text(if (state.running) "Pause" else if (state.elapsedSec == 0) "Start" else "Resume")
                }
                OutlinedButton(onClick = {
                    val cues = engine.skip(); state = engine.state
                    // Skipping the final phase finishes the workout: log it too.
                    accumulatedMs = engine.state.elapsedSec * 1000L
                    if (state.running) runningSinceMs = android.os.SystemClock.elapsedRealtime()
                    playCues(cues)
                    logIfDone()
                }, modifier = Modifier.weight(1f)) { Text("Skip") }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = {
                engine.reset(); state = engine.state; logged = false; startedAt = 0
                accumulatedMs = 0; runningSinceMs = 0
            },
                modifier = Modifier.weight(1f)) { Text("Reset") }
            OutlinedButton(onClick = onDone, modifier = Modifier.weight(1f)) { Text("Close") }
        }
        Text("Runs the same on your watch — start intervals from your wrist when your phone is in your bag.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
