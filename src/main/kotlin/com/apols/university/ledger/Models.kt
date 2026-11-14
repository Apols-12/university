package com.apols.university.ledger

import org.jetbrains.exposed.v1.core.ResultRow
import java.time.Instant
import java.util.UUID

data class LedgerEntry(
    val id: UUID? = null,

    val authorId: UUID?,

    val accountType: LedgerAccount,

    val entryType: LedgerEntryType,

    val amountXaf: Long,

    val currency: String = "XAF",

    val referenceType: LedgerReferenceType,

    val referenceId: UUID,

    val description: String,

    val createdAt: Instant = Instant.now(),

    val updatedAt: Instant = Instant.now(),
)

fun ResultRow.toLedgerEntry() =
    LedgerEntry(
        id = this[LedgerEntryTable.id].value,
        authorId = this[LedgerEntryTable.authorId]?.value,
        accountType = this[LedgerEntryTable.accountType],
        entryType = this[LedgerEntryTable.entryType],
        amountXaf = this[LedgerEntryTable.amountXaf],
        currency = this[LedgerEntryTable.currency],
        referenceType = this[LedgerEntryTable.referenceType],
        referenceId = this[LedgerEntryTable.referenceId],
        description = this[LedgerEntryTable.description],
        createdAt = this[LedgerEntryTable.createdAt],
        updatedAt = this[LedgerEntryTable.updatedAt],
    )