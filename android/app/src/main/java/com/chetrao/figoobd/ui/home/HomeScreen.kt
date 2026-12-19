package com.chetrao.figoobd.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.chetrao.figoobd.core.designsystem.component.fullWidth
import com.chetrao.figoobd.core.designsystem.icon.outlined.AutoAwesome
import com.chetrao.figoobd.core.designsystem.preview.ScreenPreviews
import com.chetrao.figoobd.ui.cooling.AcCoolingCard
import com.chetrao.figoobd.ui.cooling.acCoolingFrom
import com.chetrao.figoobd.ui.health.CheckCard
import com.chetrao.figoobd.ui.model.CheckItem
import com.chetrao.figoobd.ui.model.Fmt
import com.chetrao.figoobd.ui.model.HealthSummary
import com.chetrao.figoobd.ui.model.LiveData
import com.chetrao.figoobd.ui.model.TripItem
import com.chetrao.figoobd.ui.sample.Sample
import com.chetrao.figoobd.ui.shell.AppShell
import com.chetrao.figoobd.ui.shell.ScreenPreview
import com.chetrao.figoobd.ui.shell.Tab
import com.chetrao.figoobd.ui.trips.TripCard

data class HomeState(
    val car: String,
    val carDetail: String,
    val adapterPicked: Boolean,
    val live: LiveData,
    val health: HealthSummary,
    val checks: List<CheckItem>,
    val lastTrip: TripItem?,
)

data class HomeActions(
    val onAsk: () -> Unit = {},
    val onDashboard: () -> Unit = {},
    val widgets: List<com.chetrao.figoobd.ui.dashboard.Widget> = emptyList(),
    val reminders: List<String> = emptyList(),
    val onStart: () -> Unit = {},
    val onStop: () -> Unit = {},
    val onFullCheck: () -> Unit = {},
    val onAcTest: () -> Unit = {},
    val onPickAdapter: () -> Unit = {},
    val onOpenTrip: (TripItem) -> Unit = {},
    val onAnalyze: () -> Unit = {},
)

@Composable
fun HomeScreen(state: HomeState, actions: HomeActions = HomeActions(), onSelect: (Tab) -> Unit = {}) {
    val live = state.live
    AppShell(
        Tab.Home, state.car, subtitle = state.carDetail, onSelect = onSelect,
        actions = { IconButton(onClick = actions.onAnalyze) { Icon(Icons.Outlined.AutoAwesome, contentDescription = "Review my trips") } },
    ) { m ->
        AdaptiveGrid(m, contentPadding = com.chetrao.figoobd.ui.shell.tabPadding, minCell = 420.dp) {
            if (live.engineOn) {
                fullWidth {
                    LiveStrip(
                        listOf(
                            LiveValue("Speed", Fmt.n0(live.speed), "km/h"), LiveValue("Engine", Fmt.n0(live.rpm), "rpm"),
                            LiveValue("Coolant", Fmt.n0(live.coolant), "°C"), LiveValue("Battery", Fmt.n1(live.volts), "V"),
                        ),
                        statusText = "Driving · ${Fmt.n1(live.tripKm)} km · ${Fmt.rupees(live.tripCost)} · ${Fmt.minutes(live.tripMinutes)}",
                    )
                }
            }
            item { LoggingCard(live, state.adapterPicked, actions) }
            fullWidth { OutlinedButton(actions.onAsk) { Text("Ask about a problem") } }
            actions.reminders.forEach { note -> fullWidth { Text(note, color = MaterialTheme.colorScheme.primary) } }
            item { HealthHero(state.health, live.logging, actions.onFullCheck) }
            nextAction(state, actions, onSelect)?.let { (title, body, label, go) ->
                fullWidth { NextActionCard(title, body, label, go) }
            }
            fullWidth { SectionHeader("Dashboard", actionLabel = "Customise", onAction = actions.onDashboard) }
            if (actions.widgets.isNotEmpty()) fullWidth { com.chetrao.figoobd.ui.dashboard.DashboardWidgets(actions.widgets) }
            fullWidth { SectionHeader("Car health", actionLabel = "All checks", onAction = { onSelect(Tab.Health) }) }
            item { AcCoolingCard(acCoolingFrom(state.checks), onOpen = { onSelect(Tab.Health) }, onRunTest = actions.onAcTest) }
            topChecks(state.checks).forEach { c -> item(key = c.key) { CheckCard(c, onInfo = { onSelect(Tab.Health) }) } }
            if (state.lastTrip != null) {
                fullWidth { SectionHeader("Last journey", actionLabel = "All trips", onAction = { onSelect(Tab.Trips) }) }
                item { TripCard(state.lastTrip, onClick = { actions.onOpenTrip(state.lastTrip) }) }
            }
        }
    }
}

