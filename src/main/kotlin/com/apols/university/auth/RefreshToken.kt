package com.apols.university.auth

import com.apols.university.user.UserTable
import org.jetbrains.exposed.v1.core.dao.id.java.UUIDTable
import org.jetbrains.exposed.v1.core.java.javaUUID
import org.jetbrains.exposed.v1.javatime.timestamp
import java.time.Instant
import java.util.UUID

object RefreshTokenTable: UUIDTable("refresh_token") {
    val userId = reference("user_id", UserTable)
    val tokenHash = varchar("token_hash", 64).uniqueIndex()
    val familyId = javaUUID("family_id").clientDefault { UUID.randomUUID() }
    val expiresAt = timestamp("expires_at").nullable()
    val revokedAt = timestamp("revoked_at").nullable()
    val replacedByTokenId = javaUUID("replaced_token_id").nullable()
    val userAgent = varchar("user_agent", 512).nullable()
    val ipAddress = varchar("ip_address", 565).nullable()
    val version = long("version").clientDefault { 0L }
}