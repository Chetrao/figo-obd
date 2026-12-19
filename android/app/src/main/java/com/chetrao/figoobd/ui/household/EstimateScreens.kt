package com.chetrao.figoobd.ui.household

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.chetrao.figoobd.R
import com.chetrao.figoobd.core.designsystem.component.AdaptiveGrid
import com.chetrao.figoobd.core.designsystem.component.MetricTile
import com.chetrao.figoobd.core.designsystem.component.PlainCard
import com.chetrao.figoobd.core.designsystem.component.SectionHeader
import com.chetrao.figoobd.core.designsystem.component.Status
import com.chetrao.figoobd.core.designsystem.component.fullWidth
import com.chetrao.figoobd.core.designsystem.icon.outlined.AddCircleOutline
import com.chetrao.figoobd.core.designsystem.icon.outlined.Description
import com.chetrao.figoobd.core.designsystem.preview.ScreenPreviews
import com.chetrao.figoobd.core.designsystem.theme.MetricValueLargeStyle
import com.chetrao.figoobd.ui.shell.DetailShell
import com.chetrao.figoobd.ui.shell.ScreenPreview

/**
 * Estimate: the original total first, then each item. The possible repeat leads; tapping a
 * row compares the earlier invoice with this estimate. Nothing on this screen changes a record.
 */
@Composable
fun EstimateScreen(
    state: EstimateState,
    expandedId: String?,
    onToggle: (String) -> Unit,
    onSeePriorInvoice: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    DetailShell(
        title = stringResource(R.string.bh_estimate_title, state.car.name),
        subtitle = stringResource(R.string.bh_estimate_subtitle, state.workshop, DemoFormat.date(state.date), km(state.odometerKm)),
        onBack = onBack,
        modifier = modifier,
    ) { inner ->
        AdaptiveGrid(inner, minCell = 340.dp) {
            fullWidth("banner") { DemoBanner() }
            fullWidth("total") { TotalCard(state) }
            fullWidth("lines-h") { SectionHeader(stringResource(R.string.bh_lines_heading)) }
            state.lines.sortedBy { it.flag.ordinal }.forEach { line ->
                item(line.id) {
                    LineCard(line, state, expanded = line.id == expandedId, onToggle = { onToggle(line.id) }, onSeePrior = { onSeePriorInvoice(line.id) })
                }
            }
        }
    }
}

@Composable
private fun TotalCard(state: EstimateState) {
    PlainCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(R.string.bh_quoted_total), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(rupees(state.quotedTotalRupees), style = MetricValueLargeStyle)
            Text(
                stringResource(R.string.bh_quoted_total_note, state.lines.size, rupees(state.linesTotalRupees)),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            CarTag(state.car)
        }
    }
}

@Composable
private fun LineCard(line: EstimateLine, state: EstimateState, expanded: Boolean, onToggle: () -> Unit, onSeePrior: () -> Unit) {
    val amount = rupees(line.amountRupees)
    val toggleHint = stringResource(if (expanded) R.string.bh_line_collapse else R.string.bh_line_expand)
    val stateText = stringResource(if (expanded) R.string.bh_state_expanded else R.string.bh_state_collapsed)
    val isRepeat = line.flag == LineFlag.PossibleRepeat
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .toggleable(value = expanded, role = Role.Button, onValueChange = { onToggle() })
                .semantics { stateDescription = stateText; contentDescription = "${line.title}, $amount. $toggleHint" }
                .padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 14.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(line.title, style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FlagLabel(line.flag)
                    WorkTypeLabel(line.work)
                }
            }
            Text(amount, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 8.dp))
            Icon(
                if (expanded) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,
                contentDescription = null, modifier = Modifier.padding(start = 4.dp, top = 2.dp),
            )
        }
        if (expanded) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                line.prior?.let { prior ->
                    CompareBlock(
                        heading = stringResource(R.string.bh_compare_before),
                        text = prior.text, work = prior.work,
                        where = stringResource(R.string.bh_compare_where, prior.workshop, DemoFormat.date(prior.date), km(prior.odometerKm)),
                    )
                    CompareBlock(
                        heading = stringResource(R.string.bh_compare_now),
                        text = "${line.title} · $amount", work = line.work,
                        where = stringResource(R.string.bh_compare_where, state.workshop, DemoFormat.date(state.date), km(state.odometerKm)),
                    )
                }
                val note = when (line.flag) {
                    LineFlag.PossibleRepeat -> stringResource(R.string.bh_note_possible_repeat, km(state.odometerKm - (line.prior?.odometerKm ?: state.odometerKm)))
                    LineFlag.PriorInspection -> stringResource(R.string.bh_note_prior_inspection)
                    LineFlag.PriorRecommendation -> stringResource(R.string.bh_note_prior_recommendation)
                    LineFlag.NoPriorMatch -> stringResource(R.string.bh_note_no_match)
                }
                IconLine(Icons.Outlined.Info, note)
                if (isRepeat) {
                    FilledTonalButton(onClick = onSeePrior, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Icon(Icons.Outlined.Description, null, Modifier.padding(end = 8.dp).size(18.dp))
                        Text(stringResource(R.string.bh_see_prior_invoice))
                    }
                }
            }
        }
    }
}

