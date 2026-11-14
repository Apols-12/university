package com.apols.university.user.dto

import com.apols.university.user.Role
import com.apols.university.user.UserStatus
import com.apols.university.user.UserTable
import org.jetbrains.exposed.v1.core.ResultRow
import java.time.Instant
import java.util.UUID
import kotlin.math.ceil

data class UserEntity(
    val id: UUID,
    val email: String,
    val passwordHash: String,
    val fullName: String,
    val phone: String?,
    val university: String?,
    val faculty: String?,
    val department: String?,
    val level: Int?,
    val bio: String?,
    val avatarUrl: String?,
    val role: Role,
    val status: UserStatus,
    val emailVerified: Boolean,
    val emailVerifiedAt: Instant?,
    val pendingEmail: String?,
    val failedLoginAttempts: Int,
    val lockedUntil: Instant?,
    val lastLoginAt: Instant?,
    val createdAt: Instant,
    val version: Long,
)

data class User(
    val id: UUID,
    val email: String,
    val passwordHash: String,
    val fullName: String,

    val phone: String?,
    val university: String?,
    val faculty: String?,
    val department: String?,
    val level: Int?,

    val bio: String?,
    val avatarUrl: String?,

    val role: Role,
    val status: UserStatus = UserStatus.ACTIVE,

    val emailVerified: Boolean = false,
    val emailVerifiedAt: Instant? = null,
    val pendingEmail: String? = null,

    val failedLoginAttempts: Int = 0,
    val lockedUntil: Instant? = null,

    val lastLoginAt: Instant? = null,

    val createdAt: Instant = Instant.now(),

    val version: Long = 0,
)

data class Page<T>(
    val content: List<T>,
    val page: Int,
    val size: Int,
    val totalElements: Long,
) {
    val totalPages: Int
        get() = ceil(totalElements.toDouble() / size).toInt()
}

fun ResultRow.toUser() = User(
    id = this[UserTable.id].value,
    email = this[UserTable.email],
    passwordHash = this[UserTable.passwordHash],
    fullName = this[UserTable.fullName],
    phone = this[UserTable.phone],
    university = this[UserTable.university],
    faculty = this[UserTable.faculty],
    department = this[UserTable.department],
    level = this[UserTable.level],
    bio = this[UserTable.bio],
    avatarUrl = this[UserTable.avatarUrl],
    role = this[UserTable.role],
    status = this[UserTable.status],
    emailVerified = this[UserTable.emailVerified],
    emailVerifiedAt = this[UserTable.emailVerifiedAt],
    pendingEmail = this[UserTable.pending_email],
    failedLoginAttempts = this[UserTable.failedLoginAttempts],
    lockedUntil = this[UserTable.lockedUntil],
    lastLoginAt = this[UserTable.lastLoginAt],
    createdAt = this[UserTable.createdAt],
    version = this[UserTable.version],
)