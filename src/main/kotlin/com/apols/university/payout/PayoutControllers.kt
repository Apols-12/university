package com.apols.university.payout

import com.apols.university.common.web.PageResponse
import com.apols.university.payout.dto.ApprovePayoutRequest
import com.apols.university.payout.dto.AuthorEarningsResponse
import com.apols.university.payout.dto.AuthorSaleResponse
import com.apols.university.payout.dto.PayoutRequest
import com.apols.university.payout.dto.PayoutResponse
import com.apols.university.payout.dto.RejectPayoutRequest
import com.apols.university.payout.dto.ResolvePayoutRequest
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
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@RestController
@RequestMapping("/api/v1/author")
@Validated
@PreAuthorize("hasRole('AUTHOR')")
@Tag(name = "Author earnings")
class AuthorEarningsController(
    private val payoutService: PayoutService,
    private val earningsService: AuthorEarningsService,
) {
    @GetMapping("/earnings")
    @Operation(summary = "Get available balance, lifetime earnings and recent ledger entries")
    fun earnings(@AuthenticationPrincipal principal: UserPrincipal): AuthorEarningsResponse =
        earningsService.earnings(principal)

    @GetMapping("/sales")
    @Operation(summary = "List sales of the current author's documents")
    fun sales(
        @AuthenticationPrincipal principal: UserPrincipal,
        @RequestParam(defaultValue = "0") @Min(0) page: Int,
        @RequestParam(defaultValue = "20") @Min(1) @Max(100) size: Int,
    ): PageResponse<AuthorSaleResponse> = earningsService.sales(principal, page, size)

    @PostMapping("/payouts")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Reserve earnings and request a mobile-money payout")
    fun request(
        @AuthenticationPrincipal principal: UserPrincipal,
        @Valid @RequestBody request: PayoutRequest,
    ): PayoutResponse = payoutService.request(principal, request)

    @GetMapping("/payouts")
    @Operation(summary = "List the current author's payouts")
    fun list(
        @AuthenticationPrincipal principal: UserPrincipal,
        @RequestParam(defaultValue = "0") @Min(0) page: Int,
        @RequestParam(defaultValue = "20") @Min(1) @Max(50) size: Int,
    ): PageResponse<PayoutResponse> = payoutService.listMine(principal, page, size)
}

@RestController
@RequestMapping("/api/v1/admin/payouts")
@Validated
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Admin: payouts")
class AdminPayoutController(
    private val payoutService: PayoutService,
) {
    @GetMapping
    @Operation(summary = "List payouts, optionally by status")
    fun list(
        @RequestParam(required = false) status: PayoutStatus?,
        @RequestParam(defaultValue = "0") @Min(0) page: Int,
        @RequestParam(defaultValue = "20") @Min(1) @Max(100) size: Int,
    ): PageResponse<PayoutResponse> = payoutService.adminList(status, page, size)

    @PostMapping("/{id}/approve")
    @Operation(summary = "Approve a payout; sends a Flutterwave transfer unless a reference is supplied")
    fun approve(
        @AuthenticationPrincipal admin: UserPrincipal,
        @PathVariable id: UUID,
        @RequestBody(required = false) request: ApprovePayoutRequest?,
    ): PayoutResponse = payoutService.approve(admin, id, request ?: ApprovePayoutRequest())

    @PostMapping("/{id}/reject")
    @Operation(summary = "Reject a pending payout and release its funds")
    fun reject(
        @AuthenticationPrincipal admin: UserPrincipal,
        @PathVariable id: UUID,
        @Valid @RequestBody request: RejectPayoutRequest,
    ): PayoutResponse = payoutService.reject(admin, id, request.reason)

    @PostMapping("/{id}/resolve")
    @Operation(summary = "Resolve an ambiguous PROCESSING payout after checking Flutterwave")
    fun resolve(
        @AuthenticationPrincipal admin: UserPrincipal,
        @PathVariable id: UUID,
        @Valid @RequestBody request: ResolvePayoutRequest,
    ): PayoutResponse = payoutService.resolve(admin, id, request)
}