@Composable
private fun CompareBlock(heading: String, text: String, work: WorkType, where: String) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(heading.uppercase(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        QuotedText(text)
        WorkTypeLabel(work)
        Text(where, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * Evidence: the earlier invoice line exactly as printed, how far the car has gone since, why
 * the match is only possible, and the question the owner can add. Adding it sends nothing.
 */
@Composable
fun EvidenceScreen(
    state: EvidenceState,
    onBack: () -> Unit,
    onAddQuestion: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = state.prior
    DetailShell(
        title = stringResource(R.string.bh_evidence_title),
        subtitle = stringResource(R.string.bh_evidence_subtitle),
        onBack = onBack,
        modifier = modifier,
        bottomBar = {
            ActionBar {
                PrimaryButton(
                    label = stringResource(if (state.questionAdded) R.string.bh_question_added else R.string.bh_add_question),
                    onClick = onAddQuestion, enabled = !state.questionAdded, icon = Icons.Outlined.AddCircleOutline,
                )
            }
        },
    ) { inner ->
        AdaptiveGrid(inner) {
            fullWidth("banner") { DemoBanner() }
            item("doc") {
                PlainCard {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(stringResource(R.string.bh_evidence_original_wording), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        QuotedText(p.text)
                        WorkTypeLabel(p.work)
                        IconLine(Icons.Outlined.Description, stringResource(R.string.bh_evidence_source, p.workshop, DemoFormat.date(p.date), km(p.odometerKm), p.page))
                        CarTag(state.car)
                    }
                }
            }
            item("since") {
                MetricTile(
                    label = stringResource(R.string.bh_evidence_since),
                    value = DemoFormat.indian(state.kmSince.toLong()), unit = stringResource(R.string.bh_unit_km), status = Status.Watch,
                    caption = stringResource(R.string.bh_evidence_since_caption, km(p.odometerKm), km(state.currentOdometerKm)),
                )
            }
            item("why") {
                PlainCard {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(stringResource(R.string.bh_evidence_uncertain_heading), style = MaterialTheme.typography.titleMedium)
                        state.reasons.forEach { IconLine(Icons.Outlined.Info, stringResource(it.text())) }
                    }
                }
            }
            item("question") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ),
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.bh_question_heading), style = MaterialTheme.typography.labelLarge)
                        Text(stringResource(R.string.bh_question_filter), style = MaterialTheme.typography.titleMedium)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowForward, null, Modifier.size(16.dp))
                            Text(stringResource(R.string.bh_question_note), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(start = 6.dp))
                        }
                    }
                }
            }
        }
    }
}

private fun UncertainReason.text() = when (this) {
    UncertainReason.Wording -> R.string.bh_reason_wording
    UncertainReason.NoPartNumber -> R.string.bh_reason_no_part_number
    UncertainReason.CabinFilter -> R.string.bh_reason_cabin_filter
    UncertainReason.DustyUse -> R.string.bh_reason_dusty_use
}

@ScreenPreviews
@SmallPhonePreview
@Composable
private fun EstimatePreview() = ScreenPreview {
    EstimateScreen(HouseholdSample.estimate, expandedId = "filter", onToggle = {}, onSeePriorInvoice = {}, onBack = {})
}

@ScreenPreviews
@Composable
private fun EstimateGearOilOpenPreview() = ScreenPreview {
    EstimateScreen(HouseholdSample.estimate, expandedId = "gear-oil", onToggle = {}, onSeePriorInvoice = {}, onBack = {})
}

@ScreenPreviews
@SmallPhonePreview
@Composable
private fun EvidencePreview() = ScreenPreview {
    EvidenceScreen(HouseholdSample.evidence, onBack = {}, onAddQuestion = {})
}
