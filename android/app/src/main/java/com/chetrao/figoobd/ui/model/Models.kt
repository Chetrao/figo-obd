package com.chetrao.figoobd.ui.model

import com.chetrao.figoobd.core.designsystem.component.Status

/**
 * What the screens show. Plain data only, so screens stay previewable with sample values.
 * Real values come from AppBridge.kt (reads the existing JSON stores and the logging service).
 */

data class CarItem(
    val id: String,
    val label: String,
    val detail: String,      // "2014 · Petrol · 1.2 L · 84,250 km"
    val adapter: String,     // Bluetooth address, blank if not picked
    val price: Double,       // ₹ per litre
    val active: Boolean,
)

data class TripItem(
    val id: String,
    val title: String,        // "Today, 6:42 pm"
    val km: Double,
    val minutes: Int,
    val kmpl: Double?,        // null when too little fuel to estimate
    val cost: Double,
    val litres: Double,
    val score: Int?,          // null when under 2 min of driving
    val tips: List<String>,
    val speeds: List<Float>,  // km/h over the trip, for the chart
    val maxSpeed: Double,
    val idleMinutes: Double,
    val idleCost: Double,
    val hardAcc: Int,
    val hardBrk: Int,
    val overRevMinutes: Double,
    val revLimit: Int,
    val speedingMinutes: Double,
    val start: Long,
    val parts: Int = 1,
    val coach: String = "",
)

data class TripTotals(val trips: Int, val km: Double, val litres: Double, val cost: Double, val drivingMinutes: Double, val avgScore: Int?) {
    val kmpl: Double? get() = if (litres > 0.1) km / litres else null
}

/** One health check, from HealthBoard. */
data class CheckItem(
    val key: String,          // stable id, e.g. "cooling"
    val title: String,
    val status: Status,
    val statusLabel: String?, // overrides the badge word, e.g. "Info"
    val verdict: String,
    val about: String,
)

/** Overall picture built from the checks. Score is a rule of thumb, not a diagnosis. */
data class HealthSummary(
    val score: Int?,
    val status: Status,
    val verdict: String,
    val detail: String,
    val lastCheck: String,
)

data class LiveData(
    val logging: Boolean,     // service running
    val statusText: String,   // "Logging", "Connecting…", "Off"
    val engineOn: Boolean,    // receiving engine data
    val speed: Double?,
    val rpm: Double?,
    val coolant: Double?,
    val volts: Double?,
    val litresPerHour: Double?,
    val tripKm: Double?,
    val tripCost: Double?,
    val tripMinutes: Double?,
)

data class FillItem(
    val id: String,
    val date: String,
    val odo: Double,
    val litres: Double,
    val total: Double,
    val full: Boolean,
    val estimated: Boolean = false,
    val missed: Boolean = false,
) {
    val perLitre: Double get() = if (litres > 0) total / litres else 0.0
}

data class TankSummary(
    val averageKmpl: Double,
    val lastKmpl: Double,
    val costPerKm: Double,
    val estimateNote: String?,      // "The app estimated 26.1 L; the pump says 28.4 L."
    val calibrateFactor: Double?,   // offer calibration when the estimate is off by >3%
)
