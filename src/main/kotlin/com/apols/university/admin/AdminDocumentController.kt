package com.apols.university.admin

import com.apols.university.common.web.PageResponse
import com.apols.university.document.DocumentService
import com.apols.university.document.DocumentStatus
import com.apols.university.document.dto.DocumentDetailResponse
import com.apols.university.document.dto.DocumentModerationRequest
import com.apols.university.document.dto.DocumentSummaryResponse
import com.apols.university.security.UserPrincipal
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.validation.annotation.Validated
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@RestController
@RequestMapping("/api/v1/admin/documents")
@Validated
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Admin: documents")
class AdminDocumentController(
    private val documentService: DocumentService,
) {
    @GetMapping
    @Operation(summary = "List documents for moderation")
    fun list(
        @RequestParam(required = false) status: DocumentStatus?,
        @RequestParam(defaultValue = "0") @Min(0) page: Int,
        @RequestParam(defaultValue = "20") @Min(1) @Max(100) size: Int,
    ): PageResponse<DocumentSummaryResponse> = documentService.listForAdmin(status, page, size)

    @GetMapping("/{id}")
    @Operation(summary = "Inspect a document in any state")
    fun get(@PathVariable id: UUID): DocumentDetailResponse =
        documentService.getForAdmin(id)

    @PostMapping("/{id}/approve")
    @Operation(summary = "Publish a document")
    fun approve(
        @AuthenticationPrincipal admin: UserPrincipal,
        @PathVariable id: UUID,
    ): DocumentDetailResponse = documentService.approve(admin, id)

    @PostMapping("/{id}/reject")
    @Operation(summary = "Reject a document with a required reason")
    fun reject(
        @AuthenticationPrincipal admin: UserPrincipal,
        @PathVariable id: UUID,
        @Valid @RequestBody request: DocumentModerationRequest,
    ): DocumentDetailResponse = documentService.reject(admin, id, request.reason)

    @PostMapping("/{id}/suspend")
    @Operation(summary = "Suspend a published document")
    fun suspend(
        @AuthenticationPrincipal admin: UserPrincipal,
        @PathVariable id: UUID,
        @Valid @RequestBody request: DocumentModerationRequest,
    ): DocumentDetailResponse = documentService.suspend(admin, id, request.reason)
}
