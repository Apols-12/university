package com.apols.university.review.dto

import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Size
import java.time.Instant
import java.util.UUID

data class ReviewRequest(
    @field:NotNull
    @field:Min(1)
    @field:Max(5)
    val rating: Int,

    @field:Size(max = 1000)
    val comment: String? = null,
)

data class ReviewResponse(
    val id: UUID,
    val documentId: UUID,
    val rating: Int,
    val comment: String?,
    val buyerName: String,
    val createdAt: Instant,
    val updatedAt: Instant,
)
