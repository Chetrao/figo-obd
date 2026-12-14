package com.chetrao.figoobd.ui.cooling

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import com.chetrao.figoobd.core.designsystem.icon.outlined.AcUnit
import androidx.compose.material.icons.outlined.Info
import com.chetrao.figoobd.core.designsystem.icon.outlined.Thermostat
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.chetrao.figoobd.core.designsystem.component.AdaptiveGrid
import com.chetrao.figoobd.core.designsystem.component.InfoButton
import com.chetrao.figoobd.core.designsystem.component.NextActionCard
import com.chetrao.figoobd.core.designsystem.component.PlainCard
import com.chetrao.figoobd.core.designsystem.component.SectionHeader
import com.chetrao.figoobd.core.designsystem.component.Sparkline
import com.chetrao.figoobd.core.designsystem.component.Status
import com.chetrao.figoobd.core.designsystem.component.StatusBadge
import com.chetrao.figoobd.core.designsystem.component.StatusIcon
import com.chetrao.figoobd.core.designsystem.component.fullWidth
import com.chetrao.figoobd.core.designsystem.component.style
import com.chetrao.figoobd.core.designsystem.preview.PreviewSurface
import com.chetrao.figoobd.core.designsystem.preview.ScreenPreviews
import com.chetrao.figoobd.ui.model.CheckItem
import com.chetrao.figoobd.ui.model.worst
import com.chetrao.figoobd.ui.shell.DetailShell
import com.chetrao.figoobd.ui.shell.ScreenPreview

data class AcCoolingState(
    val overall: Status,
    val coolingStatus: Status,
    val coolingText: String,
    val coolingCurve: List<Float>,
    val acStatus: Status,
    val acText: String,
    val acEngagementsLastTrip: Int?,
)

val sampleAcCooling = AcCoolingState(
    overall = Status.Watch,
    coolingStatus = Status.Watch,
    coolingText = "At idle the engine went from 88 to 105 °C in 6 minutes. The radiator fan may not be switching on.",
    coolingCurve = listOf(88f, 90f, 92f, 95f, 97f, 99f, 101f, 103f, 105f),
    acStatus = Status.Good,
    acText = "Last test 2 Dec: compressor switched on normally. Battery dip 0.3 V.",
    acEngagementsLastTrip = 14,
)

/** Builds the card from the real "cooling" and "ac" health checks. No curve yet: trips don't store one. */
fun acCoolingFrom(checks: List<CheckItem>): AcCoolingState {
    val cool = checks.firstOrNull { it.key == "cooling" }
    val ac = checks.firstOrNull { it.key == "ac" }
    val cs = cool?.status ?: Status.Unknown
    val asx = ac?.status ?: Status.Unknown
    return AcCoolingState(
        overall = worst(cs, asx), coolingStatus = cs, coolingText = cool?.verdict ?: "Not measured yet.", coolingCurve = emptyList(),
        acStatus = asx, acText = ac?.verdict ?: "Not tested yet.", acEngagementsLastTrip = null,
    )
}

val neverTestedAc = sampleAcCooling.copy(
    overall = Status.Good, coolingStatus = Status.Good,
    coolingText = "Stayed between 88 and 97 °C at idle. Normal.",
    coolingCurve = listOf(88f, 90f, 92f, 94f, 96f, 95f, 93f, 95f, 96f),
    acStatus = Status.Unknown, acText = "Not tested yet. The test takes 2 minutes at idle.", acEngagementsLastTrip = null,
)

/** One card for A/C and cooling, on Home and Health. Clearly says the A/C part is inferred. */
@Composable
fun AcCoolingCard(state: AcCoolingState, modifier: Modifier = Modifier, onOpen: () -> Unit = {}, onRunTest: () -> Unit = {}) {
    PlainCard(modifier, onClick = onOpen) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.AcUnit, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
                Text("A/C & cooling", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 8.dp).weight(1f))
                StatusBadge(state.overall)
            }
            Part(Icons.Outlined.Thermostat, "Cooling at idle", state.coolingStatus, state.coolingText)
            if (state.coolingCurve.size > 1) Sparkline(state.coolingCurve, color = state.coolingStatus.style().accent, normalRange = 85f..100f)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Part(Icons.Outlined.AcUnit, "A/C", state.acStatus, state.acText)
            if (state.acEngagementsLastTrip != null) {
                Text(
                    "Last trip: compressor switched on about ${state.acEngagementsLastTrip} times.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Info, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    "Most cars have no A/C sensor. The app works this out from engine load and pressure.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 6.dp),
                )
            }
            if (state.acStatus == Status.Unknown) {
                Button(onClick = onRunTest, modifier = Modifier.fillMaxWidth()) { Text("Run the A/C test (7 min)") }
            } else if (state.coolingStatus == Status.Watch || state.coolingStatus == Status.Bad) {
                OutlinedButton(onClick = onOpen, modifier = Modifier.fillMaxWidth()) { Text("Do the bonnet check") }
            }
        }
    }
}

@Composable
private fun Part(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, status: Status, text: String) {
    Row(verticalAlignment = Alignment.Top) {
        StatusIcon(status, size = 20)
        Column(Modifier.padding(start = 10.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** Detail page behind the card: what we saw, why it matters, the bonnet check, A/C test history. */
@Composable
fun AcCoolingScreen(state: AcCoolingState, onBack: () -> Unit = {}) {
    DetailShell("A/C & cooling", subtitle = "Ford Figo 2014", onBack = onBack) { m ->
        AdaptiveGrid(m, minCell = 340.dp) {
            fullWidth { AcCoolingCard(state) }
            fullWidth {
                NextActionCard(
                    title = "Bonnet check: is the radiator fan spinning?",
                    body = "Park, leave the engine running and switch the A/C on. Open the bonnet: the fan behind the radiator should spin within a minute. If it doesn't, ask the mechanic to check the fan, its relay and fuse.",
                    actionLabel = "Mark as checked", onAction = {},
                )
            }
            fullWidth { SectionHeader("A/C tests") }
            item { TestRow("2 Dec 2026", Status.Good, "Compressor switched on 9 times in 2 min. Battery dip 0.3 V.") }
            item { TestRow("14 Sep 2026", Status.Watch, "Compressor cycled very fast (22 times in 2 min). Gas may be low.") }
            fullWidth {
                Column {
                    InfoButton("A/C and cooling", {})
                    Text(
                        "Cooling problems can be checked by OBD. A/C gas level, belts and the cabin blower can't: a mechanic has to look.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun TestRow(date: String, status: Status, text: String) {
    PlainCard {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
            StatusIcon(status)
            Column(Modifier.padding(start = 12.dp)) {
                Text(date, style = MaterialTheme.typography.titleSmall)
                Text(text, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@ScreenPreviews
@Composable
private fun AcCoolingScreenPreview() = ScreenPreview { AcCoolingScreen(sampleAcCooling) }

@Preview(name = "card, AC never tested", widthDp = 360)
@Composable
private fun AcCoolingNeverTestedPreview() = PreviewSurface { AcCoolingCard(neverTestedAc) }
