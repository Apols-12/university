package com.apols.university.author

import com.apols.university.author.dto.AuthorApplicationRejectRequest
import com.apols.university.author.dto.AuthorApplicationRequest
import com.apols.university.author.dto.AuthorApplicationResponse
import com.apols.university.common.web.PageResponse
import com.apols.university.security.UserPrincipal
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import org.springframework.http.HttpStatus
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.validation.annotation.Validated
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@RestController
@Validated
@Tag(name = "Authors")
class AuthorApplicationController(
    private val service: AuthorApplicationService,
) {
    @PostMapping("/api/v1/author/application")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Apply to become an author")
    fun apply(
        @AuthenticationPrincipal principal: UserPrincipal,
        @Valid @RequestBody request: AuthorApplicationRequest,
    ): AuthorApplicationResponse = service.apply(principal, request)

    @GetMapping("/api/v1/author/application")
    @Operation(summary = "Get the current user's latest author application")
    fun mine(@AuthenticationPrincipal principal: UserPrincipal): AuthorApplicationResponse? =
        service.mine(principal)

    @GetMapping("/api/v1/admin/author-applications")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "List author applications by status")
    fun adminList(
        @RequestParam(defaultValue = "PENDING") status: AuthorApplicationStatus,
        @RequestParam(defaultValue = "0") @Min(0) page: Int,
        @RequestParam(defaultValue = "20") @Min(1) @Max(100) size: Int,
    ): PageResponse<AuthorApplicationResponse> = service.adminList(status, page, size)

    @PostMapping("/api/v1/admin/author-applications/{id}/approve")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Approve an author application")
    fun approve(
        @AuthenticationPrincipal admin: UserPrincipal,
        @PathVariable id: UUID,
    ): AuthorApplicationResponse = service.approve(admin, id)

    @PostMapping("/api/v1/admin/author-applications/{id}/reject")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Reject an author application")
    fun reject(
        @AuthenticationPrincipal admin: UserPrincipal,
        @PathVariable id: UUID,
        @Valid @RequestBody request: AuthorApplicationRejectRequest,
    ): AuthorApplicationResponse = service.reject(admin, id, request.reason)
}
