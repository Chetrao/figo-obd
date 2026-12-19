package com.chetrao.figoobd.ui.carfile

import com.chetrao.figoobd.View
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.chetrao.figoobd.core.designsystem.component.SectionHeader
import com.chetrao.figoobd.core.designsystem.component.fullWidth
import com.chetrao.figoobd.core.designsystem.icon.outlined.Description
import com.chetrao.figoobd.core.designsystem.icon.outlined.LocalGasStation
import com.chetrao.figoobd.core.designsystem.icon.outlined.Receipt
import com.chetrao.figoobd.core.designsystem.preview.ScreenPreviews
import com.chetrao.figoobd.ui.model.FillItem
import com.chetrao.figoobd.ui.model.Fmt
import com.chetrao.figoobd.ui.model.TankSummary
import com.chetrao.figoobd.ui.sample.Sample
import com.chetrao.figoobd.ui.shell.AppShell
import com.chetrao.figoobd.ui.shell.ScreenPreview
import com.chetrao.figoobd.ui.shell.Tab

data class FuelActions(
    val onOpen: (View) -> Unit = {},
    val onPayment: () -> Unit = {},
    val onAddFill: () -> Unit = {},
    val onDeleteFill: (FillItem) -> Unit = {},
    val onCalibrate: (Double) -> Unit = {},
)

/** Car file tab. Fuel, maintenance and personal files. */
@Composable
fun CarFileScreen(
    car: String,
    fills: List<FillItem>,
    tank: TankSummary?,
    actions: FuelActions = FuelActions(),
    initial: CarFileSection = CarFileSection.Fuel,
    onSelect: (Tab) -> Unit = {},
) {
    var section by rememberSaveable { mutableStateOf(initial) }
    var deleting by remember { mutableStateOf<FillItem?>(null) }
    AppShell(Tab.CarFile, "Car file", subtitle = car, onSelect = onSelect) { m ->
        AdaptiveGrid(m, contentPadding = com.chetrao.figoobd.ui.shell.tabPadding, minCell = 340.dp) {
            fullWidth {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    CarFileSection.entries.forEachIndexed { i, s ->
                        SegmentedButton(s == section, { section = s }, SegmentedButtonDefaults.itemShape(i, CarFileSection.entries.size), label = { Text(s.label) })
                    }
                }
            }
            fullWidth { Button({ actions.onOpen(View.Library) }, Modifier.fillMaxWidth()) { Text("Chat with manual & service records") } }
            when (section) {
                CarFileSection.Fuel -> fuel(fills, tank, actions) { deleting = it }
                CarFileSection.Service -> fullWidth {
                    Column {
                        Button({ actions.onOpen(View.Maintenance) }) { Text("All cars · maintenance reminders") }
                        OutlinedButton({ actions.onOpen(View.Seller) }) { Text("Seller report") }
                        Button({ actions.onOpen(View.Service) }) { Text("Service history & bills") }
                        OutlinedButton({ actions.onOpen(View.Workshop) }) { Text("Workshop & re-check") }
                    }
                }
                CarFileSection.Documents -> fullWidth {
                    Column {
                        Button({ actions.onOpen(View.Documents) }) { Text("Document wallet & expiry dates") }
                        OutlinedButton({ actions.onOpen(View.Manuals) }) { Text("Owner manual · ask with page references") }
                    }
                }
            }
        }
    }
    deleting?.let { f ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete this fill-up?") },
            text = { Text("${f.date}: ${Fmt.n2(f.litres)} L for ${Fmt.rupees(f.total)}. Tank-to-tank mileage is worked out again without it.") },
            confirmButton = { TextButton(onClick = { deleting = null; actions.onDeleteFill(f) }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Keep") } },
        )
    }
}

private fun androidx.compose.foundation.lazy.grid.LazyGridScope.fuel(
    fills: List<FillItem>, tank: TankSummary?, a: FuelActions, onDelete: (FillItem) -> Unit,
) {
    fullWidth {
        Button(onClick = a.onAddFill, Modifier.fillMaxWidth()) {
            Icon(Icons.Outlined.Add, null); Text("Log a fill-up", Modifier.padding(start = 8.dp))
        }
    }
    fullWidth { OutlinedButton(a.onPayment) { Text("Log from payment or missed fill") } }
    fullWidth { SectionHeader("Measured mileage, tank to tank") }
    if (tank == null) {
        fullWidth {
            PlainCard {
                Text(
                    "Fill to full and log it. Log the next full fill too. Real mileage appears after the second full tank.",
                    style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(16.dp),
                )
            }
        }
    } else {
        fullWidth {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MetricTile("Average", Fmt.n1(tank.averageKmpl), "km/L", Modifier.weight(1f), caption = "₹${Fmt.n2(tank.costPerKm)} per km")
                MetricTile("Last tank", Fmt.n1(tank.lastKmpl), "km/L", Modifier.weight(1f))
            }
        }
        if (tank.estimateNote != null) {
            fullWidth {
                PlainCard {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(tank.estimateNote, style = MaterialTheme.typography.bodyMedium)
                        tank.calibrateFactor?.let { f ->
                            Text(
                                "Calibrating makes the trip fuel and cost estimates match the pump.",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            FilledTonalButton(onClick = { a.onCalibrate(f) }) { Text("Calibrate fuel estimate (×${Fmt.n2(f)})") }
                        }
                    }
                }
            }
        }
    }
    fullWidth { SectionHeader("Fill-ups") }
    if (fills.isEmpty()) fullWidth { EmptyState(Icons.Outlined.LocalGasStation, "No fill-ups yet", "Log one each time you fill up. Full fills give real mileage.") }
    fills.forEach { f -> item(key = f.id) { FillCard(f) { onDelete(f) } } }
}

@Composable
private fun FillCard(f: FillItem, onDelete: () -> Unit) {
    PlainCard {
        Row(Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Receipt, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                Text("${f.date} · ${Fmt.n2(f.litres)} L", style = MaterialTheme.typography.titleSmall)
                Text(
                    "${Fmt.n0(f.odo)} km · ₹${Fmt.n2(f.perLitre)}/L · ${if (f.estimated) "estimate" else if (f.full) "full" else "partial"}",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(Fmt.rupees(f.total), style = MaterialTheme.typography.titleSmall)
            IconButton(onClick = onDelete) { Icon(Icons.Outlined.Delete, contentDescription = "Delete fill-up of ${f.date}") }
        }
    }
}

@ScreenPreviews
@Composable
private fun CarFileFuelPreview() = ScreenPreview { CarFileScreen(Sample.CAR, Sample.fillItems, Sample.tank) }

@Preview(name = "no fill-ups", device = "spec:width=360dp,height=900dp,dpi=420")
@Composable
private fun CarFileFuelEmptyPreview() = ScreenPreview { CarFileScreen(Sample.CAR, emptyList(), null) }

@Preview(name = "service coming", device = "spec:width=360dp,height=900dp,dpi=420")
@Composable
private fun CarFileServiceComingPreview() = ScreenPreview { CarFileScreen(Sample.CAR, emptyList(), null, initial = CarFileSection.Service) }
