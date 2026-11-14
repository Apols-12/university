package com.apols.university.document

import com.apols.university.common.error.ApiException
import com.apols.university.config.AppProperties
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.junit.jupiter.api.Test
import java.io.ByteArrayOutputStream
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class PdfServiceTest {
    private val service = PdfService(
        AppProperties(
            storage = AppProperties.Storage(
                enabled = false,
                maxUploadBytes = 5 * 1024 * 1024,
                maxPdfPages = 10,
            ),
        ),
    )

    @Test
    fun `counts pages and creates a two-page preview`() {
        val pdf = threePagePdf()
        val info = service.validateAndBuildPreview(pdf)

        assertEquals(3, info.pageCount)
        assertEquals(pdf.size.toLong(), info.sizeBytes)
        assertEquals(852, info.previewBytes.size)
        assertEquals("%PDF-", String(info.previewBytes.copyOfRange(0, 5)))
        PDDocument.load(info.previewBytes).use { preview ->
            assertEquals(2, preview.numberOfPages)
        }
    }

    @Test
    fun `rejects non-pdf bytes`() {
        assertFailsWith<ApiException> {
            service.validateAndBuildPreview("hello world".toByteArray())
        }
    }

    @Test
    fun `rejects an empty upload`() {
        assertFailsWith<ApiException> {
            service.validateAndBuildPreview(ByteArray(0))
        }
    }

    private fun threePagePdf(): ByteArray {
        PDDocument().use { document ->
            repeat(3) { document.addPage(PDPage()) }
            val output = ByteArrayOutputStream()
            document.save(output)
            return output.toByteArray()
        }
    }
}
