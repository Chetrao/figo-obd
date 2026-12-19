package com.chetrao.figoobd.ui.health

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.chetrao.figoobd.core.designsystem.component.AdaptiveGrid
import com.chetrao.figoobd.core.designsystem.component.InfoSheetContent
import com.chetrao.figoobd.core.designsystem.component.PlainCard
import com.chetrao.figoobd.core.designsystem.component.SectionHeader
import com.chetrao.figoobd.core.designsystem.component.Status
import com.chetrao.figoobd.core.designsystem.component.StatusBadge
import com.chetrao.figoobd.core.designsystem.component.fullWidth
import com.chetrao.figoobd.core.designsystem.icon.outlined.AcUnit
import com.chetrao.figoobd.core.designsystem.icon.outlined.Air
import com.chetrao.figoobd.core.designsystem.icon.outlined.AutoAwesome
import com.chetrao.figoobd.core.designsystem.icon.outlined.BatteryChargingFull
import com.chetrao.figoobd.core.designsystem.icon.outlined.LocalGasStation
import com.chetrao.figoobd.core.designsystem.icon.outlined.Thermostat
import com.chetrao.figoobd.core.designsystem.icon.outlined.Tune
import com.chetrao.figoobd.core.designsystem.preview.ScreenPreviews
import com.chetrao.figoobd.ui.model.CheckItem
import com.chetrao.figoobd.ui.model.HealthSummary
import com.chetrao.figoobd.ui.model.worryText
import com.chetrao.figoobd.ui.sample.Sample
import com.chetrao.figoobd.ui.shell.AppShell
import com.chetrao.figoobd.ui.shell.ScreenPreview
import com.chetrao.figoobd.ui.shell.Tab

fun checkIcon(key: String): ImageVector = when (key) {
    "codes" -> Icons.Outlined.Warning
    "readiness" -> Icons.Outlined.CheckCircle
    "labtests" -> Icons.Outlined.Build
    "trim" -> Icons.Outlined.Air
    "idle" -> Icons.Outlined.Tune
    "o2" -> Icons.Outlined.Settings
    "cooling" -> Icons.Outlined.Thermostat
    "battery" -> Icons.Outlined.BatteryChargingFull
    "ac" -> Icons.Outlined.AcUnit
    "economy" -> Icons.Outlined.LocalGasStation
    else -> Icons.Outlined.Info
}

data class HealthState(
    val car: String,
    val summary: HealthSummary,
    val checks: List<CheckItem>,
    val logging: Boolean,
    val testText: String,
    val testing: Boolean = false,   // guided A/C test instruction while it runs, else blank
)

data class HealthActions(
    val onAskOwner: () -> Unit = {},
    val onWorkshop: () -> Unit = {},
    val onFullCheck: () -> Unit = {},
    val onO2Test: () -> Unit = {},
    val onAcTest: () -> Unit = {},
    val onCancelTest: () -> Unit = {},
    val onAnalyze: (days: Int) -> Unit = {},
)

