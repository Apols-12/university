package com.apols.university.ledger

import com.apols.university.user.UserTable
import com.apols.university.user.dto.Page
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.dao.id.EntityID
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.springframework.stereotype.Repository
import java.util.UUID

interface LedgerRepository {

    fun save(
        entry: LedgerEntry,
    )

    fun findById(
        id: UUID,
    ): LedgerEntry?

    fun authorBalance(
        authorId: UUID,
    ): Long

    fun totalForAccount(
        account: LedgerAccount,
    ): Long

    fun findByAuthorIdOrderByCreatedAtDesc(
        authorId: UUID,
        page: Int,
        size: Int,
    ): Page<LedgerEntry>

    fun existsByEntryTypeAndReferenceTypeAndReferenceIdAndAccountType(
        entryType: LedgerEntryType,
        referenceType: LedgerReferenceType,
        referenceId: UUID,
        accountType: LedgerAccount,
    ): Boolean

    fun findByReferenceTypeAndReferenceId(
        referenceType: LedgerReferenceType,
        referenceId: UUID,
    ): List<LedgerEntry>
}

@Repository
class LedgerRepositoryImpl : LedgerRepository {

    override fun save(
        entry: LedgerEntry,
    ): Unit = transaction {
        LedgerEntryTable.insert {
            it[authorId] =
                entry.authorId?.let { t ->
                    EntityID(t, UserTable)
                }
            it[accountType] =
                entry.accountType

            it[entryType] =
                entry.entryType

            it[amountXaf] =
                entry.amountXaf

            it[currency] =
                entry.currency

            it[referenceType] =
                entry.referenceType

            it[referenceId] =
                entry.referenceId

            it[description] =
                entry.description

            it[createdAt] =
                entry.createdAt

            it[updatedAt] =
                entry.updatedAt
        }
    }

    override fun findById(
        id: UUID,
    ): LedgerEntry? =
        transaction {
            LedgerEntryTable
                .selectAll()
                .where {
                    LedgerEntryTable.id eq id
                }
                .singleOrNull()
                ?.toLedgerEntry()
        }
    override fun authorBalance(
        authorId: UUID,
    ): Long =
        transaction {

            LedgerEntryTable
                .selectAll()
                .where {
                    LedgerEntryTable.authorId eq authorId
                }
                .sumOf {
                    it[LedgerEntryTable.amountXaf]
                }
        }

    override fun totalForAccount(
        account: LedgerAccount,
    ): Long =
        transaction {

            LedgerEntryTable
                .selectAll()
                .where {
                    LedgerEntryTable.accountType eq account
                }
                .sumOf {
                    it[LedgerEntryTable.amountXaf]
                }
        }

    override fun existsByEntryTypeAndReferenceTypeAndReferenceIdAndAccountType(
        entryType: LedgerEntryType,
        referenceType: LedgerReferenceType,
        referenceId: UUID,
        accountType: LedgerAccount,
    ): Boolean =
        transaction {

            LedgerEntryTable
                .select(
                    LedgerEntryTable.id
                )
                .where {
                    (LedgerEntryTable.entryType eq entryType) and
                            (LedgerEntryTable.referenceType eq referenceType) and
                            (LedgerEntryTable.referenceId eq referenceId) and
                            (LedgerEntryTable.accountType eq accountType)
                }
                .limit(1)
                .any()
        }

    override fun findByReferenceTypeAndReferenceId(
        referenceType: LedgerReferenceType,
        referenceId: UUID,
    ): List<LedgerEntry> =
        transaction {

            LedgerEntryTable
                .selectAll()
                .where {
                    (LedgerEntryTable.referenceType eq referenceType) and
                            (LedgerEntryTable.referenceId eq referenceId)
                }
                .orderBy(
                    LedgerEntryTable.createdAt,
                    SortOrder.ASC,
                )
                .map {
                    it.toLedgerEntry()
                }
        }

    override fun findByAuthorIdOrderByCreatedAtDesc(
        authorId: UUID,
        page: Int,
        size: Int,
    ): Page<LedgerEntry> =
        transaction {

            val total =
                LedgerEntryTable
                    .selectAll()
                    .where {
                        LedgerEntryTable.authorId eq authorId
                    }
                    .count()

            val rows =
                LedgerEntryTable
                    .selectAll()
                    .where {
                        LedgerEntryTable.authorId eq authorId
                    }
                    .orderBy(
                        LedgerEntryTable.createdAt,
                        SortOrder.DESC,
                    )
                    .limit(size)
                    .offset(
                        (page * size).toLong()
                    )
                    .map {
                        it.toLedgerEntry()
                    }

            Page(
                content = rows,
                page = page,
                size = size,
                totalElements = total,
            )
        }
}