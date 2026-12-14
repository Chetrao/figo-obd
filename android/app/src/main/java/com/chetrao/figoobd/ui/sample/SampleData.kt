package com.chetrao.figoobd.ui.sample

import com.chetrao.figoobd.core.designsystem.component.Status
import com.chetrao.figoobd.ui.model.CarItem
import com.chetrao.figoobd.ui.model.CheckItem
import com.chetrao.figoobd.ui.model.FillItem
import com.chetrao.figoobd.ui.model.HealthSummary
import com.chetrao.figoobd.ui.model.LiveData
import com.chetrao.figoobd.ui.model.TankSummary
import com.chetrao.figoobd.ui.model.TripItem
import com.chetrao.figoobd.ui.model.TripTotals

/**
 * Made-up data for previews only. Based on the field-test car (2014 Ford Figo 1.2 petrol)
 * so the screens look like what the owner will really see. Not used at runtime.
 */
object Sample {
    const val CAR = "Ford Figo 2014"
    const val CAR_DETAIL = "1.2 petrol · 84,250 km"

    data class Check(
        val title: String,
        val status: Status,
        val verdict: String,
        val worry: String? = null,
        val action: String? = null,
        val value: String? = null,
    )

    val checks = listOf(
        Check("Engine", Status.Good, "No fault codes. Idle is steady at 780 rpm.", value = "0 codes"),
        Check("Battery & charging", Status.Good, "Charging normally at 14.1 V while driving.", value = "14.1 V"),
        Check(
            "Cooling", Status.Watch, "Engine got hot while standing still: 88 → 105 °C in 6 minutes.",
            worry = "If ignored, the engine can overheat in slow traffic.",
            action = "What to check", value = "105 °C",
        ),
        Check(
            "A/C", Status.Unknown, "Not tested yet. A 2-minute test shows if the compressor switches on.",
            action = "Run A/C test",
        ),
        Check("Fuel economy", Status.Good, "15.8 km/L this week, close to normal for this car.", value = "15.8 km/L"),
        Check(
            "Fuel mixture", Status.Watch, "Engine is adding 9% extra fuel at idle.",
            worry = "Often a small air leak. Fuel use rises slowly if ignored.",
            action = "Tell my mechanic", value = "+9%",
        ),
    )

    data class Trip(
        val id: Int, val day: String, val time: String, val from: String, val to: String,
        val km: Double, val minutes: Int, val kmpl: Double, val cost: Int, val score: Int,
        val stops: Int = 0, val gapToPrevMin: Int? = null,
    )

    val trips = listOf(
        Trip(1, "Today", "6:42 pm", "Office", "Home", 18.4, 52, 14.2, 142, 78, stops = 1),
        Trip(2, "Today", "9:10 am", "Home", "Office", 17.9, 41, 15.9, 123, 86),
        Trip(3, "Yesterday", "7:55 pm", "Market", "Home", 3.2, 14, 11.0, 32, 64, gapToPrevMin = 6),
        Trip(4, "Yesterday", "7:31 pm", "Home", "Market", 3.1, 12, 11.6, 30, 70),
        Trip(5, "Sat 5 Dec", "11:02 am", "Home", "Mysuru", 146.0, 178, 18.9, 840, 91),
    )

    data class Reading(
        val name: String, val group: String, val value: String?, val unit: String,
        val plain: String, val typical: String, val supported: Boolean = true,
    )

