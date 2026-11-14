package com.apols.university.ledger

import com.apols.university.user.UserTable
import org.jetbrains.exposed.v1.core.dao.id.java.UUIDTable
import org.jetbrains.exposed.v1.core.java.javaUUID
import org.jetbrains.exposed.v1.javatime.timestamp
import java.time.Instant
import java.util.UUID

object LedgerEntryTable: UUIDTable("ledger_entry") {
    val authorId = reference("author_id", UserTable).nullable()
    val accountType = enumeration("account_type", LedgerAccount::class).clientDefault { LedgerAccount.AUTHOR_PAYABLE }
    val entryType = enumeration("entry_type", LedgerEntryType::class).clientDefault { LedgerEntryType.SALE_AUTHOR_SHARE }
    val amountXaf = long("amount_xaf").clientDefault { 0L }
    val currency = varchar("currency", 3).clientDefault { "XAF" }
    val referenceType = enumeration("reference_type", LedgerReferenceType::class).clientDefault { LedgerReferenceType.PURCHASE }
    val referenceId = javaUUID("reference_id").clientDefault { UUID.randomUUID() }
    val description = varchar("description", 255).clientDefault { "" }
    val createdAt = timestamp("created_at").clientDefault { Instant.now() }
    val updatedAt = timestamp("updated_at").clientDefault { Instant.now() }
}