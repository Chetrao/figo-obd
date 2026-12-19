package com.chetrao.figoobd.ui.household

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.chetrao.figoobd.R
import com.chetrao.figoobd.core.designsystem.component.AdaptiveGrid
import com.chetrao.figoobd.core.designsystem.component.EmptyState
import com.chetrao.figoobd.core.designsystem.component.PlainCard
import com.chetrao.figoobd.core.designsystem.component.SectionHeader
import com.chetrao.figoobd.core.designsystem.component.Status
import com.chetrao.figoobd.core.designsystem.component.fullWidth
import com.chetrao.figoobd.core.designsystem.icon.outlined.DirectionsCar
import com.chetrao.figoobd.core.designsystem.icon.outlined.Receipt
import com.chetrao.figoobd.core.designsystem.icon.outlined.Verified
import com.chetrao.figoobd.core.designsystem.preview.ScreenPreviews
import com.chetrao.figoobd.core.designsystem.theme.MetricValueStyle
import com.chetrao.figoobd.ui.shell.DetailShell
import com.chetrao.figoobd.ui.shell.ScreenPreview

/**
 * Household: the two cars and what is open for the selected one. The ₹ amount, the PUC date
 * and "Review estimate" sit in the first screenful on a 320 dp phone.
 */
@Composable
fun HouseholdScreen(
    state: HouseholdState,
    onBack: () -> Unit,
    onSelectCar: (String) -> Unit,
    onReviewEstimate: () -> Unit,
    onReviewPuc: () -> Unit,
    modifier: Modifier = Modifier,
) {
    DetailShell(
        title = stringResource(R.string.bh_title),
        subtitle = stringResource(R.string.bh_today, DemoFormat.date(state.today)),
        onBack = onBack,
        modifier = modifier,
    ) { inner ->
        AdaptiveGrid(inner) {
            fullWidth("banner") { DemoBanner() }
            fullWidth("cars-h") { SectionHeader(stringResource(R.string.bh_cars_heading)) }
            fullWidth("cars") { CarPicker(state.cars, state.selectedId, onSelectCar) }

            val car = state.selected
            fullWidth("tasks-h") { SectionHeader(stringResource(R.string.bh_tasks_heading, car.name)) }
            val showEstimate = state.estimateFor.id == car.id
            val showPuc = state.pucFor.id == car.id
            if (showEstimate) item("estimate") { EstimateTaskCard(state, onReviewEstimate) }
            if (showPuc) item("puc") {
                StateCard(
                    title = stringResource(R.string.bh_task_puc_title, state.daysToPuc),
                    icon = Icons.Outlined.Verified,
                    status = Status.Watch,
                    verdict = stringResource(R.string.bh_task_puc_body, DemoFormat.date(state.pucValidUntil)),
                    footnote = stringResource(R.string.bh_task_for, state.pucFor.name),
                    actionLabel = stringResource(R.string.bh_review_certificate),
                    onAction = onReviewPuc,
                )
            }
            if (!showEstimate && !showPuc) fullWidth("none") {
                EmptyState(
                    icon = Icons.Outlined.DirectionsCar,
                    title = stringResource(R.string.bh_no_tasks_title, car.name),
                    body = stringResource(R.string.bh_no_tasks_body, state.estimateFor.name),
                )
            }
        }
    }
}

@Composable
private fun CarPicker(cars: List<DemoCar>, selectedId: String, onSelect: (String) -> Unit) {
    FlowRow(
        Modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        maxItemsInEachRow = 2,
    ) {
        cars.forEach { car ->
            val selected = car.id == selectedId
            val state = stringResource(if (selected) R.string.bh_car_selected else R.string.bh_car_not_selected, car.name)
            Card(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 72.dp)
                    .selectable(selected = selected, role = Role.RadioButton, onClick = { onSelect(car.id) })
                    .semantics { stateDescription = state },
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(
                    containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                    contentColor = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                ),
            ) {
                Row(Modifier.padding(start = 4.dp, end = 12.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = selected, onClick = null, modifier = Modifier.padding(12.dp))
                    Column {
                        Text(car.name, style = MaterialTheme.typography.titleMedium)
                        Text(car.detail, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun EstimateTaskCard(state: HouseholdState, onReview: () -> Unit) {
    val total = rupees(state.estimateTotalRupees)
    PlainCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Receipt, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
                Text(
                    stringResource(R.string.bh_task_estimate_title), style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(start = 8.dp).weight(1f),
                )
            }
            Text(total, style = MetricValueStyle)
            Text(
                stringResource(R.string.bh_task_estimate_body, state.estimateWorkshop, DemoFormat.date(state.today)),
                style = MaterialTheme.typography.bodyLarge,
            )
            FlagLabel(LineFlag.PossibleRepeat)
            Text(stringResource(R.string.bh_task_estimate_hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            CarTag(state.estimateFor)
            Button(onClick = onReview, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(top = 4.dp)) {
                Text(stringResource(R.string.bh_review_estimate))
                Icon(Icons.AutoMirrored.Outlined.ArrowForward, null, Modifier.padding(start = 6.dp).size(18.dp))
            }
        }
    }
}

@ScreenPreviews
@SmallPhonePreview
@Composable
private fun HouseholdFigoPreview() = ScreenPreview {
    HouseholdScreen(HouseholdSample.household, {}, {}, {}, {})
}

@ScreenPreviews
@Composable
private fun HouseholdSwiftPreview() = ScreenPreview {
    HouseholdScreen(HouseholdSample.household.copy(selectedId = HouseholdSample.swift.id), {}, {}, {}, {})
}
