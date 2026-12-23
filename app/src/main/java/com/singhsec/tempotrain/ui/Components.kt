package com.singhsec.tempotrain.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.max

/**
 * Signature components for the athlete's-instrument design language.
 * Sharp slabs, slash motif, instrument readouts, glove-sized controls.
 * Screens and screenshot content share these so marketing shots match the app.
 */

val SlabShape = RoundedCornerShape(4.dp)

/** Uppercase micro-label, the instrument's engraved text. */
@Composable
fun MicroLabel(text: String, color: Color = MaterialTheme.colorScheme.onSurfaceVariant,
               modifier: Modifier = Modifier) {
    Text(text.uppercase(), style = MaterialTheme.typography.labelSmall, color = color,
        modifier = modifier, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

/** Diagonal slash stripes — the TempoTrain speed mark. */
@Composable
fun SlashStrip(color: Color, modifier: Modifier = Modifier, height: Dp = 10.dp, count: Int = 5) {
    Canvas(modifier.height(height).width(height * (1.4f * count + 0.8f))) {
        val w = size.height * 0.9f
        for (i in 0 until count) {
            val x = i * size.height * 1.4f
            val path = Path().apply {
                moveTo(x + w, 0f); lineTo(x + w * 2f, 0f)
                lineTo(x + w, size.height); lineTo(x, size.height); close()
            }
            drawPath(path, color)
        }
    }
}

/** Sharp-edged panel. [accent] draws a thick left instrument bar. */
@Composable
fun Slab(modifier: Modifier = Modifier, fill: Color = MaterialTheme.colorScheme.surface,
         accent: Color? = null, onClick: (() -> Unit)? = null,
         content: @Composable () -> Unit) {
    var m = modifier.clip(SlabShape).background(fill)
        .border(1.dp, MaterialTheme.colorScheme.outline, SlabShape)
    if (onClick != null) m = m.clickable(role = Role.Button) { onClick() }
    Row(m.height(IntrinsicSize.Min)) {
        if (accent != null) Box(Modifier.width(5.dp).fillMaxHeight().background(accent))
        Box(Modifier.weight(1f)) { content() }
    }
}

/** Massive primary action — readable, tappable with chalky hands. */
@Composable
fun VoltButton(text: String, modifier: Modifier = Modifier, color: Color = Volt,
               contentColor: Color = Ink, enabled: Boolean = true, height: Dp = 68.dp,
               showPlay: Boolean = false, onClick: () -> Unit) {
    val bg = if (enabled) color else MaterialTheme.colorScheme.surfaceVariant
    val fg = if (enabled) contentColor else MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        modifier.height(height).clip(SlabShape).background(bg)
            .clickable(enabled = enabled, role = Role.Button) { onClick() }
            .semantics { contentDescription = text },
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            if (showPlay) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = fg, modifier = Modifier.size(28.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(text.uppercase(), color = fg, fontSize = 19.sp, fontWeight = FontWeight.Black,
                letterSpacing = 1.sp, maxLines = 1)
        }
    }
}

/** Outlined secondary action, same sharp geometry. */
@Composable
fun GhostButton(text: String, modifier: Modifier = Modifier,
                color: Color = MaterialTheme.colorScheme.onSurface, height: Dp = 56.dp,
                onClick: () -> Unit) {
    Box(
        modifier.height(height).clip(SlabShape)
            .border(1.5.dp, color, SlabShape)
            .clickable(role = Role.Button) { onClick() }
            .semantics { contentDescription = text },
        contentAlignment = Alignment.Center
    ) {
        Text(text.uppercase(), color = color, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.8.sp, maxLines = 1, modifier = Modifier.padding(horizontal = 12.dp))
    }
}

/** Section header: slash mark + engraved label, no card chrome. */
@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier,
                 accent: Color = MaterialTheme.colorScheme.primary) {
    Row(modifier.padding(top = 14.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        SlashStrip(accent, count = 3, height = 12.dp)
        Spacer(Modifier.width(10.dp))
        Text(text.uppercase(), style = MaterialTheme.typography.titleLarge, letterSpacing = 0.5.sp)
    }
}

/** Instrument readout: micro-label over an oversized tabular number. */
@Composable
fun Readout(label: String, value: String, sub: String = "", modifier: Modifier = Modifier,
            accent: Color = MaterialTheme.colorScheme.primary, valueSize: Int = 34) {
    Column(modifier) {
        MicroLabel(label, accent)
        Text(value, fontSize = valueSize.sp, lineHeight = (valueSize * 1.05).sp,
            fontWeight = FontWeight.Black, letterSpacing = (-1).sp, maxLines = 1)
        if (sub.isNotEmpty()) Text(sub, style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}

@Composable
fun StatCard(label: String, value: String, sub: String = "", modifier: Modifier = Modifier) =
    Readout(label, value, sub, modifier)

/** Sharp segmented control (units, theme, modes). */
@Composable
fun ChipRow(options: List<String>, selected: String, onSelect: (String) -> Unit) {
    Row(Modifier.clip(SlabShape).border(1.dp, MaterialTheme.colorScheme.outline, SlabShape)) {
        for ((i, o) in options.withIndex()) {
            val sel = o == selected
            Box(
                Modifier.height(48.dp)
                    .background(if (sel) MaterialTheme.colorScheme.primary else Color.Transparent)
                    .clickable(role = Role.Button) { onSelect(o) }
                    .semantics { contentDescription = o }
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(o.uppercase(),
                    color = if (sel) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.8.sp)
            }
            if (i < options.lastIndex) Box(Modifier.width(1.dp).height(48.dp)
                .background(MaterialTheme.colorScheme.outline))
        }
    }
}

/** Glove-sized stepper: 56dp slabs either side of a big tabular value. */
@Composable
fun NumberStepper(label: String, valueText: String, onMinus: () -> Unit, onPlus: () -> Unit,
                  modifier: Modifier = Modifier, accent: Color = MaterialTheme.colorScheme.primary) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        MicroLabel(label)
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            StepSlab(Icons.Filled.Remove, "Decrease $label", onMinus)
            Text(valueText, fontSize = 24.sp, fontWeight = FontWeight.Black, maxLines = 1,
                modifier = Modifier.semantics { contentDescription = "$label $valueText" })
            StepSlab(Icons.Filled.Add, "Increase $label", onPlus, accent)
        }
    }
}

