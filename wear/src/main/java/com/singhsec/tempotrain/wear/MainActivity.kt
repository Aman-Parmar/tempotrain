package com.singhsec.tempotrain.wear

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material.Button
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.Colors
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.PositionIndicator
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.Switch
import androidx.wear.compose.material.Text
import androidx.wear.compose.material.TimeText
import androidx.wear.compose.material.Typography
import androidx.wear.compose.material.ToggleChip
import com.singhsec.tempotrain.wear.data.WatchPrefs
import com.singhsec.tempotrain.wear.data.WatchRoutine
import com.singhsec.tempotrain.wear.data.WatchSync
import com.singhsec.tempotrain.wear.domain.IntervalConfig
import com.singhsec.tempotrain.wear.domain.IntervalEngine
import com.singhsec.tempotrain.wear.domain.Phase
import com.singhsec.tempotrain.wear.domain.formatClock
import com.singhsec.tempotrain.wear.health.HeartRateMonitor
import com.singhsec.tempotrain.wear.sync.WatchSender
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

val Barlow = FontFamily(
    Font(R.font.barlow_semibold, FontWeight.SemiBold),
    Font(R.font.barlow_bold, FontWeight.Bold)
)
val BarlowCondensed = FontFamily(
    Font(R.font.barlow_condensed_semibold, FontWeight.SemiBold),
    Font(R.font.barlow_condensed_bold, FontWeight.Bold)
)
val WearTypography = Typography(
    display1 = TextStyle(fontFamily = BarlowCondensed, fontSize = 34.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
    title1 = TextStyle(fontFamily = Barlow, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
    title2 = TextStyle(fontFamily = Barlow, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
    title3 = TextStyle(fontFamily = Barlow, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
    body1 = TextStyle(fontFamily = Barlow, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
    body2 = TextStyle(fontFamily = Barlow, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
    button = TextStyle(fontFamily = Barlow, fontSize = 14.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
    caption1 = TextStyle(fontFamily = Barlow, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
    caption2 = TextStyle(fontFamily = Barlow, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp, fontFeatureSettings = "tnum"),
    caption3 = TextStyle(fontFamily = Barlow, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum")
)

private val Volt = Color(0xFFC8FF00)
private val Amber = Color(0xFFFFB300)
private val Pulse = Color(0xFF00E5FF)
private val Ink = Color(0xFF101210)

internal sealed interface Screen {
    data object Home : Screen
    data object Routines : Screen
    data class Workout(val routine: WatchRoutine) : Screen
    data object Intervals : Screen
    data class IntervalPlayer(val config: IntervalConfig) : Screen
    data object Settings : Screen
}

open class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val startNext = this is QuickStartActivity ||
            intent?.getBooleanExtra(EXTRA_START_NEXT, false) == true
        setContent { WearApp(startNextWorkout = startNext) }
    }

    companion object { const val EXTRA_START_NEXT = "start_next_workout" }
}

/** Tile entry point: opens straight into the next workout, not home. */
class QuickStartActivity : MainActivity()

/**
 * First screen on launch: an in-progress workout always resumes; a Tile
 * tap starts the next workout; otherwise home.
 */
internal fun initialScreen(
    sync: WatchSync, active: WatchActiveWorkout?, startNextWorkout: Boolean
): Screen {
    if (active != null) {
        sync.routines.firstOrNull { it.name == active.routineName }
            ?.let { return Screen.Workout(it) }
    }
    if (startNextWorkout) {
        val next = sync.routines.firstOrNull { it.name == sync.nextWorkout }
            ?: sync.routines.firstOrNull()
        if (next != null) return Screen.Workout(next)
    }
    return Screen.Home
}

/** Next superset partner exercise after [exerciseIdx], or null. */
internal fun supersetPartnerName(routine: WatchRoutine, exerciseIdx: Int): String? {
    val plan = routine.items.getOrNull(exerciseIdx) ?: return null
    if (plan.superset.isBlank()) return null
    val partners = routine.items.filter { it.superset == plan.superset }
    if (partners.size < 2) return null
    val slot = partners.indexOf(plan)
    return partners.getOrNull(slot + 1)?.exercise
}

fun buzz(context: Context, pattern: LongArray) {
    try {
        val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= 31) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION") context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        vibrator?.vibrate(VibrationEffect.createWaveform(pattern, -1))
    } catch (_: Exception) { }
}

@Composable
private fun KeepScreenOn() {
    val context = LocalContext.current
    androidx.compose.runtime.DisposableEffect(Unit) {
        val window = (context as? android.app.Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }
}

@Composable
fun WearApp(startNextWorkout: Boolean = false) {
    val context = LocalContext.current
    var sync by remember { mutableStateOf(WatchPrefs.load(context)) }
    var screen by remember {
        mutableStateOf<Screen>(
            initialScreen(sync, ActiveWorkoutStore.load(context), startNextWorkout))
    }
    var hrEnabled by remember { mutableStateOf(WatchPrefs.heartRateEnabled(context)) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        sync = WatchPrefs.load(context)
        scope.launch { WatchSender.retryUnsynced(context) }
    }
    MaterialTheme(colors = Colors(primary = Volt, secondary = Amber, background = Ink, surface = Color(0xFF171A16)), typography = WearTypography) {
        Scaffold(timeText = { TimeText() }) {
            Box(Modifier.fillMaxSize().background(Ink)) {
                when (val s = screen) {
                    is Screen.Home -> HomeScreen(sync,
                        onRoutines = { screen = Screen.Routines },
                        onIntervals = { screen = Screen.Intervals },
                        onSettings = { screen = Screen.Settings },
                        onQuickStart = {
                            val next = sync.routines.firstOrNull { it.name == sync.nextWorkout }
                                ?: sync.routines.firstOrNull()
                            if (next != null) screen = Screen.Workout(next)
                        })
                    is Screen.Routines -> RoutineListScreen(sync,
                        onPick = { screen = Screen.Workout(it) },
                        onBack = { screen = Screen.Home })
                    is Screen.Workout -> WorkoutScreen(s.routine, sync.isPro, hrEnabled, sync.unit) {
                        screen = Screen.Home; sync = WatchPrefs.load(context)
                    }
                    is Screen.Intervals -> IntervalListScreen(
                        onPick = { screen = Screen.IntervalPlayer(it) },
                        onBack = { screen = Screen.Home })
                    is Screen.IntervalPlayer -> IntervalPlayerScreen(s.config, hrEnabled) {
                        screen = Screen.Intervals
                    }
                    is Screen.Settings -> SettingsScreen(hrEnabled, onToggleHr = { enabled ->
                        hrEnabled = enabled; WatchPrefs.setHeartRateEnabled(context, enabled)
                    }, onBack = { screen = Screen.Home })
                }
            }
        }
    }
}

@Composable
private fun HomeScreen(
    sync: WatchSync, onRoutines: () -> Unit, onIntervals: () -> Unit,
    onSettings: () -> Unit, onQuickStart: () -> Unit
) {
    val listState = rememberScalingLazyListState()
    Box(Modifier.fillMaxSize()) {
        ScalingLazyColumn(state = listState, modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally) {
            item {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(top = 28.dp)) {
                    Text("TEMPOTRAIN", color = Volt, fontSize = 13.sp,
                        fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                    Text("NEXT", color = Color(0xFFA8ADA3), fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold, letterSpacing = 2.sp)
                    Text(sync.nextWorkout.uppercase(), fontFamily = BarlowCondensed, fontSize = 30.sp, lineHeight = 32.sp,
                        fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
                    Text(
                        if (sync.streak > 0) "${sync.streak}-DAY STREAK" else "READY TO TRAIN",
                        color = Volt, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.sp)
                    if (!sync.fromPhone) Text("Starter routines — syncs with phone when paired",
                        color = Color(0xFFA8ADA3), fontSize = 11.sp, textAlign = TextAlign.Center)
                }
            }
            item { Chip(onClick = onQuickStart, label = { Text("Start ${sync.nextWorkout}") },
                colors = ChipDefaults.primaryChipColors(), modifier = Modifier.fillMaxWidth(0.9f)) }
            item { Chip(onClick = onRoutines, label = { Text("Routines") },
                modifier = Modifier.fillMaxWidth(0.9f)) }
            item { Chip(onClick = onIntervals, label = { Text("Intervals") },
                secondaryLabel = { Text("Tabata · EMOM · AMRAP") }, modifier = Modifier.fillMaxWidth(0.9f)) }
            item { Chip(onClick = onSettings, label = { Text("Settings") },
                modifier = Modifier.fillMaxWidth(0.9f)) }
        }
        PositionIndicator(scalingLazyListState = listState)
    }
}

@Composable
private fun RoutineListScreen(sync: WatchSync, onPick: (WatchRoutine) -> Unit, onBack: () -> Unit) {
    val listState = rememberScalingLazyListState()
    Box(Modifier.fillMaxSize()) {
        ScalingLazyColumn(state = listState, modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally) {
            item { Text("Routines", fontSize = 18.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 28.dp)) }
            items(sync.routines) { r ->
                Chip(onClick = { onPick(r) }, label = { Text(r.name) },
                    secondaryLabel = { Text("${r.items.size} exercises" +
                        if (r.dayLabel.isNotBlank()) " · ${r.dayLabel}" else "") },
                    modifier = Modifier.fillMaxWidth(0.9f))
            }
            item { Chip(onClick = onBack, label = { Text("← Back") }, modifier = Modifier.fillMaxWidth(0.9f)) }
        }
        PositionIndicator(scalingLazyListState = listState)
    }
}

internal data class LoggedSet(val exercise: String, val set: Int, val weightKg: Double, val reps: Int,
                             val completedAt: Long = System.currentTimeMillis())

@Composable
private fun WorkoutScreen(routine: WatchRoutine, isPro: Boolean, hrEnabled: Boolean,
                          unit: String = "kg", onDone: () -> Unit) {
    KeepScreenOn()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // Restore an in-progress workout after process death (same routine only).
    val restored = remember {
        ActiveWorkoutStore.load(context)?.takeIf { it.routineName == routine.name }
    }
    var exerciseIdx by remember {
        mutableIntStateOf((restored?.exerciseIdx ?: 0)
            .coerceIn(0, maxOf(0, routine.items.lastIndex)))
    }
    var setIdx by remember { mutableIntStateOf(restored?.setIdx ?: 1) }
    var weight by remember {
        mutableStateOf(restored?.weightKg ?: routine.items.firstOrNull()?.weightKg ?: 20.0)
    }
    var reps by remember {
        mutableIntStateOf(restored?.reps ?: routine.items.firstOrNull()?.repBottom ?: 8)
    }
    var restLeft by remember { mutableIntStateOf(0) }
    var restEndsAtMs by remember { mutableStateOf(0L) }
    fun startRest(sec: Int) {
        restLeft = sec
        restEndsAtMs = if (sec > 0) android.os.SystemClock.elapsedRealtime() + sec * 1000L else 0L
    }
    var finished by remember { mutableStateOf(false) }
    val logged = remember {
        mutableStateListOf<LoggedSet>().apply { restored?.let { addAll(it.logged) } }
    }
    val startedAt = remember { restored?.startedAt ?: System.currentTimeMillis() }
    // Persist on every change so process death loses nothing logged.
    LaunchedEffect(exerciseIdx, setIdx, weight, reps, logged.size, finished) {
        if (finished) ActiveWorkoutStore.save(context, null)
        else ActiveWorkoutStore.save(context, WatchActiveWorkout(
            routine.name, startedAt, exerciseIdx, setIdx, weight, reps, logged.toList()))
    }
    fun finishAndSave() {
        ActiveWorkoutStore.save(context, null)
        if (logged.isNotEmpty()) {
            val payload = buildPayload(routine.name, startedAt, logged)
            scope.launch { WatchSender.saveAndSend(context, routine.name, startedAt, payload) }
        }
        finished = true
    }
    val heartRate = rememberHeartRate(hrEnabled)

    LaunchedEffect(restEndsAtMs) {
        var lastShown = restLeft
        while (restEndsAtMs > 0) {
            val remainingMs = restEndsAtMs - android.os.SystemClock.elapsedRealtime()
            if (remainingMs <= 0) {
                restLeft = 0; restEndsAtMs = 0
                buzz(context, longArrayOf(0, 250, 100, 250))
                break
            }
            val shown = ((remainingMs + 999) / 1000).toInt()
            if (shown != lastShown) {
                lastShown = shown
                restLeft = shown
                if (shown in 1..3) buzz(context, longArrayOf(0, 60))
            }
            delay(200)
        }
    }

    if (finished) {
        Column(Modifier.fillMaxSize().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center) {
            Text("✓ Done", color = Volt, fontFamily = BarlowCondensed, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
            Text("${routine.name} · ${logged.size} sets", textAlign = TextAlign.Center)
            Text("Saved on watch; syncs to phone automatically.", fontSize = 12.sp,
                color = Color(0xFFA8ADA3), textAlign = TextAlign.Center)
            Spacer(Modifier.height(12.dp))
            Chip(onClick = onDone, label = { Text("Home") })
        }
        return
    }

    val plan = routine.items.getOrNull(exerciseIdx)
    if (plan == null) { finished = true; return }

    if (restLeft > 0) {
        Column(Modifier.fillMaxSize().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center) {
            Text("REST", color = Amber, fontSize = 15.sp, fontWeight = FontWeight.Black,
                letterSpacing = 3.sp)
            Text(formatClock(restLeft), color = Amber, fontFamily = BarlowCondensed, fontSize = 76.sp, lineHeight = 78.sp,
                fontWeight = FontWeight.Black)
            Text("Next: ${plan.exercise} set $setIdx", fontSize = 13.sp, textAlign = TextAlign.Center)
            if (heartRate != null) Text("HR $heartRate bpm", color = Color(0xFFFF5A48), fontSize = 14.sp)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth(0.92f)) {
                Chip(onClick = { startRest(maxOf(0, restLeft - 15)) }, label = { Text("-15s", fontSize = 13.sp) },
                    colors = ChipDefaults.secondaryChipColors(), modifier = Modifier.weight(1f))
                Chip(onClick = { startRest(restLeft + 15) }, label = { Text("+15s", fontSize = 13.sp) },
                    colors = ChipDefaults.secondaryChipColors(), modifier = Modifier.weight(1f))
                Chip(onClick = { restLeft = 0; restEndsAtMs = 0 }, label = { Text("Skip", fontSize = 13.sp) },
                    colors = ChipDefaults.primaryChipColors(), modifier = Modifier.weight(1f))
            }
        }
        return
    }

    val listState = rememberScalingLazyListState()
    Box(Modifier.fillMaxSize()) {
        ScalingLazyColumn(state = listState, modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally) {
            item {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(top = 26.dp)) {
                    Text("${exerciseIdx + 1}/${routine.items.size} · Set $setIdx/${plan.sets}" +
                        if (plan.superset.isNotBlank()) " · Superset ${plan.superset}" else "",
                        fontSize = 12.sp, color = Color(0xFFA8ADA3))
                    Text(plan.exercise.uppercase(), fontFamily = BarlowCondensed, fontSize = 22.sp, lineHeight = 24.sp,
                        fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
                    supersetPartnerName(routine, exerciseIdx)?.let { partner ->
                        Text("Superset ${plan.superset} · then $partner",
                            fontSize = 12.sp, color = Volt, textAlign = TextAlign.Center)
                    }
                    Text("Target ${plan.repBottom}–${plan.repTop} reps" +
                        if (isPro && plan.weightKg > 0) " · Pro target ${trimNum(displayWeight(plan.weightKg, unit))} $unit" else "",
                        fontSize = 12.sp, color = Volt)
                    if (heartRate != null) Text("HR $heartRate bpm", color = Color(0xFFFF5A48), fontSize = 13.sp)
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val stepKg = if (unit == "lb") 5.0 * 0.45359237 else 2.5
                    Button(onClick = { weight = maxOf(0.0, weight - stepKg) },
                        modifier = Modifier.size(52.dp)) { Text("−") }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(trimNum(displayWeight(weight, unit)), fontFamily = BarlowCondensed, fontSize = 36.sp, fontWeight = FontWeight.Black)
                        Text(unit, fontSize = 11.sp, color = Color(0xFFA8ADA3))
                    }
                    Button(onClick = { weight = minOf(2000.0, weight + stepKg) },
                        modifier = Modifier.size(52.dp)) { Text("+") }
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { reps = maxOf(0, reps - 1) },
                        modifier = Modifier.size(52.dp)) { Text("−") }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("$reps", fontFamily = BarlowCondensed, fontSize = 36.sp, fontWeight = FontWeight.Black)
                        Text("reps", fontSize = 11.sp, color = Color(0xFFA8ADA3))
                    }
                    Button(onClick = { reps = minOf(1000, reps + 1) }, modifier = Modifier.size(52.dp)) { Text("+") }
                }
            }
            item {
                Chip(onClick = {
                    logged.add(LoggedSet(plan.exercise, setIdx, weight, reps))
                    buzz(context, longArrayOf(0, 90))
                    val lastSet = setIdx >= plan.sets
                    val lastExercise = exerciseIdx >= routine.items.lastIndex
                    when {
                        lastSet && lastExercise -> {
                            ActiveWorkoutStore.save(context, null)
                            val payload = buildPayload(routine.name, startedAt, logged)
                            scope.launch { WatchSender.saveAndSend(context, routine.name, startedAt, payload) }
                            buzz(context, longArrayOf(0, 250, 100, 250, 100, 400))
                            finished = true
                        }
                        lastSet -> {
                            exerciseIdx += 1; setIdx = 1
                            val next = routine.items[exerciseIdx]
                            weight = next.weightKg; reps = next.repBottom
                            startRest(plan.restSec)
                        }
                        else -> { setIdx += 1; startRest(plan.restSec) }
                    }
                }, label = { Text("✓ Log set") }, colors = ChipDefaults.primaryChipColors(),
                    modifier = Modifier.fillMaxWidth(0.9f))
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip(onClick = {
                        if (exerciseIdx < routine.items.lastIndex) {
                            exerciseIdx += 1; setIdx = 1
                            val next = routine.items[exerciseIdx]
                            weight = next.weightKg; reps = next.repBottom
                        } else finishAndSave() // skipping the last exercise ends the workout
                    }, label = { Text("Skip exercise") })
                    Chip(onClick = { finishAndSave() }, label = { Text("Finish") })
                }
            }
        }
        PositionIndicator(scalingLazyListState = listState)
    }
}

internal fun displayWeight(kg: Double, unit: String): Double =
    if (!kg.isFinite()) 0.0 else if (unit == "lb") kg / 0.45359237 else kg

internal fun trimNum(v: Double): String = when {
    !v.isFinite() -> "0"
    v == v.toInt().toDouble() -> v.toInt().toString()
    // Locale.ROOT: a comma-decimal locale must not leak into labels/payloads.
    else -> String.format(Locale.ROOT, "%.1f", v)
}

internal fun jsonQuote(s: String): String {
    val sb = StringBuilder("\"")
    for (c in s) when {
        c == '"' -> sb.append("\\\"")
        c == '\\' -> sb.append("\\\\")
        c == '\n' -> sb.append("\\n")
        c == '\r' -> sb.append("\\r")
        c == '\t' -> sb.append("\\t")
        c < ' ' -> sb.append(String.format(Locale.ROOT, "\\u%04x", c.code))
        else -> sb.append(c)
    }
    return sb.append("\"").toString()
}

/**
 * Watch -> phone session payload. Deliberately carries no heart-rate field:
 * HR is live-display only, never stored or synced.
 */
internal fun buildPayload(
    name: String, startedAt: Long, sets: List<LoggedSet>,
    id: String = java.util.UUID.randomUUID().toString(),
    endedAt: Long = System.currentTimeMillis()
): String {
    val items = sets.joinToString(",") {
        val weightKg = if (it.weightKg.isFinite()) it.weightKg.coerceIn(0.0, 2000.0) else 0.0
        "{\"exercise\":${jsonQuote(it.exercise)},\"set\":${it.set.coerceAtLeast(1)}," +
            "\"weightKg\":$weightKg,\"reps\":${it.reps.coerceIn(0, 1000)}," +
            "\"completedAt\":${it.completedAt}}"
    }
    return "{\"id\":${jsonQuote(id)},\"name\":${jsonQuote(name)}," +
        "\"startedAt\":$startedAt,\"endedAt\":$endedAt,\"sets\":[$items]}"
}

/** Interval sessions log as one set; AMRAP reps are the rounds completed. No HR field. */
internal fun buildIntervalPayload(
    config: IntervalConfig, startedAt: Long, amrapRounds: Int,
    id: String = java.util.UUID.randomUUID().toString(),
    endedAt: Long = System.currentTimeMillis()
): String {
    val reps = (if (config.amrap) amrapRounds else config.rounds).coerceAtLeast(0)
    return "{\"id\":${jsonQuote(id)},\"name\":${jsonQuote(config.name)}," +
        "\"startedAt\":$startedAt,\"endedAt\":$endedAt,\"sets\":[{\"exercise\":${jsonQuote(config.name)}," +
        "\"set\":1,\"weightKg\":0,\"reps\":$reps,\"completedAt\":$endedAt}]}"
}

@Composable
private fun rememberHeartRate(enabled: Boolean): Int? {
    val context = LocalContext.current
    var bpm by remember { mutableStateOf<Int?>(null) }
    val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.BODY_SENSORS) ==
        PackageManager.PERMISSION_GRANTED
    LaunchedEffect(enabled, granted) {
        if (enabled && granted) {
            HeartRateMonitor.flow(context).collect { bpm = if (it > 0) it else null }
        } else bpm = null
    }
    return bpm
}

internal val intervalPresets = listOf(
    IntervalConfig("Tabata Classic", 20, 10, 8),
    IntervalConfig("Tabata ×2 Sets", 20, 10, 8, sets = 2, setRestSec = 60),
    IntervalConfig("EMOM 10", 40, 20, 10),
    IntervalConfig("EMOM 20", 45, 15, 20),
    IntervalConfig("AMRAP 12", 720, 0, 1, amrap = true),
    IntervalConfig("HIIT 40/20", 40, 20, 10),
    IntervalConfig("Sprint 30/30", 30, 30, 10)
)

@Composable
private fun IntervalListScreen(onPick: (IntervalConfig) -> Unit, onBack: () -> Unit) {
    val listState = rememberScalingLazyListState()
    Box(Modifier.fillMaxSize()) {
        ScalingLazyColumn(state = listState, modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally) {
            item { Text("Intervals", fontSize = 18.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 28.dp)) }
            items(intervalPresets) { c ->
                Chip(onClick = { onPick(c) }, label = { Text(c.name) },
                    secondaryLabel = {
                        Text(if (c.amrap) formatClock(c.workSec)
                            else "${formatClock(c.workSec)}/${formatClock(c.restSec)} × ${c.rounds}")
                    }, modifier = Modifier.fillMaxWidth(0.9f))
            }
            item { Chip(onClick = onBack, label = { Text("← Back") }, modifier = Modifier.fillMaxWidth(0.9f)) }
        }
        PositionIndicator(scalingLazyListState = listState)
    }
}

@Composable
private fun IntervalPlayerScreen(config: IntervalConfig, hrEnabled: Boolean, onDone: () -> Unit) {
    KeepScreenOn()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val engine = remember { IntervalEngine(config) }
    var state by remember { mutableStateOf(engine.state) }
    var logged by remember { mutableStateOf(false) }
    var startedAt by remember { mutableStateOf(0L) }
    var accumulatedMs by remember { mutableStateOf(0L) }
    var runningSinceMs by remember { mutableStateOf(0L) }
    val heartRate = rememberHeartRate(hrEnabled)

    fun logIfDone() {
        if (engine.state.phase == Phase.DONE && !logged) {
            logged = true
            val start = if (startedAt > 0) startedAt else System.currentTimeMillis()
            val payload = buildIntervalPayload(config, start, engine.state.amrapRounds)
            scope.launch { WatchSender.saveAndSend(context, config.name, start, payload) }
        }
    }
    fun playCues(cues: List<IntervalEngine.Cue>) {
        when {
            IntervalEngine.Cue.FINISH in cues -> buzz(context, longArrayOf(0, 300, 100, 300, 100, 500))
            IntervalEngine.Cue.PHASE_CHANGE in cues -> buzz(context, longArrayOf(0, 180, 80, 180))
            IntervalEngine.Cue.COUNTDOWN_BEEP in cues -> buzz(context, longArrayOf(0, 60))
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
        Phase.READY -> "GET READY" to Volt
        Phase.WORK -> (if (config.amrap) "AMRAP" else "WORK") to Pulse
        Phase.REST -> "REST" to Amber
        Phase.SET_REST -> "SET REST" to Amber
        Phase.DONE -> "DONE" to Volt
    }
    val flood = when (state.phase) {
        Phase.WORK -> Pulse
        Phase.READY, Phase.DONE -> Volt
        else -> Ink
    }
    val onFlood = if (flood == Ink) Color(0xFFF2F0E6) else Ink
    Column(Modifier.fillMaxSize().background(flood).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center) {
        Text(config.name.uppercase(), fontSize = 14.sp, fontWeight = FontWeight.Black,
            color = onFlood, textAlign = TextAlign.Center)
        Text(label, color = if (flood == Ink) color else onFlood, fontSize = 16.sp,
            fontWeight = FontWeight.Black, letterSpacing = 3.sp)
        Text(if (state.phase == Phase.DONE) "✓" else formatClock(state.secondsLeft),
            color = onFlood, fontFamily = BarlowCondensed, fontSize = 76.sp, lineHeight = 78.sp, fontWeight = FontWeight.Black)
        Text(
            if (config.amrap) "Rounds: ${state.amrapRounds}"
            else "Round ${state.round}/${config.rounds}" +
                if (config.sets > 1) " · Set ${state.set}/${config.sets}" else "",
            fontSize = 13.sp, color = onFlood.copy(alpha = 0.8f), fontWeight = FontWeight.Bold)
        if (heartRate != null) Text("HR $heartRate bpm", color = Color(0xFFFF5A48), fontSize = 14.sp)
        Spacer(Modifier.height(10.dp))
        if (config.amrap && state.phase == Phase.WORK) {
            Chip(onClick = { engine.addAmrapRound(); state = engine.state },
                label = { Text("+ Round") }, colors = ChipDefaults.primaryChipColors())
            Spacer(Modifier.height(8.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (state.phase != Phase.DONE) {
                Chip(onClick = {
                    if (state.running) {
                        accumulatedMs += android.os.SystemClock.elapsedRealtime() - runningSinceMs
                        engine.pause()
                    } else {
                        if (startedAt == 0L) startedAt = System.currentTimeMillis()
                        runningSinceMs = android.os.SystemClock.elapsedRealtime()
                        engine.start()
                    }
                    state = engine.state
                }, label = { Text(if (state.running) "Pause" else "Start") },
                    colors = ChipDefaults.primaryChipColors())
                Chip(onClick = {
                    val cues = engine.skip(); state = engine.state
                    accumulatedMs = engine.state.elapsedSec * 1000L
                    if (state.running) runningSinceMs = android.os.SystemClock.elapsedRealtime()
                    playCues(cues)
                    logIfDone() // skipping the final phase still logs the session
                }, label = { Text("Skip") })
            } else {
                Chip(onClick = onDone, label = { Text("Done") },
                    colors = ChipDefaults.primaryChipColors())
            }
            Chip(onClick = onDone, label = { Text("Close") })
        }
    }
}

@Composable
private fun SettingsScreen(hrEnabled: Boolean, onToggleHr: (Boolean) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    var permissionGranted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.BODY_SENSORS) ==
            PackageManager.PERMISSION_GRANTED)
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        permissionGranted = granted
        onToggleHr(granted)
    }
    val listState = rememberScalingLazyListState()
    Box(Modifier.fillMaxSize()) {
        ScalingLazyColumn(state = listState, modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally) {
            item { Text("Settings", fontSize = 18.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 28.dp)) }
            item {
                ToggleChip(
                    checked = hrEnabled && permissionGranted,
                    onCheckedChange = { enabled ->
                        if (enabled && !permissionGranted) launcher.launch(Manifest.permission.BODY_SENSORS)
                        else onToggleHr(enabled)
                    },
                    label = { Text("Heart rate") },
                    secondaryLabel = { Text("Live bpm in workouts, on-watch only") },
                    toggleControl = { Switch(checked = hrEnabled && permissionGranted, onCheckedChange = null) },
                    modifier = Modifier.fillMaxWidth(0.92f)
                )
            }
            item {
                Text("Heart rate is optional and shown live on your watch only. It is not " +
                    "stored or synced anywhere — TempoTrain has no server.",
                    fontSize = 11.sp, color = Color(0xFFA8ADA3), textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 18.dp))
            }
            item {
                Text("General fitness tracking only — not medical advice.",
                    fontSize = 11.sp, color = Color(0xFFA8ADA3), textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 18.dp))
            }
            item { Chip(onClick = onBack, label = { Text("← Back") }, modifier = Modifier.fillMaxWidth(0.9f)) }
        }
        PositionIndicator(scalingLazyListState = listState)
    }
}
