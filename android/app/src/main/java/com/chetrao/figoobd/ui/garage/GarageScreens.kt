package com.chetrao.figoobd.ui.garage

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import com.chetrao.figoobd.core.designsystem.icon.outlined.AutoAwesome
import com.chetrao.figoobd.core.designsystem.icon.outlined.Bluetooth
import com.chetrao.figoobd.core.designsystem.icon.outlined.CurrencyRupee
import com.chetrao.figoobd.core.designsystem.icon.outlined.Download
import com.chetrao.figoobd.core.designsystem.icon.outlined.Key
import com.chetrao.figoobd.core.designsystem.icon.automirrored.outlined.Notes
import com.chetrao.figoobd.core.designsystem.icon.outlined.Restore
import com.chetrao.figoobd.core.designsystem.icon.outlined.Straighten
import com.chetrao.figoobd.core.designsystem.icon.outlined.Timer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.chetrao.figoobd.core.designsystem.component.AdaptiveGrid
import com.chetrao.figoobd.core.designsystem.component.PlainCard
import com.chetrao.figoobd.core.designsystem.component.SectionHeader
import com.chetrao.figoobd.core.designsystem.component.Status
import com.chetrao.figoobd.core.designsystem.component.StatusBadge
import com.chetrao.figoobd.core.designsystem.component.fullWidth
import com.chetrao.figoobd.core.designsystem.preview.ScreenPreviews
import com.chetrao.figoobd.ui.sample.Sample
import com.chetrao.figoobd.ui.shell.AppShell
import com.chetrao.figoobd.ui.shell.DetailShell
import com.chetrao.figoobd.ui.shell.ScreenPreview
import com.chetrao.figoobd.ui.shell.Tab

/** Design with settings not built yet (trip gap, units, AI, restore), shown in previews only. */
@Composable
private fun GarageDesign(onSelect: (Tab) -> Unit = {}) {
    AppShell(Tab.Garage, "Garage", onSelect = onSelect) { m ->
        AdaptiveGrid(m, minCell = 360.dp) {
            fullWidth { SectionHeader("Your cars", actionLabel = "Add car") }
            item { CarCard(Sample.CAR, Sample.CAR_DETAIL, active = true) }
            item { CarCard("Maruti Swift 2019", "1.2 petrol · 41,800 km", active = false) }
            fullWidth { SectionHeader("Adapter") }
            item {
                PlainCard {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Bluetooth, null, tint = MaterialTheme.colorScheme.primary)
                            Text("OBDII (ELM327)", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(start = 10.dp).weight(1f))
                            StatusBadge(Status.Good, label = "Connected")
                        }
                        Text("Reads only. The app never clears codes or changes settings in your car.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = {}) { Text("Change adapter") }
                            OutlinedButton(onClick = {}) { Text("Adapter log") }
                        }
                    }
                }
            }
            fullWidth { SectionHeader("Settings") }
            item {
                PlainCard {
                    Column {
                        TripGapSetting(10)
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row_(Icons.Outlined.CurrencyRupee, "Fuel price", "₹103.40 per litre")
                        Row_(Icons.Outlined.Straighten, "Units", "km, °C, km/L, ₹")
                        Row_(Icons.Outlined.AutoAwesome, "Ask about my car (AI)", "Your API key · ₹200 monthly budget")
                    }
                }
            }
            item {
                PlainCard {
                    Column {
                        Row_(Icons.Outlined.Download, "Export all data", "Every car, trip, fill-up and check, to Downloads")
                        Row_(Icons.Outlined.Restore, "Restore from backup", "Bring back data from an export file")
                        Row_(Icons.AutoMirrored.Outlined.Notes, "Adapter log", "For troubleshooting connection problems")
                    }
                }
            }
            fullWidth {
                Text(
                    "Version 0.4.0 (build 15) · read-only: never clears codes or writes to the car.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun CarCard(name: String, detail: String, active: Boolean) {
    PlainCard(onClick = {}) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected = active, onClick = {})
            Column(Modifier.padding(start = 8.dp).weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleMedium)
                Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (active) Text("Active car", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "Edit $name")
        }
    }
}

