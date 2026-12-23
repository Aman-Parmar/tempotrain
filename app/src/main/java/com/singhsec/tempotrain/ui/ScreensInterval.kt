package com.singhsec.tempotrain.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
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

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            TempoHeader("Free · offline · on watch", Pulse)
            Spacer(Modifier.height(8.dp))
            Text("INTERVALS", style = MaterialTheme.typography.displayMedium, color = MaterialTheme.colorScheme.secondary)
            Text("Tabata, EMOM, AMRAP and custom timers. Giant countdown, phase colors, audio + haptic cues.",
                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        }
        items(presets) { p ->
            val config = presetToConfig(p)
            Slab(Modifier.fillMaxWidth(), accent = Pulse) {
                Row(Modifier.padding(start = 20.dp, end = 14.dp, top = 16.dp, bottom = 16.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        MicroLabel(config.mode.name, MaterialTheme.colorScheme.secondary)
                        Text(p.name.uppercase(), style = MaterialTheme.typography.titleLarge,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            when (config.mode) {
                                IntervalMode.AMRAP -> "AS MANY ROUNDS AS POSSIBLE"
                                IntervalMode.EMOM -> "EVERY MINUTE × ${p.rounds} · WORK ${formatClock(p.workSec)}"
                                else -> "WORK ${formatClock(p.workSec)} / REST ${formatClock(p.restSec)} × ${p.rounds}" +
                                    if (p.sets > 1) " · ${p.sets} SETS" else ""
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(formatClock(config.totalSec()), fontSize = 26.sp,
                            fontWeight = FontWeight.Black, fontFeatureSettings = "tnum")
                        MicroLabel("Total")
                    }
                    Spacer(Modifier.width(12.dp))
                    if (p.custom) IconButton(onClick = { vm.deletePreset(p.id) }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete ${p.name}")
                    }
                    Box(Modifier.size(60.dp).clip(SlabShape).background(Pulse)
                        .clickable(role = Role.Button) { onPlay(p.name, config) }
                        .semantics { contentDescription = "Start ${p.name}" },
                        contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = Ink,
                            modifier = Modifier.size(32.dp))
                    }
                }
            }
        }
        item {
            GhostButton(if (showCustom) "Hide custom builder" else "+ Build custom interval",
                Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.secondary, height = 60.dp,
                onClick = { showCustom = !showCustom })
        }
        if (showCustom) item {
            Slab(Modifier.fillMaxWidth(), accent = Pulse) {
                Column(Modifier.padding(start = 20.dp, end = 16.dp, top = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("CUSTOM INTERVAL", style = MaterialTheme.typography.titleLarge)
                    ChipRow(IntervalMode.values().map { it.name }, mode.name) { picked ->
                        mode = IntervalMode.valueOf(picked)
                        when (mode) {
                            IntervalMode.TABATA -> { work = 20; rest = 10; rounds = 8 }
                            IntervalMode.EMOM -> { work = 40; rest = 20; rounds = 10 }
                            IntervalMode.AMRAP -> { work = 720; rest = 0; rounds = 1 }
                            IntervalMode.CUSTOM -> { work = 40; rest = 20; rounds = 8 }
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
                        GhostButton("Save preset", Modifier.weight(1f), height = 60.dp, onClick = {
                            vm.addPreset(IntervalPreset(
                                name = customName.ifBlank { "${mode.name} ${formatClock(work)}/${formatClock(rest)} ×$rounds" },
                                mode = mode.name, workSec = work, restSec = rest, rounds = rounds,
                                sets = sets, setRestSec = setRest, custom = true))
                            customName = ""
                        })
                        VoltButton("Start", Modifier.weight(1f), color = MaterialTheme.colorScheme.secondary, height = 60.dp,
                            showPlay = true,
                            onClick = { onPlay(customName.ifBlank { "Custom interval" }, config) })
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

    // Phase floods the screen: work = cyan, rest = carbon/amber, ready = volt.
    val flood by animateColorAsState(when (state.phase) {
        Phase.WORK -> Pulse
        Phase.READY -> Volt
        Phase.DONE -> Volt
        else -> Ink
    }, tween(400), label = "flood")
    val onFlood = if (state.phase == Phase.REST || state.phase == Phase.SET_REST)
        Color(0xFFF4F7EC) else Ink
    val label = when (state.phase) {
        Phase.READY -> "Get ready"
        Phase.WORK -> if (config.mode == IntervalMode.AMRAP) "AMRAP" else "Work"
        Phase.REST -> "Rest"
        Phase.SET_REST -> "Set rest"
        Phase.DONE -> "Done"
    }
    val accent = when (state.phase) {
        Phase.REST, Phase.SET_REST -> RestAmber
        else -> Ink
    }

    Column(Modifier.fillMaxSize().background(flood).padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(name.uppercase(), fontSize = 20.sp, fontWeight = FontWeight.Black,
                    color = onFlood, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    when (config.mode) {
                        IntervalMode.AMRAP -> "TAP + ROUND EACH FINISHED ROUND"
                        IntervalMode.EMOM -> "MINUTE ${state.round} OF ${config.rounds}"
                        else -> "ROUND ${state.round} OF ${config.rounds}" +
                            if (config.sets > 1) " · SET ${state.set} OF ${config.sets}" else ""
                    },
                    style = MaterialTheme.typography.labelSmall, color = onFlood.copy(alpha = 0.75f))
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(formatClock(state.elapsedSec), fontSize = 24.sp,
                    fontWeight = FontWeight.Black, color = onFlood, fontFeatureSettings = "tnum")
                Text("OF ${formatClock(config.totalSec())}",
                    style = MaterialTheme.typography.labelSmall, color = onFlood.copy(alpha = 0.75f))
            }
        }
        Spacer(Modifier.height(14.dp))
        if (config.mode != IntervalMode.AMRAP) {
            RoundPips(config.rounds, state.round, onFlood,
                trackColor = onFlood.copy(alpha = 0.3f))
        }
        Spacer(Modifier.weight(1f))
        MicroLabel(label, accent)
        Text(if (state.phase == Phase.DONE) "✓" else formatClock(state.secondsLeftInPhase),
            fontSize = 150.sp, lineHeight = 152.sp, fontWeight = FontWeight.Black,
            letterSpacing = (-4).sp, color = onFlood, fontFeatureSettings = "tnum", maxLines = 1,
            modifier = Modifier.semantics {
                contentDescription = "$label, ${state.secondsLeftInPhase} seconds remaining"
            })
        if (config.mode == IntervalMode.AMRAP) {
            Text("${state.amrapRounds} ROUNDS DONE", fontSize = 22.sp,
                fontWeight = FontWeight.Black, color = onFlood)
            Spacer(Modifier.height(12.dp))
            VoltButton("+ Round", Modifier.fillMaxWidth(), color = Ink, contentColor = Pulse,
                height = 68.dp, onClick = { engine.addAmrapRound(); state = engine.state })
        }
        Spacer(Modifier.weight(1f))
        if (state.phase != Phase.DONE) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                VoltButton(
                    if (state.running) "Pause" else if (state.elapsedSec == 0) "Start" else "Resume",
                    Modifier.weight(1.4f), color = onFlood, contentColor = flood, height = 72.dp,
                    onClick = {
                        if (state.running) {
                            accumulatedMs += android.os.SystemClock.elapsedRealtime() - runningSinceMs
                            engine.pause()
                        } else {
                            if (startedAt == 0L) startedAt = System.currentTimeMillis()
                            runningSinceMs = android.os.SystemClock.elapsedRealtime()
                            engine.start()
                        }
                        state = engine.state
                    })
                GhostButton("Skip", Modifier.weight(1f), color = onFlood, height = 72.dp,
                    onClick = {
                        val cues = engine.skip(); state = engine.state
                        accumulatedMs = engine.state.elapsedSec * 1000L
                        if (state.running) runningSinceMs = android.os.SystemClock.elapsedRealtime()
                        playCues(cues)
                        logIfDone()
                    })
            }
            Spacer(Modifier.height(10.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GhostButton("Reset", Modifier.weight(1f), color = onFlood, height = 56.dp,
                onClick = {
                    engine.reset(); state = engine.state; logged = false; startedAt = 0
                    accumulatedMs = 0; runningSinceMs = 0
                })
            GhostButton("Close", Modifier.weight(1f), color = onFlood, height = 56.dp,
                onClick = onDone)
        }
        Spacer(Modifier.height(8.dp))
        Text("Audio + haptic cues at every change. Runs the same on your watch.",
            style = MaterialTheme.typography.bodySmall, color = onFlood.copy(alpha = 0.75f))
    }
}
