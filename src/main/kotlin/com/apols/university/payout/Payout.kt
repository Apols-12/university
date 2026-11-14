package com.apols.university.payout

import com.apols.university.user.UserTable
import org.jetbrains.exposed.v1.core.dao.id.java.UUIDTable
import org.jetbrains.exposed.v1.javatime.timestamp
import java.time.Instant

object PayoutTable: UUIDTable("payout") {
    val authorId = reference("author_id", UserTable)
    val amountXaf = long("amount_xaf").clientDefault { 0L }
    val status = enumeration("status", PayoutStatus::class).clientDefault { PayoutStatus.PENDING }
    val network = enumeration("network", PayoutNetwork::class).clientDefault { PayoutNetwork.MTN }
    val phoneNumber = varchar("phone_number", 20).clientDefault { "" }
    val accountName = varchar("account_name", 120).clientDefault { "" }
    val providerReference = varchar("provider_reference", 128).nullable().clientDefault { "" }
    val providerTransferId = varchar("provider_transfer_id", 64).nullable().clientDefault { "" }
    val failedReason = varchar("failed_reason", 500).nullable()
    val reviewedBy = reference("reviewed_by", UserTable).nullable()
    val reviewedAt = timestamp("reviewed_at").nullable()
    val paidAt = timestamp("paid_at").nullable()
    val createdAt = timestamp("created_at").clientDefault { Instant.now() }
    val updatedAt = timestamp("updated_at").clientDefault { Instant.now() }
    val version = integer("version").clientDefault { 0 }
}
