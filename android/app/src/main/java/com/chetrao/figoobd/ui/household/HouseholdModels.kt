package com.chetrao.figoobd.ui.household

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/*
 * UI state for the Bengaluru household demo (UI brief Step 1). Plain immutable data: the
 * screens only draw it. Nothing here touches CarStore, Store or the service, and nothing is
 * saved. Text copied from a document (invoice wording, workshop names) is kept as data so it
 * is shown exactly as printed; everything the app says lives in strings.xml.
 */

data class DemoCar(val id: String, val name: String, val detail: String)

/** What a line on a document says was done. Shown as its own label, never merged. */
enum class WorkType { Replaced, Inspected, Recommended, QuotedReplace, QuotedService }

/** How an estimate line relates to earlier records. */
enum class LineFlag { PossibleRepeat, PriorInspection, PriorRecommendation, NoPriorMatch }

/** One line from an earlier invoice, as printed. */
data class PriorLine(
    val text: String,
    val work: WorkType,
    val workshop: String,
    val date: LocalDate,
    val odometerKm: Int,
    val page: Int,
)

data class EstimateLine(
    val id: String,
    val title: String,
    val amountRupees: Long,
    val work: WorkType,
    val flag: LineFlag,
    val prior: PriorLine? = null,
)

data class EstimateState(
    val car: DemoCar,
    val workshop: String,
    val date: LocalDate,
    val odometerKm: Int,
    /** The total printed on the estimate. Kept separately so a wrong sum would show. */
    val quotedTotalRupees: Long,
    val lines: List<EstimateLine>,
) {
    val linesTotalRupees get() = lines.sumOf { it.amountRupees }
}

enum class UncertainReason { Wording, NoPartNumber, CabinFilter, DustyUse }

data class EvidenceState(
    val car: DemoCar,
    val prior: PriorLine,
    val current: EstimateLine,
    val currentOdometerKm: Int,
    val reasons: List<UncertainReason>,
    val questionAdded: Boolean = false,
) {
    val kmSince get() = currentOdometerKm - prior.odometerKm
}

enum class PucStage { Due, RetestNeeded, WrongCar, Confirmed }

data class PucRecord(val passed: Boolean, val tested: LocalDate, val validUntil: LocalDate?, val centre: String)

data class PucCentre(val name: String, val area: String, val distanceKm: String)

data class PucState(
    val car: DemoCar,
    val otherCar: DemoCar,
    val fuel: String,
    val emissionClass: String,
    val registration: String,
    val rcSource: String,
    val today: LocalDate,
    val validUntil: LocalDate,
    val stage: PucStage,
    val failedOn: LocalDate? = null,
    val renewedUntil: LocalDate? = null,
    val history: List<PucRecord>,
    val centres: List<PucCentre>,
) {
    val daysLeft get() = ChronoUnit.DAYS.between(today, validUntil).toInt()
}

data class HouseholdState(
    val cars: List<DemoCar>,
    val selectedId: String,
    val today: LocalDate,
    /** Open tasks belong to one car. Only the selected car's tasks are shown. */
    val estimateFor: DemoCar,
    val estimateWorkshop: String,
    val estimateTotalRupees: Long,
    val pucFor: DemoCar,
    val pucValidUntil: LocalDate,
) {
    val selected get() = cars.first { it.id == selectedId }
    val daysToPuc get() = ChronoUnit.DAYS.between(today, pucValidUntil).toInt()
}

data class WorkshopQuestion(val item: String, val text: String)

data class OutcomeState(
    val car: DemoCar,
    val otherCar: DemoCar,
    val questions: List<WorkshopQuestion>,
    val nextDate: LocalDate,
)

/** Formats for this demo: Indian digit grouping (₹1,00,000), km and "14 Dec 2026". */
object DemoFormat {
    private val date = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)

    /** 8400 → "8,400", 125000 → "1,25,000". Digits only; the ₹ or km comes from strings.xml. */
    fun indian(n: Long): String {
        val neg = n < 0
        val s = kotlin.math.abs(n).toString()
        if (s.length <= 3) return (if (neg) "-" else "") + s
        val last3 = s.takeLast(3)
        val rest = s.dropLast(3).reversed().chunked(2).joinToString(",").reversed()
        return (if (neg) "-" else "") + rest + "," + last3
    }

    fun date(d: LocalDate): String = date.format(d)
}
