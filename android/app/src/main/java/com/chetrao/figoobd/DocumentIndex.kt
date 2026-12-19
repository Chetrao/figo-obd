package com.chetrao.figoobd

import org.json.JSONArray
import org.json.JSONObject

internal data class Source(val label: String, val pages: List<String>) {
    fun json() = JSONObject().put("label", label).put("pages", JSONArray(pages))
    companion object {
        fun from(row: JSONObject): Source {
            val pages = row.getJSONArray("pages")
            return Source(row.getString("label"), List(pages.length()) { pages.getString(it) })
        }
    }
}

internal data class Passage(val source: String, val text: String, val rank: Double)
internal data class Exchange(val question: String, val matches: List<Passage>, val reply: String = "") {
    fun payload(): String {
        val guides = JSONArray()
        matches.forEachIndexed { i, p -> guides.put(JSONObject().put("id", "D${i+1}").put("source", p.source).put("text", p.text)) }
        return JSONObject().put("question", question).put("guides", guides).toString()
    }
    fun checked(answer: String): String {
        val refs = Regex("""\[([^\]]+)]""").findAll(answer).map { it.groupValues[1] }.toList()
        return if (refs.isNotEmpty() && refs.all { id -> matches.indices.any { id == "D${it+1}" } })
            answer else "The reply did not cite the supplied sources correctly. Check the extracts below."
    }
}

internal object DocumentIndex {
    val sample = listOf(
        Source("Sample guide", listOf("Engine air filter (air cleaner element). Check the service record for the date and mileage of replacement. Inspection alone does not record a replacement.")),
        Source("Sample bill", listOf("2 Nov 2026 • 62,000 km • Engine air filter replaced. Gear oil inspected only. No gear oil change recorded."))
    )
    private val stop = "a an the this that of for from do does did my me i is are was were it in at by about to what which have has when last how can should tell and or with been service manual invoice bill car figo ford engine checked check changed change replaced replace replacement record records show on much cost km".split(" ").toSet()
    private val word = Regex("""[\p{L}\p{N}]+""")
    private fun tokens(value: String) = word.findAll(value.lowercase().replace("air cleaner element", "air filter")
        .replace("tires", "tyres").replace("brakes", "brake").replace("tyres", "tyre"))
        .map { it.value }.filter { it !in stop }.toSet()

    // Local lexical retrieval. Keep page boundaries and reserve a slot for each source.
    fun search(sources: List<Source>, question: String): List<Passage> {
        val query = tokens(question)
        if (query.isEmpty()) return emptyList()
        val ranked = sources.flatMap { doc ->
            doc.pages.flatMapIndexed { index, page ->
                page.windowed(700, 600, partialWindows = true).mapNotNull { chunk ->
                    val terms = tokens(chunk)
                    val hits = terms.intersect(query).size
                    if (hits == 0 || hits * 2 <= query.size || ("cabin" in query && "cabin" !in terms)) null else Passage(
                        "${doc.label} · p. ${index + 1}", chunk, hits.toDouble() + 1.0 / (terms.size + 1))
                }
            }.sortedByDescending { it.rank }.take(3)
        }.sortedByDescending { it.rank }
        val first = ranked.distinctBy { it.source.substringBefore(" · p.") }
        return (first + ranked).distinct().take(5)
    }
}
