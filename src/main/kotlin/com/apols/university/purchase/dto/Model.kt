package com.apols.university.purchase.dto

import com.apols.university.purchase.PurchaseStatus
import com.apols.university.purchase.PurchaseTable
import org.jetbrains.exposed.v1.core.ResultRow
import java.time.Instant
import java.util.UUID

data class Purchase(
    val id : UUID? = null,
    val buyerId : UUID,
    val documentId : UUID,
    val amountXaf: Long,
    val authorShareXaf : Long,
    val platformShareXaf : Long,
    val status : PurchaseStatus = PurchaseStatus.PENDING,
    val provider: String = "FLUTTERWAVE",
    val txRef: String = "",
    val providerTransactionId : String? = null,
    val providerReference: String? = null,
    val checkOutUrl : String? = null,
    val checkOutExpiredAt: Instant? = Instant.now(),
    val failureReason: String? = null,
    val paidAt: Instant? = null,
    val createdAt: Instant = Instant.now(),
    val updatedAt: Instant = Instant.now(),
    val version: Int = 0,
    )

fun ResultRow.toPurchase() = Purchase(
    id = this[PurchaseTable.id].value,
    buyerId = this[PurchaseTable.buyerId].value,
    documentId = this[PurchaseTable.documentId].value,
    amountXaf = this[PurchaseTable.amountXaf],
    authorShareXaf = this[PurchaseTable.authorShareXaf],
    platformShareXaf = this[PurchaseTable.platformShareXaf],
    status = this[PurchaseTable.status],
    provider = this[PurchaseTable.provider],
    providerTransactionId = this[PurchaseTable.providerTransactionId],
    providerReference = this[PurchaseTable.providerReference],
    txRef = this[PurchaseTable.txRef],
    checkOutUrl = this[PurchaseTable.checkoutUrl],
    checkOutExpiredAt = this[PurchaseTable.checkOutExpiresAt],
    failureReason = this[PurchaseTable.failureReason],
    createdAt = this[PurchaseTable.createdAt],
    updatedAt = this[PurchaseTable.updatedAt],
    version = this[PurchaseTable.version],
)