package com.apols.university.auth

import com.apols.university.auth.dto.RefreshToken
import com.apols.university.auth.dto.toRefreshToken
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.isNull
import org.jetbrains.exposed.v1.core.less
import org.jetbrains.exposed.v1.core.plus
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update
import org.springframework.stereotype.Repository
import java.time.Instant
import java.util.UUID

interface RefreshTokenRepository {

    fun save(
        refreshToken: RefreshToken
    ): RefreshToken

    fun update(
        refreshToken: RefreshToken
    ): Boolean

    fun findById(
        id: UUID
    ): RefreshToken?

    fun findByTokenHash(
        tokenHash: String
    ): RefreshToken?

    fun findByTokenHashForUpdate(
        tokenHash: String
    ): RefreshToken?

    fun revokeFamily(
        familyId: UUID,
        now: Instant,
    ): Int

    fun revokeAllForUser(
        userId: UUID,
        now: Instant,
    ): Int

    fun deleteExpired(
        cutoff: Instant,
    ): Int
}


@Repository
class RefreshTokenRepositoryImpl : RefreshTokenRepository {

    override fun save(
        refreshToken: RefreshToken
    ): RefreshToken =
        transaction {
            val id = RefreshTokenTable.insert {
                it[userId] = refreshToken.userId

                it[tokenHash] = refreshToken.tokenHash

                it[familyId] = refreshToken.familyId

                it[expiresAt] = refreshToken.expiresAt

                it[revokedAt] = refreshToken.revokedAt

                it[replacedByTokenId] = refreshToken.replacedByTokenId

                it[userAgent] = refreshToken.userAgent

                it[ipAddress] = refreshToken.ipAddress

                it[version] = refreshToken.version
            }[RefreshTokenTable.id].value

            RefreshTokenTable.selectAll().where { RefreshTokenTable.id eq id }.single().toRefreshToken()
        }

    override fun update(
        refreshToken: RefreshToken
    ): Boolean =
        transaction {

            RefreshTokenTable.update(
                where = {
                    (RefreshTokenTable.id eq refreshToken.id) and
                            (RefreshTokenTable.version eq refreshToken.version)
                }
            ) {
                it[familyId] =
                    refreshToken.familyId

                it[expiresAt] =
                    refreshToken.expiresAt

                it[revokedAt] =
                    refreshToken.revokedAt

                it[replacedByTokenId] =
                    refreshToken.replacedByTokenId

                it[userAgent] =
                    refreshToken.userAgent

                it[ipAddress] =
                    refreshToken.ipAddress

                it[version] =
                    refreshToken.version + 1
            } == 1
        }

    override fun findById(
        id: UUID
    ): RefreshToken? =
        transaction {

            RefreshTokenTable
                .selectAll()
                .where {
                    RefreshTokenTable.id eq id
                }
                .singleOrNull()
                ?.toRefreshToken()
        }

    override fun findByTokenHash(
        tokenHash: String
    ): RefreshToken? =
        transaction {

            RefreshTokenTable
                .selectAll()
                .where {
                    RefreshTokenTable.tokenHash eq tokenHash
                }
                .singleOrNull()
                ?.toRefreshToken()
        }

    override fun findByTokenHashForUpdate(
        tokenHash: String
    ): RefreshToken? =
        transaction {

            RefreshTokenTable
                .selectAll()
                .where {
                    RefreshTokenTable.tokenHash eq tokenHash
                }
                .forUpdate()
                .singleOrNull()
                ?.toRefreshToken()
        }

    override fun revokeFamily(
        familyId: UUID,
        now: Instant,
    ): Int =
        transaction {

            RefreshTokenTable.update(
                where = {
                    (RefreshTokenTable.familyId eq familyId) and
                            RefreshTokenTable.revokedAt.isNull()
                }
            ) {
                it[revokedAt] = now
                it[version] = RefreshTokenTable.version + 1
            }
        }

    override fun revokeAllForUser(
        userId: UUID,
        now: Instant,
    ): Int =
        transaction {
            RefreshTokenTable.update(
                where = {
                    (RefreshTokenTable.userId eq userId) and
                            RefreshTokenTable.revokedAt.isNull()
                }
            ) {
                it[revokedAt] = now
                it[version] = RefreshTokenTable.version + 1
            }
        }

    override fun deleteExpired(
        cutoff: Instant,
    ): Int =
        transaction {
            RefreshTokenTable.deleteWhere {
                expiresAt less cutoff
            }
        }
}
