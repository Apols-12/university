package com.apols.university.payout

import org.jetbrains.exposed.v1.core.ResultRow
import java.time.Instant
import java.util.UUID

data class Payout(
    val id: UUID? = null,
    val authorId: UUID,
    val amountXaf: Long,
    val status: PayoutStatus,
    val network: PayoutNetwork,
    val phoneNumber: String = "",
    val accountName: String = "",
    val providerReference: String? = "",
    val providerTransferId: String? = "",
    val failedReason: String? = null,
    val reviewedBy: UUID? = null,
    val reviewedAt: Instant? = null,
    val paidAt: Instant? = null,
    val createdAt: Instant = Instant.now(),
    val updatedAt: Instant = Instant.now(),
    val version: Int = 0,
)

fun ResultRow.toPayout() = Payout(
    id = this[PayoutTable.id].value,
    authorId = this[PayoutTable.authorId].value,
    amountXaf = this[PayoutTable.amountXaf],
    status = this[PayoutTable.status],
    network = this[PayoutTable.network],
    phoneNumber = this[PayoutTable.phoneNumber],
    accountName = this[PayoutTable.accountName],
    providerReference = this[PayoutTable.providerReference],
    providerTransferId = this[PayoutTable.providerTransferId],
    failedReason = this[PayoutTable.failedReason],
    reviewedBy = this[PayoutTable.reviewedBy]?.value,
    reviewedAt = this[PayoutTable.reviewedAt],
    paidAt = this[PayoutTable.paidAt],
    createdAt = this[PayoutTable.createdAt],
    updatedAt = this[PayoutTable.updatedAt]
)