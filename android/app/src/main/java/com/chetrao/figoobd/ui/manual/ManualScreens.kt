package com.chetrao.figoobd.ui.manual

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.chetrao.figoobd.R
import com.chetrao.figoobd.core.designsystem.component.AdaptiveGrid
import com.chetrao.figoobd.core.designsystem.component.EmptyState
import com.chetrao.figoobd.core.designsystem.component.PlainCard
import com.chetrao.figoobd.core.designsystem.component.SectionHeader
import com.chetrao.figoobd.core.designsystem.component.Status
import com.chetrao.figoobd.core.designsystem.component.StatusBadge
import com.chetrao.figoobd.core.designsystem.component.fullWidth
import com.chetrao.figoobd.core.designsystem.icon.outlined.Description
import com.chetrao.figoobd.core.designsystem.icon.outlined.UploadFile
import com.chetrao.figoobd.core.designsystem.icon.outlined.WarningAmber
import com.chetrao.figoobd.core.designsystem.preview.ScreenPreviews
import com.chetrao.figoobd.ui.shell.DetailShell
import com.chetrao.figoobd.ui.shell.ScreenPreview

/* Car file → Manuals (milestone 1). Stateless screens: the route in the root package owns storage. */

data class ManualDocUi(
    val id: String,
    val title: String,
    val detail: String,
    val fits: String,
    val unreadablePages: Int,
    val active: Boolean,
)

enum class AnswerKind { Answered, Clarify, Abstain }

data class SourceUi(val chunkId: String, val pageLabel: String, val section: String, val quote: String, val warning: Boolean)

data class AnswerUi(val kind: AnswerKind, val message: String, val manual: String, val sources: List<SourceUi>)

data class ImportUi(val fileName: String, val done: Int, val total: Int)

data class ManualsState(
    val carName: String,
    val docs: List<ManualDocUi>,
    val question: String = "",
    val asking: Boolean = false,
    val answer: AnswerUi? = null,
    val importing: ImportUi? = null,
    val message: String? = null,
    val busy: Boolean = false,
)

data class ManualsActions(
    val onBack: () -> Unit = {},
    val onQuestion: (String) -> Unit = {},
    val onAsk: () -> Unit = {},
    val onOpenSource: (SourceUi) -> Unit = {},
    val onAdd: () -> Unit = {},
    val onCancelImport: () -> Unit = {},
    val onActivate: (String) -> Unit = {},
    val onEdit: (String) -> Unit = {},
    val onReindex: (String) -> Unit = {},
    val onReplace: (String) -> Unit = {},
    val onDelete: (String) -> Unit = {},
    val onDismissMessage: () -> Unit = {},
)

@Composable
fun ManualsScreen(state: ManualsState, actions: ManualsActions, modifier: Modifier = Modifier) {
    var confirmDelete by remember { mutableStateOf<ManualDocUi?>(null) }
    DetailShell(
        title = stringResource(R.string.mn_title),
        subtitle = state.carName,
        onBack = actions.onBack,
        modifier = modifier,
    ) { inner ->
        AdaptiveGrid(inner.imePadding(), minCell = 340.dp) {
            state.message?.let { msg ->
                fullWidth("msg") { MessageCard(msg, actions.onDismissMessage) }
            }
            state.importing?.let { imp ->
                fullWidth("import") { ImportProgress(imp, actions.onCancelImport) }
            }
            if (state.docs.isEmpty() && state.importing == null) {
                fullWidth("empty") {
                    EmptyState(
                        icon = Icons.Outlined.Description,
                        title = stringResource(R.string.mn_empty_title, state.carName),
                        body = stringResource(R.string.mn_empty_body),
                        actionLabel = stringResource(R.string.mn_add),
                        onAction = actions.onAdd,
                    )
                }
            } else {
                fullWidth("ask") { AskCard(state, actions) }
                state.answer?.let { a -> fullWidth("answer") { AnswerCard(a, actions.onOpenSource) } }
                fullWidth("eds-h") {
                    SectionHeader(stringResource(R.string.mn_editions), actionLabel = stringResource(R.string.mn_add), onAction = actions.onAdd)
                }
                state.docs.forEach { d -> item(d.id) { DocCard(d, state.busy, actions) { confirmDelete = d } } }
            }
            fullWidth("privacy") {
                Text(
                    stringResource(R.string.mn_privacy), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }
    }
    confirmDelete?.let { d ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text(stringResource(R.string.mn_delete_title)) },
            text = { Text(stringResource(R.string.mn_delete_body, d.title)) },
            confirmButton = { TextButton({ actions.onDelete(d.id); confirmDelete = null }) { Text(stringResource(R.string.mn_delete)) } },
            dismissButton = { TextButton({ confirmDelete = null }) { Text(stringResource(R.string.mn_keep)) } },
        )
    }
}

