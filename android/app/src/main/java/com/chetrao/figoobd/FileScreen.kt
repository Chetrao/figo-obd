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
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import java.time.LocalDate
import java.util.UUID
import java.io.ByteArrayOutputStream

internal fun Context.readLimited(uri: Uri, max: Int): ByteArray {
    require(uri.scheme == "content")
    return requireNotNull(contentResolver.openInputStream(uri)).use { stream ->
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(16384)
        while (true) {
            val n = stream.read(buffer)
            if (n < 0) break
            require(out.size() + n <= max)
            out.write(buffer, 0, n)
        }
        out.toByteArray()
    }
}

@Composable
internal fun FileScreen(car: Car, documents: Boolean, back: () -> Unit) {
    PrivateScreen()
    val c = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var rows by remember { mutableStateOf<List<JSONObject>?>(null) }
    var failed by remember { mutableStateOf(false) }
    var km by remember { mutableDoubleStateOf(0.0) }
    var title by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(LocalDate.now().toString()) }
    var workshop by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var odo by remember { mutableStateOf("") }
    var next by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var expiry by remember { mutableStateOf("") }
    var attachment by remember { mutableStateOf<Uri?>(null) }
    var exporting by remember { mutableStateOf("") }
    var delete by remember { mutableStateOf<JSONObject?>(null) }
    val select = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { attachment = it }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri ->
        if (uri != null) scope.launch {
            val file = exporting
            val ok = withContext(Dispatchers.IO) { runCatching {
                val bytes = PrivateFiles.read(c, file)
                requireNotNull(c.contentResolver.openOutputStream(uri)).use { it.write(bytes) }
            }.isSuccess }
            toast(c, if (ok) "Saved a decrypted copy" else "Attachment unavailable")
        }
    }
    LaunchedEffect(car.id) {
        try {
            withContext(Dispatchers.IO) {
                km = CarStore.currentOdo(c, car)
                odo = km.toLong().toString()
                rows = records(c, car.id)
            }
        } catch (_: Exception) { failed = true }
    }
    fun commit(list: List<JSONObject>, prepare: () -> Unit = {}) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                withContext(Dispatchers.IO) { prepare(); saveRecords(c, car.id, list) }
                rows = list
                title = ""; workshop = ""; notes = ""; attachment = null; next = ""; expiry = ""; amount = ""
                toast(c, "File updated")
            } catch (_: Exception) { toast(c, "Could not save. Check attachment size and storage.") }
            finally { busy = false }
        }
    }
    val kind = if (documents) "document" else "service"
    val csv = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val imported = withContext(Dispatchers.IO) { runCatching {
                serviceCsv(String(c.readLimited(uri, 512000)))
            }.getOrNull() }
            if (imported.isNullOrEmpty()) toast(c, "Check CSV columns and dates.")
            else commit((rows.orEmpty() + imported).distinctBy { it.optString("id") })
        }
    }
    Page(if (documents) "Document wallet" else "Service history", car.label, back) {
        if (failed) { Text("Could not read records. No changes made."); return@Page }
        val all = rows
        if (all == null) { LinearProgressIndicator(); return@Page }
        val visible = all.filter { it.optString("kind") == kind }.sortedByDescending { it.optString("date") }
        if (documents) OutlinedButton({
            runCatching { c.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.digilocker.gov.in/"))) }
                .onFailure { toast(c, "No browser available") }
        }) { Text("Open DigiLocker") }
        if (!documents) Text("Total recorded   ₹%.2f".format(visible.sumOf { it.optDouble("cost", 0.0) }))
        var adding by remember { mutableStateOf(visible.isEmpty()) }
        OutlinedButton({ adding = !adding }) { Text(if (adding) "Hide form" else "Add $kind") }
        if (adding) Panel("New $kind") {
            val items = if (documents) listOf("RC", "Insurance", "PUC", "FASTag", "Driving licence", "Annual inspection")
                else listOf("Oil", "Oil filter", "Air filter", "Cabin filter", "Plugs", "Coolant", "Brake fluid", "Tyre rotation", "Gear oil", "Battery", "A/C", "Throttle")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                items.forEach { item ->
                    AssistChip({ title = if (documents || title.isBlank()) item else "$title, $item".take(120) }, { Text(item) })
                }
            }
            OutlinedTextField(title, { title = it.take(120) }, label = { Text(if (documents) "Document" else "Work performed") })
            if (!documents) {
                OutlinedTextField(date, { date = it.take(10) }, label = { Text("Service date YYYY-MM-DD") })
                OutlinedTextField(workshop, { workshop = it.take(100) }, label = { Text("Workshop") })
                NumField("Odometer (km)", odo, { odo = it })
                NumField("Cost (₹)", amount, { amount = it })
                NumField("Next service at km (optional)", next, { next = it })
            }
            OutlinedTextField(expiry, { expiry = it.take(10) }, label = { Text(if (documents) "Expiry YYYY-MM-DD" else "Next date YYYY-MM-DD") })
            OutlinedTextField(notes, { notes = it.take(500) }, label = { Text("Notes · included in exports") })
            Text("Home shows reminders at 30, 7 and 1 days, or when due by mileage. Keep sensitive numbers out of notes.")
            OutlinedButton({ select.launch(arrayOf("image/jpeg", "image/png", "application/pdf")) }) {
                Text(if (attachment == null) "Attach image or PDF · up to 5 MB" else "Change attachment")
            }
            if (!documents && attachment != null) {
                key(attachment) {
                    ReadBill(requireNotNull(attachment)) { draft ->
                        title = draft.items
                        workshop = draft.shop
                        date = draft.date
                        odo = draft.odo
                        amount = draft.cost
                        next = draft.next
                        expiry = draft.due
                        toast(c, "Draft only. Check all values and vehicle before saving.")
                    }
                }
            }
            if (BuildConfig.DEBUG) Text("Public test signing key. Use sample attachments only.", color = MaterialTheme.colorScheme.error)
            Button(enabled = !busy && title.isNotBlank(), onClick = {
                val serviceDate = dateOf(date)
                val cost = amount.ifBlank { "0" }.toDoubleOrNull()
                if (serviceDate == null || serviceDate > LocalDate.now() || (expiry.isNotBlank() && dateOf(expiry) == null)
                    || (!documents && (cost == null || !cost.isFinite() || cost < 0 || odo.toLongOrNull()?.let { it >= 0 } != true
                        || (next.isNotBlank() && (next.toLongOrNull() ?: 0) <= 0)))) {
                    toast(c, "Check dates, mileage and cost."); return@Button
                }
                val id = UUID.randomUUID().toString()
                val row = JSONObject().put("id", id).put("kind", kind).put("title", title.trim())
                    .put("date", date).put("due", expiry).put("notes", notes)
                if (!documents) {
                    row.put("cost", cost).put("odo", odo.toLong()).put("nextKm", next.toLongOrNull()).put("workshop", workshop)
                    if (serviceDate == LocalDate.now()) row.put("cutoff", System.currentTimeMillis())
                }
                val uri = attachment
                commit(all + row) {
                    if (uri != null) {
                        val ext = when (c.contentResolver.getType(uri)) {
                            "image/jpeg" -> "jpg"; "image/png" -> "png"; "application/pdf" -> "pdf"; else -> error("type")
                        }
                        PrivateFiles.save(c, "bill_$id", c.readLimited(uri, 5000000))
                        row.put("ext", ext)
                    }
                }
            }) { Text("Save $kind") }
        }
        if (!documents) {
            Text("Import a Fuelio service CSV with Date, Odometer, Cost and Description. Use YYYY-MM-DD dates.")
            TextButton({ csv.launch(arrayOf("text/*", "application/csv", "application/vnd.ms-excel")) }, enabled = !busy) { Text("Import CSV") }
        }
        for (row in visible) {
            val id = row.optString("id")
            Panel(row.optString("title")) {
                if (!documents) {
                    Text("${row.optString("date")} · ${row.optString("odo")} km · ₹${row.optString("cost")}")
                    Text(row.optString("workshop"))
                    Text("Review a comparable drive in Workshop after service.")
                }
                if (row.optString("notes").isNotEmpty()) Text(row.optString("notes"))
                if (row.has("nextKm")) Text("Due at ${row.optLong("nextKm")} km")
                if (row.optString("due").isNotEmpty()) Text("Due ${row.optString("due")}")
                if (!row.optBoolean("closed")) {
                    due(row, km)?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    if (row.has("nextKm") || row.optString("due").isNotEmpty()) TextButton({
                        commit(all.map { if (it === row) JSONObject(it.toString()).put("closed", true) else it })
                    }) { Text("Dismiss reminder") }
                } else Text("Reminder dismissed")
                if (row.has("ext")) {
                    if (PrivateFiles.exists(c, "bill_$id")) TextButton({
                        exporting = "bill_$id"
                        export.launch("attachment.${row.optString("ext")}")
                    }) { Text("Save decrypted copy") }
                    else Text("Attachment not on this phone")
                }
                TextButton({ delete = row }, enabled = !busy) { Text("Remove record") }
            }
        }
        delete?.let { row ->
            AlertDialog(onDismissRequest = { delete = null }, title = { Text("Remove record and attachment?") },
                confirmButton = { TextButton({
                    commit(all - row) { PrivateFiles.remove(c, "bill_${row.optString("id")}") }
                    delete = null
                }) { Text("Remove") } },
                dismissButton = { TextButton({ delete = null }) { Text("Keep") } })
        }
    }
}

