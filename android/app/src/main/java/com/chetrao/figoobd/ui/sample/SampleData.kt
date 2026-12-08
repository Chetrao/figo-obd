package com.chetrao.figoobd.ui.sample

import com.chetrao.figoobd.core.designsystem.component.Status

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
}
