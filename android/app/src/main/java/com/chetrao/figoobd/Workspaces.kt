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

import android.content.Intent
import java.io.File
import java.time.LocalDate
import java.util.UUID

enum class View { Maintenance, Ask, Library, Nearby, Seller, Payment, AI, Dashboard, Workshop, Service, Documents, Fleet, Demo, Backup, Trips, Manuals }

@Composable
internal fun Fleet(cars: List<Car>, open: (Car) -> Unit, back: () -> Unit) {
    val ctx = LocalContext.current.applicationContext
    var list by remember { mutableStateOf<List<VehicleReview>?>(null) }
    var search by remember { mutableStateOf("") }
    var priority by remember { mutableStateOf(false) }
    var failed by remember { mutableIntStateOf(0) }
    LaunchedEffect(cars) {
        val rows = withContext(Dispatchers.IO) {
            cars.mapNotNull { runCatching { review(ctx, it) }.getOrNull() }.sortedBy { it.rank }
        }
        failed = cars.size - rows.size
        list = rows
    }
    Page("Fleet", "Local garage · ${cars.size} vehicles", back) {
        val all = list
        if (all == null) { LinearProgressIndicator(); return@Page }
        Text("Priorities from saved trips and service records on this phone. Add vehicles in Garage or import their backups.")
        if (failed > 0) Text("$failed vehicles could not be read.", color = MaterialTheme.colorScheme.error)
        Panel("Maintenance queue") {
            Text("${all.count { it.rank == 0 }} flagged   ·   ${all.count { it.reminders.isNotEmpty() }} with reminders")
            Text("${all.count { it.trips.isEmpty() }} without completed trips")
            OutlinedTextField(search, { search = it }, label = { Text("Find a vehicle") }, singleLine = true)
            FilterChip(priority, { priority = !priority }, label = { Text("Only flags and reminders") })
        }
        val results = all.filter { (!priority || it.rank < 2) && it.car.label.contains(search, true) }
        if (results.isEmpty()) Text("No matches.")
        results.forEach { r ->
            Panel(r.car.label + " · " + r.car.category) {
                Text("${r.km.toLong()} km · ${r.trips.firstOrNull()?.let { AppBridge.whenText(it.start) } ?: "No trips"}")
                (r.issues + r.reminders).ifEmpty { listOf("No recorded alerts") }.forEach { Text(it) }
                FilledTonalButton({ open(r.car) }) { Text("Open workshop file") }
            }
        }
    }
}

@Composable
internal fun Workshop(car: Car, service: () -> Unit, back: () -> Unit) {
    val ctx = LocalContext.current
    var version by remember { mutableIntStateOf(0) }
    var issue by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    val review by produceState<VehicleReview?>(null, car, version) {
        value = withContext(Dispatchers.IO) { runCatching { review(ctx, car) }.getOrNull() }
        error = value == null
    }
    Page("Workshop", car.label, back) {
        if (error) { Text("Could not load the vehicle file."); return@Page }
        val r = review
        if (r == null) { LinearProgressIndicator(); return@Page }
        fun change(rows: List<JSONObject>) {
            runCatching { saveRecords(ctx, car.id, rows) }.onSuccess { version++; issue = "" }
                .onFailure { toast(ctx, "Could not save the change") }
        }
        Panel("Workshop handover") {
            Text(r.brief)
            OutlinedButton({
                ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_TEXT, r.brief), "Share this report"))
            }) { Text("Share this report") }
        }
        Panel("Track a finding") {
            r.issues.filterNot { it.startsWith("Open") }.forEach { flag ->
                TextButton({ issue = flag }) { Text(flag) }
            }
            OutlinedTextField(issue, { issue = it.take(180) }, label = { Text("Symptom or finding") })
            Button({
                change(r.entries + JSONObject().put("id", UUID.randomUUID().toString()).put("kind", "issue")
                    .put("date", LocalDate.now().toString()).put("title", issue.trim()))
            }, enabled = issue.isNotBlank()) { Text("Mark sent to workshop") }
            Text("This updates the local file only. Use Share to send it.", style = MaterialTheme.typography.bodySmall)
        }
        r.entries.filter { it.optString("kind") == "issue" }.asReversed().forEach { row ->
            Panel(row.optString("title")) {
                val closed = row.optBoolean("closed")
                Text(row.optString("date") + if (closed) " · Closed" else " · Sent to workshop")
                TextButton({ change(r.entries.map { if (it === row) JSONObject(it.toString()).put("closed", !closed) else it }) }) {
                    Text(if (closed) "Reopen" else "Close after verification")
                }
            }
        }
        Button(service) { Text("Service history & bills") }
        val last = r.entries.filter { it.optString("kind") == "service" }.maxByOrNull { it.optString("date") }
        last?.let { row ->
            val date = dateOf(row.optString("date")) ?: return@let
            val before = r.trips.firstOrNull { it.end < dayStart(date) }
            val after = r.trips.lastOrNull { it.start >= row.optLong("cutoff", dayStart(date.plusDays(1))) }
            Panel("Re-check · $date") {
                Text(row.optString("title"))
                if (before == null) Text("No earlier drive before the service day.")
                if (after == null) Text("Record a comparable drive after service for a re-check.")
                if (before != null && after != null) {
                    val pair by produceState<List<List<Pair<String, String>>>>(emptyList(), before.id, after.id) {
                        value = withContext(Dispatchers.IO) {
                            listOf(before, after).mapNotNull { Store.read(File(Store.dir(ctx), it.id + ".json"))?.let(::measures) }
                        }
                    }
                    if (pair.size == 2) {
                        Text("Before → after · ${AppBridge.whenText(before.start)} → ${AppBridge.whenText(after.start)}")
                        pair[0].zip(pair[1]).forEach { (a, b) -> Text("${a.first}    ${a.second} → ${b.second}") }
                    }
                }
                Text("A dash means unavailable. Readings cannot prove a repair or verify A/C gas, bodywork or lights.")
            }
        }
    }
}