@Composable
fun StepSlab(icon: androidx.compose.ui.graphics.vector.ImageVector, description: String,
             onClick: () -> Unit, fill: Color = MaterialTheme.colorScheme.surfaceVariant) {
    val fg = if (fill == Volt || fill == Pulse || fill == RestAmber) Ink
             else MaterialTheme.colorScheme.onSurface
    Box(
        Modifier.size(52.dp).clip(SlabShape).background(fill)
            .border(1.dp, MaterialTheme.colorScheme.outline, SlabShape)
            .clickable(role = Role.Button) { onClick() }
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) { Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(26.dp)) }
}

@Composable
fun ProBadge() {
    Box(Modifier.clip(RoundedCornerShape(2.dp)).background(Volt)
        .padding(horizontal = 7.dp, vertical = 3.dp)) {
        Text("PRO", fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 1.5.sp, color = Ink)
    }
}

@Composable
fun LockCard(title: String, body: String, onUnlock: () -> Unit) {
    Slab(Modifier.fillMaxWidth(), accent = Volt) {
        Column(Modifier.padding(start = 22.dp, end = 18.dp, top = 18.dp, bottom = 18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Lock, contentDescription = null, tint = Volt, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Text(title.uppercase(), style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f))
                ProBadge()
            }
            Spacer(Modifier.height(8.dp))
            Text(body, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(14.dp))
            VoltButton("See TempoTrain Pro", Modifier.fillMaxWidth(), height = 56.dp, onClick = onUnlock)
        }
    }
}

