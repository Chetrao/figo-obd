package com.chetrao.figoobd.manual

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.text.PDFTextStripper
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/** Import problems the owner can act on. [message] is shown as is. */
class ManualError(message: String) : Exception(message)

class ImportCancelled : Exception()

/**
 * PDF text extraction with hard limits. Runs off the UI thread; checks [cancelled] between pages.
 * Pages with almost no selectable text are flagged unreadable (scanned) instead of guessed.
 */
object PdfExtract {
    const val MAX_BYTES = 40_000_000
    const val MAX_PAGES = 800
    const val MIN_LETTERS = 40

    fun extract(c: Context, bytes: ByteArray, progress: (Int, Int) -> Unit, cancelled: () -> Boolean): List<PageText> {
        if (bytes.size > MAX_BYTES) throw ManualError("This file is larger than 40 MB. Use a smaller PDF or the section you need.")
        if (bytes.size < 5 || String(bytes, 0, 5) != "%PDF-") throw ManualError("This is not a PDF. Choose the manual as a PDF file.")
        PDFBoxResourceLoader.init(c.applicationContext)
        val doc = try {
            PDDocument.load(bytes, "", null, null, MemoryUsageSetting.setupMixed(16L * 1024 * 1024))
        } catch (_: InvalidPasswordException) {
            throw ManualError("This PDF is password-protected. Open it once with its password and save an unlocked copy.")
        } catch (_: Exception) {
            throw ManualError("This PDF could not be read. It may be damaged. Download it again and retry.")
        }
        doc.use { d ->
            if (d.isEncrypted && !d.currentAccessPermission.canExtractContent()) throw ManualError("This PDF does not allow text extraction. Save an unlocked copy and retry.")
            val total = d.numberOfPages
            if (total == 0) throw ManualError("This PDF has no pages.")
            if (total > MAX_PAGES) throw ManualError("This PDF has $total pages. The limit is $MAX_PAGES. Import the section you need.")
            val labels = runCatching { d.documentCatalog.pageLabels?.labelsByPageIndices }.getOrNull()
            val stripper = PDFTextStripper().apply { sortByPosition = true; lineSeparator = "\n"; paragraphStart = "\n" }
            return (0 until total).map { i ->
                if (cancelled()) throw ImportCancelled()
                stripper.startPage = i + 1; stripper.endPage = i + 1
                val text = runCatching { stripper.getText(d) }.getOrDefault("").take(60_000)
                progress(i + 1, total)
                PageText(i, labels?.getOrNull(i).orEmpty(), text, text.count { it.isLetter() } >= MIN_LETTERS)
            }
        }
    }
}

data class ManualDoc(
    val id: String,
    val digest: String,
    val fileName: String,
    val sizeBytes: Long,
    val pages: Int,
    val unreadable: List<String>,
    val chunks: Int,
    val meta: ManualMeta,
    val added: Long,
) {
    fun toJson(): JSONObject = JSONObject().put("id", id).put("digest", digest).put("name", fileName).put("size", sizeBytes)
        .put("pages", pages).put("unreadable", JSONArray(unreadable)).put("chunks", chunks).put("meta", meta.toJson()).put("added", added)

    companion object {
        fun from(o: JSONObject) = ManualDoc(
            o.getString("id"), o.getString("digest"), o.optString("name"), o.optLong("size"), o.optInt("pages"),
            o.optJSONArray("unreadable")?.let { a -> (0 until a.length()).map { a.getString(it) } }.orEmpty(),
            o.optInt("chunks"), ManualMeta.from(o.optJSONObject("meta") ?: JSONObject()), o.optLong("added"),
        )
    }
}

data class Shelf(val docs: List<ManualDoc>, val activeId: String?) {
    val active get() = docs.firstOrNull { it.id == activeId }
}

/** What an import produced. A duplicate leaves everything as it was. */
sealed interface ImportResult {
    data class Added(val doc: ManualDoc) : ImportResult
    data class Duplicate(val doc: ManualDoc) : ImportResult
}

/** One logged answer: the evidence used, readable by the owner. */
data class EvidenceEntry(val time: Long, val question: String, val docId: String, val outcome: String, val sources: List<Source>)

/** Encrypted storage abstraction, so tests can use memory instead of the Android Keystore. */
interface Vault {
    fun exists(name: String): Boolean
    fun read(name: String): ByteArray
    fun save(name: String, bytes: ByteArray)
    fun remove(name: String)
}

