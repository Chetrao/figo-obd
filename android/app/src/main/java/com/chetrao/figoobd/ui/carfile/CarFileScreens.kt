package com.chetrao.figoobd.ui.carfile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import com.chetrao.figoobd.core.designsystem.icon.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Add
import com.chetrao.figoobd.core.designsystem.icon.outlined.AttachFile
import com.chetrao.figoobd.core.designsystem.icon.outlined.Badge
import androidx.compose.material.icons.outlined.Build
import com.chetrao.figoobd.core.designsystem.icon.outlined.Description
import com.chetrao.figoobd.core.designsystem.icon.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Lock
import com.chetrao.figoobd.core.designsystem.icon.outlined.Receipt
import com.chetrao.figoobd.core.designsystem.icon.outlined.Toll
import com.chetrao.figoobd.core.designsystem.icon.outlined.UploadFile
import com.chetrao.figoobd.core.designsystem.icon.outlined.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.chetrao.figoobd.core.designsystem.component.AdaptiveGrid
import com.chetrao.figoobd.core.designsystem.component.MetricTile
import com.chetrao.figoobd.core.designsystem.component.NextActionCard
import com.chetrao.figoobd.core.designsystem.component.PlainCard
import com.chetrao.figoobd.core.designsystem.component.SectionHeader
import com.chetrao.figoobd.core.designsystem.component.Status
import com.chetrao.figoobd.core.designsystem.component.StatusBadge
import com.chetrao.figoobd.core.designsystem.component.StatusIcon
import com.chetrao.figoobd.core.designsystem.component.fullWidth
import com.chetrao.figoobd.core.designsystem.preview.ScreenPreviews
import com.chetrao.figoobd.ui.sample.Sample
import com.chetrao.figoobd.ui.shell.AppShell
import com.chetrao.figoobd.ui.shell.DetailShell
import com.chetrao.figoobd.ui.shell.ScreenPreview
import com.chetrao.figoobd.ui.shell.Tab

enum class CarFileSection(val label: String) { Service("Service"), Documents("Documents"), Fuel("Fuel") }

/** Car file tab: service history, document wallet and fuel log in one place. */
@Composable
fun CarFileScreen(section: CarFileSection, onSelect: (Tab) -> Unit = {}) {
    AppShell(Tab.CarFile, "Car file", subtitle = Sample.CAR, onSelect = onSelect) { m ->
        AdaptiveGrid(m, minCell = 340.dp) {
            fullWidth {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    CarFileSection.entries.forEachIndexed { i, s ->
                        SegmentedButton(s == section, {}, SegmentedButtonDefaults.itemShape(i, CarFileSection.entries.size), label = { Text(s.label) })
                    }
                }
            }
            when (section) {
                CarFileSection.Service -> serviceSection()
                CarFileSection.Documents -> documentsSection()
                CarFileSection.Fuel -> fuelSection()
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.grid.LazyGridScope.serviceSection() {
    fullWidth {
        NextActionCard(
            title = "Re-check drive after your service",
            body = "You logged a service on 12 Nov. A 15-minute drive lets us compare the engine before and after the repair.",
            actionLabel = "Start re-check", onAction = {},
        )
    }
    fullWidth {
        PlainCard {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                StatusIcon(Status.Watch)
                Column(Modifier.padding(start = 12.dp).weight(1f)) {
                    Text("Next oil change", style = MaterialTheme.typography.titleSmall)
                    Text("At 88,900 km or 12 May 2027, whichever comes first. You do many short trips, so we brought it forward by 1,000 km.", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
    fullWidth { SectionHeader("Service history", actionLabel = "Import from Fuelio") }
    Sample.services.forEach { s -> item { ServiceCard(s) } }
    fullWidth {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            ExtendedFloatingActionButton(onClick = {}, icon = { Icon(Icons.Outlined.Add, null) }, text = { Text("Add service") })
        }
    }
}

@Composable
private fun ServiceCard(s: Sample.Service) {
    PlainCard(onClick = {}) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Build, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                Text(s.date, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 8.dp).weight(1f))
                Text("₹%,d".format(s.cost), style = MaterialTheme.typography.titleMedium)
            }
            Text("${s.workshop} · ${s.km}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(s.items.joinToString(", "), style = MaterialTheme.typography.bodyMedium)
            if (s.hasBill) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.AttachFile, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                    Text("Bill attached", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 4.dp))
                }
            }
        }
    }
}

