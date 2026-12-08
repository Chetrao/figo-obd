package com.chetrao.figoobd.ui.catalogue

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import com.chetrao.figoobd.core.designsystem.icon.outlined.AddCircleOutline
import com.chetrao.figoobd.core.designsystem.icon.outlined.Block
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.chetrao.figoobd.core.designsystem.component.AdaptiveGrid
import com.chetrao.figoobd.core.designsystem.component.InfoButton
import com.chetrao.figoobd.core.designsystem.component.PlainCard
import com.chetrao.figoobd.core.designsystem.component.SectionHeader
import com.chetrao.figoobd.core.designsystem.component.fullWidth
import com.chetrao.figoobd.core.designsystem.preview.ScreenPreviews
import com.chetrao.figoobd.core.designsystem.theme.MetricValueStyle
import com.chetrao.figoobd.ui.sample.Sample
import com.chetrao.figoobd.ui.shell.DetailShell
import com.chetrao.figoobd.ui.shell.ScreenPreview

private val insights = listOf(
    Sample.Reading("Mileage now", "Worked out by the app", "15.8", "km/L", "From fuel flow and speed.", "Figo city: 13–17 km/L"),
    Sample.Reading("Trip cost", "Worked out by the app", "₹142", "", "Fuel used × your fuel price.", ""),
    Sample.Reading("Idle cost", "Worked out by the app", "₹8", "", "Fuel burnt while standing still this trip.", ""),
    Sample.Reading("Charging status", "Worked out by the app", "OK", "", "Is the alternator charging the battery?", "13.5–14.8 V running"),
    Sample.Reading("Warm-up time", "Worked out by the app", "4", "min", "Time until the engine reaches normal temperature.", "3–8 min"),
    Sample.Reading("CO₂ estimate", "Worked out by the app", "2.9", "kg", "Carbon dioxide from this trip's fuel.", ""),
)

/** Every reading this car reports, grouped, explained, with live values. Unsupported ones greyed out. */
@Composable
fun CatalogueScreen(onBack: () -> Unit = {}) {
    DetailShell("What my car reports", subtitle = "${Sample.CAR} · 11 of 15 readings", onBack = onBack) { m ->
        AdaptiveGrid(m, minCell = 320.dp) {
            fullWidth {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("All", "Engine", "Fuel & air", "Emissions", "Electrical", "Temperatures", "Insights").forEachIndexed { i, g ->
                        FilterChip(selected = i == 0, onClick = {}, label = { Text(g) })
                    }
                }
            }
            val groups = Sample.readings.groupBy { it.group } + mapOf("Worked out by the app" to insights)
            groups.forEach { (group, list) ->
                fullWidth { SectionHeader(group) }
                list.sortedBy { !it.supported }.forEach { r -> item { ReadingCard(r) } }
            }
        }
    }
}

@Composable
private fun ReadingCard(r: Sample.Reading) {
    val dim = if (r.supported) 1f else 0.5f
    PlainCard {
        Column(Modifier.padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(r.name, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = dim), modifier = Modifier.weight(1f))
                if (r.supported) {
                    IconButton(onClick = {}) { Icon(Icons.Outlined.AddCircleOutline, contentDescription = "Add ${r.name} to dashboard", tint = MaterialTheme.colorScheme.primary) }
                }
            }
            if (r.supported) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(r.value ?: "--", style = MetricValueStyle)
                    Text(r.unit, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp, bottom = 3.dp))
                }
                Text(r.plain, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(end = 12.dp))
                if (r.typical.isNotEmpty()) Text("Normal: ${r.typical}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                InfoButton(r.name, {})
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)) {
                    Icon(Icons.Outlined.Block, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = dim))
                    Text("Your car doesn't report this", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f), modifier = Modifier.padding(start = 6.dp))
                }
            }
        }
    }
}

@ScreenPreviews
@Composable
private fun CataloguePreview() = ScreenPreview { CatalogueScreen() }
