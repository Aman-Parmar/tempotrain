package com.singhsec.tempotrain.ui

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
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

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Spacer(Modifier.height(8.dp))
            Text("Tools", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.ExtraBold)
            Text("Plate math, estimated 1RM and warm-up ramps.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (!isPro) {
            item {
                LockCard("Plate, 1RM & warm-up tools",
                    "Pro unlocks the plate calculator, estimated-1RM table and warm-up ramp generator.",
                    onPaywall)
            }
        } else {
            item { SectionTitle("Plate calculator") }
            item {
                val plan = Plates.plan(targetKg, barKg,
                    if (unit == WeightUnit.KG) Plates.KG_PLATES else Plates.LB_PLATES_KG)
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            NumberStepper("Target", Units.format(targetKg, unit),
                                { targetKg = maxOf(barKg, targetKg - weightStepKg(unit)) },
                                { targetKg += weightStepKg(unit) })
                            NumberStepper("Bar", Units.format(barKg, unit),
                                { barKg = maxOf(0.0, barKg - weightStepKg(unit)) },
                                { barKg += weightStepKg(unit) })
                        }
                        Text("Per side: " + if (plan.perSide.isEmpty()) "bar only"
                            else plan.perSide.joinToString(" + ") { Units.format(it, unit) },
                            style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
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
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            NumberStepper("Weight", Units.format(ormWeight, unit),
                                { ormWeight = maxOf(0.0, ormWeight - weightStepKg(unit)) },
                                { ormWeight += weightStepKg(unit) })
                            NumberStepper("Reps", "$ormReps",
                                { ormReps = maxOf(1, ormReps - 1) }, { ormReps = minOf(20, ormReps + 1) })
                        }
                        Text("Epley estimate: ${Units.format(epley, unit)} · Brzycki estimate: ${Units.format(brzycki, unit)}",
                            style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                        Text("Estimates from standard formulas — not a tested max. Percentages of the Epley estimate:",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        for (pct in listOf(95, 90, 85, 80, 75, 70, 65, 60)) {
                            Row(Modifier.fillMaxWidth()) {
                                Text("$pct%", Modifier.weight(1f))
                                Text(Units.format(Units.roundToIncrement(epley * pct / 100.0, weightStepKg(unit)), unit))
                            }
                        }
                    }
                }
            }
            item { SectionTitle("Warm-up ramp") }
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("For a ${Units.format(targetKg, unit)} work set:",
                            style = MaterialTheme.typography.titleMedium)
                        for (w in Warmup.ramp(targetKg, barKg, weightStepKg(unit))) {
                            Row(Modifier.fillMaxWidth()) {
                                Text(if (w.percent == 0) "Bar" else "${w.percent}%", Modifier.weight(1f))
                                Text("${Units.format(w.weightKg, unit)} × ${w.reps}")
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
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TextButton(onClick = onBack) { Text("← Back") }
        Text("TempoTrain Pro", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.ExtraBold)
        Text("The watch runs the workout. Pro makes it smarter — and your data stays on your devices either way.",
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Free forever", style = MaterialTheme.typography.titleMedium)
                Text("• Interval timer core (Tabata / EMOM / AMRAP / custom)\n" +
                    "• 3 routines, full set logging, rest timer\n" +
                    "• Full history + CSV/JSON export & import\n" +
                    "• Watch: start routines/intervals, log sets, rest haptics")
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Pro adds", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.padding(horizontal = 4.dp)); ProBadge()
                }
                Text("• Unlimited routines + custom exercises\n" +
                    "• Progressive-overload targets (phone + watch)\n" +
                    "• Volume/PR charts and PR board\n" +
                    "• Plate, estimated-1RM and warm-up tools\n" +
                    "• Program templates (5×5, Upper/Lower, Full Body, HIIT)")
            }
        }
        if (isPro) {
            Card(Modifier.fillMaxWidth()) {
                Text("You're Pro. Thank you — everything above is unlocked.",
                    Modifier.padding(16.dp), style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary)
            }
        } else {
            PlanButton("Annual — best value", billing.prices[Products.ANNUAL] ?: "$34.99/yr",
                "7-day free trial, then billed yearly. Cancel anytime in Google Play.") {
                (context as? Activity)?.let { vm.billing.launchPurchase(it, Products.ANNUAL) }
            }
            PlanButton("Monthly", billing.prices[Products.MONTHLY] ?: "$5.99/mo",
                "Billed monthly. Cancel anytime in Google Play.") {
                (context as? Activity)?.let { vm.billing.launchPurchase(it, Products.MONTHLY) }
            }
            PlanButton("Lifetime", billing.prices[Products.LIFETIME] ?: "$69.99 once",
                "One payment, Pro forever on this Google account.") {
                (context as? Activity)?.let { vm.billing.launchPurchase(it, Products.LIFETIME) }
            }
        }
        OutlinedButton(onClick = { vm.billing.refresh(); vm.showMessage("Checking Google Play for existing purchases…") },
            modifier = Modifier.fillMaxWidth()) { Text("Restore purchases") }
        if (billing.pending) Text("A purchase is pending (for example, cash payment). Pro unlocks as soon as Google Play confirms it.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
        billing.message?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
        Text("No weekly plans, no hard paywall, no ads. History and export are never locked, " +
            "even if you cancel. Prices shown are from Google Play for your region when available.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun PlanButton(title: String, price: String, sub: String, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(price, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.ExtraBold)
        }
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
                    val bytes = input.readBytes()
                    if (bytes.size > 20_000_000) throw IllegalStateException("file is too large")
                    String(bytes, Charsets.UTF_8)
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

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Spacer(Modifier.height(8.dp))
            Text("More", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.ExtraBold)
        }
        item {
            Card(onClick = onPaywall, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(if (isPro) "TempoTrain Pro — active" else "TempoTrain Pro",
                            style = MaterialTheme.typography.titleMedium)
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
                OutlinedButton(onClick = onLibrary, modifier = Modifier.weight(1f)) { Text("Exercise library") }
                OutlinedButton(onClick = onTools, modifier = Modifier.weight(1f)) { Text("Tools") }
            }
        }
        item { SectionTitle("Training") }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Export and import are always free. Files go wherever you choose — TempoTrain has no server and no account.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(onClick = { exportCsv.launch("tempotrain-history.csv") },
                            modifier = Modifier.weight(1f)) { Text("Export CSV") }
                        OutlinedButton(onClick = { exportJson.launch("tempotrain-backup.json") },
                            modifier = Modifier.weight(1f)) { Text("Export JSON") }
                    }
                    OutlinedButton(onClick = { importJson.launch(arrayOf("application/json", "text/plain")) },
                        modifier = Modifier.fillMaxWidth()) { Text("Import JSON backup") }
                    TextButton(onClick = { confirmDeleteAll = true }) {
                        Text("Delete all history", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
        item { SectionTitle("About") }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("TempoTrain 1.0.0", style = MaterialTheme.typography.titleMedium)
                    Text("Goal: ${settings.goal} · Equipment: ${settings.equipment} · Experience: ${settings.experience}",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(DISCLAIMER, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton(onClick = {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY_URL)))
                    }) { Text("Privacy policy") }
                    TextButton(onClick = {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(SUPPORT_URL)))
                    }) { Text("Support") }
                    TextButton(onClick = {
                        context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$SUPPORT_EMAIL")))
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
