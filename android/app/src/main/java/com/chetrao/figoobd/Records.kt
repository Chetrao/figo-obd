package com.chetrao.figoobd

import android.content.Context
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import org.json.JSONObject
import org.json.JSONArray

internal fun recordsFile(c: Context, id: String) = File(c.filesDir, "records_$id.json")
internal fun records(c: Context, id: String): List<JSONObject> {
    val f = recordsFile(c, id)
    return if (f.exists()) JSONArray(f.readText()).rows() else emptyList()
}
internal fun saveRecords(c: Context, id: String, rows: List<JSONObject>) =
    atomicWrite(recordsFile(c, id), JSONArray(rows).toString().toByteArray())

internal fun dateOf(text: String) = runCatching { LocalDate.parse(text) }.getOrNull()
internal fun dayStart(date: LocalDate) = date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

internal fun due(row: JSONObject, km: Double, today: LocalDate = LocalDate.now()): String? {
    val remaining = row.optDouble("nextKm") - km
    if (remaining <= 0) return "Due by distance"
    val date = dateOf(row.optString("due")) ?: return null
    val days = ChronoUnit.DAYS.between(today, date)
    return when {
        days < 0 -> "Overdue by ${-days} days"
        days == 0L -> "Due today"
        days <= 1 -> "Due tomorrow"
        days <= 7 -> "Due this week · $date"
        days <= 30 -> "Due within 30 days · $date"
        else -> null
    }
}

internal data class VehicleReview(val car: Car, val km: Double, val trips: List<TripSum>,
    val entries: List<JSONObject>, val data: JSONObject, val reminders: List<String>, val issues: List<String>) {
    val rank get() = when {
        issues.isNotEmpty() -> 0
        reminders.isNotEmpty() -> 1
        trips.isEmpty() -> 2
        else -> 3
    }
    val brief get() = buildString {
        appendLine("${car.label} · ${km.toLong()} km · ${data.optInt("trips")} completed trips")
        appendLine("Coolant peak ${data.opt("peakC") ?: "—"} °C · ${data.optInt("watchTrips")} trips with a rise at idle")
        appendLine("Engine light seen on ${data.optInt("lampOnTrips")} of ${data.optInt("lampChecked")} checked trips")
        appendLine("Codes by trip count · ${data.optJSONObject("codeTripCounts")}")
        (issues + reminders).forEach { appendLine(it) }
        append("Please verify these observations and advise on follow-up.")
    }
}

internal suspend fun review(c: Context, car: Car): VehicleReview {
    val km = CarStore.currentOdo(c, car)
    val trips = CarStore.trips(c).filter { it.carId == car.id && it.complete }
    val rows = records(c, car.id)
    val data = checkNotNull(AppBridge.readReview(c, car.id, 0).payload)
    val reminders = rows.filter { !it.optBoolean("closed") }.mapNotNull { row ->
        due(row, km)?.let { row.optString("title") + " · " + it }
    }
    val issues = buildList {
        rows.filter { it.optString("kind") == "issue" && !it.optBoolean("closed") }
            .forEach { add("Open · " + it.optString("title")) }
        if (trips.take(5).count { it.heat || (it.maxCoolant ?: 0.0) > 102 } >= 2)
            add("Repeated high coolant readings in recent history. Verify operating range.")
        val latest = Store.read(Store.healthFile(c, car.id, "last-health.json"))
        if (latest?.optJSONObject("status")?.optBoolean("mil") == true) add("Engine light at latest check")
        if ((latest?.optJSONArray("stored")?.length() ?: 0) > 0) add("Stored codes at latest check")
    }
    return VehicleReview(car, km, trips, rows, data, reminders, issues)
}

internal fun measures(trip: JSONObject): List<Pair<String, String>> {
    val m = trip.optJSONObject("metrics")
    fun reading(name: String, key: String = "mean") = m?.optJSONObject(name)?.opt(key)?.toString() ?: "—"
    val snap = trip.optJSONArray("snapshots")?.rows()?.lastOrNull()
    return listOf("Peak °C" to (trip.opt("maxCoolant")?.takeUnless { it == JSONObject.NULL }?.toString() ?: "—"),
        "Rise at idle" to (trip.opt("idleHeat")?.toString() ?: "—"),
        "Idle trim %" to reading("idleTrim"), "Cruise trim %" to reading("cruiseTrim"),
        "Charging V" to reading("voltRun"), "Idle variation rpm" to reading("idleRpm", "sd"),
        "O₂ switches" to (trip.optJSONArray("o2tests")?.rows()?.lastOrNull()?.opt("crossings")?.toString() ?: "—"),
        "Stored codes" to (snap?.optJSONArray("stored")?.toString() ?: "—"))
}
