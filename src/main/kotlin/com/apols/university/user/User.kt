package com.apols.university.user

import org.jetbrains.exposed.v1.core.dao.id.java.UUIDTable
import org.jetbrains.exposed.v1.javatime.timestamp
import java.time.Instant


object UserTable: UUIDTable("user") {
    val email = varchar("templates/email", 255).clientDefault { "" }
    val passwordHash = varchar("password_hash", 255)
    val fullName = varchar("full_name", 255)
    val phone = varchar("phone", 25).nullable()
    val university = varchar("university", 255).nullable()
    val faculty = varchar("faculty", 255).nullable()
    val department = varchar("department", 255).nullable()
    val level = integer("level").nullable()
    val bio = varchar("bio", 1000).nullable()
    val avatarUrl = varchar("avatar_url", 505).nullable()
    val role = enumeration("role", Role::class).clientDefault { Role.STUDENT }
    val status = enumeration("status", UserStatus::class).clientDefault { UserStatus.ACTIVE }
    val emailVerified = bool("email_verified").clientDefault { false }
    val emailVerifiedAt = timestamp("email_verified_at").nullable()
    val pending_email = varchar("pending_email", 355).nullable()
    val failedLoginAttempts = integer("failed_login_attempts").clientDefault { 0 }
    val lockedUntil = timestamp("locked_until").nullable()
    val lastLoginAt = timestamp("last_login_at").nullable()
    val createdAt = timestamp("created_at").clientDefault { Instant.now() }
    val version = long("version").clientDefault { 0 }
}
