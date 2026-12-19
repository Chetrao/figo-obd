package com.chetrao.figoobd.manual

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** Synthetic manuals only. No real manual text is used in tests. */
object Fixtures {
    val figoScope = Scope("owner-a", "figo", "doc-figo-1")
    val swiftScope = Scope("owner-a", "swift", "doc-swift-1")
    val otherOwnerFigo = Scope("owner-b", "figo", "doc-figo-1")

    val figoPages = listOf(
        PageText(0, "i", "SYNTHETIC OWNER MANUAL\nDemo hatchback diesel. For testing only."),
        PageText(11, "12", """
            WARNING LIGHTS
            Engine coolant temperature warning
            The coolant temperature warning lamp lights red when the engine is too hot.
            WARNING Stop the vehicle as soon as it is safe to do so and switch off the engine. Do not open the coolant reservoir cap while the engine is hot.
            Have the cooling system checked by a qualified technician.
        """.trimIndent()),
        PageText(12, "13", """
            Malfunction indicator lamp
            The malfunction indicator lamp lights amber if an emission fault such as P0420 is stored.
            Have the vehicle checked soon. A flashing lamp means reduce speed.
        """.trimIndent()),
        PageText(40, "41", """
            ENGINE OIL
            Use engine oil of grade 5W-30 meeting the synthetic specification SYN-1234.
            Capacity with filter     3.8 L
            Capacity without filter     3.5 L
        """.trimIndent()),
        PageText(41, "42", "", readable = false),
    )

    val swiftPages = listOf(
        PageText(9, "10", """
            WARNING LIGHTS
            Coolant temperature warning
            The swift demo coolant lamp flashes blue. Synthetic text for isolation tests only.
        """.trimIndent()),
    )

    val figoChunks = Chunker.chunk(figoPages, figoScope)
    val swiftChunks = Chunker.chunk(swiftPages, swiftScope)
    val garage = LocalRetriever(figoChunks + swiftChunks)
}

class ManualIndexTest {
    private val f = Fixtures

    @Test fun answerCitesTheCorrectPageForTheSelectedCar() {
        val hits = f.garage.search(f.figoScope, "What does the coolant temperature warning light mean?")
        val a = Answerer.answer("coolant temperature warning", hits)
        assertEquals(Outcome.Answered, a.outcome)
        assertEquals("12", a.sources.first().label)
        assertTrue(a.sources.first().warning || a.sources.any { it.warning })
    }

    @Test fun switchingToTheSwiftNeverUsesTheFigoManual() {
        val hits = f.garage.search(f.swiftScope, "coolant temperature warning")
        assertTrue(hits.isNotEmpty())
        assertTrue(hits.all { it.chunk.carId == "swift" && it.chunk.docId == "doc-swift-1" })
        assertFalse(hits.any { it.chunk.text.contains("qualified technician") })
    }

    @Test fun anotherOwnerWithTheSameCarIdGetsNothing() {
        assertTrue(f.garage.search(f.otherOwnerFigo, "coolant warning").isEmpty())
    }

    @Test fun indexForAnotherCarIsRefused() {
        val bytes = IndexCodec.encode(f.figoScope, f.figoChunks, f.figoPages)
        try { IndexCodec.decode(bytes, f.swiftScope); fail("decoded a Figo index as the Swift") } catch (_: IllegalArgumentException) {}
        assertEquals(f.figoChunks, IndexCodec.decode(bytes, f.figoScope))
        assertEquals(listOf("42"), IndexCodec.unreadablePages(bytes))
    }

    @Test fun exactFaultCodeFindsItsPage() {
        val hits = f.garage.search(f.figoScope, "P0420")
        assertEquals(12, hits.first().chunk.page)
        assertTrue(hits.first().exact)
    }

    @Test fun unsupportedQuestionAbstainsWithoutCitations() {
        val hits = f.garage.search(f.figoScope, "How do I pair Apple CarPlay with the sunroof?")
        val a = Answerer.answer("How do I pair Apple CarPlay with the sunroof?", hits)
        assertEquals(Outcome.Abstain, a.outcome)
        assertTrue(a.sources.isEmpty())
    }

