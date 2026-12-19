package com.chetrao.figoobd.manual

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.ByteArrayOutputStream

/** Builds small synthetic PDFs in memory. No real manual is read. */
@RunWith(RobolectricTestRunner::class)
class PdfExtractTest {
    private val c: Context = ApplicationProvider.getApplicationContext()

    @Before fun init() = PDFBoxResourceLoader.init(c)

    private fun pdf(pages: List<List<String>>, protect: ((PDDocument) -> Unit)? = null): ByteArray = PDDocument().use { d ->
        pages.forEach { lines ->
            val p = PDPage(); d.addPage(p)
            if (lines.isNotEmpty()) PDPageContentStream(d, p).use { s ->
                s.beginText(); s.setFont(PDType1Font.HELVETICA, 11f); s.setLeading(14f); s.newLineAtOffset(50f, 740f)
                lines.forEach { s.showText(it); s.newLine() }
                s.endText()
            }
        }
        protect?.invoke(d)
        ByteArrayOutputStream().also { d.save(it) }.toByteArray()
    }

    private val coolant = listOf(
        "WARNING LIGHTS",
        "Coolant temperature warning lamp: if it lights red while driving,",
        "stop the vehicle as soon as it is safe to do so and switch off the engine.",
    )

    @Test fun extractsPagesFlagsBlankOnesAndIndexes() {
        val bytes = pdf(listOf(coolant, emptyList(), listOf("ENGINE OIL", "Capacity with filter change 3.8 litres for the synthetic diesel engine.")))
        var last = 0 to 0
        val pages = PdfExtract.extract(c, bytes, { d, t -> last = d to t }, { false })
        assertEquals(3, pages.size)
        assertEquals(3 to 3, last)
        assertTrue(pages[0].readable && pages[0].text.contains("Coolant temperature"))
        assertFalse("a blank page counts as unreadable, not guessed", pages[1].readable)
        val scope = Scope("o", "figo", "d1")
        val hits = LocalRetriever(Chunker.chunk(pages, scope)).search(scope, "engine oil capacity", 3)
        assertEquals(2, hits.first().chunk.page)
    }

    @Test fun emptyUserPasswordPdfOpensWithoutBouncyCastle() {
        val bytes = pdf(listOf(coolant)) { d ->
            d.protect(StandardProtectionPolicy("owner-secret", "", AccessPermission()).apply { encryptionKeyLength = 128 })
        }
        val pages = PdfExtract.extract(c, bytes, { _, _ -> }, { false })
        assertTrue(pages.single().text.contains("switch off the engine"))
    }

    @Test fun passwordLockedPdfGivesAPlainMessage() {
        val bytes = pdf(listOf(coolant)) { d -> d.protect(StandardProtectionPolicy("owner", "user-pass", AccessPermission())) }
        try { PdfExtract.extract(c, bytes, { _, _ -> }, { false }); fail() } catch (e: ManualError) {
            assertTrue(e.message!!.contains("password"))
        }
    }

    @Test fun notAPdfAndCancelAreHandled() {
        try { PdfExtract.extract(c, "hello world".toByteArray(), { _, _ -> }, { false }); fail() } catch (e: ManualError) {
            assertTrue(e.message!!.contains("not a PDF"))
        }
        try { PdfExtract.extract(c, pdf(listOf(coolant, coolant)), { _, _ -> }, { true }); fail() } catch (_: ImportCancelled) {}
    }
}