@Composable
private fun Row_(icon: ImageVector, title: String, detail: String) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(detail) },
        leadingContent = { Icon(icon, null) },
        trailingContent = { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null) },
        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    )
}

@Composable
private fun TripGapSetting(minutes: Int) {
    Column(Modifier.padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Timer, null)
            Text("Pause before a trip ends", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(start = 16.dp).weight(1f))
            Text("$minutes min", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        }
        Slider(value = minutes.toFloat(), onValueChange = {}, valueRange = 2f..30f, modifier = Modifier.padding(start = 40.dp))
        Text(
            "If you restart the engine within $minutes minutes, it's still the same trip. Also used when the adapter loses connection.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 40.dp),
        )
    }
}

/** AI settings: key, model choice, budget. */
@Composable
fun AiSettingsScreen(onBack: () -> Unit = {}) {
    DetailShell("Ask about my car (AI)", onBack = onBack) { m ->
        AdaptiveGrid(m, minCell = 480.dp) {
            item {
                PlainCard {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Key, null)
                            Text("Anthropic API key", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(start = 10.dp).weight(1f))
                            StatusBadge(Status.Good, label = "Working")
                        }
                        Text("sk-ant-•••••••••••••3f9a", style = MaterialTheme.typography.bodyMedium)
                        Text("Stored encrypted on this phone. Never shown in logs or exports.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = {}) { Text("Replace key") }
                            OutlinedButton(onClick = {}) { Text("Remove key") }
                        }
                    }
                }
            }
            item {
                PlainCard {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Monthly budget", style = MaterialTheme.typography.titleSmall)
                        Text("₹200", style = MaterialTheme.typography.headlineMedium)
                        Slider(value = 200f, onValueChange = {}, valueRange = 50f..1000f)
                        Text("₹164 used this month. We warn you at 80% and stop at 100%.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            item {
                PlainCard {
                    Column {
                        ListItem(
                            headlineContent = { Text("Deep analysis button") },
                            supportingContent = { Text("Slower, about 4× the cost. For tricky problems.") },
                            trailingContent = { Switch(checked = true, onCheckedChange = {}) },
                            colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        )
                        ListItem(
                            headlineContent = { Text("Include service history") },
                            supportingContent = { Text("Helps with repair questions") },
                            trailingContent = { Switch(checked = false, onCheckedChange = {}) },
                            colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        )
                    }
                }
            }
        }
    }
}

/** Restore from backup: preview what's in the file, then add it without replacing anything. */
@Composable
fun RestoreScreen(onBack: () -> Unit = {}) {
    DetailShell("Restore from backup", onBack = onBack) { m ->
        AdaptiveGrid(m, minCell = 480.dp) {
            fullWidth {
                PlainCard {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("figo-export-2026-12-07.json", style = MaterialTheme.typography.titleMedium)
                        Text("Made on 7 Dec 2026 by version 0.3.41", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        listOf("2 cars", "214 trips", "31 fill-ups", "58 health checks").forEach {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                com.chetrao.figoobd.core.designsystem.component.StatusIcon(Status.Good, size = 18)
                                Text(it, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 8.dp))
                            }
                        }
                    }
                }
            }
            fullWidth {
                Text(
                    "Nothing on this phone is deleted or replaced. Trips you already have are skipped, so restoring twice is safe.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            fullWidth {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = {}, Modifier.weight(1f)) { Text("Choose another file") }
                    androidx.compose.material3.Button(onClick = {}, Modifier.weight(1f)) {
                        Icon(Icons.Outlined.Add, null, Modifier.size(18.dp)); Text("Restore", Modifier.padding(start = 6.dp))
                    }
                }
            }
        }
    }
}

@ScreenPreviews
@Composable
private fun GarageDesignPreview() = ScreenPreview { GarageDesign() }

@ScreenPreviews
@Composable
private fun AiSettingsPreview() = ScreenPreview { AiSettingsScreen() }

@ScreenPreviews
@Composable
private fun RestorePreview() = ScreenPreview { RestoreScreen() }