/** Health tab: every check grouped by traffic light, the tests, and trip analysis. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HealthScreen(state: HealthState, actions: HealthActions = HealthActions(), onSelect: (Tab) -> Unit = {}) {
    var info by remember { mutableStateOf<CheckItem?>(null) }
    AppShell(Tab.Health, "Health", subtitle = "${state.car} · ${state.summary.lastCheck}", onSelect = onSelect) { m ->
        AdaptiveGrid(m, contentPadding = com.chetrao.figoobd.ui.shell.tabPadding, minCell = 340.dp) {
            if (state.testing) fullWidth { RunningTest(state.testText, actions.onCancelTest) }
            else if (state.testText.isNotBlank()) fullWidth { Text(state.testText) }
            fullWidth {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusBadge(state.summary.status)
                        Text(state.summary.verdict, style = MaterialTheme.typography.titleMedium)
                    }
                    Text(state.summary.detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            group("Needs attention", state.checks.filter { it.status == Status.Bad }) { info = it }
            group("Keep an eye on", state.checks.filter { it.status == Status.Watch }) { info = it }
            group("Looking good", state.checks.filter { it.status == Status.Good }) { info = it }
            group("For information", state.checks.filter { it.status == Status.Unknown && it.statusLabel != null }) { info = it }
            group("Not measured yet", state.checks.filter { it.status == Status.Unknown && it.statusLabel == null }) { info = it }
            fullWidth { Button(actions.onAskOwner) { Text("Ask about a problem") } }
            fullWidth { OutlinedButton(actions.onWorkshop) { Text("Workshop report & re-check") } }
            fullWidth { SectionHeader("Tests you can run") }
            if (!state.logging) {
                fullWidth {
                    Text(
                        "Tests need logging switched on and the engine running. Start logging on Home.",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            item { TestCard("Full health check", "Reads fault codes, self-tests and every sensor once. Engine running, car parked.", "about 1 min", state.logging, actions.onFullCheck) }
            item { TestCard("Oxygen sensor test", "Stay parked with the engine warm and idling. Requires a supported switching sensor.", "8 seconds", state.logging, actions.onO2Test) }
            item { TestCard("A/C test", "Parked, engine warm and idling. Switch the A/C on and off when the app asks.", "7 min", state.logging && !state.testing, actions.onAcTest) }
            fullWidth { SectionHeader("Review my trips") }
            fullWidth { AnalysisCard(actions.onAnalyze) }
            fullWidth {
                Text(
                    "A guide, not a mechanic's diagnosis. The app only reads from the car: it never clears codes or changes anything.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
    info?.let { c ->
        ModalBottomSheet(onDismissRequest = { info = null }) {
            InfoSheetContent(title = c.title, whatIsThis = c.about, shouldIWorry = worryText(c.status), whatToDo = null)
            Button(onClick = { info = null }, modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp)) { Text("Got it") }
        }
    }
}

private fun androidx.compose.foundation.lazy.grid.LazyGridScope.group(title: String, checks: List<CheckItem>, onInfo: (CheckItem) -> Unit) {
    if (checks.isEmpty()) return
    fullWidth { SectionHeader(title) }
    checks.forEach { c -> item(key = c.key) { CheckCard(c) { onInfo(c) } } }
}

/** One check: icon, title, traffic light, the verdict line, and "What is this?". */
@Composable
fun CheckCard(c: CheckItem, modifier: Modifier = Modifier, onInfo: () -> Unit = {}) {
    com.chetrao.figoobd.core.designsystem.component.StatusCard(
        c.title, checkIcon(c.key), c.status, c.verdict, modifier,
        statusLabel = c.statusLabel, onInfo = onInfo,
    )
}

@Composable
private fun TestCard(title: String, body: String, duration: String, enabled: Boolean, onStart: () -> Unit) {
    PlainCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(body, style = MaterialTheme.typography.bodyMedium)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Takes $duration", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                OutlinedButton(onClick = onStart, enabled = enabled) {
                    Icon(Icons.Outlined.PlayArrow, null, Modifier.size(18.dp)); Text("Start", Modifier.padding(start = 4.dp))
                }
            }
        }
    }
}

/** Guided test in progress: the service's current instruction, big and readable. */
@Composable
private fun RunningTest(text: String, onCancel: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = MaterialTheme.shapes.large) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("A/C test running", style = MaterialTheme.typography.labelLarge)
            Text(text, style = MaterialTheme.typography.headlineSmall)
            LinearProgressIndicator(Modifier.fillMaxWidth())
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { OutlinedButton(onClick = onCancel) { Text("Stop test") } }
        }
    }
}

@Composable
private fun AnalysisCard(onAsk: (Int) -> Unit) {
    PlainCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.AutoAwesome, null, tint = MaterialTheme.colorScheme.primary)
                Text(
                    "Review saved journeys here. Choose whether to ask OpenAI for an explanation.",
                    style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = 12.dp),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = { onAsk(1) }, Modifier.weight(1f)) { Text("24 h") }
                FilledTonalButton(onClick = { onAsk(7) }, Modifier.weight(1f)) { Text("7 days") }
                FilledTonalButton(onClick = { onAsk(0) }, Modifier.weight(1f)) { Text("All") }
            }
        }
    }
}

private val sampleHealth = HealthState(Sample.CAR, Sample.summary, Sample.checkItems, logging = true, testText = "")

@ScreenPreviews
@Composable
private fun HealthPreview() = ScreenPreview { HealthScreen(sampleHealth) }

@Preview(name = "AC test running", device = "spec:width=360dp,height=1000dp,dpi=420")
@Composable
private fun HealthTestRunningPreview() = ScreenPreview { HealthScreen(sampleHealth.copy(testText = "Switch the A/C ON now and leave it on (2:40 left)")) }

@Preview(name = "nothing measured, not logging", device = "spec:width=360dp,height=2400dp,dpi=420")
@Composable
private fun HealthEmptyPreview() = ScreenPreview {
    HealthScreen(sampleHealth.copy(summary = Sample.noSummary, checks = Sample.checkItems.map { it.copy(status = Status.Unknown, statusLabel = null) }, logging = false))
}

/** The "What is this?" sheet content, as it appears over the Health screen. */
@Preview(name = "what is this sheet", widthDp = 360)
@Composable
private fun InfoSheetPreview() = ScreenPreview {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        val c = Sample.checkItems[2]
        Column {
            InfoSheetContent(title = c.title, whatIsThis = c.about, shouldIWorry = worryText(c.status), whatToDo = null)
            Button(onClick = {}, modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp)) { Text("Got it") }
        }
    }
}