@Composable
private fun MessageCard(text: String, onDismiss: () -> Unit) {
    Card(
        Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer),
    ) {
        Row(Modifier.padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Info, null, Modifier.size(20.dp))
            Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f).padding(horizontal = 10.dp))
            TextButton(onDismiss, Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.mn_ok)) }
        }
    }
}

@Composable
private fun ImportProgress(imp: ImportUi, onCancel: () -> Unit) {
    PlainCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.mn_importing, imp.fileName), style = MaterialTheme.typography.titleMedium)
            if (imp.total > 0) {
                LinearProgressIndicator(progress = { imp.done / imp.total.toFloat() }, modifier = Modifier.fillMaxWidth())
                Text(stringResource(R.string.mn_import_pages, imp.done, imp.total), style = MaterialTheme.typography.bodySmall)
            } else LinearProgressIndicator(Modifier.fillMaxWidth())
            Text(stringResource(R.string.mn_import_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedButton(onCancel, Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.mn_cancel)) }
        }
    }
}

@Composable
private fun AskCard(state: ManualsState, actions: ManualsActions) {
    PlainCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.mn_ask_title, state.carName), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
            OutlinedTextField(
                value = state.question, onValueChange = { actions.onQuestion(it.take(300)) },
                modifier = Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.mn_ask_label)) },
                placeholder = { Text(stringResource(R.string.mn_ask_hint)) },
                singleLine = false, maxLines = 3, enabled = !state.asking,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { if (state.question.isNotBlank()) actions.onAsk() }),
            )
            Button(
                onClick = actions.onAsk, enabled = state.question.isNotBlank() && !state.asking,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                if (state.asking) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                else Icon(Icons.Outlined.Search, null, Modifier.size(18.dp))
                Text(stringResource(R.string.mn_ask), modifier = Modifier.padding(start = 8.dp))
            }
            Text(stringResource(R.string.mn_ask_offline), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun AnswerCard(a: AnswerUi, onOpen: (SourceUi) -> Unit) {
    val (status, label) = when (a.kind) {
        AnswerKind.Answered -> Status.Good to stringResource(R.string.mn_kind_answered)
        AnswerKind.Clarify -> Status.Watch to stringResource(R.string.mn_kind_clarify)
        AnswerKind.Abstain -> Status.Unknown to stringResource(R.string.mn_kind_abstain)
    }
    PlainCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            StatusBadge(status, label = label)
            Text(a.message, style = MaterialTheme.typography.bodyLarge)
            if (a.manual.isNotBlank()) Text(stringResource(R.string.mn_from_manual, a.manual), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            a.sources.forEachIndexed { i, s ->
                if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.mn_page, s.pageLabel), style = MaterialTheme.typography.labelLarge)
                        if (s.section.isNotBlank()) Text(s.section, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (s.warning) StatusBadge(Status.Watch, label = stringResource(R.string.mn_warning))
                    }
                    Text("“${s.quote}”", style = MaterialTheme.typography.bodyMedium)
                    val open = stringResource(R.string.mn_open_page_desc, s.pageLabel)
                    OutlinedButton(
                        onClick = { onOpen(s) },
                        modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = open },
                    ) { Text(stringResource(R.string.mn_open_page)) }
                }
            }
            if (a.kind != AnswerKind.Answered || a.sources.any { it.warning }) {
                Row(verticalAlignment = Alignment.Top) {
                    Icon(Icons.Outlined.WarningAmber, null, Modifier.padding(top = 2.dp).size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(stringResource(R.string.mn_safety_note), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(start = 8.dp))
                }
            }
        }
    }
}

