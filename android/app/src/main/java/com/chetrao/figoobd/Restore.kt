package com.chetrao.figoobd

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.chetrao.figoobd.ui.shell.DetailShell
import kotlinx.coroutines.*
import org.json.JSONArray
import org.json.JSONObject

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import java.io.File

internal fun safeId(s: String): String {
    require(s.matches(Regex("[A-Za-z0-9_-]{1,64}")))
    return s
}

internal fun validatedBackup(data: JSONObject): JSONObject {
    require(data.getString("format") == "carpulse-export")
    val vehicles = data.getJSONArray("cars")
    require(vehicles.length() in 1..500 && vehicles.rows().size == vehicles.length())
    val ids = vehicles.rows().map { safeId(it.getString("id")) }.toSet()
    require(ids.size == vehicles.length())
    vehicles.rows().forEach {
        val car = Car.from(it)
        require(car.odoBase in 0.0..100000000.0 && car.price in 0.0..100000.0 &&
            car.cal in 0.001..100.0 && car.engineL in 0.01..100.0)
        require(car.adapter.isEmpty() || car.adapter.matches(Regex("([0-9A-Fa-f]{2}:){5}[0-9A-Fa-f]{2}")))
    }
    val trips = data.getJSONArray("trips")
    require(trips.length() == trips.rows().size)
    trips.rows().forEach {
        require(safeId(it.getString("id")).matches(Regex("t[0-9]{1,18}")))
        require(it.optString("carId") in ids && it.getLong("start") > 0 && it.getLong("end") >= it.getLong("start"))
        require(it.optDouble("dist", 0.0) in 0.0..1000000.0 && it.optDouble("fuel", 0.0) in 0.0..100000.0)
    }
    for (section in listOf("records", "fills")) {
        val entries = data.optJSONObject(section) ?: continue
        for (id in entries.keys()) {
            val rows = entries.getJSONArray(id)
            require(rows.length() == rows.rows().size)
            for (row in rows.rows()) {
                safeId(row.getString("id"))
                if (section == "records") {
                    require(row.optString("kind") in listOf("issue", "service", "document", "plan"))
                    require(row.optString("ext") in listOf("", "pdf", "jpg", "png"))
                }
            }
        }
    }
    return data
}

/** Add missing IDs only. Each write is atomic and repeating a partially completed restore is safe. */
internal fun restoreData(c: Context, data: JSONObject): String {
    check(LoggerService.instance == null)
    val cars = data.getJSONArray("cars").rows().map { Car.from(it) }
    val existing = CarStore.cars(c)
    val fresh = cars.filter { car -> existing.none { it.id == car.id } }
    val prefs = Store.p0(c)
    var trips = 0
    if (File(c.filesDir, "cars.json").exists()) check(JSONArray(File(c.filesDir, "cars.json").readText()).length() == existing.size)
    if (fresh.isNotEmpty()) atomicWrite(File(c.filesDir, "cars.json"), JSONArray((existing + fresh).map { it.toJson() }).toString().toByteArray())
    for (car in cars) {
        val id = car.id
        fun add(section: String, filename: String) {
            val incoming = data.optJSONObject(section)?.optJSONArray(id)?.rows() ?: return
            val dest = File(c.filesDir, filename)
            val current = if (dest.exists()) JSONArray(dest.readText()).rows() else emptyList()
            val combined = (current + incoming).distinctBy { it.getString("id") }
            if (combined.size > current.size) atomicWrite(dest, JSONArray(combined).toString().toByteArray())
        }
        add("fills", "fills_$id.json")
        add("records", "records_$id.json")
        for (name in Store.HEALTH_FILES) {
            val result = data.optJSONObject("healthByCar")?.optJSONObject(id)?.optJSONObject(name)
                ?: if (cars.size == 1) data.optJSONObject("latest")?.optJSONObject(name.removeSuffix(".json")) else null
            val dest = Store.healthFile(c, id, name)
            if (result != null && !dest.exists()) atomicWrite(dest, result.toString().toByteArray())
        }
        val joins = data.optJSONObject("links")?.optJSONObject(id)
        if (joins != null && !prefs.contains("links_$id")) prefs.edit().putString("links_$id", joins.toString()).apply()
    }
    data.getJSONArray("trips").rows().forEach { trip ->
        val dest = File(Store.dir(c), safeId(trip.getString("id")) + ".json")
        if (!dest.exists()) {
            atomicWrite(dest, trip.toString().toByteArray())
            trips++
        }
    }
    if (existing.isEmpty()) {
        prefs.edit().putInt("gap", data.optInt("gap", 10).coerceIn(2, 30)).apply()
        CarStore.setActive(c, cars.firstOrNull { it.id == data.optString("active") }?.id ?: cars.first().id)
    }
    return "Restored ${fresh.size} new vehicles and $trips new trips. Existing IDs were kept."
}

@Composable
internal fun Restore(back: () -> Unit) {
    val c = LocalContext.current
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<JSONObject?>(null) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    val select = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            pending = null
            busy = true
            scope.launch {
                pending = withContext(Dispatchers.IO) { runCatching {
                    validatedBackup(JSONObject(String(c.readLimited(uri, 8000000))))
                }.getOrNull() }
                message = if (pending == null) "Check the file format, vehicle IDs and 8 MB limit." else ""
                busy = false
            }
        }
    }
    Page("Restore backup", "CarPulse JSON · up to 8 MB", { if (!busy) back() }) {
        Text("Use only your own exports. Adds missing vehicles, fuel, trips, service records and health files. Existing IDs win. Attachments, chats and keys are excluded.")
        Button({ select.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }, enabled = !busy) { Text("Choose backup") }
        pending?.let { data ->
            Text("${data.getJSONArray("cars").length()} vehicles · ${data.getJSONArray("trips").length()} trips in file")
            Button({
                busy = true
                scope.launch {
                    message = withContext(Dispatchers.IO) {
                        runCatching { restoreData(c, data) }.getOrDefault("Restore incomplete. Stop logging and check storage before retrying.")
                    }
                    pending = null
                    busy = false
                }
            }, enabled = !busy && LoggerService.instance == null) { Text("Add missing records") }
            if (LoggerService.instance != null) Text("Stop logging first.")
        }
        if (busy) LinearProgressIndicator()
        if (message.isNotBlank()) Text(message)
    }
}
