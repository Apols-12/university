package com.apols.university.payout

import com.apols.university.user.UserTable
import com.apols.university.user.dto.Page
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.dao.id.EntityID
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update
import org.springframework.stereotype.Repository
import java.util.UUID

interface PayoutRepository {

    fun save(
        payout: Payout
    ): UUID

    fun update(
        payout: Payout
    ): Int

    fun delete(
        id: UUID
    ): Boolean

    fun findById(
        id: UUID
    ): Payout?

    fun findByIdForUpdate(
        id: UUID
    ): Payout?

    fun existsByAuthorIdAndStatusIn(
        authorId: UUID,
        statuses: Collection<PayoutStatus>
    ): Boolean

    fun findByAuthorId(
        authorId: UUID,
        page: Int,
        size: Int
    ): Page<Payout>

    fun findByStatus(
        status: PayoutStatus,
        page: Int,
        size: Int
    ): Page<Payout>

    fun findAll(
        page: Int,
        size: Int
    ): Page<Payout>

    fun findByProviderReference(
        providerReference: String
    ): Payout?

    fun findByProviderReferenceForUpdate(
        providerReference: String
    ): Payout?

    fun countByStatus(
        status: PayoutStatus
    ): Long

    fun sumAmountByStatus(
        status: PayoutStatus
    ): Long

    fun sumAmountByAuthorIdAndStatusIn(
        authorId: UUID,
        statuses: Collection<PayoutStatus>
    ): Long
}

@Repository
class PayoutRepositoryImpl : PayoutRepository {
    override fun save(
        payout: Payout
    ): UUID = transaction {

        PayoutTable.insert {
            it[authorId] = EntityID(payout.authorId, UserTable)
            it[amountXaf] = payout.amountXaf
            it[status] = payout.status
            it[network] = payout.network
            it[phoneNumber] = payout.phoneNumber
            it[accountName] = payout.accountName
            it[providerReference] = payout.providerReference
            it[providerTransferId] = payout.providerTransferId
            it[failedReason] = payout.failedReason
            it[reviewedBy] = payout.reviewedBy?.let { t -> EntityID(t, UserTable) }
            it[reviewedAt] = payout.reviewedAt
            it[paidAt] = payout.paidAt
            it[createdAt] = payout.createdAt
            it[updatedAt] = payout.updatedAt
            it[version] = payout.version
        }[PayoutTable.id].value
    }

    override fun update(
        payout: Payout
    ): Int =
        transaction {
            PayoutTable.update(
                where = {
                    (PayoutTable.id eq payout.id) and
                            (PayoutTable.version eq payout.version)
                }
            ) {
                it[status] = payout.status
                it[providerReference] = payout.providerReference
                it[providerTransferId] = payout.providerTransferId
                it[failedReason] = payout.failedReason
                it[reviewedBy] = payout.reviewedBy?.let { t -> EntityID(t, UserTable) }
                it[reviewedAt] = payout.reviewedAt
                it[paidAt] = payout.paidAt
                it[updatedAt] = payout.updatedAt
                it[version] = payout.version + 1
            }
        }

    override fun delete(
        id: UUID
    ): Boolean =
        transaction {
            PayoutTable.deleteWhere {
                PayoutTable.id eq id
            } > 0
        }

    override fun findById(
        id: UUID
    ): Payout? =
        transaction {
            PayoutTable
                .selectAll()
                .where {
                    PayoutTable.id eq id
                }
                .singleOrNull()
                ?.toPayout()
        }

    override fun findByIdForUpdate(
        id: UUID
    ): Payout? =
        transaction {

            PayoutTable
                .selectAll()
                .where {
                    PayoutTable.id eq id
                }
                .forUpdate()
                .singleOrNull()
                ?.toPayout()
        }

    override fun existsByAuthorIdAndStatusIn(
        authorId: UUID,
        statuses: Collection<PayoutStatus>
    ): Boolean =
        transaction {
            PayoutTable
                .select(PayoutTable.id)
                .where {
                    (PayoutTable.authorId eq authorId) and
                            (PayoutTable.status inList statuses)
                }
                .limit(1)
                .any()
        }

    override fun findByAuthorId(
        authorId: UUID,
        page: Int,
        size: Int
    ): Page<Payout> =
        transaction {

            val total =
                PayoutTable
                    .selectAll()
                    .where {
                        PayoutTable.authorId eq authorId
                    }
                    .count()

            val rows =
                PayoutTable
                    .selectAll()
                    .where {
                        PayoutTable.authorId eq authorId
                    }
                    .orderBy(
                        PayoutTable.createdAt,
                        SortOrder.DESC
                    )
                    .limit(size)
                    .offset((page * size).toLong())
                    .map {
                        it.toPayout()
                    }

            Page(
                content = rows,
                page = page,
                size = size,
                totalElements = total
            )
        }

    override fun findByStatus(
        status: PayoutStatus,
        page: Int,
        size: Int
    ): Page<Payout> =
        transaction {

            val total =
                PayoutTable
                    .selectAll()
                    .where {
                        PayoutTable.status eq status
                    }
                    .count()

            val rows =
                PayoutTable
                    .selectAll()
                    .where {
                        PayoutTable.status eq status
                    }
                    .orderBy(
                        PayoutTable.createdAt,
                        SortOrder.DESC
                    )
                    .limit(size)
                    .offset((page * size).toLong())
                    .map {
                        it.toPayout()
                    }

            Page(
                content = rows,
                page = page,
                size = size,
                totalElements = total
            )
        }

    override fun findAll(
        page: Int,
        size: Int
    ): Page<Payout> =
        transaction {

            val total =
                PayoutTable
                    .selectAll()
                    .count()

            val rows =
                PayoutTable
                    .selectAll()
                    .orderBy(
                        PayoutTable.createdAt,
                        SortOrder.DESC
                    )
                    .limit(size)
                    .offset((page * size).toLong())
                    .map {
                        it.toPayout()
                    }

            Page(
                content = rows,
                page = page,
                size = size,
                totalElements = total
            )
        }

    override fun findByProviderReference(
        providerReference: String
    ): Payout? =
        transaction {

            PayoutTable
                .selectAll()
                .where {
                    PayoutTable.providerReference eq providerReference
                }
                .singleOrNull()
                ?.toPayout()
        }

    override fun findByProviderReferenceForUpdate(
        providerReference: String
    ): Payout? =
        transaction {

            PayoutTable
                .selectAll()
                .where {
                    PayoutTable.providerReference eq providerReference
                }
                .forUpdate()
                .singleOrNull()
                ?.toPayout()
        }

    override fun countByStatus(
        status: PayoutStatus
    ): Long =
        transaction {

            PayoutTable
                .selectAll()
                .where {
                    PayoutTable.status eq status
                }
                .count()
        }

    override fun sumAmountByStatus(
        status: PayoutStatus
    ): Long =
        transaction {

            PayoutTable
                .selectAll()
                .where {
                    PayoutTable.status eq status
                }
                .sumOf {
                    it[PayoutTable.amountXaf]
                }
        }

    override fun sumAmountByAuthorIdAndStatusIn(
        authorId: UUID,
        statuses: Collection<PayoutStatus>
    ): Long =
        transaction {

            PayoutTable
                .selectAll()
                .where {
                    (PayoutTable.authorId eq authorId) and
                            (PayoutTable.status inList statuses)
                }
                .sumOf {
                    it[PayoutTable.amountXaf]
                }
        }

}