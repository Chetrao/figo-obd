package com.chetrao.figoobd.ui.household

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class DemoFormatTest {
    @Test fun indianGrouping() {
        assertEquals("900", DemoFormat.indian(900))
        assertEquals("8,400", DemoFormat.indian(8_400))
        assertEquals("62,800", DemoFormat.indian(62_800))
        assertEquals("1,25,000", DemoFormat.indian(125_000))
        assertEquals("1,00,00,000", DemoFormat.indian(10_000_000))
    }

    @Test fun demoDates() {
        assertEquals("14 Dec 2026", DemoFormat.date(LocalDate.of(2026, 12, 14)))
        assertEquals("2 Nov 2026", DemoFormat.date(LocalDate.of(2026, 11, 2)))
    }

    @Test fun sampleMatchesTheBrief() {
        val e = HouseholdSample.estimate
        assertEquals(8_400L, e.quotedTotalRupees)
        assertEquals(e.quotedTotalRupees, e.linesTotalRupees)
        assertEquals(800, HouseholdSample.evidence.kmSince)
        assertEquals(7, HouseholdSample.household.daysToPuc)
    }
}
