package com.chetrao.figoobd.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import com.chetrao.figoobd.core.designsystem.icon.outlined.AutoAwesome
import com.chetrao.figoobd.core.designsystem.icon.outlined.BatteryChargingFull
import com.chetrao.figoobd.core.designsystem.icon.outlined.LocalGasStation
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.chetrao.figoobd.core.designsystem.component.AdaptiveGrid
import com.chetrao.figoobd.core.designsystem.component.LiveStrip
import com.chetrao.figoobd.core.designsystem.component.LiveValue
import com.chetrao.figoobd.core.designsystem.component.NextActionCard
import com.chetrao.figoobd.core.designsystem.component.PlainCard
import com.chetrao.figoobd.core.designsystem.component.ScoreRing
import com.chetrao.figoobd.core.designsystem.component.SectionHeader
import com.chetrao.figoobd.core.designsystem.component.Status
import com.chetrao.figoobd.core.designsystem.component.StatusBadge
import com.chetrao.figoobd.core.designsystem.component.StatusCard
import com.chetrao.figoobd.core.designsystem.component.fullWidth
import com.chetrao.figoobd.core.designsystem.preview.ScreenPreviews
import com.chetrao.figoobd.ui.cooling.AcCoolingCard
import com.chetrao.figoobd.ui.cooling.AcCoolingState
import com.chetrao.figoobd.ui.cooling.sampleAcCooling
import com.chetrao.figoobd.ui.dashboard.DashboardWidgets
import com.chetrao.figoobd.ui.dashboard.Widget
import com.chetrao.figoobd.ui.dashboard.simplePreset
import com.chetrao.figoobd.ui.shell.AppShell
import com.chetrao.figoobd.ui.shell.ScreenPreview
import com.chetrao.figoobd.ui.shell.Tab
import com.chetrao.figoobd.ui.trips.TripCard
import com.chetrao.figoobd.ui.sample.Sample

data class HomeState(
    val car: String,
    val score: Int?,
    val scoreStatus: Status,
    val verdict: String,
    val verdictDetail: String,
    val lastCheck: String,
    val driving: Boolean,
    val adapterConnected: Boolean,
    val widgets: List<Widget>,
    val acCooling: AcCoolingState,
)

val sampleHome = HomeState(
    car = Sample.CAR, score = 82, scoreStatus = Status.Good,
    verdict = "Your car is mostly fine",
    verdictDetail = "2 things to keep an eye on: cooling at idle and fuel mixture.",
    lastCheck = "Checked today, 6:42 pm", driving = false, adapterConnected = true,
    widgets = simplePreset, acCooling = sampleAcCooling,
)

@Composable
fun HomeScreen(state: HomeState, onSelect: (Tab) -> Unit = {}) {
    AppShell(
        Tab.Home, state.car, subtitle = if (state.adapterConnected) "Adapter connected" else "Adapter not connected",
        onSelect = onSelect,
        actions = {
            IconButton(onClick = {}) { Icon(Icons.Outlined.AutoAwesome, contentDescription = "Ask about my car") }
            IconButton(onClick = {}) { Icon(Icons.Outlined.Settings, contentDescription = "Settings") }
        },
    ) { m ->
        AdaptiveGrid(m, minCell = 420.dp) {
            if (state.driving) {
                fullWidth {
                    LiveStrip(
                        listOf(LiveValue("Speed", "42", "km/h"), LiveValue("Coolant", "96", "°C"), LiveValue("Battery", "14.1", "V"), LiveValue("Mileage", "15.8", "km/L")),
                        statusText = "Driving · trip started 6:42 pm",
                    )
                }
            }
            item { HealthHero(state) }
            item {
                NextActionCard(
                    title = "Check the radiator fan",
                    body = "The engine got hot while standing still. With the A/C on at idle, the fan behind the radiator should spin.",
                    actionLabel = "How to check", onAction = {},
                )
            }
            fullWidth { SectionHeader("Your dashboard", actionLabel = "Edit") }
            fullWidth { DashboardWidgets(state.widgets) }
            fullWidth { SectionHeader("Car health", actionLabel = "All checks") }
            item { AcCoolingCard(state.acCooling) }
            item {
                StatusCard(
                    "Engine", Icons.Outlined.Settings, Status.Good,
                    "No fault codes. Idle is steady.", onInfo = {},
                )
            }
            item {
                StatusCard("Battery", Icons.Outlined.BatteryChargingFull, Status.Good, "Charging normally at 14.1 V.", onInfo = {})
            }
            item {
                StatusCard(
                    "Fuel economy", Icons.Outlined.LocalGasStation, Status.Good,
                    "15.8 km/L this week. Normal for this car.", onInfo = {},
                )
            }
            fullWidth { SectionHeader("Last journey", actionLabel = "All trips") }
            item { TripCard(Sample.trips.first()) }
        }
    }
}

@Composable
private fun HealthHero(state: HomeState) {
    PlainCard {
        FlowRow(
            Modifier.padding(20.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            ScoreRing(state.score, state.scoreStatus, size = 132.dp)
            Column(Modifier.weight(1f, fill = false).padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                StatusBadge(state.scoreStatus)
                Text(state.verdict, style = MaterialTheme.typography.headlineSmall)
                Text(state.verdictDetail, style = MaterialTheme.typography.bodyMedium)
                Text(state.lastCheck, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row { AssistChip(onClick = {}, label = { Text("Run full check") }) }
            }
        }
    }
}

@ScreenPreviews
@Composable
private fun HomePreview() = ScreenPreview { HomeScreen(sampleHome) }

@Preview(name = "driving", device = "spec:width=360dp,height=3000dp,dpi=420")
@Composable
private fun HomeDrivingPreview() = ScreenPreview { HomeScreen(sampleHome.copy(driving = true)) }

@Preview(name = "no adapter, first day", device = "spec:width=360dp,height=900dp,dpi=420")
@Composable
private fun HomeEmptyPreview() = ScreenPreview {
    HomeScreen(
        sampleHome.copy(
            score = null, scoreStatus = Status.Unknown, verdict = "No health check yet",
            verdictDetail = "Plug in the adapter and start the engine. The first check takes about 2 minutes.",
            lastCheck = "Never checked", adapterConnected = false,
            widgets = simplePreset.map { it.copy(value = "--", status = null, caption = "Waiting for data") },
        ),
    )
}
