package com.apols.university.auth

import com.apols.university.auth.VerificationTokenTable.usedAt
import com.apols.university.auth.dto.VerificationToken
import com.apols.university.auth.dto.toVerificationToken
import com.apols.university.user.UserTable
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.dao.id.EntityID
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.isNull
import org.jetbrains.exposed.v1.core.less
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update
import org.springframework.stereotype.Repository
import java.time.Instant
import java.util.UUID

interface VerificationTokenRepository {

    fun save(
        token: VerificationToken,
    ): VerificationToken

    fun update(token: VerificationToken): VerificationToken

    fun findById(
        id: UUID,
    ): VerificationToken?

    fun findByTokenHash(
        tokenHash: String,
    ): VerificationToken?

    fun findByTokenHashForUpdate(
        tokenHash: String,
    ): VerificationToken?

    fun invalidateActive(
        userId: UUID,
        type: VerificationTokenType,
        now: Instant,
    ): Int

    fun findLatestActiveToken(
        userId: UUID,
        type: VerificationTokenType,
    ): VerificationToken?

    fun markUsed(
        tokenId: UUID,
        now: Instant,
    ): Boolean

    fun deleteExpired(
        cutoff: Instant,
    ): Int
}

@Repository
class VerificationTokenRepositoryImpl : VerificationTokenRepository {

    override fun save(
        token: VerificationToken,
    ): VerificationToken =
        transaction {
            val id = VerificationTokenTable.insert {
                it[userId] = EntityID(
                    token.userId,
                    UserTable,
                )
                it[type] = token.type
                it[tokenHash] = token.tokenHash
                it[expiresAt] = token.expiresAt
                it[usedAt] = token.usedAt
            }[VerificationTokenTable.id].value
            VerificationTokenTable.selectAll().where { VerificationTokenTable.id eq id }.single().toVerificationToken()
        }

    override fun update(token: VerificationToken): VerificationToken = transaction {
        VerificationTokenTable.update({
            VerificationTokenTable.id.eq(token.userId)
        }) {
            it[userId] = EntityID(
                token.userId,
                UserTable,
            )
            it[type] = token.type
            it[tokenHash] = token.tokenHash
            it[expiresAt] = token.expiresAt
            it[usedAt] = token.usedAt
        }
        token
    }

    override fun findById(
        id: UUID,
    ): VerificationToken? =
        transaction {

            VerificationTokenTable
                .selectAll()
                .where {
                    VerificationTokenTable.id eq id
                }
                .singleOrNull()
                ?.toVerificationToken()
        }

    override fun findByTokenHash(
        tokenHash: String,
    ): VerificationToken? =
        transaction {

            VerificationTokenTable
                .selectAll()
                .where {
                    VerificationTokenTable.tokenHash eq tokenHash
                }
                .singleOrNull()
                ?.toVerificationToken()
        }

    override fun findByTokenHashForUpdate(
        tokenHash: String,
    ): VerificationToken? =
        transaction {

            VerificationTokenTable
                .selectAll()
                .where {
                    VerificationTokenTable.tokenHash eq tokenHash
                }
                .forUpdate()
                .singleOrNull()
                ?.toVerificationToken()
        }

    override fun invalidateActive(
        userId: UUID,
        type: VerificationTokenType,
        now: Instant,
    ): Int =
        transaction {

            VerificationTokenTable.update(
                where = {
                    (VerificationTokenTable.userId eq userId) and
                            (VerificationTokenTable.type eq type) and
                            usedAt.isNull()
                }
            ) {
                it[usedAt] = now
            }
        }

    override fun findLatestActiveToken(
        userId: UUID,
        type: VerificationTokenType,
    ): VerificationToken? =
        transaction {

            VerificationTokenTable
                .selectAll()
                .where {
                    (VerificationTokenTable.userId eq userId) and
                            (VerificationTokenTable.type eq type) and
                            usedAt.isNull()
                }
                .orderBy(
                    VerificationTokenTable.createdAt,
                    SortOrder.DESC,
                )
                .limit(1)
                .singleOrNull()
                ?.toVerificationToken()
        }

    override fun markUsed(
        tokenId: UUID,
        now: Instant,
    ): Boolean =
        transaction {

            VerificationTokenTable.update(
                where = {
                    (VerificationTokenTable.id eq tokenId) and
                            usedAt.isNull()
                }
            ) {
                it[usedAt] = now
            } == 1
        }

    override fun deleteExpired(
        cutoff: Instant,
    ): Int =
        transaction {

            VerificationTokenTable.deleteWhere {
                expiresAt less cutoff
            }
        }
}