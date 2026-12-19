package com.chetrao.figoobd

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class Car(
    val id: String = UUID.randomUUID().toString().take(8),
    val name: String = "",
    val make: String = "",
    val model: String = "",
    val category: String = "Car",
    val year: Int = 2015,
    val fuel: String = "Petrol",
    val engineL: Double = 1.2,
    val tankL: Double = 40.0,
    val price: Double = 103.0,
    val odoBase: Double = 0.0,
    val odoBaseTime: Long = System.currentTimeMillis(),
    val adapter: String = "",
    val cal: Double = 1.0,
) {
    val label: String get() = name.ifBlank { listOf(make, model).filter { it.isNotBlank() }.joinToString(" ").ifBlank { "My car" } }

    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("name", name).put("make", make).put("model", model).put("category", category).put("year", year)
        .put("fuel", fuel).put("engineL", engineL).put("tankL", tankL).put("price", price)
        .put("odoBase", odoBase).put("odoBaseTime", odoBaseTime).put("adapter", adapter).put("cal", cal)

    companion object {
        fun from(o: JSONObject) = Car(
            id = o.optString("id"), name = o.optString("name"), make = o.optString("make"), model = o.optString("model"), category = o.optString("category", "Car"),
            year = o.optInt("year", 2015), fuel = o.optString("fuel", "Petrol"), engineL = o.optDouble("engineL", 1.2),
            tankL = o.optDouble("tankL", 40.0), price = o.optDouble("price", 103.0), odoBase = o.optDouble("odoBase", 0.0),
            odoBaseTime = o.optLong("odoBaseTime", System.currentTimeMillis()), adapter = o.optString("adapter"), cal = o.optDouble("cal", 1.0),
        )
    }
}

data class Fill(val id: String, val time: Long, val odo: Double, val litres: Double, val total: Double, val full: Boolean, val estimated: Boolean = false, val missed: Boolean = false) {
    fun toJson(): JSONObject = JSONObject().put("id", id).put("time", time).put("odo", odo).put("litres", litres).put("total", total).put("full", full).put("estimated", estimated).put("missed", missed)
    companion object {
        fun from(o: JSONObject) = Fill(o.optString("id"), o.optLong("time"), o.optDouble("odo"), o.optDouble("litres"), o.optDouble("total"), o.optBoolean("full", true), o.optBoolean("estimated"), o.optBoolean("missed"))
    }
}

data class TankResult(val from: Fill, val to: Fill, val km: Double, val litres: Double, val cost: Double, val kmpl: Double, val estL: Double)

data class TripSum(
    val id: String, val carId: String, val start: Long, val end: Long,
    val km: Double, val fuelL: Double, val cost: Double, val idleS: Double, val idleL: Double,
    val drivingS: Double, val maxSpd: Double, val hardAcc: Int, val hardBrk: Int,
    val overRevS: Double, val speedingS: Double, val lugS: Double, val revThr: Int,
    val score: Int, val tips: List<String>, val speeds: List<Pair<Float, Float>>, val maxCoolant: Double?, val stopped: Double, val complete: Boolean, val heat: Boolean,
    val extraIdle: Double, val extraLitres: Double, val extraCost: Double, val waits: Int,
) {
    val mins: Double get() = ((end - start) / 1000.0 - stopped).coerceAtLeast(0.0) / 60
    val kmpl: Double get() = if (fuelL > 0.05) km / fuelL else Double.NaN
}

object CarStore {
    private fun f(c: Context, n: String) = File(c.filesDir, n)
    private fun prefs(c: Context) = c.getSharedPreferences("s", Context.MODE_PRIVATE)
    private fun readArr(c: Context, n: String): JSONArray = try { JSONArray(f(c, n).readText()) } catch (e: Exception) { JSONArray() }
    private fun writeArr(c: Context, n: String, a: JSONArray) { val t = f(c, "$n.tmp"); t.writeText(a.toString()); t.renameTo(f(c, n)) }

    fun cars(c: Context): List<Car> { val a = readArr(c, "cars.json"); return (0 until a.length()).map { Car.from(a.getJSONObject(it)) } }
    private fun saveCars(c: Context, l: List<Car>) { val a = JSONArray(); l.forEach { a.put(it.toJson()) }; writeArr(c, "cars.json", a) }

    fun activeId(c: Context): String? = prefs(c).getString("carId", null)
    fun active(c: Context): Car? { val id = activeId(c); val l = cars(c); return l.firstOrNull { it.id == id } ?: l.firstOrNull() }

    fun upsert(c: Context, car: Car) {
        val l = cars(c).toMutableList()
        val i = l.indexOfFirst { it.id == car.id }
        if (i >= 0) l[i] = car else l.add(car)
        saveCars(c, l)
        if (activeId(c) == null || activeId(c) == car.id || l.size == 1) setActive(c, car.id)
    }

