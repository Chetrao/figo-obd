package com.chetrao.figoobd.ui.dashboard

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import com.chetrao.figoobd.core.designsystem.icon.outlined.DragIndicator
import com.chetrao.figoobd.core.designsystem.icon.outlined.RemoveCircleOutline
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.chetrao.figoobd.core.designsystem.component.Gauge
import com.chetrao.figoobd.core.designsystem.component.LiveStrip
import com.chetrao.figoobd.core.designsystem.component.LiveValue
import com.chetrao.figoobd.core.designsystem.component.MetricTile
import com.chetrao.figoobd.core.designsystem.component.PlainCard
import com.chetrao.figoobd.core.designsystem.component.Status
import com.chetrao.figoobd.core.designsystem.component.StatusBadge
import com.chetrao.figoobd.core.designsystem.preview.ScreenPreviews
import com.chetrao.figoobd.ui.shell.DetailShell
import com.chetrao.figoobd.ui.shell.ScreenPreview

enum class WidgetSize(val label: String) { Small("Tile"), Wide("Wide card"), Gauge("Gauge") }

data class Widget(
    val id: String, val label: String, val value: String, val unit: String,
    val size: WidgetSize = WidgetSize.Small, val status: Status? = null, val caption: String? = null,
    val raw: Float = 0f, val min: Float = 0f, val max: Float = 100f, val normal: ClosedFloatingPointRange<Float>? = null,
)

enum class Preset(val label: String, val blurb: String) {
    Simple("Simple", "The few numbers most owners need"),
    Driver("Driver", "Mileage and cost while you drive"),
    Enthusiast("Enthusiast", "Engine data, fuel trims and sensors"),
}

val simplePreset = listOf(
    Widget("kmpl", "Mileage now", "15.8", "km/L", status = Status.Good, caption = "This trip"),
    Widget("cost", "Trip cost", "₹142", "", caption = "18.4 km so far"),
    Widget("batt", "Battery", "14.1", "V", status = Status.Good, caption = "Charging"),
    Widget("cool", "Engine temp", "96", "°C", status = Status.Good, caption = "Warm, normal"),
)

val enthusiastPreset = listOf(
    Widget("cool", "Coolant", "96", "°C", WidgetSize.Gauge, Status.Good, raw = 96f, min = 40f, max = 130f, normal = 85f..100f),
    Widget("rpm", "Engine speed", "2,150", "rpm", WidgetSize.Gauge, Status.Good, raw = 2150f, min = 0f, max = 7000f, normal = 700f..4000f),
    Widget("ltft", "Long-term fuel trim", "+9", "%", WidgetSize.Wide, Status.Watch, caption = "Engine is adding extra fuel. Often a small air leak."),
    Widget("load", "Engine load", "38", "%"),
    Widget("map", "Manifold pressure", "52", "kPa"),
    Widget("batt", "Battery", "14.1", "V", status = Status.Good),
    Widget("iat", "Intake air", "41", "°C"),
)

/**
 * Lays out widgets: tiles and gauges two per row on phones (four on wide screens),
 * wide cards across the full width. Order is the user's order.
 */