/**
 * Per-car manual shelf. Files (all encrypted by [Vault]):
 *  - manuals_<car>  manifest: editions and the active one
 *  - mpdf_<doc>     the original PDF
 *  - midx_<doc>     the chunk index, scoped to owner + car + doc
 *  - mlog_<car>     evidence used for each answer
 * Writes go file-first, manifest-last, so a failed or cancelled import leaves the shelf unchanged.
 */
class ManualShelf(private val vault: Vault, private val ownerId: String) {
    private fun safe(id: String) = id.filter { it.isLetterOrDigit() || it == '-' || it == '_' }.take(60).ifEmpty { "car" }
    private fun manifest(carId: String) = "manuals_${safe(carId)}"
    private fun log(carId: String) = "mlog_${safe(carId)}"
    fun pdfName(docId: String) = "mpdf_$docId"
    private fun idxName(docId: String) = "midx_$docId"

    fun scope(carId: String, docId: String) = Scope(ownerId, carId, docId)

    @Synchronized fun shelf(carId: String): Shelf {
        if (!vault.exists(manifest(carId))) return Shelf(emptyList(), null)
        val o = JSONObject(String(vault.read(manifest(carId))))
        require(o.optString("car") == carId && o.optString("owner") == ownerId) { "manifest scope" }
        val docs = o.getJSONArray("docs").let { a -> (0 until a.length()).map { ManualDoc.from(a.getJSONObject(it)) } }
        return Shelf(docs, o.optString("active").ifEmpty { null }?.takeIf { id -> docs.any { it.id == id } })
    }

    private fun write(carId: String, s: Shelf) = vault.save(manifest(carId), JSONObject().put("v", 1).put("owner", ownerId).put("car", carId)
        .put("docs", JSONArray(s.docs.map { it.toJson() })).put("active", s.activeId ?: "").toString().toByteArray())

    /**
     * Adds a manual for one car. The same file (by SHA-256) on the same car is a harmless
     * duplicate. [replaceId] swaps an edition only after the new one is fully indexed.
     */
    fun import(carId: String, fileName: String, bytes: ByteArray, meta: ManualMeta,
               extract: (ByteArray) -> List<PageText>, replaceId: String? = null): ImportResult {
        val digest = sha256(bytes)
        shelf(carId).docs.firstOrNull { it.digest == digest }?.let { return ImportResult.Duplicate(it) }
        val docId = "d" + UUID.randomUUID().toString().replace("-", "").take(16)
        val pages = extract(bytes)
        if (pages.none { it.readable }) throw ManualError("No readable text was found. This looks like a scanned manual. Text recognition for scans is not available in this build yet.")
        val scope = scope(carId, docId)
        val chunks = Chunker.chunk(pages, scope)
        try {
            vault.save(pdfName(docId), bytes)
            vault.save(idxName(docId), IndexCodec.encode(scope, chunks, pages))
            val doc = ManualDoc(docId, digest, fileName.take(120), bytes.size.toLong(), pages.size,
                pages.filter { !it.readable }.map { it.label.ifBlank { (it.index + 1).toString() } }, chunks.size, meta, System.currentTimeMillis())
            synchronized(this) {
                val now = shelf(carId)
                val kept = now.docs.filter { it.id != replaceId }
                val active = when { now.activeId == null || now.activeId == replaceId -> docId; else -> now.activeId }
                write(carId, Shelf(kept + doc, active))
            }
            if (replaceId != null) removeFiles(carId, replaceId)
            return ImportResult.Added(doc)
        } catch (e: Exception) {
            runCatching { vault.remove(pdfName(docId)) }
            runCatching { vault.remove(idxName(docId)) }
            throw e
        }
    }

    /** Rebuilds an index from the stored PDF. The old index keeps working until the new one is saved. */
    fun reindex(carId: String, docId: String, extract: (ByteArray) -> List<PageText>) {
        val doc = requireNotNull(shelf(carId).docs.firstOrNull { it.id == docId }) { "doc" }
        val pages = extract(vault.read(pdfName(docId)))
        val scope = scope(carId, docId)
        val chunks = Chunker.chunk(pages, scope)
        vault.save(idxName(docId), IndexCodec.encode(scope, chunks, pages))
        synchronized(this) {
            val now = shelf(carId)
            write(carId, now.copy(docs = now.docs.map { if (it.id == docId) doc.copy(chunks = chunks.size,
                unreadable = pages.filter { p -> !p.readable }.map { p -> p.label.ifBlank { (p.index + 1).toString() } }) else it }))
        }
    }

