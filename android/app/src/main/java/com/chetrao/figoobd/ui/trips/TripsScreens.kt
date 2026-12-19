package com.chetrao.figoobd.ui.trips

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.chetrao.figoobd.core.designsystem.component.AdaptiveGrid
import com.chetrao.figoobd.core.designsystem.component.EmptyState
import com.chetrao.figoobd.core.designsystem.component.MetricTile
import com.chetrao.figoobd.core.designsystem.component.PlainCard
import com.chetrao.figoobd.core.designsystem.component.ScoreRing
import com.chetrao.figoobd.core.designsystem.component.SectionHeader
import com.chetrao.figoobd.core.designsystem.component.Sparkline
import com.chetrao.figoobd.core.designsystem.component.fullWidth
import com.chetrao.figoobd.core.designsystem.icon.outlined.Lightbulb
import com.chetrao.figoobd.core.designsystem.icon.outlined.Route
import com.chetrao.figoobd.core.designsystem.preview.ScreenPreviews
import com.chetrao.figoobd.ui.model.Fmt
import com.chetrao.figoobd.ui.model.TripItem
import com.chetrao.figoobd.ui.model.TripTotals
import com.chetrao.figoobd.ui.model.scoreStatus
import com.chetrao.figoobd.ui.sample.Sample
import com.chetrao.figoobd.ui.shell.AppShell
import com.chetrao.figoobd.ui.shell.DetailShell
import com.chetrao.figoobd.ui.shell.ScreenPreview
import com.chetrao.figoobd.ui.shell.Tab

/** One journey in a list: score ring, when, and the three numbers owners care about. */
@Composable
fun TripCard(trip: TripItem, modifier: Modifier = Modifier, onClick: () -> Unit = {}) {
    PlainCard(modifier, onClick = onClick) {
        Row(Modifier.padding(16.dp, 12.dp), verticalAlignment = Alignment.CenterVertically) {
            ScoreRing(trip.score, scoreStatus(trip.score), size = 52.dp, caption = "")
            Column(Modifier.padding(start = 14.dp).weight(1f)) {
                Text(trip.title, style = MaterialTheme.typography.titleMedium)
                Text("${Fmt.minutes(trip.minutes.toDouble())} · ${Fmt.n1(trip.km)} km", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    "${trip.kmpl?.let { Fmt.n1(it) + " km/L" } ?: "– km/L"}  ·  ${Fmt.rupees(trip.cost)}",
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"), modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
    }
}

/** Trips tab: week or month totals, then every journey (newest first). */
@Composable
fun TripsScreen(
    car: String,
    trips: List<TripItem>,
    week: TripTotals,
    month: TripTotals,
    onOpen: (TripItem) -> Unit = {},
    onSelect: (Tab) -> Unit = {},
) {
    var period by rememberSaveable { mutableIntStateOf(0) }
    val t = if (period == 0) week else month
    AppShell(Tab.Trips, "Trips", subtitle = car, onSelect = onSelect) { m ->
        AdaptiveGrid(m, contentPadding = com.chetrao.figoobd.ui.shell.tabPadding, minCell = 340.dp) {
            fullWidth {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    listOf("This week", "This month").forEachIndexed { i, l ->
                        SegmentedButton(i == period, { period = i }, SegmentedButtonDefaults.itemShape(i, 2), label = { Text(l) })
                    }
                }
            }
            fullWidth {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MetricTile("Distance", Fmt.n0(t.km), "km", Modifier.weight(1f), caption = "${t.trips} trips")
                    MetricTile("Fuel cost", Fmt.rupees(t.cost), "", Modifier.weight(1f), caption = "${Fmt.n1(t.litres)} L")
                }
            }
            fullWidth {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MetricTile("Mileage", Fmt.n1(t.kmpl), "km/L", Modifier.weight(1f), caption = "Estimated from engine data")
                    MetricTile(
                        "Average score", t.avgScore?.toString() ?: "–", "", Modifier.weight(1f),
                        status = t.avgScore?.let { scoreStatus(it) }, caption = "Driving ${Fmt.minutes(t.drivingMinutes)}",
                    )
                }
            }
            fullWidth { SectionHeader("Journeys") }
            if (trips.isEmpty()) {
                fullWidth { EmptyState(Icons.Outlined.Route, "No trips yet", "Start logging on Home and drive. Every drive is recorded by itself.") }
            }
            items(trips.size, key = { trips[it].id }) { i -> TripCard(trips[i], onClick = { onOpen(trips[i]) }) }
        }
    }
}

