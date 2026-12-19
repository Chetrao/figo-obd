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

import android.app.*
import android.app.job.*
import android.content.ComponentName
import android.content.Intent
import java.time.LocalDate
import java.util.UUID

internal data class Reminder(val car: Car, val row: JSONObject, val km: Double) {
    val status = due(row, km)
    val action get() = when {
        row.optString("title").contains("PUC", true) -> "PUC emission testing centre"
        row.optString("title").contains("inspection", true) -> "Vehicle inspection station"
        row.optString("title").contains("tyre", true) -> "Tyre shop"
        row.optString("kind") == "document" -> null
        else -> "Car service centre"
    }
}

internal fun reminders(c: Context, cars: List<Car>) = cars.flatMap { car ->
    val km = CarStore.currentOdo(c, car)
    records(c, car.id).filter { !it.optBoolean("closed") && (it.has("nextKm") || it.optString("due").isNotBlank()) }
        .map { Reminder(car, it, km) }
}.sortedWith(compareBy({ it.status == null }, { it.row.optString("due") }))

/** Daily, inexact and persisted across reboot. One generic notification per changed reminder window. */
class ReminderJob : JobService() {
    companion object {
        fun schedule(c: Context) {
            val scheduler = c.getSystemService(JobScheduler::class.java)
            if (scheduler.getPendingJob(510) == null) {
                scheduler.schedule(JobInfo.Builder(510, ComponentName(c, ReminderJob::class.java))
                    .setPeriodic(24 * 60 * 60 * 1000L).setPersisted(true).build())
            }
        }
    }
    private var work: Job? = null
    override fun onStartJob(params: JobParameters): Boolean {
        work = CoroutineScope(Dispatchers.Main).launch {
            val retry = runCatching { withContext(Dispatchers.IO) { checkReminders() } }.isFailure
            if (isActive) jobFinished(params, retry)
        }
        return true
    }
    override fun onStopJob(params: JobParameters): Boolean { work?.cancel(); return true }
    private fun checkReminders() {
        val manager = getSystemService(NotificationManager::class.java)
        if (!manager.areNotificationsEnabled()) return
        val due = reminders(this, CarStore.cars(this)).filter { it.status != null }
        val token = due.joinToString { it.car.id + it.row.getString("id") + it.status?.substringBefore(" by ") }
        val prefs = Store.p0(this)
        if (prefs.getString("notified", "") == token) return
        if (due.isNotEmpty()) {
            manager.createNotificationChannel(NotificationChannel("maintenance", "Maintenance", NotificationManager.IMPORTANCE_DEFAULT))
            val tap = PendingIntent.getActivity(this, 510, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
            manager.notify(510, Notification.Builder(this, "maintenance").setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("CarPulse · maintenance")
                .setContentText("${due.size} upcoming or overdue. Open Garage → Maintenance.")
                .setContentIntent(tap).setAutoCancel(true).build())
        } else manager.cancel(510)
        prefs.edit().putString("notified", token).apply()
    }
}

internal fun planItem(title: String, date: LocalDate, odo: Long, months: Int?, interval: Long?): JSONObject {
    require(title.isNotBlank() && odo >= 0 && (months != null || interval != null))
    require(months == null || months in 1..600)
    require(interval == null || interval in 1..10000000)
    return JSONObject().put("id", UUID.randomUUID().toString()).put("kind", "plan")
        .put("title", title).put("date", date.toString()).put("odo", odo)
        .put("due", months?.let { date.plusMonths(it.toLong()).toString() }.orEmpty())
        .put("nextKm", interval?.let { Math.addExact(odo, it) })
        .put("months", months).put("interval", interval)
}

@Composable
internal fun Maintenance(cars: List<Car>, back: () -> Unit) {
    val c = LocalContext.current
    var version by remember { mutableIntStateOf(0) }
    var selected by remember { mutableStateOf<Car?>(null) }
    var draft by remember { mutableStateOf<JSONObject?>(null) }
    var failed by remember { mutableStateOf(false) }
    val list by produceState<List<Reminder>?>(null, version, cars) {
        value = withContext(Dispatchers.IO) { runCatching { reminders(c, cars) }.getOrNull() }
        failed = value == null
    }
    val car = selected
    val history = remember(car, version) { car?.let { runCatching { records(c, it.id) }.getOrNull() }.orEmpty() }
    Page("Maintenance", "All personal vehicles", back) {
        Text("Calendar or mileage, whichever comes first. Check intervals against the manual for this exact vehicle.")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(car == null, { selected = null; draft = null }, { Text("All") })
            cars.forEach { vehicle ->
                FilterChip(car == vehicle, { selected = vehicle; draft = null }, { Text(vehicle.label) })
            }
        }
        if (failed) { Text("Could not load the schedule."); return@Page }
        val items = list?.filter { car == null || it.car.id == car.id }
        if (items == null) { LinearProgressIndicator(); return@Page }
        if (items.isEmpty()) Text("No reminders. Select a vehicle and choose an earlier service or add a task.")
        items.forEach { r ->
            val row = r.row
            Panel("${r.car.label} · ${row.optString("title")}") {
                Text(r.status ?: "Upcoming", color = if (r.status == null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                if (row.optString("due").isNotBlank()) Text("Due ${row.optString("due")}")
                if (row.has("nextKm")) Text("At ${row.optLong("nextKm")} km · now ${r.km.toLong()} km")
                if (row.optString("kind") == "plan") {
                    Text("Last done ${row.optString("date")} · ${row.optLong("odo")} km")
                    TextButton({ selected = r.car; draft = row }) { Text("Renew or edit interval") }
                }
                r.action?.let { q -> OutlinedButton({ lookup(c, "$q near me", true) }) { Text("Find nearby · $q") } }
            }
        }
        if (car == null) { Text("Choose a vehicle above to set a reminder."); return@Page }
        val bills = history.filter { it.optString("kind") == "service" }.sortedByDescending { it.optString("date") }
        if (bills.isNotEmpty()) Panel("Start from a service report") {
            bills.forEach { row ->
                TextButton({ draft = row }) { Text(row.optString("date") + " · " + row.optString("title")) }
            }
        }
        key(car.id, draft) {
            val current = remember { CarStore.currentOdo(c, car).toLong() }
            var title by remember { mutableStateOf(draft?.optString("title").orEmpty()) }
            var date by remember { mutableStateOf(draft?.optString("date") ?: LocalDate.now().toString()) }
            var odo by remember { mutableStateOf((draft?.optLong("odo") ?: current).toString()) }
            var months by remember { mutableStateOf(draft?.optString("months").orEmpty()) }
            var km by remember { mutableStateOf(draft?.optString("interval").orEmpty()) }
            Panel("Set interval · ${car.label}") {
                Text("Make a separate reminder for each item on a multi-item bill.")
                FlowRow {
                    listOf("Tyre rotation", "Gear oil", "Engine oil", "Brake fluid", "Annual inspection").forEach {
                        TextButton({ title = it }) { Text(it) }
                    }
                }
                OutlinedTextField(title, { title = it.take(120) }, label = { Text("Task") })
                OutlinedTextField(date, { date = it.take(10) }, label = { Text("Last done YYYY-MM-DD") })
                NumField("Last done at km", odo, { odo = it })
                NumField("Every x months", months, { months = it })
                NumField("Every x km", km, { km = it })
                TextButton({ date = LocalDate.now().toString(); odo = current.toString() }) { Text("Use today and current mileage") }
                Button({
                    runCatching {
                        val day = LocalDate.parse(date)
                        require(day <= LocalDate.now())
                        val plan = planItem(title.trim(), day, odo.toLong(), months.takeIf { it.isNotBlank() }?.toInt(),
                            km.takeIf { it.isNotBlank() }?.toLong())
                        val existing = records(c, car.id)
                        val updated = existing.map {
                            if (it.optString("kind") == "plan" && (it.optString("title").equals(title.trim(), true)
                                || it.optString("id") == draft?.optString("id"))) it.put("closed", true) else it
                        }
                        saveRecords(c, car.id, updated + plan)
                    }.onSuccess { version++; title = ""; draft = null; toast(c, "Schedule updated") }
                        .onFailure { toast(c, "Check task, date, mileage and at least one interval.") }
                }) { Text("Save reminder") }
            }
        }
    }
}