/** The three checks worth showing on Home: problems first, then the basics. */
private fun topChecks(checks: List<CheckItem>): List<CheckItem> {
    val rest = checks.filter { it.key != "cooling" && it.key != "ac" }
    val order = listOf(Status.Bad, Status.Watch, Status.Good, Status.Unknown)
    return rest.sortedBy { order.indexOf(it.status) }.take(3)
}

private data class Next(val title: String, val body: String, val label: String, val go: () -> Unit)

private fun nextAction(s: HomeState, a: HomeActions, onSelect: (Tab) -> Unit): Next? {
    if (!s.adapterPicked) return Next(
        "Pick your adapter", "Pair the OBD adapter in your phone's Bluetooth settings (PIN 1234 or 0000), then choose it for this car.",
        "Choose adapter", a.onPickAdapter,
    )
    if (!s.live.logging) return Next(
        "Switch on logging", "Leave it on. It finds the adapter and records every drive by itself, even with the screen off.",
        "Start logging", a.onStart,
    )
    val worst = s.checks.firstOrNull { it.status == Status.Bad } ?: s.checks.firstOrNull { it.status == Status.Watch } ?: return null
    return Next(worst.title.substringBefore(" ("), worst.verdict, "See details") { onSelect(Tab.Health) }
}

@Composable
private fun LoggingCard(live: LiveData, adapterPicked: Boolean, a: HomeActions) {
    val status = when {
        !live.logging -> Status.Unknown
        live.statusText == "Logging" -> Status.Good
        else -> Status.Watch
    }
    PlainCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Logging", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                StatusBadge(status, label = live.statusText)
            }
            Text(
                if (live.logging) "Records every drive by itself, even with the screen off. Stop it only if you need the adapter for something else."
                else "Off. Switch it on and leave it on: it connects to the adapter whenever the car is running.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (live.logging) OutlinedButton(onClick = a.onStop) { Text("Stop logging") }
                else Button(onClick = a.onStart, enabled = adapterPicked) { Text("Start logging") }
            }
        }
    }
}

@Composable
private fun HealthHero(h: HealthSummary, logging: Boolean, onFullCheck: () -> Unit) {
    PlainCard {
        FlowRow(
            Modifier.padding(20.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            ScoreRing(h.score, h.status, size = 132.dp)
            Column(Modifier.weight(1f, fill = false).padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                StatusBadge(h.status)
                Text(h.verdict, style = MaterialTheme.typography.headlineSmall)
                Text(h.detail, style = MaterialTheme.typography.bodyMedium)
                Text(h.lastCheck, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (logging) Row { AssistChip(onClick = onFullCheck, label = { Text("Run full check") }) }
            }
        }
    }
}

private val sampleHome = HomeState(
    car = Sample.CAR, carDetail = "84,250 km · Petrol · 1.2 L", adapterPicked = true,
    live = Sample.liveOff.copy(logging = true, statusText = "Waiting for the car"),
    health = Sample.summary, checks = Sample.checkItems, lastTrip = Sample.tripItems.first(),
)

@Preview(name = "Home with Ask AI", widthDp = 390, heightDp = 844)
@ScreenPreviews
@Composable
private fun HomePreview() = ScreenPreview { HomeScreen(sampleHome) }

@Preview(name = "driving", device = "spec:width=360dp,height=3000dp,dpi=420")
@Composable
private fun HomeDrivingPreview() = ScreenPreview { HomeScreen(sampleHome.copy(live = Sample.liveDriving)) }

@Preview(name = "no adapter, first day", device = "spec:width=360dp,height=1800dp,dpi=420")
@Composable
private fun HomeEmptyPreview() = ScreenPreview {
    HomeScreen(
        sampleHome.copy(
            adapterPicked = false, live = Sample.liveOff, health = Sample.noSummary, lastTrip = null,
            checks = Sample.checkItems.map { it.copy(status = Status.Unknown, statusLabel = null) },
        ),
    )
}
