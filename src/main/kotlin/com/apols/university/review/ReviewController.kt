package com.apols.university.review

import com.apols.university.common.web.PageResponse
import com.apols.university.review.dto.ReviewRequest
import com.apols.university.review.dto.ReviewResponse
import com.apols.university.security.UserPrincipal
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import org.springframework.http.HttpStatus
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.validation.annotation.Validated
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@RestController
@RequestMapping("/api/v1")
@Validated
@Tag(name = "Reviews")
class ReviewController(
    private val reviewService: ReviewService,
) {
    @GetMapping("/documents/{documentId}/reviews")
    @Operation(summary = "List reviews for a published document")
    fun list(
        @PathVariable documentId: UUID,
        @RequestParam(defaultValue = "0") @Min(0) page: Int,
        @RequestParam(defaultValue = "20") @Min(1) @Max(50) size: Int,
    ): PageResponse<ReviewResponse> = reviewService.list(documentId, page, size)

    @PostMapping("/documents/{documentId}/reviews")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Review a document you purchased")
    fun create(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable documentId: UUID,
        @Valid @RequestBody request: ReviewRequest,
    ): ReviewResponse = reviewService.create(principal, documentId, request)

    @PatchMapping("/reviews/{id}")
    @Operation(summary = "Update your review")
    fun update(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable id: UUID,
        @Valid @RequestBody request: ReviewRequest,
    ): ReviewResponse = reviewService.update(principal, id, request)

    @DeleteMapping("/reviews/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete your review")
    fun delete(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable id: UUID,
    ) {
        reviewService.delete(principal, id)
    }
}
