package com.chetrao.figoobd

import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import com.chetrao.figoobd.core.designsystem.component.Status
import com.chetrao.figoobd.ui.model.CarItem
import com.chetrao.figoobd.ui.model.CheckItem
import com.chetrao.figoobd.ui.model.FillItem
import com.chetrao.figoobd.ui.model.HealthSummary
import com.chetrao.figoobd.ui.model.LiveData
import com.chetrao.figoobd.ui.model.TankSummary
import com.chetrao.figoobd.ui.model.TripItem
import com.chetrao.figoobd.ui.model.TripTotals
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import kotlinx.coroutines.ensureActive
import java.util.Locale
import kotlin.math.abs

/**
 * The only place the new UI touches the existing storage and logging service.
 * Reads the same files the app has always written (trips/, cars.json, fills_<car>.json,
 * last-*.json), so updating the app keeps all data. Nothing here changes the file formats.
 * Readers do disk I/O: call them off the main thread.
 */
object AppBridge {

    // ------------------------------------------------------------------ cars
    fun activeCar(c: Context): Car? = CarStore.active(c)

    fun cars(c: Context): List<CarItem> {
        val active = CarStore.active(c)?.id
        return CarStore.cars(c).map { car ->
            CarItem(
                id = car.id, label = car.label,
                detail = "${car.year} · ${car.fuel} · ${car.engineL} L · ${"%,.0f".format(CarStore.currentOdo(c, car))} km",
                adapter = car.adapter, price = car.price, active = car.id == active,
            )
        }
    }

    fun setActiveCar(c: Context, id: String) = CarStore.setActive(c, id)

    // ------------------------------------------------------------------ trips
    fun trips(c: Context, carId: String): List<TripItem> =
        grouped(CarStore.trips(c).filter { it.carId == carId }, links(c, carId)).map { group ->
            aggregate(group).toItem().copy(parts = group.size)
        }

    private fun TripSum.toItem() = TripItem(
        coach = coachTip(extraIdle, extraLitres, extraCost, waits),
        id = id, title = whenText(start) + if (stopped >= 1) " · stopped " + (stopped / 60).toInt() + " min" else "", km = km, minutes = mins.toInt(),
        kmpl = kmpl.takeUnless { it.isNaN() }, cost = cost, litres = fuelL, score = score.takeIf { it >= 0 }, tips = tips,
        speeds = speeds.map { it.second }, maxSpeed = maxSpd, idleMinutes = idleS / 60,
        idleCost = if (fuelL > 0) idleL * (cost / fuelL) else 0.0,
        hardAcc = hardAcc, hardBrk = hardBrk, overRevMinutes = overRevS / 60, revLimit = revThr,
        speedingMinutes = speedingS / 60, start = start,
    )

    fun totals(trips: List<TripItem>, from: Long): TripTotals {
        val l = trips.filter { it.start >= from }
        val scored = l.mapNotNull { it.score }
        return TripTotals(
            trips = l.size, km = l.sumOf { it.km }, litres = l.sumOf { it.litres }, cost = l.sumOf { it.cost },
            drivingMinutes = l.sumOf { it.minutes.toDouble() }, avgScore = if (scored.isEmpty()) null else scored.sum() / scored.size,
        )
    }

