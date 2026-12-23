package com.singhsec.tempotrain.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.singhsec.tempotrain.data.Routine
import com.singhsec.tempotrain.domain.IntervalConfig

private enum class Tab(val label: String, val icon: ImageVector) {
    TODAY("Today", Icons.Filled.Home),
    TRAIN("Train", Icons.Filled.FitnessCenter),
    INTERVALS("Intervals", Icons.Filled.Timer),
    PROGRESS("Progress", Icons.Filled.BarChart),
    MORE("More", Icons.Filled.MoreHoriz)
}

private sealed interface Overlay {
    data object Session : Overlay
    data class IntervalPlayer(val name: String, val config: IntervalConfig) : Overlay
    data object Paywall : Overlay
    data class RoutineDetail(val routine: Routine) : Overlay
    data class Library(val pickForRoutineId: Long?, val pickForSession: Boolean) : Overlay
    data object Tools : Overlay
}

@Composable
fun TempoTrainApp(vm: AppViewModel = viewModel()) {
    val settings by vm.settings.collectAsState()
    val message by vm.message.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    var tab by remember { mutableStateOf(Tab.TODAY) }
    var overlay by remember { mutableStateOf<Overlay?>(null) }

    val dark = when (settings.theme) {
        "light" -> false
        "system" -> isSystemInDarkTheme()
        else -> true
    }
    LaunchedEffect(message) {
        message?.let { snackbar.showSnackbar(it); vm.showMessage(null) }
    }
    BackHandler(enabled = overlay != null) { overlay = null }

    TempoTheme(dark = dark) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            if (!settings.onboarded) {
                OnboardingScreen(vm)
            } else {
                Scaffold(
                    snackbarHost = { SnackbarHost(snackbar) },
                    bottomBar = {
                        if (overlay == null) TempoNavBar(tab) { tab = it }
                    }
                ) { padding ->
                    Column(Modifier.fillMaxSize().padding(padding)) {
                        when (val o = overlay) {
                            is Overlay.Session -> SessionScreen(vm,
                                onAddExercise = { overlay = Overlay.Library(null, true) },
                                onDone = { overlay = null })
                            is Overlay.IntervalPlayer -> IntervalPlayerScreen(vm, o.name, o.config) { overlay = null }
                            is Overlay.Paywall -> PaywallScreen(vm) { overlay = null }
                            is Overlay.RoutineDetail -> RoutineDetailScreen(vm, o.routine,
                                onBack = { overlay = null },
                                onStart = { vm.startRoutine(it); overlay = Overlay.Session },
                                onAddExercise = { overlay = Overlay.Library(it, false) },
                                onPaywall = { overlay = Overlay.Paywall })
                            is Overlay.Library -> Column {
                                GhostButton("Back", Modifier.padding(start = 16.dp, top = 12.dp), height = 48.dp, onClick = {
                                    overlay = when {
                                        o.pickForSession -> Overlay.Session
                                        o.pickForRoutineId != null ->
                                            vm.routines.value.firstOrNull { it.id == o.pickForRoutineId }
                                                ?.let { Overlay.RoutineDetail(it) }
                                        else -> null
                                    }
                                })
                                LibraryScreen(vm, onPick = { exercise ->
                                    when {
                                        o.pickForRoutineId != null -> {
                                            vm.addExerciseToRoutine(o.pickForRoutineId, exercise)
                                            overlay = vm.routines.value
                                                .firstOrNull { it.id == o.pickForRoutineId }
                                                ?.let { Overlay.RoutineDetail(it) }
                                        }
                                        o.pickForSession -> {
                                            vm.addPlannedExercise(exercise)
                                            overlay = Overlay.Session
                                        }
                                        else -> overlay = null
                                    }
                                }, onPaywall = { overlay = Overlay.Paywall })
                            }
                            is Overlay.Tools -> Column {
                                GhostButton("Back", Modifier.padding(start = 16.dp, top = 12.dp), height = 48.dp, onClick = { overlay = null })
                                ToolsScreen(vm) { overlay = Overlay.Paywall }
                            }
                            null -> when (tab) {
                                Tab.TODAY -> TodayScreen(vm,
                                    onStartRoutine = { vm.startRoutine(it); overlay = Overlay.Session },
                                    onIntervals = { tab = Tab.INTERVALS },
                                    onPaywall = { overlay = Overlay.Paywall },
                                    onResume = { overlay = Overlay.Session })
                                Tab.TRAIN -> TrainScreen(vm,
                                    onOpenRoutine = { overlay = Overlay.RoutineDetail(it) },
                                    onStartRoutine = { vm.startRoutine(it); overlay = Overlay.Session },
                                    onPaywall = { overlay = Overlay.Paywall })
                                Tab.INTERVALS -> IntervalsScreen(vm) { name, config ->
                                    overlay = Overlay.IntervalPlayer(name, config)
                                }
                                Tab.PROGRESS -> ProgressScreen(vm) { overlay = Overlay.Paywall }
                                Tab.MORE -> SettingsScreen(vm,
                                    onPaywall = { overlay = Overlay.Paywall },
                                    onLibrary = { overlay = Overlay.Library(null, false) },
                                    onTools = { overlay = Overlay.Tools })
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Sharp instrument nav: volt block on the active tab, engraved labels. */
@Composable
private fun TempoNavBar(tab: Tab, onSelect: (Tab) -> Unit) {
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outline))
        Row(Modifier.fillMaxWidth().height(72.dp)) {
            for (t in Tab.values()) {
                val sel = tab == t
                val accent = if (t == Tab.INTERVALS) Pulse else Volt
                Column(
                    Modifier.weight(1f).fillMaxHeight()
                        .background(if (sel) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent)
                        .clickable(role = Role.Tab) { onSelect(t) }
                        .semantics { contentDescription = t.label },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(Modifier.width(28.dp).height(4.dp)
                        .background(if (sel) accent else Color.Transparent))
                    Spacer(Modifier.height(6.dp))
                    Icon(t.icon, contentDescription = null, modifier = Modifier.size(24.dp),
                        tint = if (sel) MaterialTheme.colorScheme.onSurface
                               else MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(3.dp))
                    Text(t.label.uppercase(), fontSize = 10.sp, fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.sp,
                        color = if (sel) MaterialTheme.colorScheme.onSurface
                                else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun OnboardingScreen(vm: AppViewModel) {
    var goal by remember { mutableStateOf("Build strength") }
    var equipment by remember { mutableStateOf("Full gym") }
    var experience by remember { mutableStateOf("Intermediate") }
    var unit by remember { mutableStateOf("kg") }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Spacer(Modifier.height(28.dp))
        SlashStrip(Volt, count = 5, height = 14.dp)
        Text("TEMPO\nTRAIN", style = MaterialTheme.typography.displayLarge)
        Text("Your watch runs the workout. Strength + intervals, no account, " +
            "no ads, no server — everything stays on your devices.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        BarbellArt(MaterialTheme.colorScheme.onSurfaceVariant,
            Modifier.fillMaxWidth().height(72.dp), plateColor = Volt)
        MicroLabel("Pick your path", Volt)
        for (g in listOf("Build strength", "Build muscle", "Conditioning")) {
            val sel = goal == g
            Slab(Modifier.fillMaxWidth(), accent = if (sel) Volt else null,
                fill = if (sel) MaterialTheme.colorScheme.surfaceVariant
                       else MaterialTheme.colorScheme.surface,
                onClick = { goal = g }) {
                Row(Modifier.padding(start = 22.dp, end = 18.dp, top = 18.dp, bottom = 18.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(g.uppercase(), style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f))
                    if (sel) Text("●", color = Volt, fontSize = 18.sp)
                }
            }
        }
        OnboardingChoice("Equipment", listOf("Full gym", "Dumbbells", "Bodyweight"), equipment) { equipment = it }
        OnboardingChoice("Experience", listOf("Beginner", "Intermediate", "Advanced"), experience) { experience = it }
        OnboardingChoice("Units", listOf("kg", "lb"), unit) { unit = it }
        Text("Push / Pull / Leg starter routines are set up for you — edit anything. " +
            "First workout in under a minute, on phone or wrist.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(DISCLAIMER, style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        VoltButton("Start training", Modifier.fillMaxWidth(), showPlay = true, onClick = {
            vm.updateSettings { it.copy(onboarded = true, goal = goal, equipment = equipment,
                experience = experience, unit = unit) }
        })
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun OnboardingChoice(label: String, options: List<String>, selected: String, onSelect: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        MicroLabel(label)
        ChipRow(options, selected, onSelect)
    }
}
