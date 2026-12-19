package com.chetrao.figoobd.manual

import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import kotlin.math.ln

/*
 * Manual retrieval core (milestone 1). Pure Kotlin + org.json so it runs in plain JVM tests.
 *
 * Isolation rule: every search names an owner, a car and one active document. Chunks are
 * filtered by that scope BEFORE scoring, and an index whose chunks name another car is
 * refused outright. A second car in the garage can never change an answer.
 */

/** One extracted page. [index] is the 0-based PDF page; [label] is the printed page number, if any. */
data class PageText(val index: Int, val label: String, val text: String, val readable: Boolean = true)

/** Who may read a chunk. Search requires all three to match. */
data class Scope(val ownerId: String, val carId: String, val docId: String)

/** Manual metadata the owner confirms on import. Blank fields mean "not stated". */
data class ManualMeta(
    val market: String = "",
    val make: String = "",
    val model: String = "",
    val yearFrom: Int = 0,
    val yearTo: Int = 0,
    val variant: String = "",
    val fuel: String = "",
    val edition: String = "",
) {
    fun toJson(): JSONObject = JSONObject().put("market", market).put("make", make).put("model", model)
        .put("yearFrom", yearFrom).put("yearTo", yearTo).put("variant", variant).put("fuel", fuel).put("edition", edition)

    companion object {
        fun from(o: JSONObject) = ManualMeta(
            o.optString("market"), o.optString("make"), o.optString("model"), o.optInt("yearFrom"), o.optInt("yearTo"),
            o.optString("variant"), o.optString("fuel"), o.optString("edition"),
        )
    }
}

/** The car facts a manual is checked against. Kept separate from [com.chetrao.figoobd.Car] so this file stays Android-free. */
data class CarFacts(val make: String, val model: String, val year: Int, val fuel: String)

/** Why a manual might not fit the selected car. Empty means no conflict was found. */
fun mismatches(meta: ManualMeta, car: CarFacts): List<String> = buildList {
    fun same(a: String, b: String) = a.isBlank() || b.isBlank() || a.trim().equals(b.trim(), ignoreCase = true)
    if (!same(meta.make, car.make)) add("Make: manual ${meta.make}, car ${car.make}")
    if (!same(meta.model, car.model)) add("Model: manual ${meta.model}, car ${car.model}")
    if (meta.fuel.isNotBlank() && !meta.fuel.equals("All", true) && !same(meta.fuel, car.fuel)) add("Fuel: manual ${meta.fuel}, car ${car.fuel}")
    if (car.year > 0 && meta.yearFrom > 0 && car.year < meta.yearFrom) add("Year: manual from ${meta.yearFrom}, car ${car.year}")
    if (car.year > 0 && meta.yearTo > 0 && car.year > meta.yearTo) add("Year: manual to ${meta.yearTo}, car ${car.year}")
}

enum class ChunkKind { Text, Warning, Table }

data class Chunk(
    val id: String,
    val ownerId: String,
    val carId: String,
    val docId: String,
    val page: Int,
    val label: String,
    val section: String,
    val kind: ChunkKind,
    val text: String,
) {
    fun toJson(): JSONObject = JSONObject().put("id", id).put("owner", ownerId).put("car", carId).put("doc", docId)
        .put("page", page).put("label", label).put("section", section).put("kind", kind.name).put("text", text)

    companion object {
        fun from(o: JSONObject) = Chunk(
            o.getString("id"), o.getString("owner"), o.getString("car"), o.getString("doc"), o.getInt("page"),
            o.optString("label"), o.optString("section"), ChunkKind.valueOf(o.optString("kind", "Text")), o.getString("text"),
        )
    }
}