    @Synchronized fun setActive(carId: String, docId: String) {
        val now = shelf(carId)
        require(now.docs.any { it.id == docId })
        write(carId, now.copy(activeId = docId))
    }

    @Synchronized fun updateMeta(carId: String, docId: String, meta: ManualMeta) {
        val now = shelf(carId)
        write(carId, now.copy(docs = now.docs.map { if (it.id == docId) it.copy(meta = meta) else it }))
    }

    /** Deletes an edition, its index and every logged excerpt that cited it. */
    fun delete(carId: String, docId: String) {
        synchronized(this) {
            val now = shelf(carId)
            val kept = now.docs.filter { it.id != docId }
            write(carId, Shelf(kept, if (now.activeId == docId) kept.lastOrNull()?.id else now.activeId))
        }
        removeFiles(carId, docId)
    }

    private fun removeFiles(carId: String, docId: String) {
        runCatching { vault.remove(pdfName(docId)) }
        runCatching { vault.remove(idxName(docId)) }
        val kept = evidence(carId).filter { it.docId != docId }
        saveEvidence(carId, kept)
    }

    fun chunks(carId: String, docId: String): List<Chunk> = IndexCodec.decode(vault.read(idxName(docId)), scope(carId, docId))

    /** Answers from the active edition of this car's manual only. */
    fun ask(carId: String, car: CarFacts, question: String): Pair<ManualDoc?, ManualAnswer> {
        val doc = shelf(carId).active ?: return null to ManualAnswer(Outcome.Abstain,
            "No manual is added for this car yet. Add one in Car file → Manuals.", emptyList())
        val scope = scope(carId, doc.id)
        val hits = LocalRetriever(chunks(carId, doc.id)).search(scope, question, Answerer.MAX_SNIPPETS)
        val answer = Answerer.answer(question, hits, mismatches(doc.meta, car))
        record(carId, EvidenceEntry(System.currentTimeMillis(), question.take(300), doc.id, answer.outcome.name, answer.sources))
        return doc to answer
    }

    fun evidence(carId: String): List<EvidenceEntry> {
        if (!vault.exists(log(carId))) return emptyList()
        val a = JSONArray(String(vault.read(log(carId))))
        return (0 until a.length()).map { a.getJSONObject(it) }.map { o ->
            EvidenceEntry(o.getLong("t"), o.optString("q"), o.optString("doc"), o.optString("outcome"),
                o.optJSONArray("src")?.let { s -> (0 until s.length()).map { s.getJSONObject(it) }.map {
                    Source(it.getString("id"), it.getInt("page"), it.optString("label"), it.optString("section"), it.optString("quote"), it.optBoolean("warn"))
                } }.orEmpty())
        }
    }

    private fun record(carId: String, e: EvidenceEntry) = saveEvidence(carId, (listOf(e) + evidence(carId)).take(100))

    @Synchronized private fun saveEvidence(carId: String, list: List<EvidenceEntry>) {
        if (list.isEmpty()) { if (vault.exists(log(carId))) vault.remove(log(carId)); return }
        vault.save(log(carId), JSONArray(list.map { e ->
            JSONObject().put("t", e.time).put("q", e.question).put("doc", e.docId).put("outcome", e.outcome)
                .put("src", JSONArray(e.sources.map { s -> JSONObject().put("id", s.chunkId).put("page", s.page).put("label", s.label)
                    .put("section", s.section).put("quote", s.quote).put("warn", s.warning) }))
        }).toString().toByteArray())
    }
}

/** Renders one stored PDF page. The decrypted copy lives in no-backup storage only while rendering. */
object PageRenderer {
    fun render(c: Context, pdf: ByteArray, pageIndex: Int, widthPx: Int): Bitmap {
        val dir = File(c.noBackupFilesDir, "render").apply { mkdirs() }
        val tmp = File(dir, UUID.randomUUID().toString() + ".pdf")
        try {
            tmp.writeBytes(pdf)
            ParcelFileDescriptor.open(tmp, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
                PdfRenderer(fd).use { r ->
                    require(pageIndex in 0 until r.pageCount) { "page" }
                    r.openPage(pageIndex).use { p ->
                        val w = widthPx.coerceIn(320, 2000)
                        val h = (w.toLong() * p.height / p.width).toInt().coerceIn(1, 4000)
                        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(Color.WHITE)
                        p.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        return bmp
                    }
                }
            }
        } finally { tmp.delete() }
    }
}
