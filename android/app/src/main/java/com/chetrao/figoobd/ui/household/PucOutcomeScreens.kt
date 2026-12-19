package com.chetrao.figoobd.ui.household

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.unit.dp
import com.chetrao.figoobd.R
import com.chetrao.figoobd.core.designsystem.component.AdaptiveGrid
import com.chetrao.figoobd.core.designsystem.component.MetricTile
import com.chetrao.figoobd.core.designsystem.component.PlainCard
import com.chetrao.figoobd.core.designsystem.component.SectionHeader
import com.chetrao.figoobd.core.designsystem.component.Status
import com.chetrao.figoobd.core.designsystem.component.StatusIcon
import com.chetrao.figoobd.core.designsystem.component.fullWidth
import com.chetrao.figoobd.core.designsystem.component.style
import com.chetrao.figoobd.core.designsystem.icon.outlined.DirectionsCar
import com.chetrao.figoobd.core.designsystem.icon.outlined.Verified
import com.chetrao.figoobd.core.designsystem.icon.outlined.WarningAmber
import com.chetrao.figoobd.core.designsystem.preview.ScreenPreviews
import com.chetrao.figoobd.ui.shell.DetailShell
import com.chetrao.figoobd.ui.shell.ScreenPreview

/**
 * PUC: the car's facts from its RC, the certificate's own expiry, the history and where to
 * test. One layout covers the four states (due, retest, wrong car, renewed). Map results are
 * always labelled "Authorisation unverified".
 */
