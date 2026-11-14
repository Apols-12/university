package com.apols.university.document

import com.apols.university.common.error.ApiException
import com.apols.university.common.error.ErrorCode
import com.apols.university.config.AppProperties
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException
import org.springframework.stereotype.Service
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

data class PdfInfo(
    val pageCount: Int,
    val sizeBytes: Long,
    val previewBytes: ByteArray,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false

        other as PdfInfo

        if (pageCount != other.pageCount) return false
        if (sizeBytes != other.sizeBytes) return false
        if (!previewBytes.contentEquals(other.previewBytes)) return false

        return true
    }

    override fun hashCode(): Int {
        var result = pageCount
        result = 31 * result + sizeBytes.hashCode()
        result = 31 * result + previewBytes.contentHashCode()
        return result
    }
}

@Service
class PdfService(
    private val properties: AppProperties,
) {
    fun validateAndBuildPreview(bytes: ByteArray): PdfInfo {
        if (bytes.isEmpty()) {
            throw ApiException(ErrorCode.UNSUPPORTED_MEDIA_TYPE, "The uploaded file is empty.")
        }
        if (bytes.size.toLong() > properties.storage.maxUploadBytes) {
            throw ApiException(ErrorCode.PAYLOAD_TOO_LARGE)
        }
        if (!startsWithPdfMagic(bytes)) {
            throw ApiException(ErrorCode.UNSUPPORTED_MEDIA_TYPE, "Only PDF files are accepted.")
        }

        try {
            ByteArrayInputStream(bytes).use { input ->
                PDDocument.load(input).use { source ->
                    if (source.isEncrypted) {
                        throw ApiException(
                            ErrorCode.UNSUPPORTED_MEDIA_TYPE,
                            "Password-protected PDFs are not accepted.",
                        )
                    }
                    val pages = source.numberOfPages
                    if (pages < 1) {
                        throw ApiException(ErrorCode.UNSUPPORTED_MEDIA_TYPE, "The PDF has no pages.")
                    }
                    if (pages > properties.storage.maxPdfPages) {
                        throw ApiException(
                            ErrorCode.UNPROCESSABLE_ENTITY,
                            "The PDF has more than ${properties.storage.maxPdfPages} pages.",
                        )
                    }
                    val preview = PDDocument()
                    preview.use { preview ->
                        val previewPages = minOf(PREVIEW_PAGE_COUNT, pages)
                        for (index in 0 until previewPages) {
                            preview.importPage(source.getPage(index))
                        }
                        val output = ByteArrayOutputStream()
                        preview.save(output)
                        return PdfInfo(
                            pageCount = pages,
                            sizeBytes = bytes.size.toLong(),
                            previewBytes = output.toByteArray(),
                        )
                    }
                }
            }
        } catch (ex: ApiException) {
            throw ex
        } catch (ex: InvalidPasswordException) {
            ex.printStackTrace()
            throw ApiException(ErrorCode.UNSUPPORTED_MEDIA_TYPE, "Password-protected PDFs are not accepted.")
        } catch (ex: Exception) {
            ex.printStackTrace()
            throw ApiException(ErrorCode.UNSUPPORTED_MEDIA_TYPE, "The uploaded file is not a valid PDF.")
        }
    }

    private fun startsWithPdfMagic(bytes: ByteArray): Boolean {
        if (bytes.size < 5) return false
        return bytes[0] == '%'.code.toByte() &&
            bytes[1] == 'P'.code.toByte() &&
            bytes[2] == 'D'.code.toByte() &&
            bytes[3] == 'F'.code.toByte() &&
            bytes[4] == '-'.code.toByte()
    }

    companion object {
        private const val PREVIEW_PAGE_COUNT = 2
    }
}