    @Test fun wrongVariantAsksForConfirmation() {
        val meta = ManualMeta(make = "Ford", model = "Figo", fuel = "Petrol", yearFrom = 2015, yearTo = 2019)
        val m = mismatches(meta, CarFacts("Ford", "Figo", 2014, "Diesel"))
        assertEquals(2, m.size)
        val a = Answerer.answer("oil", f.garage.search(f.figoScope, "engine oil capacity"), m)
        assertEquals(Outcome.Clarify, a.outcome)
        assertTrue(mismatches(meta.copy(fuel = "All", yearFrom = 0), CarFacts("ford", "FIGO", 2014, "Diesel")).isEmpty())
    }

    @Test fun conflictingValuesAskForClarification() {
        val scope = Scope("o", "c", "d")
        val pages = listOf(
            PageText(1, "2", "ENGINE OIL\nEngine oil capacity is 3.8 L with filter."),
            PageText(5, "6", "SPECIFICATIONS\nEngine oil capacity is 4.2 L with filter."),
        )
        val r = LocalRetriever(Chunker.chunk(pages, scope))
        val a = Answerer.answer("engine oil capacity", r.search(scope, "engine oil capacity"))
        assertEquals(Outcome.Clarify, a.outcome)
        assertEquals(2, a.sources.size)
    }

    @Test fun quotesAreVerbatim() {
        val hits = f.garage.search(f.figoScope, "engine oil grade")
        val a = Answerer.answer("engine oil grade", hits)
        a.sources.forEach { s ->
            val chunk = f.figoChunks.first { it.id == s.chunkId }
            assertTrue(chunk.text.contains(s.quote.removeSuffix("…")))
        }
    }

    @Test fun warningsAndTablesStayWhole() {
        val warning = f.figoChunks.first { it.kind == ChunkKind.Warning }
        assertTrue(warning.text.startsWith("WARNING"))
        assertTrue(warning.text.contains("engine is hot"))
        val table = f.figoChunks.first { it.kind == ChunkKind.Table }
        assertTrue(table.text.contains("3.8 L") && table.text.contains("3.5 L"))
        assertEquals("ENGINE OIL", table.section)
    }

    @Test fun longPagesSplitWithOverlapAndStableIds() {
        val words = (1..1500).joinToString(" ") { "word$it" }
        val scope = Scope("o", "c", "d")
        val chunks = Chunker.chunk(listOf(PageText(3, "4", words)), scope)
        assertTrue(chunks.size >= 3)
        assertTrue(chunks.all { Text.approxTokens(it.text) <= Chunker.MAX_TOKENS })
        val firstEnd = chunks[0].text.split(" ").takeLast(20)
        assertTrue(chunks[1].text.split(" ").take(80).containsAll(firstEnd))
        assertEquals(chunks.map { it.id }, Chunker.chunk(listOf(PageText(3, "4", words)), scope).map { it.id })
    }

    @Test fun citationCheckRejectsInventedPagesAndQuotes() {
        val hits = f.garage.search(f.figoScope, "coolant warning")
        val chunks = hits.map { it.chunk }
        val id = chunks.first().id
        assertTrue(CitationCheck.check("Stop safely [$id].", chunks) is CitationCheck.Result.Valid)
        assertTrue(CitationCheck.check("See [M000000000000].", chunks) is CitationCheck.Result.Rejected)
        assertTrue(CitationCheck.check("It says \"drive to the nearest workshop immediately\" [$id].", chunks) is CitationCheck.Result.Rejected)
        assertTrue(CitationCheck.check("The coolant lamp is fine to ignore.", chunks) is CitationCheck.Result.Rejected)
        assertTrue(CitationCheck.check("The manual does not cover this.", chunks) is CitationCheck.Result.Valid)
    }

    @Test fun codesAndTermsNormalise() {
        assertEquals(setOf("P0420", "5W30"), Text.codes("Code p0420 and 5W-30 oil"))
        assertEquals(listOf("lamp", "flash"), Text.terms("the lamps flashes"))
    }
}