object Text {
    private val stop = setOf(
        "a", "an", "the", "and", "or", "of", "to", "in", "on", "for", "is", "are", "be", "it", "this", "that", "with",
        "what", "does", "do", "my", "i", "me", "when", "how", "if", "at", "by", "as", "from", "can", "should", "mean",
        "means", "your", "you", "car", "vehicle", "there", "which", "why", "will", "about", "into", "its", "was", "has",
    )
    private val word = Regex("[A-Za-z0-9][A-Za-z0-9./-]*")

    /** Exact identifiers worth matching verbatim: fault codes (P0420), part numbers, specs like 5W-30. */
    val codeLike = Regex("\\b(?:[PBCU][0-9A-F]{4}|[0-9]+W-?[0-9]+|[A-Z]{1,4}-?[0-9]{3,}[A-Z0-9-]*)\\b", RegexOption.IGNORE_CASE)

    fun stem(t: String): String = when {
        t.length > 5 && t.endsWith("ing") -> t.dropLast(3)
        t.length > 4 && t.endsWith("ed") -> t.dropLast(2)
        t.length > 4 && t.endsWith("es") -> t.dropLast(2)
        t.length > 3 && t.endsWith("s") && !t.endsWith("ss") -> t.dropLast(1)
        else -> t
    }

    fun terms(s: String): List<String> = word.findAll(s.lowercase()).map { it.value.trim('.', '/', '-') }
        .filter { it.isNotEmpty() && it !in stop }.map(::stem).toList()

    fun codes(s: String): Set<String> = codeLike.findAll(s).map { it.value.uppercase().replace("-", "") }.toSet()

    fun normalise(s: String) = s.replace(Regex("\\s+"), " ").trim()

    fun approxTokens(s: String) = (s.split(Regex("\\s+")).count { it.isNotBlank() } * 1.33).toInt()
}

/**
 * Section-aware chunking. Chunks never cross a page, so every citation is one page.
 * Warnings and tables stay whole; long text splits around ~550 tokens with ~80 tokens overlap.
 */
object Chunker {
    const val TARGET_TOKENS = 550
    const val MAX_TOKENS = 700
    const val OVERLAP_TOKENS = 80

    private val warning = Regex("^(WARNING|CAUTION|DANGER|IMPORTANT|NOTICE)\\b.*", RegexOption.IGNORE_CASE)
    private val numbered = Regex("^[0-9]{1,2}(\\.[0-9]{1,2}){0,3}\\s+[A-Z].{1,70}$")

    fun isHeading(line: String): Boolean {
        val l = line.trim()
        if (l.length !in 3..72 || l.endsWith(".") || l.endsWith(",")) return false
        if (numbered.matches(l)) return true
        val letters = l.filter { it.isLetter() }
        return letters.length >= 3 && letters.all { it.isUpperCase() } && l.split(" ").size <= 8
    }

    private fun isTableRow(line: String) = line.contains('\t') || Regex("\\S\\s{3,}\\S").containsMatchIn(line) || line.count { it == '|' } >= 2

    private data class Block(val kind: ChunkKind, val text: String)

    /** Splits one page into paragraph blocks, keeping each warning and each table together. */
    private fun blocks(page: String): List<Pair<String?, Block>> {
        val out = mutableListOf<Pair<String?, Block>>()
        var heading: String? = null
        val buf = StringBuilder()
        var kind = ChunkKind.Text
        fun flush() {
            if (buf.isNotBlank()) out.add(heading to Block(kind, buf.toString().trim()))
            buf.clear(); kind = ChunkKind.Text
        }
        for (raw in page.lines()) {
            val line = raw.trimEnd()
            when {
                line.isBlank() -> if (kind != ChunkKind.Table) flush()
                isHeading(line) -> { flush(); heading = Text.normalise(line) }
                warning.matches(line.trim()) -> { flush(); kind = ChunkKind.Warning; buf.append(line.trim()).append('\n') }
                isTableRow(line) -> {
                    if (kind != ChunkKind.Table) { flush(); kind = ChunkKind.Table }
                    buf.append(line.trim()).append('\n')
                }
                else -> {
                    if (kind == ChunkKind.Table) flush()
                    buf.append(line.trim()).append(if (kind == ChunkKind.Warning) "\n" else " ")
                }
            }
        }
        flush()
        return out
    }