internal fun demoSummary(after: Boolean): JSONObject {
    val report = TripReport("demo", 0, 10000000)
    val peaks = if (after) listOf(96, 97) else listOf(105, 104, 98)
    peaks.forEachIndexed { index, temp ->
        report.add(JSONObject().put("carId", "demo").put("start", 9000000 - index * 60000)
            .put("dist", 12).put("maxCoolant", temp).put("idleHeat", temp > 102))
    }
    return report.result().put("synthetic", true)
}

@Composable
internal fun Capstone(back: () -> Unit) {
    var stage by remember { mutableIntStateOf(0) }
    var ask by remember { mutableStateOf(false) }
    var fleet by remember { mutableStateOf("50") }
    var days by remember { mutableStateOf("5") }
    var value by remember { mutableStateOf("1800") }
    var fee by remember { mutableStateOf("99") }
    val before = remember { demoSummary(false) }
    val after = remember { demoSummary(true) }
    Page("Capstone demo", "Synthetic data · guided case", back) {
        Text("A rental operator needs to decide which vehicle to inspect before the next booking. The walkthrough uses sample data. An optional live question uses OpenAI credits.")
        Panel("1   Fleet · morning review") {
            Text("Van 07    ·    Repeated temperature rises")
            Text("Bus 12    ·    Service due in 7 days")
            Text("Car 03    ·    No recorded alerts")
            Text("Example vehicle types only. Verify hardware compatibility separately.", style = MaterialTheme.typography.bodySmall)
            if (stage == 0) Button({ stage++ }) { Text("Investigate Van 07") }
        }
        if (stage >= 1) Panel("2   Owner · review the evidence") {
            Text("${before.optInt("watchTrips")} of ${before.optInt("trips")} trips showed rising coolant at idle. Peak ${before.optInt("peakC")} °C.")
            Text("Retrieved from the local CarPulse guide")
            Evidence.retrieve(before, "").forEach { Text(it.toString()) }
            if (stage == 1) Button({ stage++ }) { Text("Create workshop case") }
        }
        if (stage >= 1) {
            OutlinedButton({ ask = !ask }) { Text(if (ask) "Close live AI" else "Optional live AI · paid") }
            if (ask) Questions(Car(id = "demo", name = "Van 07"), 0, before, demo = true)
        }
        if (stage >= 2) Panel("3   Workshop · inspect and re-check") {
            Text("The technician records a cooling inspection. Two follow-up drives check whether the pattern returns.")
            if (stage == 2) Button({ stage++ }) { Text("Compare follow-up drives") }
            else Text("Peak ${before.optInt("peakC")} → ${after.optInt("peakC")} °C. No repeated rise in ${after.optInt("trips")} new trips. Continue monitoring.")
        }
        Panel("4   Test the business case") {
            Text("Pricing hypotheses · Owner ₹99/month, workshop ₹999/site/month, fleet per vehicle. No purchases.")
            fun number(s: String) = s.filter { it.isDigit() }.take(5)
            NumField("Vehicles", fleet, { fleet = number(it) })
            NumField("Monthly fee per vehicle (₹)", fee, { fee = number(it) })
            NumField("Fleet downtime days avoided / month", days, { days = number(it) })
            NumField("Value per day (₹)", value, { value = number(it) })
            val cost = (fleet.toLongOrNull() ?: 0) * (fee.toLongOrNull() ?: 0)
            val net = (days.toLongOrNull() ?: 0) * (value.toLongOrNull() ?: 0) - cost
            Text("Monthly fee ₹$cost   ·   Net benefit ₹$net", style = MaterialTheme.typography.titleMedium)
            Text("Illustration before hardware and setup. Compare downtime against similar vehicles and track false alarms in a pilot.")
        }
        OutlinedButton({ stage = 0; ask = false }) { Text("Restart case") }
    }
}
