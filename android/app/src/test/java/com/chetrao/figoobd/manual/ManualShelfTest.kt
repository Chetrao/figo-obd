package com.chetrao.figoobd.manual

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class MemoryVault : Vault {
    val files = linkedMapOf<String, ByteArray>()
    var failOn: String? = null
    override fun exists(name: String) = name in files
    override fun read(name: String) = files[name] ?: error("missing $name")
    override fun save(name: String, bytes: ByteArray) { if (failOn != null && name.startsWith(failOn!!)) error("disk full"); files[name] = bytes.copyOf() }
    override fun remove(name: String) { files.remove(name) }
}

class ManualShelfTest {
    private val figo = CarFacts("Demo", "Hatch", 2014, "Diesel")
    private val swift = CarFacts("Demo", "Swift", 2019, "Petrol")
    private val pdfA = "%PDF-synthetic figo".toByteArray()
    private val pdfB = "%PDF-synthetic swift".toByteArray()
    private fun extractFigo(@Suppress("UNUSED_PARAMETER") b: ByteArray) = Fixtures.figoPages
    private fun extractSwift(@Suppress("UNUSED_PARAMETER") b: ByteArray) = Fixtures.swiftPages

    @Test fun firstFlowFigoThenSwift() {
        val v = MemoryVault(); val shelf = ManualShelf(v, "owner-a")
        shelf.import("figo", "figo.pdf", pdfA, ManualMeta(make = "Demo", model = "Hatch"), ::extractFigo)
        val (doc, a) = shelf.ask("figo", figo, "coolant temperature warning")
        assertEquals(Outcome.Answered, a.outcome)
        assertEquals("12", a.sources.first().label)
        // The Swift has no manual yet: it must not borrow the Figo's.
        val (none, b) = shelf.ask("swift", swift, "coolant temperature warning")
        assertNull(none); assertEquals(Outcome.Abstain, b.outcome); assertTrue(b.sources.isEmpty())
        shelf.import("swift", "swift.pdf", pdfB, ManualMeta(model = "Swift"), ::extractSwift)
        val (_, c) = shelf.ask("swift", swift, "coolant temperature warning")
        assertEquals("10", c.sources.first().label)
        assertFalse(c.sources.any { s -> shelf.chunks("figo", doc!!.id).any { it.id == s.chunkId } })
    }

    @Test fun duplicateImportIsHarmless() {
        val v = MemoryVault(); val shelf = ManualShelf(v, "o")
        val first = shelf.import("figo", "a.pdf", pdfA, ManualMeta(), ::extractFigo) as ImportResult.Added
        val before = v.files.keys.toSet()
        val again = shelf.import("figo", "copy.pdf", pdfA, ManualMeta(), ::extractFigo)
        assertTrue(again is ImportResult.Duplicate)
        assertEquals(first.doc.id, (again as ImportResult.Duplicate).doc.id)
        assertEquals(before, v.files.keys.toSet())
        assertEquals(1, shelf.shelf("figo").docs.size)
        // The same file on another car is that car's own copy.
        assertTrue(shelf.import("swift", "a.pdf", pdfA, ManualMeta(), ::extractFigo) is ImportResult.Added)
    }

    @Test fun cancelledImportLeavesNoBrokenState() {
        val v = MemoryVault(); val shelf = ManualShelf(v, "o")
        try { shelf.import("figo", "a.pdf", pdfA, ManualMeta(), { throw ImportCancelled() }); fail() } catch (_: ImportCancelled) {}
        assertTrue(v.files.isEmpty())
        v.failOn = "midx_"
        try { shelf.import("figo", "a.pdf", pdfA, ManualMeta(), ::extractFigo); fail() } catch (_: IllegalStateException) {}
        assertTrue("no orphaned files: ${v.files.keys}", v.files.isEmpty())
        v.failOn = null
        assertTrue(shelf.import("figo", "a.pdf", pdfA, ManualMeta(), ::extractFigo) is ImportResult.Added)
    }

    @Test fun scannedOnlyManualIsRejectedClearly() {
        val shelf = ManualShelf(MemoryVault(), "o")
        try { shelf.import("figo", "scan.pdf", pdfA, ManualMeta(), { listOf(PageText(0, "1", "", false)) }); fail() }
        catch (e: ManualError) { assertTrue(e.message!!.contains("scanned")) }
    }

    @Test fun replaceKeepsOldEditionUntilNewIsReady() {
        val v = MemoryVault(); val shelf = ManualShelf(v, "o")
        val old = (shelf.import("figo", "2014.pdf", pdfA, ManualMeta(edition = "2014"), ::extractFigo) as ImportResult.Added).doc
        try { shelf.import("figo", "2016.pdf", pdfB, ManualMeta(edition = "2016"), { throw ImportCancelled() }, replaceId = old.id); fail() } catch (_: ImportCancelled) {}
        assertEquals(old.id, shelf.shelf("figo").activeId)
        assertEquals(Outcome.Answered, shelf.ask("figo", figo, "coolant temperature warning").second.outcome)
        val new = (shelf.import("figo", "2016.pdf", pdfB, ManualMeta(edition = "2016"), ::extractFigo, replaceId = old.id) as ImportResult.Added).doc
        assertEquals(listOf(new.id), shelf.shelf("figo").docs.map { it.id })
        assertEquals(new.id, shelf.shelf("figo").activeId)
        assertFalse(v.exists("mpdf_${old.id}"))
    }

    @Test fun multipleEditionsOneActive() {
        val shelf = ManualShelf(MemoryVault(), "o")
        val a = (shelf.import("figo", "a.pdf", pdfA, ManualMeta(edition = "1"), ::extractFigo) as ImportResult.Added).doc
        val b = (shelf.import("figo", "b.pdf", pdfB, ManualMeta(edition = "2"), ::extractFigo) as ImportResult.Added).doc
        assertEquals(a.id, shelf.shelf("figo").activeId)
        shelf.setActive("figo", b.id)
        assertEquals(b.id, shelf.ask("figo", figo, "coolant warning").first!!.id)
    }

    @Test fun deleteRemovesFilesAndLoggedExcerpts() {
        val v = MemoryVault(); val shelf = ManualShelf(v, "o")
        val d = (shelf.import("figo", "a.pdf", pdfA, ManualMeta(), ::extractFigo) as ImportResult.Added).doc
        shelf.ask("figo", figo, "coolant temperature warning")
        assertEquals(1, shelf.evidence("figo").size)
        shelf.delete("figo", d.id)
        assertTrue(shelf.shelf("figo").docs.isEmpty())
        assertTrue(shelf.evidence("figo").isEmpty())
        assertTrue(v.files.keys.none { it.contains(d.id) })
        assertEquals(Outcome.Abstain, shelf.ask("figo", figo, "coolant").second.outcome)
    }

    @Test fun anotherOwnersManifestIsRefused() {
        val v = MemoryVault()
        ManualShelf(v, "owner-a").import("figo", "a.pdf", pdfA, ManualMeta(), ::extractFigo)
        try { ManualShelf(v, "owner-b").shelf("figo"); fail() } catch (_: IllegalArgumentException) {}
    }

    @Test fun reindexKeepsWorking() {
        val shelf = ManualShelf(MemoryVault(), "o")
        val d = (shelf.import("figo", "a.pdf", pdfA, ManualMeta(), ::extractFigo) as ImportResult.Added).doc
        shelf.reindex("figo", d.id, ::extractFigo)
        assertEquals(Outcome.Answered, shelf.ask("figo", figo, "coolant temperature warning").second.outcome)
    }
}