    fun chunk(pages: List<PageText>, scope: Scope): List<Chunk> {
        val chunks = mutableListOf<Chunk>()
        var section = ""
        for (p in pages) {
            if (!p.readable) continue
            var current = StringBuilder()
            var currentKind = ChunkKind.Text
            var n = 0
            fun emit() {
                val text = current.toString().trim()
                if (text.isNotEmpty()) {
                    chunks.add(Chunk(stableId(scope.docId, p.index, n++, text), scope.ownerId, scope.carId, scope.docId,
                        p.index, p.label, section, currentKind, text))
                }
                current = StringBuilder(); currentKind = ChunkKind.Text
            }
            for ((heading, block) in blocks(p.text)) {
                if (heading != null && heading != section) { emit(); section = heading }
                val keepWhole = block.kind != ChunkKind.Text
                val size = Text.approxTokens(current.toString()) + Text.approxTokens(block.text)
                if (size > MAX_TOKENS && current.isNotBlank()) emit()
                if (keepWhole) {
                    if (current.isNotBlank()) emit()
                    current.append(block.text); currentKind = block.kind; emit()
                    continue
                }
                // Long plain text: split by words with overlap.
                val words = block.text.split(Regex("\\s+"))
                val step = (TARGET_TOKENS / 1.33).toInt()
                val overlap = (OVERLAP_TOKENS / 1.33).toInt()
                if (Text.approxTokens(block.text) <= MAX_TOKENS) {
                    if (current.isNotEmpty()) current.append("\n")
                    current.append(block.text)
                    if (Text.approxTokens(current.toString()) >= TARGET_TOKENS) emit()
                } else {
                    if (current.isNotBlank()) emit()
                    var start = 0
                    while (start < words.size) {
                        val end = minOf(words.size, start + step)
                        current.append(words.subList(start, end).joinToString(" ")); emit()
                        if (end == words.size) break
                        start = end - overlap
                    }
                }
            }
            emit()
        }
        return chunks
    }

    fun stableId(docId: String, page: Int, n: Int, text: String): String {
        val d = MessageDigest.getInstance("SHA-256").digest("$docId|$page|$n|$text".toByteArray())
        return "M" + d.take(6).joinToString("") { "%02x".format(it) }
    }
}

data class Hit(val chunk: Chunk, val score: Double, val exact: Boolean, val coverage: Double)

/** Retrieval behind one interface so a cloud (Astra DB) implementation can sit beside the local one. */
interface Retriever {
    /** Returns hits for [scope] only. Implementations must filter before ranking. */
    fun search(scope: Scope, query: String, limit: Int = 5): List<Hit>
}

/** Offline keyword retrieval: BM25 over stemmed terms plus exact-identifier matching. */
class LocalRetriever(chunks: List<Chunk>) : Retriever {
    private val all = chunks