    val readings = listOf(
        Reading("Engine speed", "Engine", "780", "rpm", "How fast the engine is turning.", "700–850 at idle"),
        Reading("Engine load", "Engine", "24", "%", "How hard the engine is working.", "15–30% at idle"),
        Reading("Throttle position", "Engine", "14", "%", "How far the accelerator is open.", "10–20% at idle"),
        Reading("Timing advance", "Engine", "8", "°", "When the spark fires. The engine adjusts it itself.", "5–15° at idle"),
        Reading("Short-term fuel trim", "Fuel & air", "+3", "%", "Quick fuel correction the engine makes.", "−5 to +5%"),
        Reading("Long-term fuel trim", "Fuel & air", "+9", "%", "Fuel correction the engine has learned over time.", "−5 to +5%"),
        Reading("Intake air temp", "Fuel & air", "41", "°C", "Temperature of air going into the engine.", "Outside temp + 5–20 °C"),
        Reading("Manifold pressure", "Fuel & air", "34", "kPa", "Air pressure inside the intake.", "25–40 kPa at idle"),
        Reading("Mass air flow", "Fuel & air", null, "g/s", "", "", supported = false),
        Reading("Oxygen sensor 1", "Emissions", "0.1–0.8", "V", "Checks the exhaust to keep fuel mixture right.", "Switching quickly"),
        Reading("Catalyst temp", "Emissions", null, "°C", "", "", supported = false),
        Reading("Battery voltage", "Electrical", "14.1", "V", "Voltage while the engine runs.", "13.5–14.8 V running"),
        Reading("Coolant temp", "Temperatures", "96", "°C", "How hot the engine's cooling liquid is.", "85–100 °C warm"),
        Reading("Oil temp", "Temperatures", null, "°C", "", "", supported = false),
        Reading("Ambient air temp", "Temperatures", null, "°C", "", "", supported = false),
    )

    data class Service(val date: String, val km: String, val workshop: String, val items: List<String>, val cost: Int, val hasBill: Boolean)

    val services = listOf(
        Service("12 Nov 2026", "83,900 km", "Sri Sai Motors", listOf("Engine oil", "Oil filter", "Air filter", "Throttle-body clean"), 4350, true),
        Service("3 Jun 2026", "78,120 km", "Sri Sai Motors", listOf("A/C gas", "Cabin filter"), 2800, true),
        Service("18 Dec 2025", "72,400 km", "Ford service centre", listOf("Engine oil", "Oil filter", "Spark plugs", "Brake fluid"), 6900, false),
    )

    data class Doc(val name: String, val detail: String, val expiry: String?, val status: Status, val note: String)

    val documents = listOf(
        Doc("Insurance", "Policy ends", "14 Dec 2026", Status.Bad, "Expires in 6 days"),
        Doc("PUC certificate", "Valid until", "2 Jan 2027", Status.Watch, "Expires in 25 days"),
        Doc("Registration (RC)", "Valid until", "20 Mar 2029", Status.Good, "Photo saved"),
        Doc("FASTag", "Bank", null, Status.Good, "Details saved"),
        Doc("Driving licence", "Valid until", "9 Aug 2034", Status.Good, "Photo saved"),
    )

    data class Fill(val date: String, val litres: Double, val rupees: Int, val odo: String, val kmpl: Double?)

    val fills = listOf(
        Fill("6 Dec", 28.4, 2915, "84,190 km", 15.6),
        Fill("24 Nov", 30.1, 3090, "83,747 km", 16.1),
        Fill("10 Nov", 26.8, 2751, "83,262 km", null),
    )

    // ---------------------------------------------------------------- the real-app models, for previews

    val carItems = listOf(
        CarItem("figo", CAR, "2014 · Petrol · 1.2 L · 84,250 km", "00:1D:A5:68:98:8B", 103.4, true),
        CarItem("swift", "Maruti Swift 2019", "2019 · Petrol · 1.2 L · 41,800 km", "", 103.4, false),
    )

    private fun trip(id: String, title: String, km: Double, min: Int, kmpl: Double?, cost: Double, score: Int?, start: Long, tips: List<String> = emptyList()) = TripItem(
        id = id, title = title, km = km, minutes = min, kmpl = kmpl, cost = cost, litres = cost / 103.4, score = score, tips = tips,
        speeds = listOf(0f, 18f, 32f, 41f, 22f, 0f, 12f, 35f, 48f, 52f, 40f, 24f, 8f, 0f),
        maxSpeed = 58.0, idleMinutes = 7.0, idleCost = 8.0, hardAcc = 1, hardBrk = 2,
        overRevMinutes = 0.0, revLimit = 4000, speedingMinutes = 0.0, start = start,
    )

