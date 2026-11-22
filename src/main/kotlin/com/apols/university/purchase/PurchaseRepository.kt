package com.apols.university.purchase

import com.apols.university.document.DocumentTable
import com.apols.university.purchase.dto.Purchase
import com.apols.university.purchase.dto.toPurchase
import com.apols.university.user.UserTable
import com.apols.university.user.dto.Page
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.dao.id.EntityID
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greaterEq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.lessEq
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update
import org.springframework.stereotype.Repository
import java.time.Instant
import java.util.UUID

interface PurchaseRepository {

    fun save(
        purchase: Purchase
    ): Purchase

    fun update(
        purchase: Purchase
    ): Int

    fun delete(
        id: UUID
    ): Boolean

    fun findById(
        id: UUID
    ): Purchase?

    fun findByTxRef(
        txRef: String
    ): Purchase?

    fun findByTxRefForUpdate(
        txRef: String
    ): Purchase?

    fun existsByBuyerIdAndDocumentIdAndStatus(
        buyerId: UUID,
        documentId: UUID,
        status: PurchaseStatus,
    ): Boolean

    fun findFirstByBuyerIdAndDocumentIdAndStatusInOrderByCreatedAtDesc(
        buyerId: UUID,
        documentId: UUID,
        statuses: Collection<PurchaseStatus>,
    ): Purchase?

    fun findByBuyerId(
        buyerId: UUID,
        page: Int,
        size: Int,
    ): Page<Purchase>

    fun findByDocumentAuthorId(
        authorId: UUID,
        page: Int,
        size: Int,
    ): Page<Purchase>

    fun findForReconciliation(
        status: PurchaseStatus,
        from: Instant,
        to: Instant,
        page: Int,
        size: Int,
    ): List<Purchase>

    fun countByStatus(
        status: PurchaseStatus
    ): Long

    fun sumAmountByStatus(
        status: PurchaseStatus
    ): Long

    fun sumAuthorShareByAuthorId(
        authorId: UUID,
        status: PurchaseStatus
    ): Long

    fun countByDocumentIdAndStatus(
        documentId: UUID,
        status: PurchaseStatus
    ): Long

    fun sumAmountByAuthorIdAndStatus(
        authorId: UUID,
        status: PurchaseStatus
    ): Long

    fun countByAuthorIdAndStatus(
        authorId: UUID,
        status: PurchaseStatus
    ): Long

    fun deleteByDocumentId(
        documentId: UUID
    ): Int
}

@Repository
class PurchaseRepositoryImpl : PurchaseRepository {

    override fun save(
        purchase: Purchase
    ): Purchase =
        transaction {
            val id = PurchaseTable.insert {
                it[buyerId] =
                    EntityID(
                        purchase.buyerId,
                        UserTable
                    )

                it[documentId] =
                    EntityID(
                        purchase.documentId,
                        DocumentTable
                    )

                it[amountXaf] =
                    purchase.amountXaf

                it[authorShareXaf] =
                    purchase.authorShareXaf

                it[platformShareXaf] =
                    purchase.platformShareXaf

                it[status] =
                    purchase.status

                it[provider] =
                    purchase.provider

                it[txRef] =
                    purchase.txRef

                it[providerTransactionId] =
                    purchase.providerTransactionId

                it[providerReference] =
                    purchase.providerReference

                it[checkoutUrl] =
                    purchase.checkOutUrl

                it[checkOutExpiresAt] =
                    purchase.checkOutExpiredAt

                it[failureReason] =
                    purchase.failureReason

                it[paidAt] = purchase.paidAt

                it[createdAt] =
                    purchase.createdAt

                it[updatedAt] =
                    purchase.updatedAt

                it[version] =
                    purchase.version
            }[PurchaseTable.id].value

            PurchaseTable.selectAll()
                .where { PurchaseTable.id eq id }
                .single()
                .toPurchase()
        }

    override fun update(
        purchase: Purchase
    ): Int =
        transaction {
            PurchaseTable.update(
                where = {
                    (PurchaseTable.id eq purchase.id) and
                            (PurchaseTable.version eq purchase.version)
                }
            ) {

                it[status] =
                    purchase.status

                it[providerTransactionId] =
                    purchase.providerTransactionId

                it[providerReference] =
                    purchase.providerReference

                it[checkoutUrl] =
                    purchase.checkOutUrl

                it[checkOutExpiresAt] =
                    purchase.checkOutExpiredAt

                it[failureReason] =
                    purchase.failureReason

                it[paidAt] =
                    purchase.paidAt

                it[updatedAt] =
                    purchase.updatedAt

                it[version] =
                    purchase.version + 1
            }
        }

    override fun delete(
        id: UUID
    ): Boolean =
        transaction {

            PurchaseTable.deleteWhere {
                PurchaseTable.id eq id
            } > 0
        }

    override fun findById(id: UUID): Purchase? =
        transaction {
            PurchaseTable.selectAll().where {
                PurchaseTable.id eq id
            }.singleOrNull()?.toPurchase()
        }


    override fun findByTxRef(
        txRef: String
    ): Purchase? =
        transaction {

            PurchaseTable
                .selectAll()
                .where {
                    PurchaseTable.txRef eq txRef
                }
                .singleOrNull()
                ?.toPurchase()
        }

    override fun findByTxRefForUpdate(
        txRef: String
    ): Purchase? =
        transaction {

            PurchaseTable
                .selectAll()
                .where {
                    PurchaseTable.txRef eq txRef
                }
                .forUpdate()
                .singleOrNull()
                ?.toPurchase()
        }

