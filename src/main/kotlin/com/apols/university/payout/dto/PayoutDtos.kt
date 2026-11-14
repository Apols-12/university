package com.apols.university.payout.dto

import com.apols.university.ledger.LedgerEntryResponse
import com.apols.university.payout.PayoutNetwork
import com.apols.university.payout.PayoutStatus
import com.apols.university.purchase.PurchaseStatus
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size
import java.time.Instant
import java.util.UUID

data class PayoutRequest(
    @field:NotNull
    @field:Min(1)
    val amountXaf: Long,

    @field:NotNull
    val network: PayoutNetwork,

    @field:NotBlank
    @field:Pattern(
        regexp = "^\\+237[6-9]\\d{8}$",
        message = "Mobile-money number must be a Cameroonian number in the form +2376XXXXXXXX.",
    )
    val phoneNumber: String,

    @field:NotBlank
    @field:Size(min = 2, max = 120)
    val accountName: String,
)

data class PayoutResponse(
    val id: UUID,
    val amountXaf: Long,
    val status: PayoutStatus,
    val network: PayoutNetwork,
    val phoneNumber: String,
    val accountName: String,
    val providerReference: String?,
    val failureReason: String?,
    val createdAt: Instant,
    val paidAt: Instant?,
)

data class ApprovePayoutRequest(
    @field:Size(max = 128)
    val providerReference: String? = null,
)

data class RejectPayoutRequest(
    @field:NotBlank
    @field:Size(min = 3, max = 500)
    val reason: String,
)

data class ResolvePayoutRequest(
    @field:NotNull
    val status: PayoutStatus,

    @field:Size(max = 128)
    val providerReference: String? = null,

    @field:Size(max = 500)
    val reason: String? = null,
)

data class AuthorEarningsResponse(
    val availableBalanceXaf: Long,
    val lifetimeSalesXaf: Long,
    val lifetimeEarningsXaf: Long,
    val reservedPayoutXaf: Long,
    val salesCount: Long,
    val activePayout: Boolean,
    val recentEntries: List<LedgerEntryResponse>,
)

data class AuthorSaleResponse(
    val purchaseId: UUID,
    val documentId: UUID,
    val documentTitle: String,
    val courseCode: String,
    val buyerName: String,
    val amountXaf: Long,
    val authorShareXaf: Long,
    val status: PurchaseStatus,
    val paidAt: Instant?,
    val createdAt: Instant,
)
