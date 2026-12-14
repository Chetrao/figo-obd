package com.chetrao.figoobd

import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** The owner's laptop receives a summary through adb reverse. Never send an OpenAI credential from Android. */
internal object AnalysisClient {
    fun explain(summary: String, pin: String): String {
        require(pin.matches(Regex("[0-9]{8}")))
        val conn = URL("http://127.0.0.1:8765/analyse").openConnection(java.net.Proxy.NO_PROXY) as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.instanceFollowRedirects = false
            conn.useCaches = false
            conn.connectTimeout = 4000
            conn.readTimeout = 42000
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json")
            conn.setRequestProperty("Authorization", "Bearer $pin")
            conn.outputStream.use { it.write(summary.toByteArray(Charsets.UTF_8)) }
            return when (conn.responseCode) {
                200 -> JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
                    .getString("report").takeIf { it.isNotBlank() } ?: throw IOException()
                401 -> "Check the eight-digit code on your computer."
                429 -> "Request limit reached. Check the relay and your API credits before retrying."
                503 -> "The relay could not use its OpenAI key. Check the key on your computer."
                else -> "Analysis unavailable. Check the relay before trying again."
            }
        } finally { conn.disconnect() }
    }
}
