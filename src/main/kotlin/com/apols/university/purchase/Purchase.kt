package com.apols.university.purchase

import com.apols.university.document.DocumentTable
import com.apols.university.user.UserTable
import org.jetbrains.exposed.v1.core.dao.id.java.UUIDTable
import org.jetbrains.exposed.v1.javatime.timestamp
import java.time.Instant

object PurchaseTable: UUIDTable("purchase") {
    val buyerId = reference("buyer_id", UserTable)
    val documentId = reference("document_id", DocumentTable)
    val amountXaf = long("amount_xaf").clientDefault { 0L }
    val authorShareXaf = long("author_share_xaf").clientDefault { 0L }
    val platformShareXaf = long("platform_share_xaf").clientDefault { 0L }
    val status = enumeration("status", PurchaseStatus::class).clientDefault { PurchaseStatus.PENDING }
    val provider = varchar("provider_name", 200).clientDefault { "FLUTTERWAVE" }
    val txRef = varchar("tx_ref", 100).uniqueIndex()
    val providerTransactionId = varchar("providerTransactionId", 248).nullable()
    val providerReference = varchar("providerReference", 128).nullable()
    val checkoutUrl = varchar("checkout_url", 2048).nullable()
    val checkOutExpiresAt = timestamp("chex_out_expires_at").nullable()
    val failureReason = varchar("failure_reason", 500).nullable()
    val paidAt = timestamp("paid_at").nullable()
    val createdAt = timestamp("created_at").clientDefault { Instant.now() }
    val updatedAt = timestamp("updated_at").clientDefault { Instant.now() }
    val version = integer("version").clientDefault { 0 }
}