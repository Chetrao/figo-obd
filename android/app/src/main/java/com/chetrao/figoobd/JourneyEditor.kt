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

import kotlin.math.roundToInt

internal fun links(c: Context, car: String) = JSONObject(Store.p0(c).getString("links_$car", "{}")!!)

/** Group only adjacent, completed records. Original samples, timings and odometer inputs stay intact. */
internal fun grouped(parts: List<TripSum>, links: JSONObject): List<List<TripSum>> {
    val groups = mutableListOf<MutableList<TripSum>>()
    for (part in parts) {
        val later = groups.lastOrNull()?.lastOrNull()
        if (later != null && part.carId == later.carId && part.complete && later.complete &&
            part.end <= later.start && links.optString(later.id) == part.id) {
            groups.last().add(part)
        } else groups.add(mutableListOf(part))
    }
    return groups
}

internal fun aggregate(parts: List<TripSum>): TripSum {
    val newest = parts.first()
    if (parts.size == 1) return newest
    val oldest = parts.last()
    val scores = parts.filter { it.score >= 0 }
    val stops = parts.sumOf { it.stopped } + parts.zipWithNext().sumOf { (later, prior) -> (later.start - prior.end) / 1000.0 }
    return newest.copy(start = oldest.start, stopped = stops, km = parts.sumOf { it.km },
        extraIdle = parts.sumOf { it.extraIdle }, extraLitres = parts.sumOf { it.extraLitres },
        extraCost = parts.sumOf { it.extraCost }, waits = parts.sumOf { it.waits },
        cost = parts.sumOf { it.cost }, fuelL = parts.sumOf { it.fuelL },
        idleS = parts.sumOf { it.idleS }, idleL = parts.sumOf { it.idleL },
        drivingS = parts.sumOf { it.drivingS }, maxSpd = parts.maxOf { it.maxSpd },
        hardAcc = parts.sumOf { it.hardAcc }, hardBrk = parts.sumOf { it.hardBrk },
        overRevS = parts.sumOf { it.overRevS }, speedingS = parts.sumOf { it.speedingS },
        lugS = parts.sumOf { it.lugS }, heat = parts.any { it.heat },
        maxCoolant = parts.mapNotNull { it.maxCoolant }.maxOrNull(),
        score = if (scores.isEmpty()) -1 else scores.map { it.score }.average().roundToInt(),
        tips = parts.flatMap { it.tips }.distinct().take(3),
        speeds = parts.asReversed().flatMap { p -> p.speeds.map { (s, v) -> s + (p.start - oldest.start) / 1000f to v } })
}

internal fun joinedReport(parts: List<JSONObject>): JSONObject {
    if (parts.size == 1) return parts.first()
    val result = JSONObject().put("carId", parts.first().getString("carId")).put("start", parts.last().getLong("start"))
        .put("idleHeat", parts.any { it.optBoolean("idleHeat") })
    for (key in listOf("dist", "fuel", "maxCoolant")) {
        val values = parts.map { it.optDouble(key) }.filter { it.isFinite() }
        if (values.isNotEmpty()) result.put(key, if (key == "maxCoolant") values.max() else values.sum())
    }
    val metrics = JSONObject()
    for (key in listOf("voltRun", "idleTrim", "cruiseTrim", "idleRpm")) {
        val stats = parts.mapNotNull { it.optJSONObject("metrics")?.optJSONObject(key) }
            .filter { it.optInt("n") > 0 && it.optDouble("mean").isFinite() }
        val count = stats.sumOf { it.optInt("n") }
        if (count > 0) metrics.put(key, JSONObject().put("n", count)
            .put("mean", stats.sumOf { it.optInt("n") * it.optDouble("mean") } / count))
    }
    result.put("metrics", metrics)
    return result.put("snapshots", JSONArray(parts.flatMap { it.optJSONArray("snapshots")?.rows().orEmpty() }))
}

@Composable
internal fun JourneyEditor(car: Car, selected: String?, back: () -> Unit) {
    val c = LocalContext.current
    val prefs = Store.p0(c)
    var gap by remember { mutableIntStateOf(prefs.getInt("gap", 10)) }
    var data by remember { mutableStateOf(links(c, car.id)) }
    val parts = remember(car.id) { CarStore.trips(c).filter { it.carId == car.id } }
    val pairs = parts.zipWithNext().filter { (later, prior) ->
        later.complete && prior.complete && later.start >= prior.end
    }.sortedByDescending { it.first.id == selected || it.second.id == selected }
    fun change(action: (JSONObject) -> Unit) {
        if (LoggerService.instance != null) { toast(c, "Stop logging to edit journeys."); return }
        data = JSONObject(data.toString()).also(action)
        prefs.edit().putString("links_${car.id}", data.toString()).apply()
    }
    Page("Trip settings", car.label, back) {
        Panel("Resume within $gap min") {
            Text("All vehicles · engine off or lost connection. Stops do not add to driving or idling.")
            Slider(gap.toFloat(), { gap = it.roundToInt() }, valueRange = 2f..30f, steps = 27,
                onValueChangeFinished = { prefs.edit().putInt("gap", gap).apply() })
        }
        Text("Each join is reversible at the original boundary. The journey score averages available scores. The raw files stay separate.")
        val candidates = pairs.filter { (a, b) -> a.start - b.end < gap * 60000L && data.optString(a.id) != b.id }
        if (candidates.isNotEmpty()) Button({
            change { map -> candidates.forEach { (a, b) -> map.put(a.id, b.id) } }
        }) { Text("Combine ${candidates.size} gaps under $gap min") }
        if (pairs.isEmpty()) Text("No adjacent completed trips to combine.")
        pairs.forEach { (a, b) ->
            val joined = data.optString(a.id) == b.id
            Panel(AppBridge.whenText(a.start)) {
                Text("Previous · ${AppBridge.whenText(b.start)}   ·   ${(a.start - b.end) / 60000} min gap")
                OutlinedButton({ change { if (joined) it.remove(a.id) else it.put(a.id, b.id) } }) {
                    Text(if (joined) "Split here" else "Merge with previous")
                }
            }
        }
    }
}
