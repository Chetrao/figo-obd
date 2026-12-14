package com.chetrao.figoobd

import org.json.JSONArray
import org.json.JSONObject

internal fun JSONArray.rows() = (0 until length()).mapNotNull { optJSONObject(it) }

internal data class Guide(val id: String, val title: String, val text: String) {
    override fun toString() = "[$id] $title · $text"
}

/** Small local retrieval corpus. These are CarPulse triage notes, not manufacturer specifications. */
internal object Evidence {
    private val cooling = Guide("CP-01", "Cooling trend",
        "Compare similar drives and idle conditions. A peak alone cannot identify a fault. Ask a workshop to check cooling operation. Follow the vehicle manual for temperature warnings.")
    private val codes = Guide("CP-02", "Fault history",
        "Distinguish stored, pending and permanent codes. Ask the workshop to verify the cause before replacing parts.")
    private val fuel = Guide("CP-03", "Fuel use",
        "Compare similar routes and check estimates against full-tank receipts. Short trips and idling can lower km/L.")
    private val battery = Guide("CP-04", "Charging",
        "Running voltage varies with electrical load. Ask for battery and charging tests if warnings recur.")
    private val general = Guide("CP-05", "Coverage",
        "Missing readings do not rule out a fault. Compare multiple trips and ask a mechanic about warning lights or symptoms.")

    fun retrieve(data: JSONObject, question: String): List<Guide> {
        val q = question.lowercase()
        val codesSeen = data.optJSONObject("codeTripCounts")?.length() ?: 0
        return listOfNotNull(
            cooling.takeIf { data.optInt("watchTrips") > 0 || data.optDouble("peakC") > 102 || Regex("cool|hot|heat|fan").containsMatchIn(q) },
            codes.takeIf { codesSeen > 0 || data.optInt("lampOnTrips") > 0 || "code" in q },
            battery.takeIf { "volt" in q || "battery" in q },
            fuel.takeIf { "fuel" in q || "mileage" in q },
            general
        ).take(3)
    }

    fun input(data: JSONObject, question: String, previous: JSONObject?): String =
        JSONObject().put("tripSummary", data).put("question", question)
            .put("guides", JSONArray(retrieve(data, question).map { it.toString() }))
            .put("previousExchange", previous).toString(2)
}