/** Barbell motif drawn in Canvas — empty-state art and poster decoration. */
@Composable
fun BarbellArt(color: Color, modifier: Modifier = Modifier, plateColor: Color = color) {
    Canvas(modifier.semantics { contentDescription = "Barbell illustration" }) {
        val cy = size.height / 2
        val barH = size.height * 0.07f
        drawRect(color, Offset(0f, cy - barH / 2), Size(size.width, barH))
        // plates: tall outer, shorter inner, both sides
        val plates = listOf(0.06f to 1.0f, 0.13f to 0.78f, 0.19f to 0.55f)
        for ((xFrac, hFrac) in plates) {
            val pw = size.width * 0.045f
            val ph = size.height * hFrac
            drawRect(plateColor, Offset(size.width * xFrac, cy - ph / 2), Size(pw, ph))
            drawRect(plateColor, Offset(size.width * (1f - xFrac) - pw, cy - ph / 2), Size(pw, ph))
        }
        // pulse line through the middle
        val pulse = Path().apply {
            moveTo(size.width * 0.34f, cy)
            lineTo(size.width * 0.44f, cy)
            lineTo(size.width * 0.50f, cy - size.height * 0.30f)
            lineTo(size.width * 0.56f, cy + size.height * 0.30f)
            lineTo(size.width * 0.62f, cy)
            lineTo(size.width * 0.66f, cy)
        }
        drawPath(pulse, plateColor, style = Stroke(width = size.height * 0.05f, cap = StrokeCap.Round))
    }
}

@Composable
fun EmptyState(title: String, body: String, actionLabel: String? = null, onAction: (() -> Unit)? = null) {
    Slab(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            BarbellArt(MaterialTheme.colorScheme.onSurfaceVariant,
                Modifier.fillMaxWidth(0.7f).height(64.dp),
                plateColor = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(16.dp))
            Text(title.uppercase(), style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(6.dp))
            Text(body, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(16.dp))
                VoltButton(actionLabel, Modifier.fillMaxWidth(), height = 56.dp, onClick = onAction)
            }
        }
    }
}

/** Round pips for interval sets — filled = done, ring = current. */
@Composable
fun RoundPips(total: Int, current: Int, color: Color, modifier: Modifier = Modifier,
              trackColor: Color = MaterialTheme.colorScheme.outline) {
    if (total <= 0 || total > 40) return
    Row(modifier.semantics { contentDescription = "Round $current of $total" },
        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (i in 1..total) {
            Box(Modifier.size(width = 22.dp, height = 8.dp).clip(RoundedCornerShape(2.dp))
                .background(when {
                    i < current -> color
                    i == current -> color.copy(alpha = 0.45f)
                    else -> trackColor
                }))
        }
    }
}

/** Progress segments for sets done / total. */
@Composable
fun SetSegments(done: Int, total: Int, modifier: Modifier = Modifier,
                color: Color = Volt) {
    if (total <= 0) return
    Row(modifier.semantics { contentDescription = "$done of $total sets done" },
        horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        for (i in 0 until total) {
            Box(Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(1.dp))
                .background(if (i < done) color else MaterialTheme.colorScheme.outline))
        }
    }
}

/**
 * Countdown ring with a haptic-synced visual pulse each second.
 * [fraction] = remaining / total.
 */
@Composable
fun CountdownRing(text: String, label: String, color: Color, fraction: Float,
                   modifier: Modifier = Modifier, ringSize: Dp = 280.dp,
                   textColor: Color = color, trackColor: Color = MaterialTheme.colorScheme.outline) {
    var pulse by remember { mutableStateOf(false) }
    LaunchedEffect(text) { pulse = true }
    val scale by animateFloatAsState(if (pulse) 1.035f else 1f, tween(160), label = "pulse") {
        pulse = false
    }
    val sweep by animateFloatAsState(fraction.coerceIn(0f, 1f), tween(450), label = "sweep")
    Box(modifier.size(ringSize).graphicsLayer { scaleX = scale; scaleY = scale },
        contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().semantics {
            contentDescription = "$label, $text remaining"
        }) {
            val stroke = size.minDimension * 0.055f
            drawArc(trackColor, -90f, 360f, false,
                topLeft = Offset(stroke / 2, stroke / 2),
                size = Size(size.width - stroke, size.height - stroke),
                style = Stroke(width = stroke, cap = StrokeCap.Butt))
            drawArc(color, -90f, 360f * sweep, false,
                topLeft = Offset(stroke / 2, stroke / 2),
                size = Size(size.width - stroke, size.height - stroke),
                style = Stroke(width = stroke, cap = StrokeCap.Butt))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            MicroLabel(label, color)
            Text(text, fontSize = (ringSize.value * 0.30f).sp,
                lineHeight = (ringSize.value * 0.32f).sp, fontWeight = FontWeight.Black,
                letterSpacing = (-2).sp, color = textColor, maxLines = 1)
        }
    }
}

