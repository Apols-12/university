package com.apols.university.review

import com.apols.university.document.DocumentTable
import com.apols.university.purchase.PurchaseTable
import com.apols.university.user.UserTable
import com.apols.university.user.dto.Page
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.dao.id.EntityID
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update
import org.springframework.stereotype.Repository
import java.util.UUID

interface ReviewRepository {

    fun save(
        review: Review,
    )

    fun update(
        review: Review,
    ): Int

    fun delete(
        id: UUID,
    ): Boolean

    fun findById(
        id: UUID,
    ): Review?

    fun existsByDocumentIdAndBuyerId(
        documentId: UUID,
        buyerId: UUID,
    ): Boolean

    fun findByPurchaseId(
        purchaseId: UUID,
    ): Review?

    fun findByDocumentId(
        documentId: UUID,
        page: Int,
        size: Int
    ): Page<Review>

    fun findByIdAndBuyerId(
        id: UUID,
        buyerId: UUID,
    ): Review?

    fun countByDocumentId(
        documentId: UUID,
    ): Long
}

@Repository
class ReviewRepositoryImpl : ReviewRepository {

    override fun save(
        review: Review,
    ) {
        transaction {

            ReviewTable.insert {
                it[documentId] =
                    EntityID(
                        review.documentId,
                        DocumentTable,
                    )

                it[buyerId] =
                    EntityID(
                        review.buyerId,
                        UserTable,
                    )

                it[purchaseId] =
                    EntityID(
                        review.purchaseId,
                        PurchaseTable,
                    )

                it[rating] =
                    review.rating

                it[comment] =
                    review.comment

                it[createdAt] =
                    review.createdAt

                it[updatedAt] =
                    review.updatedAt

                it[version] =
                    review.version
            }
        }
    }

    override fun update(
        review: Review,
    ): Int =
        transaction {

            ReviewTable.update(
                where = {
                    (ReviewTable.id eq review.id) and
                            (ReviewTable.version eq review.version)
                }
            ) {

                it[rating] =
                    review.rating

                it[comment] =
                    review.comment

                it[updatedAt] =
                    review.updatedAt

                it[version] =
                    review.version + 1
            }
        }

    override fun delete(
        id: UUID,
    ): Boolean =
        transaction {

            ReviewTable.deleteWhere {
                ReviewTable.id eq id
            } > 0
        }

    override fun findById(
        id: UUID,
    ): Review? =
        transaction {

            ReviewTable
                .selectAll()
                .where {
                    ReviewTable.id eq id
                }
                .singleOrNull()
                ?.toReview()
        }

    override fun existsByDocumentIdAndBuyerId(
        documentId: UUID,
        buyerId: UUID,
    ): Boolean =
        transaction {

            ReviewTable
                .select(ReviewTable.id)
                .where {
                    (ReviewTable.documentId eq documentId) and
                            (ReviewTable.buyerId eq buyerId)
                }
                .limit(1)
                .any()
        }

    override fun findByPurchaseId(
        purchaseId: UUID,
    ): Review? =
        transaction {

            ReviewTable
                .selectAll()
                .where {
                    ReviewTable.purchaseId eq purchaseId
                }
                .singleOrNull()
                ?.toReview()
        }

    override fun findByDocumentId(
        documentId: UUID,
        page: Int,
        size: Int
    ): Page<Review> =
        transaction {

            val total =
                ReviewTable
                    .selectAll()
                    .where {
                        ReviewTable.documentId eq documentId
                    }
                    .count()

            val rows =
                ReviewTable
                    .join(
                        UserTable,
                        JoinType.INNER,
                        onColumn = ReviewTable.buyerId,
                        otherColumn = UserTable.id,
                    )
                    .selectAll()
                    .where {
                        ReviewTable.documentId eq documentId
                    }
                    .orderBy(
                        ReviewTable.createdAt,
                        SortOrder.DESC,
                    )
                    .limit(
                        size,
                    )
                    .offset(
                        (page * size).toLong(),
                    )
                    .map {
                        it.toReview()
                    }

            Page(
                rows,
                page,
                size,
                total,
            )
        }

    override fun findByIdAndBuyerId(
        id: UUID,
        buyerId: UUID,
    ): Review? =
        transaction {

            ReviewTable
                .selectAll()
                .where {
                    (ReviewTable.id eq id) and
                            (ReviewTable.buyerId eq buyerId)
                }
                .singleOrNull()
                ?.toReview()
        }

    override fun countByDocumentId(
        documentId: UUID,
    ): Long =
        transaction {
            ReviewTable
                .selectAll()
                .where {
                    ReviewTable.documentId eq documentId
                }
                .count()
        }
}
