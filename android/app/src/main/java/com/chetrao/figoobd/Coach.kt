package com.chetrao.figoobd

/** Count only sampled stationary time beyond the first minute of each continuous wait. */
internal class Coach {
    private var waiting = 0.0
    var seconds = 0.0
    var litres = 0.0
    var waits = 0

    fun sample(delta: Double, rpm: Double, speed: Double, rate: Double) {
        if (!delta.isFinite() || !rpm.isFinite() || delta <= 0 || delta > 5 || rpm <= 300 || speed !in 0.0..0.5 || rate !in 0.0..20.0) {
            waiting = 0.0
            return
        }
        val extra = (waiting + delta - 60).coerceIn(0.0, delta)
        if (extra > 0 && waiting <= 60) waits++
        waiting += delta
        seconds += extra
        litres += extra * rate / 3600
    }
}

internal fun coachTip(seconds: Double, litres: Double, cost: Double, waits: Int): String {
    if (seconds <= 0) return "No measurable fuel-saving opportunity beyond one minute of continuous stationary idling. This requires speed, RPM and fuel-rate readings."
    return "Across $waits long waits, %.1f min of idling after the first minute used about %.3f L (₹%.2f). ".format(seconds / 60, litres, cost) +
        "That is an upper estimate of what could be saved. The app cannot identify signals, restart cost or A/C needs. Use factory stop-start where appropriate. Never turn off a moving vehicle."
}
