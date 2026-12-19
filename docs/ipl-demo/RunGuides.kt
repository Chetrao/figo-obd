package com.chetrao.figoobd
import org.json.JSONObject

// Only the question and optional trip signals reach the production retriever.
fun main() {
    generateSequence(::readLine).forEach { line ->
        val r = JSONObject(line)
        fun hits(d: JSONObject) = Evidence.retrieve(d, r.getString("question")).joinToString(",") { it.id }
        println(listOf(r.getString("id"), hits(JSONObject()), hits(r.getJSONObject("signals"))).joinToString("\t"))
    }
}
