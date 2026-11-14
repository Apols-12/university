package com.apols.university.document

import com.apols.university.common.web.PageResponse
import com.apols.university.document.dto.DocumentCreateRequest
import com.apols.university.document.dto.DocumentDetailResponse
import com.apols.university.document.dto.DocumentSummaryResponse
import com.apols.university.document.dto.DocumentUpdateRequest
import com.apols.university.security.UserPrincipal
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.validation.annotation.Validated
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RequestPart
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.multipart.MultipartFile
import java.util.UUID

@RestController
@RequestMapping("/api/v1/author/documents")
@Validated
@PreAuthorize("hasAnyRole('AUTHOR', 'ADMIN')")
@Tag(name = "Author documents")
class AuthorDocumentController(
    private val documentService: DocumentService,
) {
    @PostMapping(consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Upload a PDF and submit it for moderation")
    fun create(
        @AuthenticationPrincipal principal: UserPrincipal,
        @Valid @RequestPart("metadata") metadata: DocumentCreateRequest,
        @RequestPart("file") file: MultipartFile,
    ): DocumentDetailResponse = documentService.create(principal, metadata, file)

    @GetMapping
    @Operation(summary = "List the current author's documents")
    fun list(
        @AuthenticationPrincipal principal: UserPrincipal,
        @RequestParam(defaultValue = "0") @Min(0) page: Int,
        @RequestParam(defaultValue = "20") @Min(1) @Max(50) size: Int,
    ): PageResponse<DocumentSummaryResponse> = documentService.listMine(principal, page, size)

    @GetMapping("/{id}")
    @Operation(summary = "Get one of the current author's documents")
    fun get(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable id: UUID,
    ): DocumentDetailResponse = documentService.getMine(principal, id)

    @PatchMapping("/{id}")
    @Operation(summary = "Edit metadata; a rejected document returns to review")
    fun update(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable id: UUID,
        @Valid @RequestBody request: DocumentUpdateRequest,
    ): DocumentDetailResponse = documentService.update(principal, id, request)

    @PutMapping("/{id}/file", consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    @Operation(summary = "Replace the PDF; the document returns to review")
    fun replaceFile(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable id: UUID,
        @RequestPart("file") file: MultipartFile,
    ): DocumentDetailResponse = documentService.replaceFile(principal, id, file)

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete an unsold document")
    fun delete(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable id: UUID,
    ) {
        documentService.delete(principal, id)
    }
}