internal fun serviceCsv(text: String): List<JSONObject> {
    val lines = text.trim().removePrefix("\uFEFF").lines().filter { it.isNotBlank() }
    val separator = if (';' in lines.first()) ';' else ','
    fun fields(line: String): List<String> {
        var quoted = false
        val result = mutableListOf<String>()
        val field = StringBuilder()
        for (ch in line) when {
            ch == '"' -> quoted = !quoted
            ch == separator && !quoted -> { result.add(field.toString().trim()); field.clear() }
            else -> field.append(ch)
        }
        require(!quoted)
        return result + field.toString().trim()
    }
    val header = fields(lines.first()).map { it.lowercase() }
    return lines.drop(1).map { line ->
        val cells = fields(line)
        fun cell(vararg labels: String) = cells[header.indexOfFirst { it in labels }]
        val odo = cell("odometer", "mileage", "odo").toLong()
        val cost = cell("cost", "price", "total").toDouble()
        val date = LocalDate.parse(cell("date"))
        require(cost.isFinite() && cost >= 0 && odo >= 0 && date <= LocalDate.now())
        JSONObject().put("id", UUID.nameUUIDFromBytes(line.toByteArray()).toString()).put("kind", "service")
            .put("date", date.toString()).put("cost", cost).put("odo", odo)
            .put("title", cell("description", "title", "type", "category").take(120))
    }
}
