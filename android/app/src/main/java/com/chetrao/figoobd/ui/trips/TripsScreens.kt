package com.chetrao.figoobd.ui.trips

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import com.chetrao.figoobd.core.designsystem.icon.automirrored.outlined.CallMerge
import com.chetrao.figoobd.core.designsystem.icon.outlined.ContentCut
import com.chetrao.figoobd.core.designsystem.icon.outlined.Lightbulb
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.chetrao.figoobd.core.designsystem.component.AdaptiveGrid
import com.chetrao.figoobd.core.designsystem.component.MetricTile
import com.chetrao.figoobd.core.designsystem.component.PlainCard
import com.chetrao.figoobd.core.designsystem.component.ScoreRing
import com.chetrao.figoobd.core.designsystem.component.SectionHeader
import com.chetrao.figoobd.core.designsystem.component.Status
import com.chetrao.figoobd.core.designsystem.component.fullWidth
import com.chetrao.figoobd.core.designsystem.component.style
import com.chetrao.figoobd.core.designsystem.preview.ScreenPreviews
import com.chetrao.figoobd.ui.sample.Sample
import com.chetrao.figoobd.ui.shell.AppShell
import com.chetrao.figoobd.ui.shell.DetailShell
import com.chetrao.figoobd.ui.shell.ScreenPreview
import com.chetrao.figoobd.ui.shell.Tab

private fun scoreStatus(score: Int) = when {
    score >= 80 -> Status.Good
    score >= 60 -> Status.Watch
    else -> Status.Bad
}

/** One journey in a list. Score ring, route, and the three numbers owners care about. */
@Composable
fun TripCard(trip: Sample.Trip, modifier: Modifier = Modifier, showMenu: Boolean = false) {
    PlainCard(modifier, onClick = {}) {
        Row(Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            ScoreRing(trip.score, scoreStatus(trip.score), size = 52.dp, caption = "")
            Column(Modifier.padding(start = 14.dp).weight(1f)) {
                Text("${trip.from} → ${trip.to}", style = MaterialTheme.typography.titleMedium)
                Text("${trip.day}, ${trip.time} · ${trip.minutes} min" + if (trip.stops > 0) " · ${trip.stops} stop" else "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("${trip.km} km  ·  ${trip.kmpl} km/L  ·  ₹${trip.cost}", style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"), modifier = Modifier.padding(top = 2.dp))
            }
            if (showMenu) IconButton(onClick = {}) { Icon(Icons.Outlined.MoreVert, contentDescription = "More for this trip") }
        }
    }
}

@Composable
fun TripsScreen(showCombinePrompt: Boolean, onSelect: (Tab) -> Unit = {}) {
    AppShell(Tab.Trips, "Trips", subtitle = Sample.CAR, onSelect = onSelect) { m ->
        AdaptiveGrid(m, minCell = 340.dp) {
            fullWidth {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    listOf("This week", "This month").forEachIndexed { i, l ->
                        SegmentedButton(i == 0, {}, SegmentedButtonDefaults.itemShape(i, 2), label = { Text(l) })
                    }
                }
            }
            fullWidth {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MetricTile("Distance", "189", "km", Modifier.weight(1f))
                    MetricTile("Fuel cost", "₹1,167", "", Modifier.weight(1f))
                }
            }
            fullWidth {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MetricTile("Mileage", "16.4", "km/L", Modifier.weight(1f), status = Status.Good)
                    MetricTile("Idling", "38", "min", Modifier.weight(1f), caption = "Cost ₹41")
                }
            }
            if (showCombinePrompt) fullWidth { CombinePrompt() }
            fullWidth { SectionHeader("Journeys") }
            items(Sample.trips.size) { i ->
                val t = Sample.trips[i]
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    TripCard(t, showMenu = true)
                    if (t.gapToPrevMin != null) MergeHint(t.gapToPrevMin)
                }
            }
        }
    }
}

/** Shown under a trip that started soon after the previous one ended. */
@Composable
private fun MergeHint(gap: Int) {
    Row(
        Modifier.fillMaxWidth().padding(start = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("$gap min after the previous trip. Same journey?", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        TextButton(onClick = {}) {
            Icon(Icons.AutoMirrored.Outlined.CallMerge, null, Modifier.size(18.dp)); Text("Merge with previous", Modifier.padding(start = 6.dp))
        }
    }
}

/** One-time prompt after the trip-pause update. */
@Composable
private fun CombinePrompt() {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        shape = MaterialTheme.shapes.large,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Combine split trips?", style = MaterialTheme.typography.titleMedium)
            Text(
                "Before this update, switching the engine off at a signal started a new trip. We found 7 trips less than 10 minutes apart. Combine them into 3 journeys?",
                style = MaterialTheme.typography.bodyMedium,
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = {}) { Text("Not now") }
                Button(onClick = {}, modifier = Modifier.padding(start = 8.dp)) { Text("Combine") }
            }
        }
    }
}