    override fun search(scope: Scope, query: String, limit: Int): List<Hit> {
        val docs = all.filter { it.ownerId == scope.ownerId && it.carId == scope.carId && it.docId == scope.docId }
        if (docs.isEmpty()) return emptyList()
        val qTerms = Text.terms(query).distinct()
        val qCodes = Text.codes(query)
        if (qTerms.isEmpty() && qCodes.isEmpty()) return emptyList()
        val docTerms = docs.map { Text.terms(it.section + " " + it.text) }
        val avg = docTerms.map { it.size }.average().coerceAtLeast(1.0)
        val df = qTerms.associateWith { t -> docTerms.count { t in it } }
        val k1 = 1.4; val b = 0.75
        return docs.indices.mapNotNull { i ->
            val terms = docTerms[i]
            val tf = terms.groupingBy { it }.eachCount()
            var score = 0.0
            var matched = 0
            for (t in qTerms) {
                val f = tf[t] ?: continue
                matched++
                val idf = ln(1 + (docs.size - df.getValue(t) + 0.5) / (df.getValue(t) + 0.5))
                score += idf * f * (k1 + 1) / (f + k1 * (1 - b + b * terms.size / avg))
            }
            val chunkCodes = Text.codes(docs[i].text)
            val exact = qCodes.isNotEmpty() && qCodes.any { it in chunkCodes }
            if (exact) score += 10.0
            if (docs[i].kind == ChunkKind.Warning && matched > 0) score *= 1.15
            val heading = Text.terms(docs[i].section).toSet()
            score += 0.5 * qTerms.count { it in heading }
            val coverage = if (qTerms.isEmpty()) 0.0 else matched.toDouble() / qTerms.size
            if (score <= 0) null else Hit(docs[i], score, exact, coverage)
        }.sortedByDescending { it.score }.take(limit)
    }
}

/** A source shown to the owner: document, section, page and a short verbatim quote. */
data class Source(val chunkId: String, val page: Int, val label: String, val section: String, val quote: String, val warning: Boolean)

enum class Outcome { Answered, Clarify, Abstain }

data class ManualAnswer(val outcome: Outcome, val message: String, val sources: List<Source>)

object Answerer {
    const val MAX_SNIPPETS = 5
    const val SNIPPET_BUDGET_CHARS = 3000
    const val MIN_COVERAGE = 0.5

    private val unitValue = Regex("([0-9]+(?:[.,][0-9]+)?)\\s?(L|litres?|liters?|bar|psi|kPa|km|Nm|mm|°C|V)\\b", RegexOption.IGNORE_CASE)

    /** Best one or two sentences of [text] for [query], copied verbatim (never paraphrased). */
    fun quote(text: String, query: String, max: Int = 240): String {
        val q = Text.terms(query).toSet()
        val sentences = Regex("(?<=[.!?])\\s+|\\n").split(text).map { it.trim() }.filter { it.length > 2 }
        val best = sentences.maxByOrNull { s -> Text.terms(s).count { it in q } * 10 - s.length / 100 } ?: text
        return if (best.length <= max) best else best.take(max - 1).substringBeforeLast(' ') + "…"
    }

    /**
     * Turns hits into an owner-facing answer. Weak matches abstain, a manual that may not fit
     * the car asks for confirmation, and conflicting values across pages ask for clarification.
     */
    fun answer(query: String, hits: List<Hit>, mismatch: List<String> = emptyList()): ManualAnswer {
        if (mismatch.isNotEmpty()) return ManualAnswer(Outcome.Clarify,
            "This manual may not match the selected car (${mismatch.joinToString("; ")}). Confirm or correct the manual's details first.", emptyList())
        val strong = hits.filter { it.exact || it.coverage >= MIN_COVERAGE }
        if (strong.isEmpty()) return ManualAnswer(Outcome.Abstain,
            "The manual for this car doesn't seem to cover this. No page is cited. Check the printed index or ask a qualified mechanic.", emptyList())
        var budget = SNIPPET_BUDGET_CHARS
        val sources = strong.distinctBy { it.chunk.id }.take(MAX_SNIPPETS).mapNotNull { h ->
            val q = quote(h.chunk.text, query)
            if (budget - q.length < 0) null else { budget -= q.length
                Source(h.chunk.id, h.chunk.page, h.chunk.label, h.chunk.section, q, h.chunk.kind == ChunkKind.Warning) }
        }
        val values = sources.take(3).map { s -> unitValue.findAll(s.quote).map { it.value.lowercase().replace(" ", "") }.toSet() }
            .filter { it.isNotEmpty() }
        if (values.size >= 2 && values.zipWithNext().any { (a, b) -> a.intersect(b).isEmpty() && sameUnits(a, b) }) {
            return ManualAnswer(Outcome.Clarify,
                "The manual gives different values on different pages. Check which applies to your variant before relying on either.", sources)
        }
        val lead = if (sources.any { it.warning }) "The manual includes a warning about this. Read it in full on the page." else "The manual covers this on the pages below."
        return ManualAnswer(Outcome.Answered, lead, sources)
    }