    val tripItems = listOf(
        trip("t1", "Today, 6:42 pm", 18.4, 52, 14.2, 142.0, 78, 5,
            listOf("7 minutes of idling cost about ₹8. Switching off at long signals saves fuel.", "Two hard stops. Leaving more gap saves brakes and fuel.")),
        trip("t2", "Today, 9:10 am", 17.9, 41, 15.9, 123.0, 86, 4),
        trip("t3", "Yesterday, 7:55 pm", 3.2, 14, 11.0, 32.0, 64, 3),
        trip("t4", "Yesterday, 7:31 pm", 1.1, 2, null, 12.0, null, 2),
        trip("t5", "Sat 5 Dec, 11:02 am", 146.0, 178, 18.9, 840.0, 91, 1),
    )

    val week = TripTotals(trips = 4, km = 40.6, litres = 2.8, cost = 309.0, drivingMinutes = 109.0, avgScore = 76)
    val month = TripTotals(trips = 23, km = 612.0, litres = 38.9, cost = 4022.0, drivingMinutes = 1260.0, avgScore = 81)

    val checkItems = listOf(
        CheckItem("codes", "Fault codes & check-engine light", Status.Good, null, "No fault codes. Check-engine light off.", "Codes the engine computer has stored or is watching."),
        CheckItem("readiness", "Self-tests (readiness)", Status.Watch, null, "4 of 5 passed; not finished: evap", "Tests the car runs on itself while driving."),
        CheckItem("trim", "Fuel mixture (fuel trim)", Status.Watch, null, "Adding 9% extra fuel at idle.", "How much extra fuel the engine adds to keep the mixture right. Within ±10% is healthy; positive = lean."),
        CheckItem("idle", "Idle quality & engine vacuum", Status.Good, null, "Idle 780 rpm, wobble ±22 rpm, manifold 33 kPa", "Steady idle (wobble under ±40 rpm) and 25–40 kPa manifold pressure are healthy."),
        CheckItem("o2", "Front O2 sensor response", Status.Unknown, null, "Runs automatically when warm, or tap 'O2 sensor test'.", "A healthy sensor flips rich/lean quickly."),
        CheckItem("cooling", "Thermostat & cooling", Status.Good, null, "Warmed up in 8 min, peak 98 °C", "Engine should reach 85–100 °C within ~10 minutes of driving and stay there."),
        CheckItem("battery", "Battery & charging", Status.Good, null, "Rest 12.6 V, running 14.1 V", "Engine off: 12.4–12.7 V healthy. Running: 13.5–14.7 V means the alternator is charging well."),
        CheckItem("ac", "A/C compressor", Status.Unknown, null, "Tap 'A/C test' with the engine warm and idling (7 minutes).", "Checks the compressor engages and whether it short-cycles."),
        CheckItem("economy", "Fuel economy", Status.Unknown, "Info", "Last trip 14.2 km/L over 18.4 km", "Estimated from engine data; calibrate after a tank-to-tank fill."),
    )

    val summary = HealthSummary(76, Status.Watch, "Mostly fine", "2 to keep an eye on: self-tests, fuel mixture. 2 not measured yet.", "Last check Today, 6:42 pm")
    val noSummary = HealthSummary(null, Status.Unknown, "No health check yet", "Start logging and drive. The first check runs at the start of every trip.", "Never checked")

    val liveOff = LiveData(false, "Off", false, null, null, null, null, null, null, null, null)
    val liveDriving = LiveData(true, "Logging", true, 42.0, 2150.0, 96.0, 14.1, 2.4, 9.8, 74.0, 23.0)

    val fillItems = listOf(
        FillItem("f1", "6 Dec 2026", 84190.0, 28.4, 2915.0, true),
        FillItem("f2", "24 Nov 2026", 83747.0, 30.1, 3090.0, true),
        FillItem("f3", "10 Nov 2026", 83262.0, 12.0, 1240.0, false),
    )

    val tank = TankSummary(15.8, 15.6, 6.6, "The app estimated 26.1 L for the last tank; the pump says 28.4 L.", 1.09)
}
