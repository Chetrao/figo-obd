package com.chetrao.figoobd

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.chetrao.figoobd.manual.CarFacts
import com.chetrao.figoobd.manual.ImportCancelled
import com.chetrao.figoobd.manual.ImportResult
import com.chetrao.figoobd.manual.ManualDoc
import com.chetrao.figoobd.manual.ManualError
import com.chetrao.figoobd.manual.ManualMeta
import com.chetrao.figoobd.manual.ManualShelf
import com.chetrao.figoobd.manual.Outcome
import com.chetrao.figoobd.manual.PageRenderer
import com.chetrao.figoobd.manual.PdfExtract
import com.chetrao.figoobd.manual.Vault
import com.chetrao.figoobd.ui.manual.AnswerKind
import com.chetrao.figoobd.ui.manual.AnswerUi
import com.chetrao.figoobd.ui.manual.ImportConfirmScreen
import com.chetrao.figoobd.ui.manual.ImportDraft
import com.chetrao.figoobd.ui.manual.ImportUi
import com.chetrao.figoobd.ui.manual.ManualDocUi
import com.chetrao.figoobd.ui.manual.ManualPageScreen
import com.chetrao.figoobd.ui.manual.ManualsActions
import com.chetrao.figoobd.ui.manual.ManualsScreen
import com.chetrao.figoobd.ui.manual.ManualsState
import com.chetrao.figoobd.ui.manual.SourceUi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

/** Manual files go through the Keystore-backed [PrivateFiles] (AES-GCM, no-backup storage). */
private class KeystoreVault(private val c: Context) : Vault {
    override fun exists(name: String) = PrivateFiles.exists(c, name)
    override fun read(name: String) = PrivateFiles.read(c, name)
    override fun save(name: String, bytes: ByteArray) = PrivateFiles.save(c, name, bytes)
    override fun remove(name: String) = PrivateFiles.remove(c, name)
}

internal object Manuals {
    /** A random per-install owner id that scopes every manual index. Kept apart from the service prefs. */
    fun ownerId(c: Context): String {
        val p = c.getSharedPreferences("manual_owner", Context.MODE_PRIVATE)
        return p.getString("id", null) ?: UUID.randomUUID().toString().replace("-", "").also { p.edit().putString("id", it).apply() }
    }

    fun shelf(c: Context) = ManualShelf(KeystoreVault(c.applicationContext), ownerId(c))

    fun facts(car: Car) = CarFacts(car.make, car.model, car.year, car.fuel)

    fun sizeText(bytes: Long): String = when {
        bytes >= 1_000_000 -> "%.1f MB".format(bytes / 1_000_000.0)
        bytes >= 1_000 -> "${bytes / 1_000} KB"
        else -> "$bytes B"
    }

    fun docUi(d: ManualDoc, active: Boolean): ManualDocUi {
        val m = d.meta
        val title = listOfNotNull("Owner manual", m.edition.takeIf { it.isNotBlank() }?.let { "$it edition" }).joinToString(" · ")
            .let { if (m.edition.isBlank()) "$it · ${d.fileName}" else it }
        val years = when {
            m.yearFrom > 0 && m.yearTo > 0 -> " ${m.yearFrom}–${m.yearTo}"
            m.yearFrom > 0 -> " ${m.yearFrom} on"
            m.yearTo > 0 -> " to ${m.yearTo}"
            else -> ""
        }
        val fits = "Fits: " + (listOf(m.make, m.model).filter { it.isNotBlank() }.joinToString(" ").ifBlank { "car not set" }) + years +
            (m.fuel.takeIf { it.isNotBlank() }?.let { " · $it" } ?: "") + (m.variant.takeIf { it.isNotBlank() }?.let { " · $it" } ?: "")
        return ManualDocUi(d.id, title, "PDF · ${sizeText(d.sizeBytes)} · ${d.pages} pages", fits, d.unreadable.size, active)
    }

    /** Reads a picked file with a hard size cap, so a huge file is refused before it is in memory. */
    fun readPicked(c: Context, uri: Uri): Triple<String, Long, ByteArray> {
        var name = "manual.pdf"
        var size = -1L
        c.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cur ->
            if (cur.moveToFirst()) {
                cur.getString(0)?.let { name = it }
                if (!cur.isNull(1)) size = cur.getLong(1)
            }
        }
        if (size > PdfExtract.MAX_BYTES) throw ManualError("This file is larger than 40 MB. Use a smaller PDF or the section you need.")
        val bytes = c.contentResolver.openInputStream(uri)?.use { s ->
            val out = java.io.ByteArrayOutputStream()
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = s.read(buf); if (n < 0) break
                out.write(buf, 0, n)
                if (out.size() > PdfExtract.MAX_BYTES) throw ManualError("This file is larger than 40 MB. Use a smaller PDF or the section you need.")
            }
            out.toByteArray()
        } ?: throw ManualError("The file could not be opened.")
        return Triple(name, bytes.size.toLong(), bytes)
    }
}

