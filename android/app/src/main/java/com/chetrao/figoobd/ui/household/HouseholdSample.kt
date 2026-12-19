package com.chetrao.figoobd.ui.household

import java.time.LocalDate

/**
 * The fictional Bengaluru household from docs/bengaluru-roadmap.md, frozen at 14 Dec 2026.
 * Static preview data only (Step 1): no state machine, no storage.
 */
object HouseholdSample {
    val today: LocalDate = LocalDate.of(2026, 12, 14)
    val renewalDay: LocalDate = LocalDate.of(2026, 12, 18)

    val figo = DemoCar("figo", "Figo", "Diesel · 62,800 km")
    val swift = DemoCar("swift", "Swift", "Petrol · 18,400 km")

    private const val JAYANAGAR = "Jayanagar workshop"
    private const val HSR = "HSR Layout workshop"
    private val nov2 = LocalDate.of(2026, 11, 2)

    val priorFilter = PriorLine("Air cleaner element replaced", WorkType.Replaced, JAYANAGAR, nov2, 62_000, 1)
    val priorGearOil = PriorLine("Gear oil inspected", WorkType.Inspected, JAYANAGAR, nov2, 62_000, 1)
    val priorAlignment = PriorLine("Wheel alignment recommended", WorkType.Recommended, JAYANAGAR, nov2, 62_000, 1)

    val filterLine = EstimateLine("filter", "Engine air filter", 900, WorkType.QuotedReplace, LineFlag.PossibleRepeat, priorFilter)

    val estimate = EstimateState(
        car = figo, workshop = HSR, date = today, odometerKm = 62_800, quotedTotalRupees = 8_400,
        lines = listOf(
            filterLine,
            EstimateLine("gear-oil", "Gear oil", 2_400, WorkType.QuotedReplace, LineFlag.PriorInspection, priorGearOil),
            EstimateLine("alignment", "Wheel alignment", 1_100, WorkType.QuotedService, LineFlag.PriorRecommendation, priorAlignment),
            EstimateLine("other", "Other scheduled work", 4_000, WorkType.QuotedService, LineFlag.NoPriorMatch),
        ),
    )

    val household = HouseholdState(
        cars = listOf(figo, swift), selectedId = figo.id, today = today,
        estimateFor = figo, estimateWorkshop = HSR, estimateTotalRupees = 8_400,
        pucFor = figo, pucValidUntil = LocalDate.of(2026, 12, 21),
    )

    val evidence = EvidenceState(
        car = figo, prior = priorFilter, current = filterLine, currentOdometerKm = 62_800,
        reasons = listOf(UncertainReason.Wording, UncertainReason.NoPartNumber, UncertainReason.CabinFilter, UncertainReason.DustyUse),
    )

    private val oldPass = PucRecord(true, LocalDate.of(2025, 12, 22), LocalDate.of(2026, 12, 21), "Sample centre, Jayanagar")
    private val failed = PucRecord(false, LocalDate.of(2026, 12, 16), null, "Sample centre, HSR Layout")
    private val newPass = PucRecord(true, renewalDay, LocalDate.of(2027, 12, 18), "Sample centre, HSR Layout")

    private val centres = listOf(
        PucCentre("Sample emission test centre", "HSR Layout", "1.2"),
        PucCentre("Sample fuel station test bay", "Agara", "2.8"),
    )

    val pucDue = PucState(
        car = figo, otherCar = swift, fuel = "Diesel", emissionClass = "BS IV", registration = "Karnataka · private",
        rcSource = "sample RC", today = today, validUntil = LocalDate.of(2026, 12, 21), stage = PucStage.Due,
        history = listOf(oldPass), centres = centres,
    )
    val pucRetest = pucDue.copy(today = LocalDate.of(2026, 12, 16), stage = PucStage.RetestNeeded, failedOn = failed.tested, history = listOf(failed, oldPass))
    val pucWrongCar = pucDue.copy(stage = PucStage.WrongCar)
    val pucConfirmed = pucDue.copy(
        today = renewalDay, stage = PucStage.Confirmed, failedOn = failed.tested, renewedUntil = newPass.validUntil,
        history = listOf(newPass, failed, oldPass),
    )

    val outcome = OutcomeState(
        car = figo, otherCar = swift,
        questions = listOf(WorkshopQuestion("Engine air filter", "Can you show me why the filter needs replacing again?")),
        nextDate = LocalDate.of(2026, 12, 21),
    )
}
