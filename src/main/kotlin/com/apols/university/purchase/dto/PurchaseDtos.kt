package com.apols.university.purchase.dto

import com.apols.university.purchase.PurchaseStatus
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Pattern
import java.time.Instant
import java.util.UUID

data class CheckoutRequest(
    @field:NotNull
    val documentId: UUID,

    @field:Pattern(
        regexp = "^\\+237[6-9]\\d{8}$",
        message = "Phone number must be a Cameroonian number in the form +2376XXXXXXXX.",
    )
    val phoneNumber: String? = null,
)

data class CheckoutResponse(
    val purchaseId: UUID,
    val txRef: String,
    val checkoutUrl: String,
    val amountXaf: Long,
    val expiresAt: Instant,
    val statusUrl: String,
)

data class PurchaseResponse(
    val id: UUID,
    val documentId: UUID,
    val documentTitle: String,
    val courseCode: String,
    val amountXaf: Long,
    val status: PurchaseStatus,
    val downloadAvailable: Boolean,
    val paidAt: Instant?,
    val createdAt: Instant,
)

data class PaymentStatusResponse(
    val purchaseId: UUID,
    val txRef: String,
    val status: PurchaseStatus,
    val amountXaf: Long,
    val paidAt: Instant?,
    val checkoutUrl: String?,
    val failureReason: String?,
)
