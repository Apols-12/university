package com.apols.university.document

import com.apols.university.common.web.PageResponse
import com.apols.university.document.dto.DocumentDetailResponse
import com.apols.university.document.dto.DocumentFilter
import com.apols.university.document.dto.DocumentSummaryResponse
import com.apols.university.document.dto.DownloadResponse
import com.apols.university.security.UserPrincipal
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.Size
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.validation.annotation.Validated
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@RestController
@RequestMapping("/api/v1/documents")
@Validated
@Tag(name = "Documents")
class DocumentController(
    private val documentService: DocumentService,
) {
    @GetMapping
    @Operation(summary = "Search published past papers and notes")
    fun search(
        @RequestParam(required = false) @Size(max = 100) q: String?,
        @RequestParam(required = false) @Size(max = 160) university: String?,
        @RequestParam(required = false) @Size(max = 30) courseCode: String?,
        @RequestParam(required = false) @Min(100) @Max(700) level: Int?,
        @RequestParam(required = false) type: DocumentType?,
        @RequestParam(required = false) @Size(max = 9) academicYear: String?,
        @RequestParam(required = false) @Min(1) minPriceXaf: Long?,
        @RequestParam(required = false) @Min(1) maxPriceXaf: Long?,
        @RequestParam(defaultValue = "0") @Min(0) page: Int,
        @RequestParam(defaultValue = "20") @Min(1) @Max(50) size: Int,
        @RequestParam(defaultValue = "newest") sort: String,
    ): PageResponse<DocumentSummaryResponse> = documentService.search(
        DocumentFilter(
            q = q,
            university = university,
            courseCode = courseCode,
            level = level,
            type = type,
            academicYear = academicYear,
            minPriceXaf = minPriceXaf,
            maxPriceXaf = maxPriceXaf,
        ),
        page,
        size,
        sort,
    )

    @GetMapping("/{id}")
    @Operation(summary = "Get a published document's details")
    fun get(
        @PathVariable id: UUID,
        @AuthenticationPrincipal principal: UserPrincipal?,
    ): DocumentDetailResponse = documentService.getPublic(id, principal)

    @GetMapping("/{id}/preview")
    @Operation(summary = "Get a short-lived URL for the first two pages")
    fun preview(@PathVariable id: UUID): DownloadResponse = documentService.preview(id)

    @GetMapping("/{id}/download")
    @Operation(summary = "Get a short-lived download URL after purchase")
    fun download(
        @PathVariable id: UUID,
        @AuthenticationPrincipal principal: UserPrincipal,
    ): DownloadResponse = documentService.download(principal, id)
}