@Composable
private fun DocCard(d: ManualDocUi, busy: Boolean, actions: ManualsActions, onDelete: () -> Unit) {
    PlainCard {
        Column(Modifier.padding(start = 4.dp, end = 12.dp, top = 8.dp, bottom = 8.dp)) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .selectable(selected = d.active, enabled = !busy, role = Role.RadioButton) { actions.onActivate(d.id) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = d.active, onClick = null, modifier = Modifier.padding(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(d.title, style = MaterialTheme.typography.titleMedium)
                    Text(d.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(d.fits, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (d.active) StatusBadge(Status.Good, label = stringResource(R.string.mn_active))
            }
            if (d.unreadablePages > 0) {
                Text(
                    stringResource(R.string.mn_unreadable, d.unreadablePages), style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(start = 12.dp, bottom = 4.dp),
                )
            }
            FlowRow(Modifier.padding(start = 4.dp)) {
                TextButton({ actions.onEdit(d.id) }, Modifier.heightIn(min = 48.dp), enabled = !busy) {
                    Icon(Icons.Outlined.Edit, null, Modifier.size(18.dp)); Text(stringResource(R.string.mn_edit), Modifier.padding(start = 6.dp))
                }
                TextButton({ actions.onReindex(d.id) }, Modifier.heightIn(min = 48.dp), enabled = !busy) {
                    Icon(Icons.Outlined.Refresh, null, Modifier.size(18.dp)); Text(stringResource(R.string.mn_reindex), Modifier.padding(start = 6.dp))
                }
                TextButton({ actions.onReplace(d.id) }, Modifier.heightIn(min = 48.dp), enabled = !busy) {
                    Icon(Icons.Outlined.UploadFile, null, Modifier.size(18.dp)); Text(stringResource(R.string.mn_replace), Modifier.padding(start = 6.dp))
                }
                TextButton(onDelete, Modifier.heightIn(min = 48.dp), enabled = !busy) {
                    Icon(Icons.Outlined.Delete, null, Modifier.size(18.dp)); Text(stringResource(R.string.mn_delete), Modifier.padding(start = 6.dp))
                }
            }
        }
    }
}

/** What the owner confirms before a manual is indexed for a car. */
data class ImportDraft(
    val fileName: String,
    val fileType: String,
    val sizeText: String,
    val carName: String,
    val market: String = "India",
    val make: String = "",
    val model: String = "",
    val yearFrom: String = "",
    val yearTo: String = "",
    val variant: String = "",
    val fuel: String = "",
    val edition: String = "",
    val replacing: String? = null,
)

@Composable
fun ImportConfirmScreen(draft: ImportDraft, onChange: (ImportDraft) -> Unit, onImport: () -> Unit, onCancel: () -> Unit, modifier: Modifier = Modifier) {
    fun year(s: String) = s.filter { it.isDigit() }.take(4)
    val validYears = listOf(draft.yearFrom, draft.yearTo).all { it.isBlank() || it.toIntOrNull() in 1950..2100 }
    DetailShell(
        title = stringResource(if (draft.replacing == null) R.string.mn_confirm_title else R.string.mn_replace_title),
        subtitle = draft.carName, onBack = onCancel, modifier = modifier,
    ) { inner ->
        Column(inner.imePadding().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            PlainCard {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(draft.fileName, style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.mn_file_facts, draft.fileType, draft.sizeText), style = MaterialTheme.typography.bodyMedium)
                    Text(stringResource(R.string.mn_for_car, draft.carName), style = MaterialTheme.typography.bodyMedium)
                    draft.replacing?.let { Text(stringResource(R.string.mn_replacing, it), style = MaterialTheme.typography.bodySmall) }
                }
            }
            Text(stringResource(R.string.mn_confirm_body), style = MaterialTheme.typography.bodyMedium)
            @Composable fun field(label: Int, value: String, numeric: Boolean = false, set: (String) -> Unit) = OutlinedTextField(
                value, { set(it.take(60)) }, Modifier.fillMaxWidth(), label = { Text(stringResource(label)) }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = if (numeric) KeyboardType.Number else KeyboardType.Text, imeAction = ImeAction.Next),
            )
            field(R.string.mn_f_make, draft.make) { onChange(draft.copy(make = it)) }
            field(R.string.mn_f_model, draft.model) { onChange(draft.copy(model = it)) }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f)) { field(R.string.mn_f_year_from, draft.yearFrom, true) { onChange(draft.copy(yearFrom = year(it))) } }
                Column(Modifier.weight(1f)) { field(R.string.mn_f_year_to, draft.yearTo, true) { onChange(draft.copy(yearTo = year(it))) } }
            }
            field(R.string.mn_f_fuel, draft.fuel) { onChange(draft.copy(fuel = it)) }
            field(R.string.mn_f_variant, draft.variant) { onChange(draft.copy(variant = it)) }
            field(R.string.mn_f_market, draft.market) { onChange(draft.copy(market = it)) }
            field(R.string.mn_f_edition, draft.edition) { onChange(draft.copy(edition = it)) }
            if (!validYears) Text(stringResource(R.string.mn_years_invalid), color = MaterialTheme.colorScheme.error)
            Button(onImport, Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = validYears) {
                Icon(Icons.Outlined.UploadFile, null, Modifier.size(18.dp)); Text(stringResource(R.string.mn_import), Modifier.padding(start = 8.dp))
            }
            OutlinedButton(onCancel, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(stringResource(R.string.mn_cancel)) }
        }
    }
}