private val docIcons = mapOf(
    "Insurance" to Icons.Outlined.Verified,
    "PUC certificate" to Icons.Outlined.Description,
    "Registration (RC)" to Icons.Outlined.DirectionsCar,
    "FASTag" to Icons.Outlined.Toll,
    "Driving licence" to Icons.Outlined.Badge,
)

private fun androidx.compose.foundation.lazy.grid.LazyGridScope.documentsSection() {
    fullWidth {
        NextActionCard(
            title = "Insurance ends in 6 days",
            body = "Renew before 14 Dec to keep your no-claim bonus. We'll remind you again 1 day before.",
            actionLabel = "Add new policy", onAction = {},
        )
    }
    Sample.documents.forEach { d -> item { DocCard(d, docIcons[d.name] ?: Icons.Outlined.Description) } }
    fullWidth {
        PlainCard {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Have them in DigiLocker?", style = MaterialTheme.typography.titleSmall)
                Text("We can't read DigiLocker directly yet. Open it, download the PDF, then attach it here.", style = MaterialTheme.typography.bodyMedium)
                OutlinedButton(onClick = {}) {
                    Text("Open DigiLocker"); Icon(Icons.AutoMirrored.Outlined.OpenInNew, null, Modifier.padding(start = 6.dp).size(16.dp))
                }
            }
        }
    }
    fullWidth {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp)) {
            Icon(Icons.Outlined.Lock, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Documents stay on this phone, encrypted. They are never uploaded.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 6.dp))
        }
    }
}

@Composable
private fun DocCard(d: Sample.Doc, icon: ImageVector) {
    PlainCard(onClick = {}) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                Text(d.name, style = MaterialTheme.typography.titleSmall)
                Text(if (d.expiry != null) "${d.detail} ${d.expiry}" else d.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            StatusBadge(d.status, label = if (d.status == Status.Good) "OK" else d.note)
        }
    }
}

