package com.apols.university.review

import org.jetbrains.exposed.v1.core.ResultRow
import java.time.Instant
import java.util.UUID

data class Review(
    val id: UUID? = null,
    val documentId: UUID,
    val buyerId: UUID,
    val purchaseId: UUID,
    val rating: Int,
    val comment: String? = null,
    val createdAt: Instant = Instant.now(),
    val updatedAt: Instant = Instant.now(),
    val version: Long = 0
)

fun ResultRow.toReview() = Review(
    id = this[ReviewTable.id].value,
    documentId = this[ReviewTable.documentId].value,
    buyerId = this[ReviewTable.buyerId].value,
    purchaseId = this[ReviewTable.purchaseId].value,
    rating = this[ReviewTable.rating],
    comment = this[ReviewTable.comment],
    createdAt = this[ReviewTable.createdAt],
    updatedAt = this[ReviewTable.updatedAt],
    version = this[ReviewTable.version]
)