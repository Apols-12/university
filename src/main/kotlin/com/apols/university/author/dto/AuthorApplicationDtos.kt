package com.apols.university.author.dto

import com.apols.university.author.AuthorApplicationStatus
import com.apols.university.author.AuthorApplicationTable
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import org.jetbrains.exposed.v1.core.ResultRow
import java.time.Instant
import java.util.UUID

data class AuthorApplicationRequest(
    @field:NotBlank
    @field:Size(min = 2, max = 160)
    val university: String,

    @field:NotBlank
    @field:Size(min = 2, max = 160)
    val department: String,

    @field:NotBlank
    @field:Size(min = 50, max = 1500)
    val motivation: String,
)

data class AuthorApplicationResponse(
    val id: UUID,
    val userId: UUID,
    val userName: String,
    val userEmail: String,
    val status: AuthorApplicationStatus,
    val university: String,
    val department: String,
    val motivation: String,
    val rejectionReason: String?,
    val createdAt: Instant,
    val reviewedAt: Instant?,
)

data class AuthorApplicationRejectRequest(
    @field:NotBlank
    @field:Size(min = 3, max = 500)
    val reason: String,
)

data class AuthorApplication(
    val id: UUID? = null,

    val userId: UUID,

    val status: AuthorApplicationStatus,

    val university: String,

    val department: String,

    val motivation: String,

    val reviewedBy: UUID? = null,

    val reviewedAt: Instant? = null,

    val rejectionReason: String? = null,

    val createdAt: Instant = Instant.now(),

    val version: Long = 0,
)

fun ResultRow.toAuthorApplication() =
    AuthorApplication(
        id = this[AuthorApplicationTable.id].value,
        userId = this[AuthorApplicationTable.userId].value,
        status = this[AuthorApplicationTable.status],
        university = this[AuthorApplicationTable.university],
        department = this[AuthorApplicationTable.department],
        motivation = this[AuthorApplicationTable.motivation],
        reviewedBy = this[AuthorApplicationTable.reviewedBy]?.value,
        reviewedAt = this[AuthorApplicationTable.reviewedAt],
        rejectionReason = this[AuthorApplicationTable.rejectionReason],
        createdAt = this[AuthorApplicationTable.createdAt],
        version = this[AuthorApplicationTable.version]
    )

data class PageResult<T>(
    val content: List<T>,
    val page: Int,
    val size: Int,
    val totalElements: Long,
) {
    val totalPages: Int
        get() = kotlin.math.ceil(
            totalElements.toDouble() / size
        ).toInt()
}