private data class Pending(val draft: ImportDraft, val bytes: ByteArray)
private data class PageView(val source: SourceUi, val page: Int, val docId: String)

/** Car file → Manuals: import, search and page view for one car. All work happens on this phone. */
@Composable
internal fun ManualsRoute(car: Car, back: () -> Unit) {
    PrivateScreen()
    val c = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val shelf = remember { Manuals.shelf(c) }
    var version by remember { mutableIntStateOf(0) }
    var docs by remember { mutableStateOf<List<ManualDoc>>(emptyList()) }
    var activeId by remember { mutableStateOf<String?>(null) }
    var question by remember { mutableStateOf("") }
    var asking by remember { mutableStateOf(false) }
    var answer by remember { mutableStateOf<AnswerUi?>(null) }
    var answerDoc by remember { mutableStateOf<String?>(null) }
    var sourcePages by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var importing by remember { mutableStateOf<ImportUi?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<Pending?>(null) }
    var replaceId by remember { mutableStateOf<String?>(null) }
    var editId by remember { mutableStateOf<String?>(null) }
    var page by remember { mutableStateOf<PageView?>(null) }
    val cancel = remember { AtomicBoolean(false) }

    LaunchedEffect(car.id, version) {
        val s = withContext(Dispatchers.IO) { runCatching { shelf.shelf(car.id) } }
        s.onSuccess { docs = it.docs; activeId = it.activeId }
            .onFailure { message = "The manual list for this car could not be read." }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) { replaceId = null; return@rememberLauncherForActivityResult }
        scope.launch {
            val read = withContext(Dispatchers.IO) { runCatching { Manuals.readPicked(c, uri) } }
            read.onSuccess { (name, size, bytes) ->
                val old = docs.firstOrNull { it.id == replaceId }
                val m = old?.meta
                pending = Pending(
                    ImportDraft(
                        fileName = name.take(120), fileType = "PDF", sizeText = Manuals.sizeText(size), carName = car.label,
                        market = m?.market?.ifBlank { null } ?: "India", make = m?.make ?: car.make, model = m?.model ?: car.model,
                        yearFrom = (m?.yearFrom?.takeIf { it > 0 } ?: car.year).toString(), yearTo = m?.yearTo?.takeIf { it > 0 }?.toString() ?: "",
                        variant = m?.variant ?: "", fuel = m?.fuel ?: car.fuel, edition = "",
                        replacing = old?.let { Manuals.docUi(it, false).title },
                    ),
                    bytes,
                )
            }.onFailure { replaceId = null; message = (it as? ManualError)?.message ?: "The file could not be opened." }
        }
    }

    fun meta(d: ImportDraft) = ManualMeta(
        d.market.trim(), d.make.trim(), d.model.trim(), d.yearFrom.toIntOrNull() ?: 0, d.yearTo.toIntOrNull() ?: 0,
        d.variant.trim(), d.fuel.trim(), d.edition.trim(),
    )

    fun runImport(p: Pending) {
        pending = null
        cancel.set(false)
        importing = ImportUi(p.draft.fileName, 0, 0)
        busy = true
        val replacing = replaceId
        scope.launch {
            val r = withContext(Dispatchers.IO) {
                runCatching {
                    shelf.import(car.id, p.draft.fileName, p.bytes, meta(p.draft), { bytes ->
                        PdfExtract.extract(c, bytes, { done, total -> scope.launch { importing = ImportUi(p.draft.fileName, done, total) } }, { cancel.get() })
                    }, replacing)
                }
            }
            importing = null; busy = false; replaceId = null
            message = r.fold(
                onSuccess = { res ->
                    when (res) {
                        is ImportResult.Added -> "Added: ${res.doc.pages} pages read" +
                            (if (res.doc.unreadable.isNotEmpty()) ", ${res.doc.unreadable.size} without readable text." else ".")
                        is ImportResult.Duplicate -> "This manual is already added for the ${car.label}. Nothing changed."
                    }
                },
                onFailure = { e ->
                    when (e) {
                        is ImportCancelled -> "Import cancelled. Your manuals are unchanged."
                        is ManualError -> e.message
                        else -> "The manual could not be read. Your manuals are unchanged."
                    }
                },
            )
            version++
        }
    }

    fun reindex(docId: String) {
        busy = true
        val d = docs.firstOrNull { it.id == docId } ?: return
        cancel.set(false)
        importing = ImportUi(d.fileName, 0, d.pages)
        scope.launch {
            val r = withContext(Dispatchers.IO) {
                runCatching { shelf.reindex(car.id, docId) { b -> PdfExtract.extract(c, b, { done, total -> scope.launch { importing = ImportUi(d.fileName, done, total) } }, { cancel.get() }) } }
            }
            importing = null; busy = false
            message = r.fold({ "Re-read finished." }, { e -> if (e is ImportCancelled) "Re-read cancelled. The previous index is kept." else (e as? ManualError)?.message ?: "Re-read failed. The previous index is kept." })
            version++
        }
    }

    pending?.let { p ->
        BackHandler { pending = null; replaceId = null }
        ImportConfirmScreen(p.draft, { pending = p.copy(draft = it) }, { runImport(p) }, { pending = null; replaceId = null })
        return
    }
    editId?.let { id ->
        val d = docs.firstOrNull { it.id == id }
        if (d == null) { editId = null; return }
        var draft by remember(id) {
            mutableStateOf(ImportDraft(d.fileName, "PDF", Manuals.sizeText(d.sizeBytes), car.label, d.meta.market, d.meta.make, d.meta.model,
                d.meta.yearFrom.takeIf { it > 0 }?.toString() ?: "", d.meta.yearTo.takeIf { it > 0 }?.toString() ?: "",
                d.meta.variant, d.meta.fuel, d.meta.edition))
        }
        BackHandler { editId = null }
        ImportConfirmScreen(draft, { draft = it }, {
            scope.launch {
                withContext(Dispatchers.IO) { runCatching { shelf.updateMeta(car.id, id, meta(draft)) } }
                editId = null; version++
            }
        }, { editId = null })
        return
    }
    page?.let { pv ->
        BackHandler { page = null }
        val widthPx = with(LocalDensity.current) { (LocalConfiguration.current.screenWidthDp.dp - 32.dp).toPx().toInt() }
        var image by remember(pv) { mutableStateOf<ImageBitmap?>(null) }
        var error by remember(pv) { mutableStateOf<String?>(null) }
        LaunchedEffect(pv) {
            withContext(Dispatchers.IO) {
                runCatching { PageRenderer.render(c, PrivateFiles.read(c, shelf.pdfName(pv.docId)), pv.page, widthPx).asImageBitmap() }
            }.onSuccess { image = it }.onFailure { error = "This page could not be shown. The quoted text above is from the manual." }
        }
        ManualPageScreen(pv.source.pageLabel, pv.source.section, pv.source.quote, image, error, { page = null })
        return
    }

    ManualsScreen(
        ManualsState(
            carName = car.label,
            docs = docs.map { Manuals.docUi(it, it.id == activeId) },
            question = question, asking = asking, answer = answer, importing = importing, message = message, busy = busy,
        ),
        ManualsActions(
            onBack = back,
            onQuestion = { question = it },
            onAsk = {
                val q = question.trim()
                if (q.isNotEmpty() && !asking) {
                    asking = true
                    scope.launch {
                        val r = withContext(Dispatchers.IO) { runCatching { shelf.ask(car.id, Manuals.facts(car), q) } }
                        asking = false
                        r.onSuccess { (doc, a) ->
                            answerDoc = doc?.id
                            sourcePages = a.sources.associate { it.chunkId to it.page }
                            answer = AnswerUi(
                                when (a.outcome) { Outcome.Answered -> AnswerKind.Answered; Outcome.Clarify -> AnswerKind.Clarify; Outcome.Abstain -> AnswerKind.Abstain },
                                a.message, doc?.let { Manuals.docUi(it, true).title } ?: "",
                                a.sources.map { s -> SourceUi(s.chunkId, s.label.ifBlank { (s.page + 1).toString() }, s.section, s.quote, s.warning) },
                            )
                        }.onFailure { message = "The manual could not be searched. Try Re-read on the active edition." }
                    }
                }
            },
            onOpenSource = { s ->
                val docId = answerDoc
                val p = sourcePages[s.chunkId]
                if (docId != null && p != null) page = PageView(s, p, docId)
            },
            onAdd = { replaceId = null; picker.launch(arrayOf("application/pdf")) },
            onCancelImport = { cancel.set(true) },
            onActivate = { id ->
                scope.launch { withContext(Dispatchers.IO) { runCatching { shelf.setActive(car.id, id) } }; answer = null; version++ }
            },
            onEdit = { editId = it },
            onReindex = { reindex(it) },
            onReplace = { id -> replaceId = id; picker.launch(arrayOf("application/pdf")) },
            onDelete = { id ->
                scope.launch {
                    withContext(Dispatchers.IO) { runCatching { shelf.delete(car.id, id) } }
                    if (answerDoc == id) answer = null
                    message = "Manual deleted from this phone."; version++
                }
            },
            onDismissMessage = { message = null },
        ),
    )
}