@Composable
fun DashboardWidgets(widgets: List<Widget>, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val perRow = if (maxWidth >= 600.dp) 4 else 2
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val rows = mutableListOf<List<Widget>>()
            var current = mutableListOf<Widget>()
            widgets.forEach { w ->
                if (w.size == WidgetSize.Wide) {
                    if (current.isNotEmpty()) { rows += current; current = mutableListOf() }
                    rows += listOf(w)
                } else {
                    current += w
                    if (current.size == perRow) { rows += current; current = mutableListOf() }
                }
            }
            if (current.isNotEmpty()) rows += current
            rows.forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { w -> WidgetView(w, Modifier.weight(1f)) }
                    if (row.size < perRow && row.first().size != WidgetSize.Wide) repeat(perRow - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun WidgetView(w: Widget, modifier: Modifier) {
    when (w.size) {
        WidgetSize.Gauge -> PlainCard(modifier) {
            Gauge(w.label, w.raw, w.unit, w.min, w.max, Modifier.padding(12.dp), normal = w.normal, status = w.status ?: Status.Good, format = { w.value })
        }
        else -> MetricTile(w.label, w.value, w.unit, modifier, status = w.status, caption = w.caption, onInfo = {})
    }
}

/** Full-screen drive view: the user's dashboard, big and glanceable. */
@Composable
fun DriveDashboardScreen(widgets: List<Widget>, onBack: () -> Unit = {}, onEdit: () -> Unit = {}) {
    DetailShell(
        "Drive view", subtitle = "Ford Figo 2014 · Enthusiast", onBack = onBack,
        actions = { TextButton(onClick = onEdit) { Text("Edit") } },
    ) { m ->
        Column(m.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            LiveStrip(listOf(LiveValue("Speed", "48", "km/h"), LiveValue("Trip", "12.6", "km"), LiveValue("Cost", "₹96", ""), LiveValue("Mileage", "15.1", "km/L")), statusText = "Live · trip started 6:42 pm")
            DashboardWidgets(widgets)
        }
    }
}

/** Editor: pick a preset, then add, remove, reorder (drag handle) and resize each widget. Saved per car. */
@Composable
fun DashboardEditorScreen(widgets: List<Widget>, preset: Preset?, onBack: () -> Unit = {}) {
    DetailShell(
        "Edit dashboard", subtitle = "Saved for Ford Figo 2014 only", onBack = onBack,
        bottomBar = {
            Surface(tonalElevation = 3.dp) {
                Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = {}, modifier = Modifier.weight(1f)) { Text("Cancel") }
                    Button(onClick = {}, modifier = Modifier.weight(1f)) { Text("Save") }
                }
            }
        },
    ) { m ->
        Column(m.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Start from a preset", style = MaterialTheme.typography.titleMedium)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Preset.entries.forEach { p -> FilterChip(selected = p == preset, onClick = {}, label = { Text(p.label) }) }
            }
            Text(preset?.blurb ?: "Custom layout", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Your widgets", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
            Text("Drag to reorder. The first ones also show on Home.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            widgets.forEachIndexed { i, w -> EditorRow(w, dragging = i == 1) }
            OutlinedButton(onClick = {}, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Outlined.Add, null, Modifier.size(18.dp)); Text("Add a reading", Modifier.padding(start = 8.dp))
            }
        }
    }
}

@Composable
private fun EditorRow(w: Widget, dragging: Boolean) {
    val border = if (dragging) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, MaterialTheme.shapes.large) else Modifier
    PlainCard(border) {
        Column(Modifier.padding(start = 4.dp, end = 4.dp, top = 8.dp, bottom = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = {}) { Icon(Icons.Outlined.DragIndicator, contentDescription = "Move ${w.label}") }
                Column(Modifier.weight(1f)) {
                    Text(w.label, style = MaterialTheme.typography.titleSmall)
                    Text("${w.value} ${w.unit}".trim(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (w.status != null) StatusBadge(w.status)
                IconButton(onClick = {}) { Icon(Icons.Outlined.RemoveCircleOutline, contentDescription = "Remove ${w.label}") }
            }
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                WidgetSize.entries.forEachIndexed { i, s ->
                    SegmentedButton(
                        selected = s == w.size, onClick = {},
                        shape = SegmentedButtonDefaults.itemShape(i, WidgetSize.entries.size),
                        label = { Text(s.label, maxLines = 1) },
                    )
                }
            }
        }
    }
}

@ScreenPreviews
@Composable
private fun DriveDashboardPreview() = ScreenPreview { DriveDashboardScreen(enthusiastPreset) }

@ScreenPreviews
@Composable
private fun DashboardEditorPreview() = ScreenPreview { DashboardEditorScreen(enthusiastPreset.take(5), Preset.Enthusiast) }
