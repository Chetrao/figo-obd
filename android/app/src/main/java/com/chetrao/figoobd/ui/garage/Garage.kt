package com.chetrao.figoobd.ui.garage

import com.chetrao.figoobd.View
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.chetrao.figoobd.core.designsystem.component.AdaptiveGrid
import com.chetrao.figoobd.core.designsystem.component.PlainCard
import com.chetrao.figoobd.core.designsystem.component.SectionHeader
import com.chetrao.figoobd.core.designsystem.component.Status
import com.chetrao.figoobd.core.designsystem.component.StatusBadge
import com.chetrao.figoobd.core.designsystem.component.fullWidth
import com.chetrao.figoobd.core.designsystem.icon.outlined.Bluetooth
import com.chetrao.figoobd.core.designsystem.preview.ScreenPreviews
import com.chetrao.figoobd.ui.model.CarItem
import com.chetrao.figoobd.ui.sample.Sample
import com.chetrao.figoobd.ui.shell.AppShell
import com.chetrao.figoobd.ui.shell.ScreenPreview
import com.chetrao.figoobd.ui.shell.Tab

data class GarageState(
    val cars: List<CarItem>,
    val adapterName: String,   // blank if the active car has none
    val logging: Boolean,
    val loggingStatus: String,
    val batteryAllowed: Boolean,
    val version: String,
    val log: String?,          // adapter log text when shown
)

data class GarageActions(
    val onSelectCar: (String) -> Unit = {},
    val onEditCar: (String) -> Unit = {},
    val onAddCar: () -> Unit = {},
    val onChangeAdapter: () -> Unit = {},
    val onToggleLog: () -> Unit = {},
    val onSaveLog: () -> Unit = {},
    val onBattery: () -> Unit = {},
    val onOpen: (View) -> Unit = {},
    val onExport: () -> Unit = {},
)

/** Garage: your cars, the adapter, phone settings and your data. */
@Composable
fun GarageScreen(state: GarageState, actions: GarageActions = GarageActions(), onSelect: (Tab) -> Unit = {}) {
    AppShell(Tab.Garage, "Garage", onSelect = onSelect) { m ->
        AdaptiveGrid(m, contentPadding = com.chetrao.figoobd.ui.shell.tabPadding, minCell = 360.dp) {
            fullWidth { SectionHeader("Your cars", actionLabel = "Add car", onAction = actions.onAddCar) }
            state.cars.forEach { c -> item(key = c.id) { CarRow(c, { actions.onSelectCar(c.id) }, { actions.onEditCar(c.id) }) } }
            fullWidth { SectionHeader("Workspaces") }
            fullWidth {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(View.Maintenance, View.Workshop, View.Fleet, View.Nearby, View.Demo).forEach { page ->
                        OutlinedButton({ actions.onOpen(page) }) { Text(if (page == View.Demo) "Capstone demo" else page.name) }
                    }
                }
            }
            fullWidth { SectionHeader("Settings") }
            fullWidth {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button({ actions.onOpen(View.AI) }) { Text("AI configuration") }
                    OutlinedButton({ actions.onOpen(View.Dashboard) }) { Text("Dashboard") }
                    OutlinedButton({ actions.onOpen(View.Trips) }) { Text("Trip gap & merging") }
                }
            }
            fullWidth { SectionHeader("Adapter") }
            item {
                PlainCard {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Bluetooth, null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                state.adapterName.ifBlank { "No adapter picked" },
                                style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(start = 10.dp).weight(1f),
                            )
                            StatusBadge(
                                when { !state.logging -> Status.Unknown; state.loggingStatus == "Logging" -> Status.Good; else -> Status.Watch },
                                label = state.loggingStatus,
                            )
                        }
                        Text(
                            "Reads only. The app never clears codes or changes settings in your car.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = actions.onChangeAdapter) { Text(if (state.adapterName.isBlank()) "Choose adapter" else "Change adapter") }
                            OutlinedButton(onClick = actions.onToggleLog) { Text(if (state.log == null) "Show adapter log" else "Hide adapter log") }
                        }
                        if (state.log != null) {
                            Text(state.log.ifBlank { "Nothing logged yet." }, style = MaterialTheme.typography.bodySmall)
                            TextButton(onClick = actions.onSaveLog) { Text("Save adapter log to Downloads") }
                        }
                    }
                }
            }
            fullWidth { SectionHeader("Phone") }
            item {
                PlainCard {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Background running", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            StatusBadge(if (state.batteryAllowed) Status.Good else Status.Watch, label = if (state.batteryAllowed) "Allowed" else "Not allowed")
                        }
                        Text(
                            "Some phones (OnePlus, Xiaomi, Vivo, Oppo) stop background apps. Allow CarPulse to run in the background and set its battery use to Unrestricted.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        OutlinedButton(onClick = actions.onBattery) { Text(if (state.batteryAllowed) "Open app battery settings" else "Allow background running") }
                    }
                }
            }
            fullWidth { SectionHeader("Your data") }
            item {
                PlainCard {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Save private JSON to Downloads with vehicles, trips, health, fuel and service records. Keys, chats and attachment files stay on this phone.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Button(onClick = actions.onExport) { Text("Export garage") }
                        OutlinedButton({ actions.onOpen(View.Backup) }) { Text("Restore backup") }
                    }
                }
            }
            fullWidth {
                Text(
                    "${state.version} · read-only: never clears codes or writes to the car.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun CarRow(c: CarItem, onSelect: () -> Unit, onEdit: () -> Unit) {
    PlainCard(onClick = onSelect) {
        Row(Modifier.padding(start = 8.dp, top = 12.dp, bottom = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected = c.active, onClick = onSelect)
            Column(Modifier.padding(start = 4.dp).weight(1f)) {
                Text(c.label, style = MaterialTheme.typography.titleMedium)
                Text(c.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (c.active) Text("Active car", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
            IconButton(onClick = onEdit) { Icon(Icons.Outlined.Edit, contentDescription = "Edit ${c.label}") }
        }
    }
}

private val sampleGarage = GarageState(
    cars = Sample.carItems, adapterName = "OBDII", logging = true, loggingStatus = "Logging",
    batteryAllowed = false, version = "Version 0.4.0 (build 15)", log = null,
)

@ScreenPreviews
@Composable
private fun GaragePreview() = ScreenPreview { GarageScreen(sampleGarage) }