/** Journey detail: score, numbers, speed over the trip, driving style and tips. */
@Composable
fun TripDetailScreen(trip: TripItem, onEdit: () -> Unit = {}, onBack: () -> Unit = {}, onDelete: () -> Unit = {}) {
    var confirm by remember { mutableStateOf(false) }
    DetailShell(trip.title, subtitle = "${Fmt.n1(trip.km)} km in ${Fmt.minutes(trip.minutes.toDouble())}", onBack = onBack) { m ->
        AdaptiveGrid(m, minCell = 340.dp) {
            fullWidth {
                PlainCard {
                    Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                        ScoreRing(trip.score, scoreStatus(trip.score), size = 112.dp, caption = "trip score")
                        Column(Modifier.padding(start = 20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(headline(trip.score), style = MaterialTheme.typography.titleLarge)
                            Text(
                                if (trip.score == null) "A score needs at least 2 minutes of moving."
                                else "Idling ${Fmt.minutes(trip.idleMinutes)}, about ${Fmt.rupees(trip.idleCost)} of fuel.",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
            }
            fullWidth {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MetricTile("Distance", Fmt.n1(trip.km), "km", Modifier.weight(1f))
                    MetricTile("Cost", Fmt.rupees(trip.cost), "", Modifier.weight(1f), caption = "${Fmt.n2(trip.litres)} L")
                }
            }
            fullWidth {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MetricTile("Mileage", trip.kmpl?.let { Fmt.n1(it) } ?: "–", "km/L", Modifier.weight(1f), caption = "Estimated")
                    MetricTile("Top speed", Fmt.n0(trip.maxSpeed), "km/h", Modifier.weight(1f))
                }
            }
            fullWidth { OutlinedButton(onEdit) { Text("Merge or split journeys") } }
            if (trip.speeds.size > 2) {
                fullWidth {
                    PlainCard {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Speed over the trip", style = MaterialTheme.typography.titleSmall)
                            Sparkline(trip.speeds, Modifier.height(96.dp))
                        }
                    }
                }
            }
            if (trip.coach.isNotBlank()) {
                fullWidth { SectionHeader("Driving coach") }
                fullWidth { PlainCard { Text(trip.coach, Modifier.padding(16.dp)) } }
            }
            fullWidth { SectionHeader("Driving style") }
            fullWidth {
                PlainCard {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Fact("Hard acceleration", "${trip.hardAcc}")
                        Fact("Hard braking", "${trip.hardBrk}")
                        Fact("Above ${"%,d".format(trip.revLimit)} rpm", Fmt.minutes(trip.overRevMinutes))
                        Fact("Above 100 km/h", Fmt.minutes(trip.speedingMinutes))
                        Fact("Idling", Fmt.minutes(trip.idleMinutes))
                    }
                }
            }
            if (trip.tips.isNotEmpty()) {
                fullWidth { SectionHeader("Tips") }
                trip.tips.forEach { item { Tip(it) } }
            }
            fullWidth {
                if (trip.parts > 1) Text("Split the journey to delete individual trips.") else OutlinedButton(onClick = { confirm = true }, Modifier.fillMaxWidth()) {
                    Icon(Icons.Outlined.Delete, null, Modifier.size(18.dp)); Text("Delete this trip", Modifier.padding(start = 6.dp))
                }
            }
        }
    }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Delete this trip?") },
            text = { Text("${trip.title}, ${Fmt.n1(trip.km)} km. It can't be brought back unless you have an export.") },
            confirmButton = { TextButton(onClick = { confirm = false; onDelete() }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Keep") } },
        )
    }
}

private fun headline(score: Int?) = when {
    score == null -> "Short trip"
    score >= 80 -> "Smooth drive"
    score >= 60 -> "Fair drive"
    else -> "Rough drive"
}

@Composable
private fun Fact(label: String, value: String) {
    Row {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"))
    }
}

@Composable
private fun Tip(text: String) {
    PlainCard {
        Row(Modifier.padding(16.dp)) {
            Icon(Icons.Outlined.Lightbulb, null, tint = MaterialTheme.colorScheme.tertiary)
            Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = 12.dp))
        }
    }
}

@ScreenPreviews
@Composable
private fun TripsPreview() = ScreenPreview { TripsScreen(Sample.CAR, Sample.tripItems, Sample.week, Sample.month) }

@Preview(name = "no trips", device = "spec:width=360dp,height=900dp,dpi=420")
@Composable
private fun TripsEmptyPreview() = ScreenPreview { TripsScreen(Sample.CAR, emptyList(), TripTotals(0, 0.0, 0.0, 0.0, 0.0, null), TripTotals(0, 0.0, 0.0, 0.0, 0.0, null)) }

@ScreenPreviews
@Composable
private fun TripDetailPreview() = ScreenPreview { TripDetailScreen(Sample.tripItems.first()) }