/** One manual page, with the quoted passage above it so the owner can find it on the page. */
@Composable
fun ManualPageScreen(
    pageLabel: String, section: String, quote: String, image: ImageBitmap?, error: String?, onBack: () -> Unit, modifier: Modifier = Modifier,
) {
    DetailShell(title = stringResource(R.string.mn_page, pageLabel), subtitle = section.ifBlank { null }, onBack = onBack, modifier = modifier) { inner ->
        Column(inner.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            PlainCard {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(stringResource(R.string.mn_quoted), style = MaterialTheme.typography.labelLarge)
                    Text("“$quote”", style = MaterialTheme.typography.bodyLarge)
                }
            }
            when {
                error != null -> Text(error, color = MaterialTheme.colorScheme.error)
                image == null -> CircularProgressIndicator()
                else -> Image(image, contentDescription = stringResource(R.string.mn_page_image, pageLabel), modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

// ---- Previews (synthetic manual only) ----

private val sampleDocs = listOf(
    ManualDocUi("d1", "Owner manual · 2014 edition", "PDF · 6.2 MB · 212 pages", "Fits: Demo Hatch 2012–2015 · Diesel", 3, true),
    ManualDocUi("d2", "Owner manual · 2016 edition", "PDF · 7.0 MB · 228 pages", "Fits: Demo Hatch 2016–2019 · Petrol", 0, false),
)

private val sampleAnswer = AnswerUi(
    AnswerKind.Answered, "The manual includes a warning about this. Read it in full on the page.", "Owner manual · 2014 edition",
    listOf(
        SourceUi("Ma", "12", "WARNING LIGHTS", "WARNING Stop the vehicle as soon as it is safe to do so and switch off the engine.", true),
        SourceUi("Mb", "13", "WARNING LIGHTS", "The coolant temperature warning lamp lights red when the engine is too hot.", false),
    ),
)

@ScreenPreviews
@Composable
private fun ManualsAnsweredPreview() = ScreenPreview {
    ManualsScreen(ManualsState("Figo", sampleDocs, question = "What does the red thermometer light mean?", answer = sampleAnswer), ManualsActions())
}

@ScreenPreviews
@Composable
private fun ManualsAbstainPreview() = ScreenPreview {
    ManualsScreen(
        ManualsState("Figo", sampleDocs.take(1), question = "How do I pair CarPlay?",
            answer = AnswerUi(AnswerKind.Abstain, "The manual for this car doesn't seem to cover this. No page is cited.", "Owner manual · 2014 edition", emptyList()),
            importing = ImportUi("figo-2016.pdf", 84, 228)),
        ManualsActions(),
    )
}

@ScreenPreviews
@Composable
private fun ManualsEmptyPreview() = ScreenPreview { ManualsScreen(ManualsState("Swift", emptyList()), ManualsActions()) }

@ScreenPreviews
@Composable
private fun ImportConfirmPreview() = ScreenPreview {
    ImportConfirmScreen(ImportDraft("figo-manual.pdf", "PDF", "6.2 MB", "Figo", make = "Ford", model = "Figo", yearFrom = "2012", yearTo = "2015", fuel = "Diesel", edition = "2014"), {}, {}, {})
}