    private fun sameUnits(a: Set<String>, b: Set<String>): Boolean {
        fun units(s: Set<String>) = s.map { it.dropWhile { c -> c.isDigit() || c == '.' || c == ',' } }.toSet()
        return units(a).intersect(units(b)).isNotEmpty()
    }
}

/**
 * Checks a model's reply against the excerpts it was given. Only citations to retrieved IDs
 * are accepted, and every quoted passage must appear in the cited excerpt. Anything else is
 * rejected so the app shows the local sources instead of an invented citation.
 */
object CitationCheck {
    private val cite = Regex("\\[(M[0-9a-f]{12})]")
    private val quoted = Regex("[\"“]([^\"”]{12,300})[\"”]")

    sealed interface Result {
        data class Valid(val cited: List<String>) : Result
        data class Rejected(val reason: String) : Result
    }

    fun check(reply: String, retrieved: List<Chunk>): Result {
        val byId = retrieved.associateBy { it.id }
        val ids = cite.findAll(reply).map { it.groupValues[1] }.toList()
        val unknown = ids.filter { it !in byId }
        if (unknown.isNotEmpty()) return Result.Rejected("Cited a page that was not retrieved")
        val abstained = reply.contains("not covered", true) || reply.contains("doesn't cover", true) || reply.contains("does not cover", true)
        if (ids.isEmpty() && !abstained) return Result.Rejected("No manual citation")
        for (m in quoted.findAll(reply)) {
            val q = Text.normalise(m.groupValues[1]).lowercase()
            val ok = ids.ifEmpty { byId.keys.toList() }.any { Text.normalise(byId.getValue(it).text).lowercase().contains(q) }
            if (!ok) return Result.Rejected("Quoted text not found on the cited page")
        }
        return Result.Valid(ids.distinct())
    }
}

/** Serialisation for the encrypted per-document index. */
object IndexCodec {
    const val VERSION = 1

    fun encode(scope: Scope, chunks: List<Chunk>, pages: List<PageText>): ByteArray = JSONObject()
        .put("v", VERSION).put("owner", scope.ownerId).put("car", scope.carId).put("doc", scope.docId)
        .put("chunks", JSONArray(chunks.map { it.toJson() }))
        .put("pages", JSONArray(pages.map { JSONObject().put("i", it.index).put("label", it.label).put("ok", it.readable) }))
        .toString().toByteArray()

    /** Refuses an index that names a different owner, car or document than the one requested. */
    fun decode(bytes: ByteArray, expected: Scope): List<Chunk> {
        val o = JSONObject(String(bytes))
        require(o.getInt("v") == VERSION) { "index version" }
        require(o.getString("owner") == expected.ownerId && o.getString("car") == expected.carId && o.getString("doc") == expected.docId) { "scope" }
        val chunks = (0 until o.getJSONArray("chunks").length()).map { Chunk.from(o.getJSONArray("chunks").getJSONObject(it)) }
        require(chunks.all { it.ownerId == expected.ownerId && it.carId == expected.carId && it.docId == expected.docId }) { "chunk scope" }
        return chunks
    }

    fun unreadablePages(bytes: ByteArray): List<String> {
        val pages = JSONObject(String(bytes)).optJSONArray("pages") ?: return emptyList()
        return (0 until pages.length()).map { pages.getJSONObject(it) }.filter { !it.optBoolean("ok", true) }
            .map { it.optString("label").ifBlank { (it.getInt("i") + 1).toString() } }
    }
}

fun sha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
