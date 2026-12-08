package com.chetrao.figoobd.ui.health

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import com.chetrao.figoobd.core.designsystem.icon.outlined.AcUnit
import com.chetrao.figoobd.core.designsystem.icon.outlined.Air
import com.chetrao.figoobd.core.designsystem.icon.outlined.BatteryChargingFull
import com.chetrao.figoobd.core.designsystem.icon.outlined.LocalGasStation
import com.chetrao.figoobd.core.designsystem.icon.automirrored.outlined.ManageSearch
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Settings
import com.chetrao.figoobd.core.designsystem.icon.outlined.Thermostat
import com.chetrao.figoobd.core.designsystem.icon.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.chetrao.figoobd.core.designsystem.component.AdaptiveGrid
import com.chetrao.figoobd.core.designsystem.component.InfoSheetContent
import com.chetrao.figoobd.core.designsystem.component.PlainCard
import com.chetrao.figoobd.core.designsystem.component.SectionHeader
import com.chetrao.figoobd.core.designsystem.component.Status
import com.chetrao.figoobd.core.designsystem.component.StatusCard
import com.chetrao.figoobd.core.designsystem.component.fullWidth
import com.chetrao.figoobd.core.designsystem.preview.ScreenPreviews
import com.chetrao.figoobd.ui.cooling.AcCoolingCard
import com.chetrao.figoobd.ui.cooling.sampleAcCooling
import com.chetrao.figoobd.ui.sample.Sample
import com.chetrao.figoobd.ui.shell.AppShell
import com.chetrao.figoobd.ui.shell.ScreenPreview
import com.chetrao.figoobd.ui.shell.Tab

private val checkIcons = mapOf(
    "Engine" to Icons.Outlined.Settings,
    "Battery & charging" to Icons.Outlined.BatteryChargingFull,
    "Cooling" to Icons.Outlined.Thermostat,
    "A/C" to Icons.Outlined.AcUnit,
    "Fuel economy" to Icons.Outlined.LocalGasStation,
    "Fuel mixture" to Icons.Outlined.Air,
)

data class TestInfo(val title: String, val body: String, val duration: String, val last: String?)

private val tests = listOf(
    TestInfo("Full health check", "Reads fault codes and every sensor once. Engine running, car parked.", "1 min", "Today, 6:42 pm"),
    TestInfo("Oxygen sensor test", "Checks the sensor that keeps the fuel mixture right. Engine warm, at idle.", "3 min", "28 Nov"),
    TestInfo("A/C test", "Switch the A/C on and off when asked. We watch the engine's response.", "2 min", "2 Dec"),
)

/** Health tab: every check with a traffic light, the A/C & cooling card, and the tests. */
@Composable
fun HealthScreen(runningTest: String? = null, onSelect: (Tab) -> Unit = {}) {
    AppShell(Tab.Health, "Health", subtitle = "${Sample.CAR} · checked today", onSelect = onSelect) { m ->
        AdaptiveGrid(m, minCell = 340.dp) {
            if (runningTest != null) fullWidth { RunningTest(runningTest) }
            fullWidth {
                Text(
                    "4 fine, 2 to keep an eye on, nothing urgent.",
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            val needsAttention = Sample.checks.filter { it.status == Status.Watch || it.status == Status.Bad }
            fullWidth { SectionHeader("Keep an eye on") }
            needsAttention.filter { it.title != "Cooling" }.forEach { c ->
                item { CheckCard(c) }
            }
            item { AcCoolingCard(sampleAcCooling) }
            fullWidth { SectionHeader("Looking good") }
            Sample.checks.filter { it.status == Status.Good }.forEach { c -> item { CheckCard(c) } }
            fullWidth { SectionHeader("Tests you can run") }
            tests.forEach { t -> item { TestCard(t) } }
            item {
                PlainCard(onClick = {}) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.AutoMirrored.Outlined.ManageSearch, null, tint = MaterialTheme.colorScheme.primary)
                        Column(Modifier.padding(start = 12.dp).weight(1f)) {
                            Text("What my car reports", style = MaterialTheme.typography.titleSmall)
                            Text("11 of 15 readings. See each one with a plain explanation.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            item {
                PlainCard(onClick = {}) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Tune, null, tint = MaterialTheme.colorScheme.primary)
                        Column(Modifier.padding(start = 12.dp).weight(1f)) {
                            Text("Before and after a repair", style = MaterialTheme.typography.titleSmall)
                            Text("Compare engine readings from before and after your last service.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CheckCard(c: Sample.Check) {
    StatusCard(
        c.title, checkIcons[c.title] ?: Icons.Outlined.Settings, c.status, c.verdict,
        worry = c.worry, actionLabel = c.action, onInfo = {},
    )
}

@Composable
private fun TestCard(t: TestInfo) {
    PlainCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(t.title, style = MaterialTheme.typography.titleMedium)
            Text(t.body, style = MaterialTheme.typography.bodyMedium)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Takes ${t.duration}" + (t.last?.let { " · last run $it" } ?: ""),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                OutlinedButton(onClick = {}) {
                    Icon(Icons.Outlined.PlayArrow, null, Modifier.size(18.dp)); Text("Start", Modifier.padding(start = 4.dp))
                }
            }
        }
    }
}

/** Guided test in progress: one instruction at a time, big and readable. */
@Composable
private fun RunningTest(name: String) {
    Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = MaterialTheme.shapes.large) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("$name · step 2 of 4", style = MaterialTheme.typography.labelLarge)
            Text("Switch the A/C ON now", style = MaterialTheme.typography.headlineSmall)
            Text("Keep the engine idling. We're watching for the compressor to start.", style = MaterialTheme.typography.bodyMedium)
            LinearProgressIndicator(progress = { 0.45f }, modifier = Modifier.fillMaxWidth())
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { OutlinedButton(onClick = {}) { Text("Stop test") } }
        }
    }
}

@ScreenPreviews
@Composable
private fun HealthPreview() = ScreenPreview { HealthScreen() }

@Preview(name = "AC test running", device = "spec:width=360dp,height=1000dp,dpi=420")
@Composable
private fun HealthTestRunningPreview() = ScreenPreview { HealthScreen(runningTest = "A/C test") }

/** The "What is this?" sheet over the Health screen. */
@Preview(name = "what is this sheet", device = "spec:width=360dp,height=800dp,dpi=420")
@Composable
private fun InfoSheetOverHealthPreview() = ScreenPreview {
    Box(Modifier.fillMaxSize()) {
        HealthScreen()
        Box(Modifier.fillMaxSize().padding(0.dp)) {
            Surface(Modifier.fillMaxSize(), color = Color.Black.copy(alpha = 0.4f)) {}
            Surface(
                Modifier.fillMaxWidth().align(Alignment.BottomCenter),
                shape = MaterialTheme.shapes.extraLarge, tonalElevation = 1.dp,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Column {
                    InfoSheetContent(
                        title = "Fuel mixture (fuel trim)",
                        whatIsThis = "The engine adjusts how much fuel it adds to match the air coming in. +9% means it's adding 9% more than expected.",
                        typical = "Between −5% and +5%.",
                        shouldIWorry = "Not urgent. Above +10% usually means extra air is getting in (a small leak), so fuel use creeps up.",
                        whatToDo = "At your next service, ask the mechanic to check for intake air leaks and clean the throttle body.",
                    )
                    Button(onClick = {}, modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp)) { Text("Got it") }
                }
            }
        }
    }
}
