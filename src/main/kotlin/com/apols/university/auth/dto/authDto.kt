package com.apols.university.auth.dto

import com.apols.university.auth.RefreshTokenTable
import com.apols.university.auth.VerificationTokenTable
import com.apols.university.auth.VerificationTokenType
import org.jetbrains.exposed.v1.core.ResultRow
import java.time.Instant
import java.util.UUID

data class RefreshToken(
    val id: UUID? = null,

    val userId: UUID,

    val tokenHash: String,

    val familyId: UUID,

    val expiresAt: Instant? = null,

    val revokedAt: Instant? = null,

    val replacedByTokenId: UUID? = null,

    val userAgent: String? = null,

    val ipAddress: String? = null,

    val version: Long = 0,
)

data class VerificationToken(
    val id: UUID? = null,

    val userId: UUID,

    val type: VerificationTokenType,

    val tokenHash: String,

    val expiresAt: Instant,

    val usedAt: Instant? = null,
    val createdAt: Instant? = null,
)


fun ResultRow.toRefreshToken() = RefreshToken(
    id = this[RefreshTokenTable.id].value,
    userId = this[RefreshTokenTable.userId].value,
    tokenHash = this[RefreshTokenTable.tokenHash],
    familyId = this[RefreshTokenTable.familyId],
    expiresAt = this[RefreshTokenTable.expiresAt],
    revokedAt = this[RefreshTokenTable.revokedAt],
    replacedByTokenId = this[RefreshTokenTable.replacedByTokenId],
    userAgent = this[RefreshTokenTable.userAgent],
    ipAddress = this[RefreshTokenTable.ipAddress],
    version = this[RefreshTokenTable.version]
)


fun ResultRow.toVerificationToken() =
    VerificationToken(
        id = this[VerificationTokenTable.id].value,
        userId = this[VerificationTokenTable.userId].value,
        type = this[VerificationTokenTable.type],
        tokenHash = this[VerificationTokenTable.tokenHash],
        expiresAt = this[VerificationTokenTable.expiresAt],
        usedAt = this[VerificationTokenTable.usedAt],
        createdAt = this[VerificationTokenTable.createdAt],
    )