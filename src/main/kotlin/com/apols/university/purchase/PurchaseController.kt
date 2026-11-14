package com.apols.university.purchase

import com.apols.university.common.web.PageResponse
import com.apols.university.payment.PaymentService
import com.apols.university.purchase.dto.CheckoutRequest
import com.apols.university.purchase.dto.CheckoutResponse
import com.apols.university.purchase.dto.PaymentStatusResponse
import com.apols.university.purchase.dto.PurchaseResponse
import com.apols.university.security.UserPrincipal
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import org.springframework.http.HttpStatus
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
@RequestMapping("/api/v1/purchases")
@Validated
@Tag(name = "Purchases")
class PurchaseController(
    private val paymentService: PaymentService,
) {
    @PostMapping("/checkout")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a Flutterwave checkout for a document")
    fun checkout(
        @AuthenticationPrincipal principal: UserPrincipal,
        @Valid @RequestBody request: CheckoutRequest,
    ): CheckoutResponse = paymentService.checkout(principal, request)

    @GetMapping
    @Operation(summary = "List the current user's purchases")
    fun list(
        @AuthenticationPrincipal principal: UserPrincipal,
        @RequestParam(defaultValue = "0") @Min(0) page: Int,
        @RequestParam(defaultValue = "20") @Min(1) @Max(50) size: Int,
    ): PageResponse<PurchaseResponse> = paymentService.listMine(principal, page, size)

    @GetMapping("/{id}")
    @Operation(summary = "Poll a purchase/payment status")
    fun status(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable id: UUID,
    ): PaymentStatusResponse = paymentService.status(principal, id)
}
