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
import android.net.Uri
import java.time.LocalDate
import java.util.UUID

internal fun paymentAmount(message: String): Double? {
    val input = message.take(1500)
    if (Regex("(?i)\\b(otp|refund|failed|declined|credited|reversed)\\b").containsMatchIn(input)) return null
    val amounts = Regex("""(?i)(?:₹|INR|Rs\.?)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)""")
        .findAll(input.substringBefore(RegexBalance.find(input)?.value ?: "\u0000"))
        .mapNotNull { it.groupValues[1].replace(",", "").toDoubleOrNull() }.distinct().toList()
    return amounts.singleOrNull()?.takeIf { it in 0.01..1000000.0 }
}
private val RegexBalance = Regex("(?i)\\b(?:avl|available|bal|balance)\\b")

@Composable
internal fun Payment(cars: List<Car>, initial: Car, amount: Double?, back: () -> Unit) {
    val c = LocalContext.current
    var car by remember { mutableStateOf(initial) }
    var paid by remember { mutableStateOf(amount?.toString().orEmpty()) }
    var price by remember(car) { mutableStateOf(car.price.toString()) }
    var odo by remember(car) { mutableStateOf(CarStore.currentOdo(c, car).toLong().toString()) }
    var measured by remember { mutableStateOf("") }
    var full by remember { mutableStateOf(false) }
    var missed by remember { mutableStateOf(false) }
    var date by remember { mutableStateOf(LocalDate.now().toString()) }
    var confirm by remember(car, paid, price, odo, date, measured, full, missed) { mutableStateOf(false) }
    val cost = paid.toDoubleOrNull() ?: 0.0
    val rate = price.toDoubleOrNull() ?: 0.0
    val estimated = measured.isBlank()
    val volume = if (estimated && rate > 0) cost / rate else measured.toDoubleOrNull() ?: 0.0
    val day = dateOf(date)
    val distance = odo.toLongOrNull()
    Page("Was this a refuel?", "Confirm before saving", back) {
        Text("Share a payment text to CarPulse from Messages or a payment app. Only the amount is suggested. Your inbox stays private.")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            cars.forEach { option -> FilterChip(car == option, { car = option }, { Text(option.label) }) }
        }
        NumField("Amount paid ₹", paid, { paid = it })
        NumField("Pump price ₹/L · from vehicle settings", price, { price = it })
        NumField("Odometer km · verify against vehicle", odo, { odo = it })
        OutlinedTextField(date, { date = it.take(10) }, label = { Text("Refuel date YYYY-MM-DD") })
        if (day != LocalDate.now()) Text("Enter mileage from the earlier receipt. The suggested odometer is current.")
        NumField("Receipt litres if known", measured, { measured = it })
        if (volume > 0 && volume.isFinite()) Panel("%.2f L".format(volume) + if (estimated) " · estimated" else " · measured") {
            Text(if (estimated) "Assumes the entire payment was for fuel. This estimate breaks the measured tank interval and is excluded from calibration."
                else "Use the actual litres from the pump to calibrate mileage.")
        }
        if (car.fuel == "CNG") Text("CNG in kg cannot be estimated as litres.")
        FilterChip(full, { full = !full }, { Text("Filled to full") })
        FilterChip(missed, { missed = !missed }, { Text("Missed a previous fill") })
        if (missed) Text("This interval is excluded. A confirmed full tank starts a new baseline.")
        val valid = cost in 0.01..1000000.0 && volume in 0.01..10000.0 && car.fuel != "CNG" &&
            distance != null && distance >= 0 && day != null && day <= LocalDate.now()
        val duplicate = remember(car, cost, distance) {
            CarStore.fills(c, car.id).any { it.odo == distance?.toDouble() && it.total == cost }
        }
        if (duplicate) Text("A matching amount and odometer already exist. Check your log first.")
        Button(enabled = valid && !duplicate, onClick = {
            if (!confirm) { confirm = true; return@Button }
            val time = if (day == LocalDate.now()) System.currentTimeMillis() else dayStart(requireNotNull(day))
            CarStore.addFill(c, car.id, Fill(UUID.randomUUID().toString(), time, requireNotNull(distance).toDouble(),
                volume, cost, full, estimated, missed))
            toast(c, "Saved for ${car.label}")
            back()
        }) { Text(if (confirm) "Confirm fill for ${car.label}" else "Review fill") }
        TextButton(back) { Text("Dismiss without saving") }
    }
}