    override fun existsByBuyerIdAndDocumentIdAndStatus(
        buyerId: UUID,
        documentId: UUID,
        status: PurchaseStatus
    ): Boolean =
        transaction {

            PurchaseTable
                .select(PurchaseTable.id)
                .where {
                    (PurchaseTable.buyerId eq buyerId) and
                            (PurchaseTable.documentId eq documentId) and
                            (PurchaseTable.status eq status)
                }
                .limit(1)
                .any()
        }

    override fun findFirstByBuyerIdAndDocumentIdAndStatusInOrderByCreatedAtDesc(
        buyerId: UUID,
        documentId: UUID,
        statuses: Collection<PurchaseStatus>
    ): Purchase? =
        transaction {

            PurchaseTable
                .selectAll()
                .where {
                    (PurchaseTable.buyerId eq buyerId) and
                            (PurchaseTable.documentId eq documentId) and
                            (PurchaseTable.status inList statuses)
                }
                .orderBy(
                    PurchaseTable.createdAt,
                    SortOrder.DESC
                )
                .limit(1)
                .singleOrNull()
                ?.toPurchase()
        }

    override fun findByBuyerId(
        buyerId: UUID,
        page: Int,
        size: Int
    ): Page<Purchase> =
        transaction {

            val total =
                PurchaseTable
                    .selectAll()
                    .where {
                        PurchaseTable.buyerId eq buyerId
                    }
                    .count()

            val rows =
                PurchaseTable
                    .selectAll()
                    .where {
                        PurchaseTable.buyerId eq buyerId
                    }
                    .orderBy(
                        PurchaseTable.createdAt,
                        SortOrder.DESC
                    )
                    .limit(size)
                    .offset((page * size).toLong())
                    .map { it.toPurchase() }

            Page(
                rows,
                page,
                rows.size,
                total
            )
        }

    override fun findByDocumentAuthorId(
        authorId: UUID,
        page: Int,
        size: Int
    ): Page<Purchase> =
        transaction {

            val query =
                PurchaseTable.join(
                    DocumentTable,
                    JoinType.INNER,
                    PurchaseTable.documentId,
                    DocumentTable.id
                )

            val total =
                query
                    .selectAll()
                    .where {
                        DocumentTable.authorId eq authorId
                    }
                    .count()

            val rows =
                query
                    .selectAll()
                    .where {
                        DocumentTable.authorId eq authorId
                    }
                    .orderBy(
                        PurchaseTable.createdAt,
                        SortOrder.DESC
                    )
                    .limit(size)
                    .offset((page * size).toLong())
                    .map { it.toPurchase() }

            Page(
                rows,
                page,
                rows.size,
                total
            )
        }

    override fun findForReconciliation(
        status: PurchaseStatus,
        from: Instant,
        to: Instant,
        page: Int,
        size: Int
    ): List<Purchase> =
        transaction {

            PurchaseTable
                .selectAll()
                .where {
                    (PurchaseTable.status eq status) and
                            (PurchaseTable.createdAt greaterEq from) and
                            (PurchaseTable.createdAt lessEq to)
                }
                .orderBy(
                    PurchaseTable.createdAt,
                    SortOrder.ASC
                )
                .limit(size)
                .offset((page * size).toLong())
                .map { it.toPurchase() }
        }

    override fun countByStatus(
        status: PurchaseStatus
    ): Long =
        transaction {

            PurchaseTable
                .selectAll()
                .where {
                    PurchaseTable.status eq status
                }
                .count()
        }

    override fun sumAmountByStatus(
        status: PurchaseStatus
    ): Long =
        transaction {

            PurchaseTable
                .selectAll()
                .where {
                    PurchaseTable.status eq status
                }
                .sumOf {
                    it[PurchaseTable.amountXaf]
                }
        }

    override fun sumAuthorShareByAuthorId(
        authorId: UUID,
        status: PurchaseStatus
    ): Long =
        transaction {

            PurchaseTable
                .join(
                    DocumentTable,
                    JoinType.INNER,
                    PurchaseTable.documentId,
                    DocumentTable.id
                )
                .selectAll()
                .where {
                    (DocumentTable.authorId eq authorId) and
                            (PurchaseTable.status eq status)
                }
                .sumOf {
                    it[PurchaseTable.authorShareXaf]
                }
        }

    override fun countByDocumentIdAndStatus(
        documentId: UUID,
        status: PurchaseStatus
    ): Long =
        transaction {

            PurchaseTable
                .selectAll()
                .where {
                    (PurchaseTable.documentId eq documentId) and
                            (PurchaseTable.status eq status)
                }
                .count()
        }

    override fun sumAmountByAuthorIdAndStatus(
        authorId: UUID,
        status: PurchaseStatus
    ): Long =
        transaction {

            PurchaseTable
                .join(
                    DocumentTable,
                    JoinType.INNER,
                    PurchaseTable.documentId,
                    DocumentTable.id
                )
                .selectAll()
                .where {
                    (DocumentTable.authorId eq authorId) and
                            (PurchaseTable.status eq status)
                }
                .sumOf {
                    it[PurchaseTable.amountXaf]
                }
        }

    override fun countByAuthorIdAndStatus(
        authorId: UUID,
        status: PurchaseStatus
    ): Long =
        transaction {

            PurchaseTable
                .join(
                    DocumentTable,
                    JoinType.INNER,
                    PurchaseTable.documentId,
                    DocumentTable.id
                )
                .selectAll()
                .where {
                    (DocumentTable.authorId eq authorId) and
                            (PurchaseTable.status eq status)
                }
                .count()
        }

    override fun deleteByDocumentId(
        documentId: UUID
    ): Int =
        transaction {

            PurchaseTable.deleteWhere {
                PurchaseTable.documentId eq documentId
            }
        }
}