package com.chetrao.figoobd.ui.model

import com.chetrao.figoobd.core.designsystem.component.Status

/** Number formats used across screens. "–" when there is no value. */
object Fmt {
    fun n0(v: Double?) = if (v == null || v.isNaN()) "–" else "%,.0f".format(v)
    fun n1(v: Double?) = if (v == null || v.isNaN()) "–" else "%.1f".format(v)
    fun n2(v: Double?) = if (v == null || v.isNaN()) "–" else "%.2f".format(v)
    fun rupees(v: Double?) = if (v == null || v.isNaN()) "–" else "₹" + "%,.0f".format(v)

    /** "52 min", "1 h 12 min". */
    fun minutes(m: Double?): String {
        if (m == null || m.isNaN()) return "–"
        val t = m.toInt()
        return if (t >= 60) "${t / 60} h ${t % 60} min" else "$t min"
    }
}

/** Trip score bands, the same as the old app: 80+ good, 60+ fair, below 60 poor. */
fun scoreStatus(score: Int?) = when {
    score == null -> Status.Unknown
    score >= 80 -> Status.Good
    score >= 60 -> Status.Watch
    else -> Status.Bad
}

/** Worst of several statuses (Bad > Watch > Good > Unknown). */
fun worst(vararg s: Status): Status = when {
    Status.Bad in s -> Status.Bad
    Status.Watch in s -> Status.Watch
    Status.Good in s -> Status.Good
    else -> Status.Unknown
}

/** Plain "Should I worry?" text for a check, by its status. Rules of thumb, not diagnoses. */
fun worryText(s: Status): String? = when (s) {
    Status.Good -> "No. This looks normal."
    Status.Watch -> "Not urgent. If it stays like this over several trips, mention it at your next service."
    Status.Bad -> "Get it looked at soon. Show this screen to your mechanic."
    Status.Unknown -> null
}