    fun delete(c: Context, id: String) {
        if (id.matches(Regex("[a-zA-Z0-9_-]{1,90}"))) PrivateFiles.remove(c, "library_$id")
        val l = cars(c).filter { it.id != id }
        saveCars(c, l)
        if (activeId(c) == id) l.firstOrNull()?.let { setActive(c, it.id) } ?: prefs(c).edit().remove("carId").remove("addr").apply()
    }

    fun setActive(c: Context, id: String) { cars(c).firstOrNull { it.id == id }?.let { sync(c, it) } }

    /** Copies the active car's settings to where the logging service reads them. */
    fun sync(c: Context, car: Car) {
        prefs(c).edit()
            .putString("carId", car.id).putString("carName", car.label).putString("fuel", car.fuel)
            .putString("price", car.price.toString()).putString("disp", car.engineL.toString()).putString("cal", car.cal.toString())
            .putString("addr", car.adapter).putString("odo", currentOdo(c, car).roundToInt().toString())
            .apply()
    }

    /** First run of the new app: turn the old single-car settings into a car profile. */
    fun migrate(c: Context) {
        if (cars(c).isNotEmpty()) return
        val p = prefs(c)
        val addr = p.getString("addr", null) ?: return
        val odo = p.getString("odo", "")?.toDoubleOrNull() ?: 0.0
        val car = Car(name = "My car", price = p.getString("price", "103")?.toDoubleOrNull() ?: 103.0,
            engineL = p.getString("disp", "1.2")?.toDoubleOrNull() ?: 1.2, odoBase = odo, adapter = addr,
            cal = p.getString("cal", "1.0")?.toDoubleOrNull() ?: 1.0)
        saveCars(c, listOf(car)); sync(c, car)
    }

    fun currentOdo(c: Context, car: Car): Double =
        car.odoBase + trips(c).filter { it.carId == car.id && it.start >= car.odoBaseTime }.sumOf { it.km }

    // ---------------------------------------------------------------- fills
    fun fills(c: Context, carId: String): List<Fill> { val a = readArr(c, "fills_$carId.json"); return (0 until a.length()).map { Fill.from(a.getJSONObject(it)) }.sortedBy { it.odo } }
    private fun saveFills(c: Context, carId: String, l: List<Fill>) { val a = JSONArray(); l.forEach { a.put(it.toJson()) }; writeArr(c, "fills_$carId.json", a) }
    fun addFill(c: Context, carId: String, fill: Fill) { saveFills(c, carId, fills(c, carId) + fill) }
    fun deleteFill(c: Context, carId: String, id: String) { saveFills(c, carId, fills(c, carId).filter { it.id != id }) }

    fun tanks(c: Context, car: Car): List<TankResult> {
        val l = fills(c, car.id)
        val trips = trips(c).filter { it.carId == car.id }
        val out = mutableListOf<TankResult>()
        var last: Fill? = null
        for (x in l) {
            if (x.estimated || x.missed) last = null
            if (!x.full || x.estimated) continue
            val a = last
            if (a != null && x.odo > a.odo) {
                val between = l.filter { it.odo > a.odo && it.odo <= x.odo }
                val litres = between.sumOf { it.litres }
                val cost = between.sumOf { it.total }
                val km = x.odo - a.odo
                val est = trips.filter { it.start >= a.time && it.start < x.time }.sumOf { it.fuelL }
                if (litres > 0) out.add(TankResult(a, x, km, litres, cost, km / litres, est))
            }
            last = x
        }
        return out.reversed()
    }

    // ---------------------------------------------------------------- trips
    private val cache = HashMap<String, Pair<Long, TripSum>>()

    @Synchronized
    fun trips(c: Context): List<TripSum> {
        val dir = File(c.filesDir, "trips")
        val files = dir.listFiles { _, n -> n.endsWith(".json") } ?: return emptyList()
        val firstCar = cars(c).firstOrNull()?.id ?: ""
        val out = ArrayList<TripSum>()
        for (fl in files) {
            val key = fl.name
            val cached = cache[key]
            if (cached != null && cached.first == fl.lastModified()) { out.add(cached.second); continue }
            val t = try { JSONObject(fl.readText()) } catch (e: Exception) { null } ?: continue
            val s = summarise(t, firstCar, cars(c))
            cache[key] = fl.lastModified() to s
            out.add(s)
        }
        return out.sortedByDescending { it.start }
    }

    fun deleteTrip(c: Context, id: String) { File(File(c.filesDir, "trips"), "$id.json").delete(); cache.remove("$id.json") }

