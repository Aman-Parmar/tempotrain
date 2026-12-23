package com.singhsec.tempotrain.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.ui.Modifier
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
                        if (overlay == null) NavigationBar {
                            for (t in Tab.values()) {
                                NavigationBarItem(
                                    selected = tab == t,
                                    onClick = { tab = t },
                                    icon = { Icon(t.icon, contentDescription = t.label) },
                                    label = { Text(t.label) }
                                )
                            }
                        }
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
                                TextButton(onClick = {
                                    overlay = when {
                                        o.pickForSession -> Overlay.Session
                                        o.pickForRoutineId != null ->
                                            vm.routines.value.firstOrNull { it.id == o.pickForRoutineId }
                                                ?.let { Overlay.RoutineDetail(it) }
                                        else -> null
                                    }
                                }) { Text("← Back") }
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
                                TextButton(onClick = { overlay = null }) { Text("← Back") }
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

@Composable
private fun OnboardingScreen(vm: AppViewModel) {
    var goal by remember { mutableStateOf("Build strength") }
    var equipment by remember { mutableStateOf("Full gym") }
    var experience by remember { mutableStateOf("Intermediate") }
    var unit by remember { mutableStateOf("kg") }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Spacer(Modifier.height(24.dp))
        Text("TempoTrain", style = MaterialTheme.typography.displayLarge, fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.primary)
        Text("Strength + interval training where your watch runs the workout. " +
            "No account, no ads, no server — everything stays on your devices.",
            style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                OnboardingChoice("Your goal", listOf("Build strength", "Build muscle", "Conditioning"), goal) { goal = it }
                OnboardingChoice("Equipment", listOf("Full gym", "Dumbbells", "Bodyweight"), equipment) { equipment = it }
                OnboardingChoice("Experience", listOf("Beginner", "Intermediate", "Advanced"), experience) { experience = it }
                OnboardingChoice("Units", listOf("kg", "lb"), unit) { unit = it }
            }
        }
        Text("We'll set up Push / Pull / Leg starter routines you can edit. " +
            "Pair a Wear OS watch to log sets and run intervals from your wrist.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(DISCLAIMER, style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Button(onClick = {
            vm.updateSettings { it.copy(onboarded = true, goal = goal, equipment = equipment,
                experience = experience, unit = unit) }
        }, modifier = Modifier.fillMaxWidth()) { Text("Start training") }
    }
}

@Composable
private fun OnboardingChoice(label: String, options: List<String>, selected: String, onSelect: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (o in options) {
                FilterChip(selected = o == selected, onClick = { onSelect(o) }, label = { Text(o) })
            }
        }
    }
}