data class TimelineEvent(val time: String, val title: String, val detail: String, val kind: Kind) {
    enum class Kind { Drive, Stop, Note, Warning }
}

private val sampleTimeline = listOf(
    TimelineEvent("6:42 pm", "Started", "Engine warm in 4 min", TimelineEvent.Kind.Drive),
    TimelineEvent("6:42–7:05", "Drove 9.8 km", "Mostly 20–40 km/h, heavy traffic", TimelineEvent.Kind.Drive),
    TimelineEvent("7:05", "Stopped 3 min", "Engine off at a signal. Same trip continued.", TimelineEvent.Kind.Stop),
    TimelineEvent("7:08–7:22", "Drove 6.1 km", "Smooth. Best mileage of the trip: 17.2 km/L", TimelineEvent.Kind.Drive),
    TimelineEvent("7:22", "Idled 7 min", "Coolant rose to 103 °C while standing", TimelineEvent.Kind.Warning),
    TimelineEvent("7:34", "Arrived", "18.4 km in 52 min", TimelineEvent.Kind.Note),
)

/** Journey detail: score, numbers, a map-free timeline, and tips. Merge and Split live in the menu. */
@Composable
fun TripDetailScreen(trip: Sample.Trip, onBack: () -> Unit = {}) {
    DetailShell(
        "${trip.from} → ${trip.to}", subtitle = "${trip.day}, ${trip.time}", onBack = onBack,
        actions = { IconButton(onClick = {}) { Icon(Icons.Outlined.MoreVert, contentDescription = "Merge, split or delete") } },
    ) { m ->
        AdaptiveGrid(m, minCell = 340.dp) {
            fullWidth {
                PlainCard {
                    Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                        ScoreRing(trip.score, scoreStatus(trip.score), size = 112.dp, caption = "trip score")
                        Column(Modifier.padding(start = 20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Good drive, slow traffic", style = MaterialTheme.typography.titleLarge)
                            Text("Smooth speed changes. 7 minutes of idling cost about ₹8.", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
            fullWidth {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MetricTile("Distance", "${trip.km}", "km", Modifier.weight(1f))
                    MetricTile("Cost", "₹${trip.cost}", "", Modifier.weight(1f), caption = "₹103/L")
                }
            }
            fullWidth {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MetricTile("Mileage", "${trip.kmpl}", "km/L", Modifier.weight(1f), status = Status.Good, onInfo = {})
                    MetricTile("Stopped", "3", "min", Modifier.weight(1f), caption = "Not counted as idling")
                }
            }
            fullWidth { SectionHeader("What happened") }
            fullWidth { Timeline(sampleTimeline) }
            fullWidth { SectionHeader("Tips") }
            item { Tip("Switching off at long signals saves fuel. The trip continues if you restart within 10 minutes.") }
            item { Tip("The engine got hot while you idled at the end. See A/C & cooling on Health.") }
            fullWidth {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = {}, Modifier.weight(1f)) {
                        Icon(Icons.AutoMirrored.Outlined.CallMerge, null, Modifier.size(18.dp)); Text("Merge with previous", Modifier.padding(start = 6.dp))
                    }
                    OutlinedButton(onClick = {}, Modifier.weight(1f)) {
                        Icon(Icons.Outlined.ContentCut, null, Modifier.size(18.dp)); Text("Split here", Modifier.padding(start = 6.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun Timeline(events: List<TimelineEvent>) {
    PlainCard {
        Column(Modifier.padding(vertical = 8.dp)) {
            events.forEachIndexed { i, e ->
                val dot: Color = when (e.kind) {
                    TimelineEvent.Kind.Drive -> MaterialTheme.colorScheme.primary
                    TimelineEvent.Kind.Stop -> MaterialTheme.colorScheme.outline
                    TimelineEvent.Kind.Note -> MaterialTheme.colorScheme.secondary
                    TimelineEvent.Kind.Warning -> Status.Watch.style().accent
                }
                Row(Modifier.height(IntrinsicSize.Min).padding(horizontal = 16.dp)) {
                    Text(e.time, style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(76.dp).padding(top = 10.dp))
                    Column(Modifier.fillMaxHeight().width(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.width(2.dp).height(12.dp).background(if (i == 0) Color.Transparent else MaterialTheme.colorScheme.outlineVariant))
                        Box(Modifier.size(10.dp).background(dot, CircleShape))
                        Box(Modifier.width(2.dp).weight(1f).background(if (i == events.lastIndex) Color.Transparent else MaterialTheme.colorScheme.outlineVariant))
                    }
                    Column(Modifier.padding(start = 10.dp, top = 6.dp, bottom = 10.dp)) {
                        Text(e.title, style = MaterialTheme.typography.titleSmall)
                        Text(e.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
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
private fun TripsPreview() = ScreenPreview { TripsScreen(showCombinePrompt = true) }

@ScreenPreviews
@Composable
private fun TripDetailPreview() = ScreenPreview { TripDetailScreen(Sample.trips.first()) }
