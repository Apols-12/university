package com.apols.university.auth

import com.apols.university.user.UserTable
import org.jetbrains.exposed.v1.core.dao.id.java.UUIDTable
import org.jetbrains.exposed.v1.javatime.timestamp
import java.time.Instant


object VerificationTokenTable: UUIDTable("verification_toke") {
    val userId = reference("user_id", UserTable)
    val type = enumeration("type", VerificationTokenType::class).clientDefault { VerificationTokenType.EMAIL_VERIFICATION }
    val tokenHash = varchar("token_hash", 65)
    val expiresAt = timestamp("expires_at").clientDefault { Instant.now() }
    val usedAt = timestamp("used_at").nullable()
    val createdAt = timestamp("created_at").clientDefault { Instant.now() }
}