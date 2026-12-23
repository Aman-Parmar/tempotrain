package com.singhsec.tempotrain.ui

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.singhsec.tempotrain.billing.Products
import com.singhsec.tempotrain.domain.OneRepMax
import com.singhsec.tempotrain.domain.Plates
import com.singhsec.tempotrain.domain.Units
import com.singhsec.tempotrain.domain.Warmup
import com.singhsec.tempotrain.domain.WeightUnit
import com.singhsec.tempotrain.domain.formatClock
import kotlinx.coroutines.launch

const val PRIVACY_URL = "https://tempotrain.singhsec.com/tempotrain-privacy"
const val SUPPORT_URL = "https://tempotrain.singhsec.com/tempotrain-support"
const val SUPPORT_EMAIL = "support@singhsec.com"
const val DISCLAIMER =
    "TempoTrain is a general fitness tracking tool. It does not provide medical advice, " +
    "diagnosis, or treatment, and estimated 1RM and overload suggestions are estimates based " +
    "on what you log — not prescriptions. Talk to a qualified professional about your health " +
    "and training, and stop if something hurts."

@Composable
fun ToolsScreen(vm: AppViewModel, onPaywall: () -> Unit) {
    val settings by vm.settings.collectAsState()
    val isPro by vm.isPro.collectAsState()
    val unit = unitOf(settings.unit)
    var targetKg by remember { mutableStateOf(100.0) }
    var barKg by remember { mutableStateOf(if (unit == WeightUnit.KG) 20.0 else Units.lbToKg(45.0)) }
    var ormWeight by remember { mutableStateOf(80.0) }
    var ormReps by remember { mutableStateOf(5) }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            TempoHeader("Instruments")
            Spacer(Modifier.height(8.dp))
            Text("TOOLS", style = MaterialTheme.typography.displayMedium)
        }
        if (!isPro) {
            item {
                LockCard("Plate, 1RM & warm-up tools",
                    "Plate calculator, 1RM table, warm-up ramps.",
                    onPaywall)
            }
        } else {
            item { SectionTitle("Plate calculator") }
            item {
                val plan = Plates.plan(targetKg, barKg,
                    if (unit == WeightUnit.KG) Plates.KG_PLATES else Plates.LB_PLATES_KG)
                Slab(Modifier.fillMaxWidth(), accent = Volt) {
                    Column(Modifier.padding(start = 20.dp, end = 16.dp, top = 18.dp, bottom = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        PlateBarbell(plan.perSide, unit)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            NumberStepper("Target", Units.format(targetKg, unit),
                                { targetKg = maxOf(barKg, targetKg - weightStepKg(unit)) },
                                { targetKg += weightStepKg(unit) })
                            NumberStepper("Bar", Units.format(barKg, unit),
                                { barKg = maxOf(0.0, barKg - weightStepKg(unit)) },
                                { barKg += weightStepKg(unit) })
                        }
                        MicroLabel("Per side", MaterialTheme.colorScheme.primary)
                        Text(if (plan.perSide.isEmpty()) "BAR ONLY"
                            else plan.perSide.joinToString(" + ") { Units.format(it, unit) },
                            fontFamily = BarlowCondensed, fontSize = 30.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary)
                        Text("Loaded total ${Units.format(plan.achievedKg, unit)}" +
                            if (plan.remainderKg > 0.01) " (${Units.format(plan.remainderKg, unit)} short of target with these plates)" else "",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            item { SectionTitle("Estimated 1RM") }
            item {
                val epley = OneRepMax.epley(ormWeight, ormReps)
                val brzycki = OneRepMax.brzycki(ormWeight, ormReps)
                Slab(Modifier.fillMaxWidth(), accent = Volt) {
                    Column(Modifier.padding(start = 20.dp, end = 16.dp, top = 18.dp, bottom = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            NumberStepper("Weight", Units.format(ormWeight, unit),
                                { ormWeight = maxOf(0.0, ormWeight - weightStepKg(unit)) },
                                { ormWeight += weightStepKg(unit) })
                            NumberStepper("Reps", "$ormReps",
                                { ormReps = maxOf(1, ormReps - 1) }, { ormReps = minOf(20, ormReps + 1) })
                        }
                        Row(Modifier.fillMaxWidth()) {
                            Readout("Epley est.", Units.format(epley, unit).substringBefore(" "),
                                unit.label, Modifier.weight(1f), valueSize = 44)
                            Readout("Brzycki est.", Units.format(brzycki, unit).substringBefore(" "),
                                unit.label, Modifier.weight(1f), valueSize = 44)
                        }
                        Text("Estimates from standard formulas — not a tested max. Percentages of the Epley estimate:",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        for (pct in listOf(95, 90, 85, 80, 75, 70, 65, 60)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text("$pct%", Modifier.width(52.dp), fontWeight = FontWeight.ExtraBold)
                                Box(Modifier.weight(1f).height(10.dp).clip(SlabShape)
                                    .background(MaterialTheme.colorScheme.surfaceVariant)) {
                                    Box(Modifier.fillMaxWidth(pct / 100f).height(10.dp)
                                        .background(if (pct >= 85) Volt else Volt.copy(alpha = 0.45f)))
                                }
                                Spacer(Modifier.width(12.dp))
                                Text(Units.format(Units.roundToIncrement(
                                    epley * pct / 100.0, weightStepKg(unit)), unit),
                                    fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
            item { SectionTitle("Warm-up ramp") }
            item {
                Slab(Modifier.fillMaxWidth(), accent = RestAmber) {
                    Column(Modifier.padding(start = 20.dp, end = 16.dp, top = 18.dp, bottom = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        MicroLabel("For a ${Units.format(targetKg, unit)} work set", RestAmber)
                        for (w in Warmup.ramp(targetKg, barKg, weightStepKg(unit))) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(if (w.percent == 0) "BAR" else "${w.percent}%",
                                    Modifier.width(52.dp), fontWeight = FontWeight.ExtraBold)
                                Box(Modifier.weight(1f).height(12.dp).clip(SlabShape)
                                    .background(MaterialTheme.colorScheme.surfaceVariant)) {
                                    Box(Modifier.fillMaxWidth(
                                            if (targetKg > 0) (w.weightKg / targetKg).toFloat()
                                                .coerceIn(0.05f, 1f) else 0.05f)
                                        .height(12.dp).background(RestAmber))
                                }
                                Spacer(Modifier.width(12.dp))
                                Text("${Units.format(w.weightKg, unit)} × ${w.reps}",
                                    fontSize = 18.sp, fontWeight = FontWeight.Black)
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
fun PaywallScreen(vm: AppViewModel, onBack: () -> Unit) {
    val billing by vm.billingState.collectAsState()
    val isPro by vm.isPro.collectAsState()
    val context = LocalContext.current
    var selected by remember { mutableStateOf(Products.ANNUAL) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.weight(1f))
            GhostButton("Close ✕", height = 48.dp, onClick = onBack)
        }
        SlashStrip(Volt, count = 5, height = 14.dp)
        Text("TRAIN SMARTER.", fontFamily = BarlowCondensed, fontSize = 40.sp, lineHeight = 42.sp,
            fontWeight = FontWeight.Black, letterSpacing = (-1.5).sp)
        Text("Targets, charts, tools. Data stays on your devices either way.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyLarge)
        Slab(Modifier.fillMaxWidth(), accent = Volt) {
            Column(Modifier.padding(start = 20.dp, end = 16.dp, top = 14.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Row {
                    MicroLabel("Included", MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.weight(1f))
                    MicroLabel("Free")
                    Spacer(Modifier.width(28.dp))
                    MicroLabel("Pro", MaterialTheme.colorScheme.primary)
                }
                for ((feature, free) in listOf(
                    "Interval timers (Tabata / EMOM / AMRAP)" to true,
                    "Set logging + rest timer" to true,
                    "History + CSV/JSON export & import" to true,
                    "Watch logging + rest haptics" to true,
                    "4 routines" to true,
                    "Unlimited routines + custom exercises" to false,
                    "Progressive-overload targets" to false,
                    "Volume / PR charts + PR board" to false,
                    "Plate, 1RM + warm-up tools" to false,
                    "Program templates (5×5, PPL, HIIT)" to false
                )) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(feature, Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium)
                        Text(if (free) "✓" else "—", Modifier.width(44.dp),
                            fontWeight = FontWeight.Black,
                            color = if (free) MaterialTheme.colorScheme.onSurface
                                    else MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("✓", Modifier.width(36.dp), fontWeight = FontWeight.Black, color = Volt)
                    }
                }
            }
        }
        if (isPro) {
            Slab(Modifier.fillMaxWidth(), accent = Volt,
                fill = MaterialTheme.colorScheme.surfaceVariant) {
                Text("YOU'RE PRO. Everything above is unlocked — thank you.",
                    Modifier.padding(18.dp), style = MaterialTheme.typography.titleMedium,
                    color = Volt)
            }
        } else {
            PlanSlab("Annual", billing.prices[Products.ANNUAL] ?: "$34.99/yr",
                if (billing.hasTrialOffer) "${billing.annualPerMonth} billed yearly after trial."
                else "${billing.annualPerMonth} billed yearly.",
                selected = selected == Products.ANNUAL, badge = "Best value") {
                selected = Products.ANNUAL
            }
            if (selected == Products.ANNUAL && billing.hasTrialOffer) TrialTimeline()
            PlanSlab("Monthly", billing.prices[Products.MONTHLY] ?: "$5.99/mo",
                "Billed monthly. Cancel anytime in Google Play.",
                selected = selected == Products.MONTHLY) {
                selected = Products.MONTHLY
            }
            PlanSlab("Lifetime", billing.prices[Products.LIFETIME] ?: "$69.99 once",
                "One payment, Pro forever on this Google account.",
                selected = selected == Products.LIFETIME) {
                selected = Products.LIFETIME
            }
            VoltButton(
                when (selected) {
                    Products.ANNUAL -> if (billing.hasTrialOffer) "Start 7-day free trial" else "Subscribe yearly"
                    Products.MONTHLY -> "Subscribe monthly"
                    else -> "Get lifetime Pro"
                },
                Modifier.fillMaxWidth(), height = 68.dp, onClick = {
                    (context as? Activity)?.let { vm.billing.launchPurchase(it, selected) }
                })
        }
        GhostButton("Restore purchases", Modifier.fillMaxWidth(), height = 56.dp, onClick = {
            vm.billing.refresh()
            vm.showMessage("Checking Google Play for existing purchases…")
        })
        if (billing.pending) Text(
            "A purchase is pending (for example, cash payment). Pro unlocks as soon as Google Play confirms it.",
            style = MaterialTheme.typography.bodySmall, color = RestAmber)
        billing.message?.let {
            Text(it, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error)
        }
        Text("No weekly plans, no hard paywall, no ads. History and export are never locked, " +
            "even if you cancel. Prices shown are from Google Play for your region when available.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun TrialTimeline() {
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
        for ((step, label) in listOf(
            "TODAY" to "Free trial starts",
            "DAY 5" to "Decide",
            "DAY 7" to "Billed unless cancelled"
        )) {
            Column(Modifier.weight(1f)) {
                MicroLabel(step, Volt)
                Text(label, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun PlanSlab(title: String, price: String, sub: String, selected: Boolean = false,
                     badge: String? = null, onClick: () -> Unit) {
    Slab(Modifier.fillMaxWidth(), accent = if (selected) Volt else null,
        fill = if (selected) MaterialTheme.colorScheme.surfaceVariant
               else MaterialTheme.colorScheme.surface, onClick = onClick) {
        Row(Modifier.padding(start = 20.dp, end = 16.dp, top = 18.dp, bottom = 18.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(title.uppercase(), style = MaterialTheme.typography.titleLarge)
                    if (badge != null) {
                        Spacer(Modifier.width(10.dp))
                        Box(Modifier.clip(SlabShape).background(Volt)
                            .padding(horizontal = 8.dp, vertical = 3.dp)) {
                            Text(badge.uppercase(), fontSize = 10.sp,
                                fontWeight = FontWeight.Black, letterSpacing = 1.sp, color = Ink)
                        }
                    }
                }
                Text(sub, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(price, fontFamily = BarlowCondensed, fontSize = 28.sp, fontWeight = FontWeight.Black, color = if (selected) Volt
                else MaterialTheme.colorScheme.onSurface)
        }
    }
}

/** Loaded-bar visual for the plate calculator: plates sized by weight. */
@Composable
private fun PlateBarbell(perSide: List<Double>, unit: WeightUnit) {
    val bar = MaterialTheme.colorScheme.onSurfaceVariant
    Canvas(Modifier.fillMaxWidth().height(110.dp).semantics {
        contentDescription = "Barbell loaded with " +
            if (perSide.isEmpty()) "no plates" else perSide.joinToString(", ") {
                Units.format(it, unit)
            } + " per side"
    }) {
        val cy = size.height / 2
        drawRect(bar, Offset(0f, cy - 4f), Size(size.width, 8f))
        val maxPlate = perSide.maxOrNull() ?: 1.0
        val plateW = 16f
        var x = size.width * 0.30f
        for (plate in perSide) {
            val h = size.height * (0.45f + 0.55f * (plate / maxPlate).toFloat())
            drawRect(Volt, Offset(x, cy - h / 2), Size(plateW, h))
            drawRect(Volt, Offset(size.width - x - plateW, cy - h / 2), Size(plateW, h))
            x -= plateW + 6f
        }
        // collars
        drawRect(bar, Offset(size.width * 0.32f, cy - 16f), Size(8f, 32f))
        drawRect(bar, Offset(size.width * 0.68f - 8f, cy - 16f), Size(8f, 32f))
    }
}

@Composable
fun SettingsScreen(vm: AppViewModel, onPaywall: () -> Unit, onLibrary: () -> Unit, onTools: () -> Unit) {
    val settings by vm.settings.collectAsState()
    val isPro by vm.isPro.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var confirmDeleteAll by remember { mutableStateOf(false) }

    fun exportTo(uri: Uri?, produce: suspend () -> String, okMessage: String) {
        if (uri == null) return
        scope.launch {
            try {
                val out = context.contentResolver.openOutputStream(uri)
                    ?: throw IllegalStateException("could not open that location")
                out.use { it.write(produce().toByteArray()) }
                vm.showMessage(okMessage)
            } catch (e: Exception) {
                vm.showMessage("Export failed: ${e.message ?: "unknown error"}")
            }
        }
    }
    val exportCsv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        exportTo(uri, { vm.exportCsv() }, "CSV exported.")
    }
    val exportJson = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        exportTo(uri, { vm.exportJson() }, "JSON backup exported.")
    }
    val importJson = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            try {
                val text = context.contentResolver.openInputStream(uri)?.use { input ->
                    val buffer = ByteArray(8192)
                    val out = java.io.ByteArrayOutputStream()
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        if (out.size() + read > 20_000_000) {
                            throw IllegalStateException("file is too large")
                        }
                        out.write(buffer, 0, read)
                    }
                    String(out.toByteArray(), Charsets.UTF_8)
                }
                if (text != null) vm.importJson(text) else vm.showMessage("Could not read that file.")
            } catch (e: Exception) {
                vm.showMessage("Import failed: ${e.message ?: "could not read that file"}")
            }
        }
    }
    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) vm.updateSettings { it.copy(reminders = true) }
        else vm.showMessage("Notifications are off, so reminders can't show. You can enable them in Android Settings.")
    }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            TempoHeader("Data · about")
            Spacer(Modifier.height(8.dp))
            Text("MORE", style = MaterialTheme.typography.displayMedium)
        }
        item {
            Slab(Modifier.fillMaxWidth(), accent = Volt, onClick = onPaywall) {
                Row(Modifier.padding(start = 20.dp, end = 16.dp, top = 18.dp, bottom = 18.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(if (isPro) "TEMPOTRAIN PRO — ACTIVE" else "TEMPOTRAIN PRO",
                            style = MaterialTheme.typography.titleLarge)
                        Text(if (isPro) "Everything unlocked. Manage in Google Play."
                            else "Unlimited routines, overload targets, charts, tools.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (!isPro) ProBadge()
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GhostButton("Exercise library", Modifier.weight(1f), height = 60.dp, onClick = onLibrary)
                GhostButton("Tools", Modifier.weight(1f), color = MaterialTheme.colorScheme.primary, height = 60.dp, onClick = onTools)
            }
        }
        item { SectionTitle("Training") }
        item {
            Slab(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Units", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                        ChipRow(listOf("kg", "lb"), settings.unit) { u -> vm.updateSettings { it.copy(unit = u) } }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Default rest", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                        NumberStepper("Rest", formatClock(settings.defaultRestSec),
                            { vm.updateSettings { s -> s.copy(defaultRestSec = maxOf(15, s.defaultRestSec - 15)) } },
                            { vm.updateSettings { s -> s.copy(defaultRestSec = minOf(600, s.defaultRestSec + 15)) } })
                    }
                    SettingToggle("Sound cues", settings.soundCues) { v -> vm.updateSettings { it.copy(soundCues = v) } }
                    SettingToggle("Haptic cues", settings.hapticCues) { v -> vm.updateSettings { it.copy(hapticCues = v) } }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Goal", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                        ChipRow(listOf("Build strength", "Build muscle", "Conditioning"), settings.goal) { g ->
                            vm.updateSettings { it.copy(goal = g) }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Equipment", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                        ChipRow(listOf("Full gym", "Dumbbells", "Bodyweight"), settings.equipment) { e ->
                            vm.updateSettings { it.copy(equipment = e) }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Experience", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                        ChipRow(listOf("Beginner", "Intermediate", "Advanced"), settings.experience) { e ->
                            vm.updateSettings { it.copy(experience = e) }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Theme", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                        ChipRow(listOf("dark", "light", "system"), settings.theme) { t ->
                            vm.updateSettings { it.copy(theme = t) }
                        }
                    }
                }
            }
        }
        item { SectionTitle("Reminders") }
        item {
            Slab(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SettingToggle("Daily training reminder", settings.reminders) { v ->
                        if (v && Build.VERSION.SDK_INT >= 33) {
                            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else vm.updateSettings { it.copy(reminders = v) }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Reminder hour", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                        NumberStepper("Hour", "${settings.reminderHour}:00",
                            { vm.updateSettings { s -> s.copy(reminderHour = (s.reminderHour + 23) % 24) } },
                            { vm.updateSettings { s -> s.copy(reminderHour = (s.reminderHour + 1) % 24) } })
                    }
                }
            }
        }
        item { SectionTitle("Your data") }
        item {
            Slab(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Always free. No server, no account — files go where you choose.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        GhostButton("Export CSV", Modifier.weight(1f), height = 56.dp,
                            onClick = { exportCsv.launch("tempotrain-history.csv") })
                        GhostButton("Export JSON", Modifier.weight(1f), height = 56.dp,
                            onClick = { exportJson.launch("tempotrain-backup.json") })
                    }
                    VoltButton("Import JSON backup", Modifier.fillMaxWidth(), height = 56.dp,
                        onClick = { importJson.launch(arrayOf("application/json", "text/plain")) })
                    TextButton(onClick = { confirmDeleteAll = true }) {
                        Text("Delete all history", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
        item { SectionTitle("About") }
        item {
            Slab(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("TempoTrain 1.0.0", style = MaterialTheme.typography.titleMedium)
                    Text("Goal: ${settings.goal} · Equipment: ${settings.equipment} · Experience: ${settings.experience}",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Type: Barlow + Barlow Condensed, SIL Open Font License 1.1.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(DISCLAIMER, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton(onClick = {
                        try { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY_URL))) } catch (_: Exception) { vm.showMessage("No browser found to open that link.") }
                    }) { Text("Privacy policy") }
                    TextButton(onClick = {
                        try { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(SUPPORT_URL))) } catch (_: Exception) { vm.showMessage("No browser found to open that link.") }
                    }) { Text("Support") }
                    TextButton(onClick = {
                        try { context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$SUPPORT_EMAIL"))) } catch (_: Exception) { vm.showMessage("No email app found. Write to $SUPPORT_EMAIL") }
                    }) { Text("Email $SUPPORT_EMAIL") }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
    if (confirmDeleteAll) {
        AlertDialog(onDismissRequest = { confirmDeleteAll = false },
            title = { Text("Delete all history?") },
            text = { Text("All sessions and logged sets on this phone will be deleted. Routines stay. Export a backup first if you might want it back.") },
            confirmButton = {
                TextButton(onClick = { vm.deleteAllHistory(); confirmDeleteAll = false }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmDeleteAll = false }) { Text("Cancel") } })
    }
}

@Composable
private fun SettingToggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