internal fun sellerReport(car: Car, km: Double, entries: List<JSONObject>): String = buildString {
    appendLine("Vehicle maintenance history · ${LocalDate.now()}")
    appendLine("${car.make} ${car.model} · ${car.year} · ${car.fuel}")
    appendLine("App mileage estimate · ${km.toLong()} km")
    val services = entries.filter { it.optString("kind") == "service" }.sortedBy { it.optString("date") }
    appendLine("Recorded visits · ${services.size}")
    for (s in services) appendLine("${s.optString("date")} · ${s.optLong("odo")} km · ${s.optString("title")}")
    appendLine("Owner-supplied records may be incomplete. Request original receipts and an independent inspection.")
}

@Composable
internal fun Seller(car: Car, back: () -> Unit) {
    val c = LocalContext.current
    val report = remember(car) { runCatching { sellerReport(car, CarStore.currentOdo(c, car), records(c, car.id)) }.getOrNull() }
    Page("Seller report", car.label, back) {
        if (report == null) { Text("Unable to load the service history."); return@Page }
        Text("Check the work descriptions for personal information. Receipts, amounts, workshop names, trip logs, notes and documents are excluded.")
        Panel("Preview") { Text(report) }
        Button({
            c.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, report), "Share vehicle history"))
        }) { Text("Share this report") }
    }
}

internal fun lookup(c: Context, query: String, maps: Boolean) {
    val base = if (maps) "https://www.google.com/maps/search/?api=1&query=" else "https://www.google.com/search?q="
    runCatching { c.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(base + Uri.encode(query)))) }
        .onFailure { toast(c, "No map or browser available.") }
}

@Composable
internal fun Nearby(car: Car, back: () -> Unit) {
    val c = LocalContext.current
    var place by remember { mutableStateOf("") }
    Page("Nearby services", car.label, back) {
        Text("Opens a search in Google Maps. Check hours, certification and prices with the provider. CarPulse does not read your location.")
        OutlinedTextField(place, { place = it.take(100) }, label = { Text("Area or postcode · optional") })
        listOf("Petrol station", "PUC emission testing centre", "Vehicle inspection station", "Car service centre",
            "Auto electrical repair", "Tyre shop", "Towing service", "Roadside assistance").forEach { name ->
            OutlinedButton({ lookup(c, "$name near ${place.ifBlank { "me" }}", true) }, Modifier.fillMaxWidth()) { Text(name) }
        }
    }
}

@Composable
internal fun AskOwner(car: Car, back: () -> Unit, library: () -> Unit) {
    val c = LocalContext.current
    var concern by remember { mutableStateOf("") }
    val model = listOf(car.year.toString(), car.make, car.model).joinToString(" ").trim()
    val facts = remember(car) { JSONObject().put("vehicle", model).put("fuel", car.fuel).put("scope", "Owner symptom only. No OBD confirmation.") }
    PrivateScreen()
    Page("Ask about a problem", model, back) {
        Button(library) { Text("Chat with manual & service records") }
        Text("Describe the symptom. Most lighting faults are outside generic OBD coverage. Avoid driving when visibility or required lighting is affected.")
        OutlinedTextField(concern, { concern = it.take(240) }, Modifier.fillMaxWidth(), label = { Text("What happened?") }, placeholder = { Text("My high beam stopped working") })
        Text("External searches share the model and symptom. Forum posts are unverified.")
        OutlinedButton({ lookup(c, "$model $concern (site:team-bhp.com OR site:reddit.com)", false) },
            enabled = concern.isNotBlank()) { Text("Find similar owner experiences") }
        OutlinedButton({ lookup(c, "$model car repair $concern near me", true) },
            enabled = concern.isNotBlank()) { Text("Find a local repairer") }
        var chat by remember { mutableStateOf<String?>(null) }
        Button({ chat = concern }, enabled = concern.isNotBlank()) { Text("Discuss this symptom") }
        chat?.let { key(it) { Questions(car, -1, facts, initialQuestion = it) } }
    }
}