    private fun summarise(t: JSONObject, firstCar: String, cars: List<Car>): TripSum {
        val carId = t.optString("carId").ifBlank { firstCar }
        val car = cars.firstOrNull { it.id == carId }
        val diesel = (t.optString("fuelType").ifBlank { car?.fuel ?: "Petrol" }) == "Diesel"
        val revThr = if (diesel) 2500 else 3000
        val cols = t.optJSONArray("cols") ?: JSONArray()
        fun idx(k: String): Int { for (i in 0 until cols.length()) if (cols.optString(i) == k) return i; return -1 }
        val coach = Coach()
        val rateIndex = idx("lph")
        val iR = idx("0C"); val iS = idx("0D"); val iL = idx("04")
        val samples = t.optJSONArray("samples") ?: JSONArray()
        var over = 0.0; var speeding = 0.0; var lug = 0.0; var driving = 0.0
        val speeds = ArrayList<Pair<Float, Float>>()
        var prevT = Double.NaN
        val step = max(1, samples.length() / 300)
        for (i in 0 until samples.length()) {
            val r = samples.optJSONArray(i) ?: continue
            val ts = r.optDouble(0, 0.0)
            val dt = if (prevT.isNaN()) 1.0 else if (ts - prevT > 5) 0.0 else max(0.0, ts - prevT)
            if (iS >= 0 && iR >= 0 && rateIndex >= 0) {
                coach.sample(ts - prevT, r.optDouble(iR, 0.0), r.optDouble(iS), r.optDouble(rateIndex))
            }
            prevT = ts
            val rpm = if (iR >= 0) r.optDouble(iR, 0.0) else 0.0
            val spd = if (iS >= 0) r.optDouble(iS, 0.0) else 0.0
            val load = if (iL >= 0) r.optDouble(iL, 0.0) else 0.0
            if (rpm > 300 && spd > 2) {
                driving += dt
                if (rpm > revThr) over += dt
                if (spd > 100) speeding += dt
                if (rpm < 1300 && spd > 25 && load > 70) lug += dt
            }
            if (i % step == 0) speeds.add(ts.toFloat() to spd.toFloat())
        }
        val km = t.optDouble("dist", 0.0)
        val fuel = t.optDouble("fuel", 0.0)
        val price = t.optDouble("price", car?.price ?: 103.0)
        val idleS = t.optDouble("idle", 0.0)
        val idleL = t.optDouble("idleFuel", 0.0)
        val ha = t.optInt("hardAcc"); val hb = t.optInt("hardBrk")
        val total = max(1.0, driving + idleS)
        val overPct = over / max(1.0, driving) * 100
        val speedPct = speeding / max(1.0, driving) * 100
        val idlePct = idleS / total * 100
        val lugPct = lug / max(1.0, driving) * 100
        var score = 100.0
        score -= min(20.0, 4.0 * hb)
        score -= min(15.0, 3.0 * ha)
        score -= min(20.0, overPct * 1.5)
        score -= min(15.0, speedPct)
        score -= min(15.0, max(0.0, idlePct - 15) * 0.75)
        score -= min(10.0, lugPct)
        val tips = ArrayList<String>()
        if (hb > 0) tips.add("Brake earlier and more gently: $hb harsh stop${if (hb > 1) "s" else ""} this trip. Looking further ahead saves fuel and brake pads.")
        if (ha > 0) tips.add("Ease onto the accelerator: $ha hard launch${if (ha > 1) "es" else ""}. Smooth starts use noticeably less fuel in city traffic.")
        if (overPct > 5) tips.add("Shift up earlier: the engine was above ${"%,d".format(revThr)} rpm for ${overPct.roundToInt()}% of driving time.")
        if (lugPct > 5) tips.add("Don't lug the engine: downshift when rpm falls below 1,300 while climbing or accelerating.")
        if (speedPct > 5) tips.add("You were above 100 km/h for ${speedPct.roundToInt()}% of the drive. Fuel use rises sharply above about 90 km/h.")
        if (idlePct > 25 && idleL * price > 2) tips.add("Idling cost ₹${"%.0f".format(idleL * price)} this trip (${idlePct.roundToInt()}% of the time). Review the stationary periods in Driving coach.")
        if (driving > 120 && tips.isEmpty()) tips.add("Smooth, efficient drive. Nothing to improve.")
        val usable = driving > 120
        return TripSum(
            id = t.optString("id"), carId = carId, start = t.optLong("start"), end = t.optLong("end", t.optLong("start")),
            km = km, fuelL = fuel, cost = fuel * price, idleS = idleS, idleL = idleL, drivingS = driving,
            maxSpd = t.optDouble("maxSpd", 0.0), hardAcc = ha, hardBrk = hb, overRevS = over, speedingS = speeding, lugS = lug, revThr = revThr,
            score = if (usable) max(0.0, score).roundToInt() else -1, tips = tips.take(3), speeds = speeds,
            extraIdle = coach.seconds, extraLitres = coach.litres, extraCost = coach.litres * price, waits = coach.waits,
            stopped = t.optDouble("pausedSeconds", 0.0), complete = t.optBoolean("ended", true), heat = t.optBoolean("idleHeat"),
            maxCoolant = if (t.isNull("maxCoolant")) null else t.optDouble("maxCoolant"),
        )
    }
}