    fun weekStart(): Long = Calendar.getInstance().apply {
        set(Calendar.DAY_OF_WEEK, firstDayOfWeek); set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0)
    }.timeInMillis

    fun monthStart(): Long = Calendar.getInstance().apply {
        set(Calendar.DAY_OF_MONTH, 1); set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0)
    }.timeInMillis

    fun deleteTrip(c: Context, id: String) = CarStore.deleteTrip(c, id)

    // ------------------------------------------------------------------ health
    fun checks(c: Context): List<CheckItem> = HealthBoard.build(c).map { r ->
        val (status, label) = when (r.level) {
            "ok" -> Status.Good to null
            "watch" -> Status.Watch to null
            "bad" -> Status.Bad to null
            "info" -> Status.Unknown to "Info"
            else -> Status.Unknown to null
        }
        CheckItem(keyOf(r.title), r.title, status, label, r.verdict, r.about)
    }

    private fun keyOf(title: String) = when {
        title.startsWith("Fault codes") -> "codes"
        title.startsWith("Self-tests") -> "readiness"
        title.startsWith("Catalyst") -> "labtests"
        title.startsWith("Fuel mixture") -> "trim"
        title.startsWith("Idle quality") -> "idle"
        title.startsWith("Front O2") -> "o2"
        title.startsWith("Thermostat") -> "cooling"
        title.startsWith("Battery") -> "battery"
        title.startsWith("A/C") -> "ac"
        title.startsWith("Fuel economy") -> "economy"
        else -> title
    }

    /** Overall score from the checks: a rule of thumb (each amber −12, each red −30). */
    fun summary(c: Context, checks: List<CheckItem>): HealthSummary {
        val measured = checks.filter { it.status != Status.Unknown }
        val bad = checks.filter { it.status == Status.Bad }
        val watch = checks.filter { it.status == Status.Watch }
        val notYet = checks.count { it.status == Status.Unknown && it.statusLabel == null }
        val last = lastHealthCheck(c)
        if (measured.isEmpty()) {
            return HealthSummary(
                null, Status.Unknown, "No health check yet",
                "Start logging and drive. The first check runs at the start of every trip.", last ?: "Never checked",
            )
        }
        val score = (100 - 30 * bad.size - 12 * watch.size).coerceIn(0, 100)
        val names = (bad + watch).joinToString(", ") { it.title.substringBefore(" (").substringBefore(" &").lowercase() }
        val (status, verdict, detail) = when {
            bad.isNotEmpty() -> Triple(Status.Bad, "Something needs attention", "Check: $names.")
            watch.isNotEmpty() -> Triple(Status.Watch, "Mostly fine", "${watch.size} to keep an eye on: $names.")
            else -> Triple(Status.Good, "Your car looks healthy", "All ${measured.size} measured checks look normal.")
        }
        val more = if (notYet > 0) " $notYet not measured yet." else ""
        return HealthSummary(score, status, verdict, detail + more, last ?: "")
    }

    private fun lastHealthCheck(c: Context): String? {
        val t = Store.readJson(c, "last-health.json")?.optString("time").orEmpty()
        if (t.length < 16) return null
        return try {
            val d = SimpleDateFormat("yyyy-MM-dd'T'HH:mm", Locale.US).parse(t.substring(0, 16)) ?: return null
            "Last check " + whenText(d.time)
        } catch (e: Exception) { null }
    }

    // ------------------------------------------------------------------ live
    fun live(car: Car?): LiveData {
        val running = LoggerService.instance != null
        val m = LoggerService.liveMap
        val engineOn = running && (m["0C"] ?: 0.0) > 300
        fun v(k: String) = if (running) m[k] else null
        return LiveData(
            logging = running, statusText = if (running) LoggerService.status else "Off", engineOn = engineOn,
            speed = v("0D"), rpm = v("0C"), coolant = v("05"), volts = v("volt"), litresPerHour = v("lph"),
            tripKm = v("tripKm"), tripCost = v("tripL")?.let { it * (car?.price ?: 0.0) }, tripMinutes = v("tripS")?.let { it / 60 },
        )
    }

    fun startLogging(c: Context, car: Car): String? {
        if (car.adapter.isBlank()) return "Pick your adapter in Garage first"
        CarStore.sync(c, car)
        c.startForegroundService(Intent(c, LoggerService::class.java))
        return null
    }

    fun stopLogging(c: Context) { c.stopService(Intent(c, LoggerService::class.java)) }

    // ------------------------------------------------------------------ tests
    val testRunning: Boolean get() = LoggerService.instance?.manual?.acRunning() == true
    val testText: String get() = LoggerService.instance?.manual?.text(android.os.SystemClock.elapsedRealtime()).orEmpty()
    internal fun requestTest(kind: ManualCheck.Kind) {
        LoggerService.instance?.manual?.request(kind, android.os.SystemClock.elapsedRealtime())
    }
    fun cancelAcTest() { LoggerService.instance?.acCancel = true }

    // ------------------------------------------------------------------ fuel
    fun fills(c: Context, carId: String): List<FillItem> = CarStore.fills(c, carId).reversed().map {
        FillItem(it.id, SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(it.time)), it.odo, it.litres, it.total, it.full, it.estimated, it.missed)
    }

    fun tankSummary(c: Context, car: Car): TankSummary? {
        val tanks = CarStore.tanks(c, car)
        if (tanks.isEmpty()) return null
        val km = tanks.sumOf { it.km }; val l = tanks.sumOf { it.litres }; val cost = tanks.sumOf { it.cost }
        val t = tanks.first()
        var note: String? = null; var factor: Double? = null
        if (t.estL > 1) {
            val f = t.litres / t.estL * car.cal
            note = "The app estimated ${"%.1f".format(t.estL)} L for the last tank; the pump says ${"%.1f".format(t.litres)} L."
            if (abs(f - car.cal) > 0.03) factor = Math.round(f * 100) / 100.0
        }
        return TankSummary(km / l, t.kmpl, cost / km, note, factor)
    }

    fun calibrate(c: Context, car: Car, factor: Double) { CarStore.upsert(c, car.copy(cal = factor)); CarStore.setActive(c, car.id) }
    fun deleteFill(c: Context, carId: String, id: String) = CarStore.deleteFill(c, carId, id)

    // ------------------------------------------------------------------ data & phone
    fun exportAll(c: Context): String = Store.exportAll(c)
    fun exportLog(c: Context): String = Store.exportLog(c)
    fun adapterLog(): String = LoggerService.logText().takeLast(4000)

    internal data class ReviewData(val payload: org.json.JSONObject?, val unreadable: Int)

    internal suspend fun readReview(context: Context, carId: String, days: Int): ReviewData {
        val report = TripReport(carId, days, System.currentTimeMillis())
        var skipped = 0
        val all = CarStore.trips(context)
        skipped += (Store.tripFiles(context).size - all.size).coerceAtLeast(0)
        val groups = grouped(all.filter { it.carId == carId && it.complete }, links(context, carId))
        for (group in groups) {
            kotlinx.coroutines.currentCoroutineContext().ensureActive()
            val parts = group.mapNotNull { Store.read(java.io.File(Store.dir(context), it.id + ".json")) }
            if (parts.size != group.size || parts.any { it.optString("carId") != carId || !it.optBoolean("ended", true) }) {
                skipped++
            } else report.add(joinedReport(parts))
        }
        return ReviewData(report.result(), skipped)
    }

    fun batteryAllowed(c: Context): Boolean = c.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(c.packageName)

    @SuppressLint("BatteryLife")
    fun openBatterySettings(c: Context) {
        try {
            if (!batteryAllowed(c)) c.startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + c.packageName)))
            else c.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + c.packageName)))
        } catch (e: Exception) {
            c.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + c.packageName)))
        }
    }

    /** Name of the paired adapter for display, falling back to its address. */
    @SuppressLint("MissingPermission")
    fun adapterName(c: Context, address: String): String {
        if (address.isBlank()) return ""
        return try {
            c.getSystemService(BluetoothManager::class.java)?.adapter?.bondedDevices?.firstOrNull { it.address == address }?.name ?: address
        } catch (e: SecurityException) { address }
    }

    // ------------------------------------------------------------------ format
    fun whenText(t: Long): String {
        val d = Calendar.getInstance().apply { timeInMillis = t }
        val today = Calendar.getInstance()
        val yest = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
        fun same(a: Calendar, b: Calendar) = a.get(Calendar.YEAR) == b.get(Calendar.YEAR) && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
        val time = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(t)).lowercase()
        return when {
            same(d, today) -> "Today, $time"
            same(d, yest) -> "Yesterday, $time"
            else -> SimpleDateFormat("EEE d MMM", Locale.getDefault()).format(Date(t)) + ", " + time
        }
    }
}