@Composable
fun BigCountdown(text: String, label: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        MicroLabel(label, color)
        Text(text, fontSize = 120.sp, lineHeight = 122.sp, fontWeight = FontWeight.Black,
            letterSpacing = (-3).sp, color = color, maxLines = 1,
            modifier = Modifier.semantics { contentDescription = "$label, $text remaining" })
    }
}

/** Sharp volt bar chart with the current bar lit and the rest dimmed. */
@Composable
fun BarChart(values: List<Float>, labels: List<String>, modifier: Modifier = Modifier,
             color: Color = Volt) {
    val maxV = max(1f, values.maxOrNull() ?: 1f)
    val grid = MaterialTheme.colorScheme.outline
    Column(modifier) {
        Canvas(Modifier.fillMaxWidth().height(160.dp)
            .semantics { contentDescription = "Bar chart, max value ${maxV.toInt()}" }) {
            if (values.isEmpty()) return@Canvas
            for (g in 0..3) {
                val y = size.height * g / 3f
                drawLine(grid, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
            }
            val slot = size.width / values.size
            val barW = slot * 0.66f
            values.forEachIndexed { i, v ->
                val h = max(4f, (v / maxV) * (size.height - 6f))
                drawRect(
                    color = if (i == values.lastIndex) color else color.copy(alpha = 0.38f),
                    topLeft = Offset(i * slot + (slot - barW) / 2, size.height - h),
                    size = Size(barW, h)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth()) {
            labels.forEachIndexed { i, l ->
                Text(l.uppercase(), style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.weight(1f),
                    color = if (i == labels.lastIndex) color
                            else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** e1RM line with volt area fill and an end-point marker. */
@Composable
fun LineChart(values: List<Float>, modifier: Modifier = Modifier, color: Color = Volt) {
    val grid = MaterialTheme.colorScheme.outline
    Canvas(modifier.fillMaxWidth().height(160.dp)
        .semantics { contentDescription = "Progress line chart with ${values.size} points" }) {
        if (values.size < 2) return@Canvas
        for (g in 0..3) {
            val y = size.height * g / 3f
            drawLine(grid, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
        }
        val minV = values.min(); val maxV = values.max()
        val range = max(1f, maxV - minV)
        val stepX = size.width / (values.size - 1)
        fun pt(i: Int, v: Float) = Offset(i * stepX,
            size.height - 14f - ((v - minV) / range) * (size.height - 34f))
        val area = Path().apply {
            moveTo(0f, size.height)
            values.forEachIndexed { i, v -> val p = pt(i, v); lineTo(p.x, p.y) }
            lineTo(size.width, size.height); close()
        }
        drawPath(area, color.copy(alpha = 0.16f))
        val line = Path().apply {
            values.forEachIndexed { i, v ->
                val p = pt(i, v)
                if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
            }
        }
        drawPath(line, color, style = Stroke(width = 5f, cap = StrokeCap.Round))
        val last = pt(values.lastIndex, values.last())
        drawCircle(color, radius = 9f, center = last)
        drawCircle(Color.Black, radius = 4f, center = last)
    }
}

/** 12-week training heatmap — sharp cells, today ringed in volt. */
@Composable
fun Heatmap(activeDays: Set<Int>, modifier: Modifier = Modifier) {
    val active = Volt
    val inactive = MaterialTheme.colorScheme.surfaceVariant
    Column(modifier.semantics {
        contentDescription = "Training calendar, ${activeDays.size} active days in last 12 weeks"
    }) {
        for (row in 0 until 7) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(vertical = 2.dp)) {
                for (col in 0 until 12) {
                    val idx = col * 7 + row
                    val isToday = idx == 83
                    Box(Modifier.size(21.dp).clip(RoundedCornerShape(2.dp))
                        .background(if (idx in activeDays) active else inactive)
                        .then(if (isToday) Modifier.border(2.dp,
                            MaterialTheme.colorScheme.onSurface, RoundedCornerShape(2.dp))
                              else Modifier))
                }
            }
        }
    }
}
