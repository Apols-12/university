package com.apols.university.review

import com.apols.university.document.DocumentTable
import com.apols.university.purchase.PurchaseTable
import com.apols.university.user.UserTable
import org.jetbrains.exposed.v1.core.dao.id.java.UUIDTable
import org.jetbrains.exposed.v1.javatime.datetime
import org.jetbrains.exposed.v1.javatime.timestamp
import java.time.Instant
import java.time.LocalDateTime

object ReviewTable: UUIDTable("review") {
    val documentId = reference("document_id", DocumentTable)
    val buyerId = reference("buyer_id", UserTable)
    val purchaseId = reference("purchase_id", PurchaseTable).uniqueIndex()
    val rating = integer("rating").clientDefault { 5 }
    val comment = varchar("comment", 1000).nullable()
    val createdAt = timestamp("created_at").clientDefault { Instant.now() }
    val updatedAt = timestamp("updated_at").clientDefault { Instant.now() }
    val version = long("version").clientDefault { 0 }
}