private fun androidx.compose.foundation.lazy.grid.LazyGridScope.fuelSection() {
    fullWidth {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MetricTile("Tank to tank", "15.6", "km/L", Modifier.weight(1f), status = Status.Good, caption = "Last full tank")
            MetricTile("This month", "₹6,005", "", Modifier.weight(1f), caption = "58.5 L")
        }
    }
    fullWidth { SectionHeader("Fill-ups", actionLabel = "Add fill-up") }
    Sample.fills.forEach { f ->
        item {
            PlainCard {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Receipt, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Column(Modifier.padding(start = 12.dp).weight(1f)) {
                        Text("${f.date} · ${f.litres} L", style = MaterialTheme.typography.titleSmall)
                        Text(f.odo, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("₹%,d".format(f.rupees), style = MaterialTheme.typography.titleSmall)
                        Text(f.kmpl?.let { "$it km/L" } ?: "Partial fill", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

private val serviceItems = listOf(
    "Engine oil", "Oil filter", "Air filter", "Cabin filter", "Spark plugs", "Coolant",
    "Brake fluid", "Battery", "A/C gas", "Throttle-body clean", "Other",
)

/** Add a service record. Items are picked, not typed, so they can be matched to checks later. */
@Composable
fun AddServiceScreen(onBack: () -> Unit = {}) {
    DetailShell(
        "Add service", subtitle = Sample.CAR, onBack = onBack,
        bottomBar = {
            Surface(tonalElevation = 3.dp) {
                Button(onClick = {}, modifier = Modifier.fillMaxWidth().padding(16.dp)) { Text("Save service") }
            }
        },
    ) { m ->
        Column(m.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField("12 Nov 2026", {}, Modifier.weight(1f), label = { Text("Date") })
                OutlinedTextField("83,900", {}, Modifier.weight(1f), label = { Text("Odometer (km)") })
            }
            OutlinedTextField("Sri Sai Motors", {}, Modifier.fillMaxWidth(), label = { Text("Workshop") })
            Text("What was done?", style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                serviceItems.forEach { item ->
                    FilterChip(selected = item in Sample.services.first().items, onClick = {}, label = { Text(item) })
                }
            }
            OutlinedTextField("4,350", {}, Modifier.fillMaxWidth(), label = { Text("Total cost (₹)") })
            OutlinedTextField("Mechanic said the fan relay looks old.", {}, Modifier.fillMaxWidth(), label = { Text("Notes") }, minLines = 2)
            OutlinedButton(onClick = {}, Modifier.fillMaxWidth()) {
                Icon(Icons.Outlined.UploadFile, null, Modifier.size(18.dp)); Text("Attach bill (photo or PDF)", Modifier.padding(start = 8.dp))
            }
            PlainCard {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    StatusIcon(Status.Watch)
                    Text(
                        "This service may fix \"Fuel mixture\" (marked Sent to workshop). After saving, we'll ask for a short re-check drive.",
                        style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = 12.dp),
                    )
                }
            }
        }
    }
}

data class Compare(val measure: String, val before: String, val after: String, val beforeStatus: Status, val afterStatus: Status)

private val compares = listOf(
    Compare("Fault codes", "1 (P0171)", "None", Status.Bad, Status.Good),
    Compare("Fuel trim at idle", "+9%", "+3%", Status.Watch, Status.Good),
    Compare("Fuel trim cruising", "+6%", "+2%", Status.Watch, Status.Good),
    Compare("Coolant at idle", "105 °C", "97 °C", Status.Watch, Status.Good),
    Compare("Charging voltage", "14.1 V", "14.1 V", Status.Good, Status.Good),
    Compare("Oxygen sensor", "Normal", "Normal", Status.Good, Status.Good),
    Compare("Idle steadiness", "±60 rpm", "±25 rpm", Status.Watch, Status.Good),
)

/** Before vs after a repair, from the re-check drive. Honest about what OBD can't see. */
@Composable
fun RecheckScreen(onBack: () -> Unit = {}) {
    DetailShell("Before and after", subtitle = "Service on 12 Nov 2026 · Sri Sai Motors", onBack = onBack) { m ->
        AdaptiveGrid(m, minCell = 480.dp) {
            fullWidth {
                PlainCard {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        StatusBadge(Status.Good, label = "Repair worked")
                        Text("5 of 7 engine measures improved", style = MaterialTheme.typography.headlineSmall)
                        Text("The fuel mixture and the cooling at idle are back to normal. Nothing got worse.", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            fullWidth {
                PlainCard {
                    Column(Modifier.padding(vertical = 8.dp)) {
                        Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                            Text("Measure", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1.3f))
                            Text("Before", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                            Text("After", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                        }
                        compares.forEachIndexed { i, c ->
                            if (i > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
                            Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(c.measure, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1.3f))
                                Cell(c.before, c.beforeStatus, Modifier.weight(1f))
                                Cell(c.after, c.afterStatus, Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
            fullWidth {
                PlainCard {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("We can't check these by OBD", style = MaterialTheme.typography.titleSmall)
                        Text("A/C gas, cabin filter, lights, brakes and body work. Check them yourself or ask the mechanic to show you.", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun Cell(text: String, status: Status, modifier: Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        StatusIcon(status, size = 16)
        Text(text, style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"), modifier = Modifier.padding(start = 6.dp))
    }
}

@ScreenPreviews
@Composable
private fun CarFileServicePreview() = ScreenPreview { CarFileScreen(CarFileSection.Service) }

@ScreenPreviews
@Composable
private fun CarFileDocumentsPreview() = ScreenPreview { CarFileScreen(CarFileSection.Documents) }

@ScreenPreviews
@Composable
private fun CarFileFuelPreview() = ScreenPreview { CarFileScreen(CarFileSection.Fuel) }

@ScreenPreviews
@Composable
private fun AddServicePreview() = ScreenPreview { AddServiceScreen() }

@ScreenPreviews
@Composable
private fun RecheckPreview() = ScreenPreview { RecheckScreen() }