@Composable
fun PucScreen(
    state: PucState,
    onBack: () -> Unit,
    onReviewCertificate: () -> Unit,
    onOpenCentreList: () -> Unit,
    onOpenKarnatakaContacts: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val car = state.car
    val (status, statusLabel, verdict, worry) = when (state.stage) {
        PucStage.Due -> Quad(
            Status.Watch, stringResource(R.string.bh_puc_status_due, state.daysLeft),
            stringResource(R.string.bh_puc_verdict_due, DemoFormat.date(state.validUntil)),
            stringResource(R.string.bh_puc_worry_due),
        )
        PucStage.RetestNeeded -> Quad(
            Status.Bad, stringResource(R.string.bh_puc_status_retest),
            stringResource(R.string.bh_puc_verdict_retest, DemoFormat.date(state.failedOn ?: state.today), DemoFormat.date(state.validUntil)),
            stringResource(R.string.bh_puc_worry_retest),
        )
        PucStage.WrongCar -> Quad(
            Status.Watch, stringResource(R.string.bh_puc_status_wrong_car),
            stringResource(R.string.bh_puc_verdict_wrong_car, state.otherCar.name, car.name),
            stringResource(R.string.bh_puc_worry_wrong_car),
        )
        PucStage.Confirmed -> Quad(
            Status.Good, stringResource(R.string.bh_puc_status_confirmed),
            stringResource(R.string.bh_puc_verdict_confirmed, DemoFormat.date(state.renewedUntil ?: state.validUntil), car.name),
            stringResource(R.string.bh_puc_worry_confirmed),
        )
    }
    val expiry = if (state.stage == PucStage.Confirmed) state.renewedUntil ?: state.validUntil else state.validUntil

    DetailShell(
        title = stringResource(R.string.bh_puc_title, car.name),
        subtitle = stringResource(R.string.bh_today, DemoFormat.date(state.today)),
        onBack = onBack,
        modifier = modifier,
        bottomBar = { ActionBar { PrimaryButton(stringResource(R.string.bh_review_certificate), onReviewCertificate, icon = Icons.Outlined.Verified) } },
    ) { inner ->
        AdaptiveGrid(inner) {
            fullWidth("banner") { DemoBanner() }
            item("expiry") {
                MetricTile(
                    label = stringResource(R.string.bh_puc_expiry), value = DemoFormat.date(expiry), unit = "",
                    status = status, caption = stringResource(R.string.bh_task_for, car.name),
                )
            }
            item("status") {
                StateCard(
                    title = stringResource(R.string.bh_puc_status_heading), icon = Icons.Outlined.Verified, status = status,
                    badge = statusLabel, verdict = verdict, worry = worry,
                )
            }
            item("car") { CarFactsCard(state) }
            item("history") { HistoryCard(state.history) }
            fullWidth("where-h") { SectionHeader(stringResource(R.string.bh_puc_where_heading)) }
            item("official") {
                LinkCard(Icons.Outlined.Place, stringResource(R.string.bh_puc_official_list), stringResource(R.string.bh_puc_official_list_body), onOpenCentreList)
            }
            item("karnataka") {
                LinkCard(Icons.Outlined.Phone, stringResource(R.string.bh_puc_karnataka_contacts), stringResource(R.string.bh_puc_karnataka_contacts_body), onOpenKarnatakaContacts)
            }
            item("nearby") { NearbyCard(state.centres) }
            fullWidth("rule") {
                Text(
                    stringResource(R.string.bh_puc_rule_note), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }
    }
}

private data class Quad(val status: Status, val label: String, val verdict: String, val worry: String)

@Composable
private fun CarFactsCard(state: PucState) {
    PlainCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.bh_puc_car_heading), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.DirectionsCar, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
                Text(state.car.name, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 8.dp))
            }
            Text(stringResource(R.string.bh_puc_car_facts, state.fuel, state.emissionClass, state.registration), style = MaterialTheme.typography.bodyLarge)
            Text(stringResource(R.string.bh_puc_car_source, state.rcSource), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun HistoryCard(history: List<PucRecord>) {
    PlainCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.bh_puc_history_heading), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
            history.forEachIndexed { i, r ->
                if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(verticalAlignment = Alignment.Top) {
                    StatusIcon(if (r.passed) Status.Good else Status.Bad, size = 20)
                    Column(Modifier.padding(start = 10.dp)) {
                        Text(
                            if (r.passed) stringResource(R.string.bh_puc_history_passed, DemoFormat.date(r.validUntil!!))
                            else stringResource(R.string.bh_puc_history_failed),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        Text(
                            stringResource(R.string.bh_puc_history_source, DemoFormat.date(r.tested), r.centre),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LinkCard(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, body: String, onClick: () -> Unit) {
    PlainCard {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onClick).padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Outlined.ArrowForward, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun NearbyCard(centres: List<PucCentre>) {
    val unverified = stringResource(R.string.bh_puc_unverified)
    val watch = Status.Watch.style()
    PlainCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.bh_puc_nearby_heading), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
            centres.forEachIndexed { i, c ->
                if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(c.name, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        stringResource(R.string.bh_puc_centre_line, c.area, stringResource(R.string.bh_distance_km, c.distanceKm)),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Pill(unverified, Icons.Outlined.WarningAmber, watch.container, watch.onContainer)
                }
            }
        }
    }
}

/**
 * Outcome: what is open, the next date, and proof that nothing was sent or reset. Replay
 * starts the case again; Reset puts the demo back to 14 Dec 2026.
 */
@Composable
fun OutcomeScreen(
    state: OutcomeState,
    onBack: () -> Unit,
    onReplay: () -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier,
) {
    DetailShell(
        title = stringResource(R.string.bh_outcome_title, state.car.name),
        subtitle = stringResource(R.string.bh_demo_banner),
        onBack = onBack,
        modifier = modifier,
        bottomBar = {
            ActionBar {
                OutlinedButton(onClick = onReplay, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.bh_replay))
                }
                PrimaryButton(stringResource(R.string.bh_reset_demo), onReset, icon = Icons.Outlined.Refresh)
            }
        },
    ) { inner ->
        AdaptiveGrid(inner) {
            fullWidth("sent") {
                StateCard(
                    title = stringResource(R.string.bh_outcome_nothing_sent), icon = Icons.Outlined.Lock, status = Status.Good,
                    badge = stringResource(R.string.bh_outcome_local),
                    verdict = stringResource(R.string.bh_outcome_nothing_sent_body),
                )
            }
            item("questions") {
                PlainCard {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(stringResource(R.string.bh_outcome_questions_heading), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                        if (state.questions.isEmpty()) {
                            Text(stringResource(R.string.bh_outcome_no_questions), style = MaterialTheme.typography.bodyMedium)
                        }
                        state.questions.forEach { q ->
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(q.item, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                QuotedText(q.text)
                            }
                        }
                        CarTag(state.car)
                    }
                }
            }
            item("next") {
                MetricTile(
                    label = stringResource(R.string.bh_outcome_next_heading, state.car.name),
                    value = DemoFormat.date(state.nextDate), unit = "",
                    caption = stringResource(R.string.bh_outcome_next_puc),
                )
            }
            item("changed") {
                PlainCard {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(stringResource(R.string.bh_outcome_records_heading), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                        val good = Status.Good.style().accent
                        IconLine(Icons.Outlined.CheckCircle, stringResource(R.string.bh_outcome_records_draft), tint = good)
                        IconLine(Icons.Outlined.CheckCircle, stringResource(R.string.bh_outcome_records_original), tint = good)
                        IconLine(Icons.Outlined.CheckCircle, stringResource(R.string.bh_outcome_records_other_car, state.otherCar.name), tint = good)
                        IconLine(Icons.Outlined.Info, stringResource(R.string.bh_outcome_saving_note))
                    }
                }
            }
        }
    }
}

@ScreenPreviews
@SmallPhonePreview
@Composable
private fun PucDuePreview() = ScreenPreview { PucScreen(HouseholdSample.pucDue, {}, {}, {}, {}) }

@ScreenPreviews
@Composable
private fun PucRetestPreview() = ScreenPreview { PucScreen(HouseholdSample.pucRetest, {}, {}, {}, {}) }

@ScreenPreviews
@Composable
private fun PucWrongCarPreview() = ScreenPreview { PucScreen(HouseholdSample.pucWrongCar, {}, {}, {}, {}) }

@ScreenPreviews
@Composable
private fun PucConfirmedPreview() = ScreenPreview { PucScreen(HouseholdSample.pucConfirmed, {}, {}, {}, {}) }

@ScreenPreviews
@SmallPhonePreview
@Composable
private fun OutcomePreview() = ScreenPreview { OutcomeScreen(HouseholdSample.outcome, {}, {}, {}) }
