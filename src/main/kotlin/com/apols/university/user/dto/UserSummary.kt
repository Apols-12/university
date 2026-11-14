package com.apols.university.user.dto

import com.apols.university.user.Role
import com.apols.university.user.UserTable
import org.jetbrains.exposed.v1.core.ResultRow
import java.util.UUID

data class UserSummary(
    val id: UUID,
    val fullName: String,
    val email: String,
    val role: Role,
    val emailVerified: Boolean,
    val avatarUrl: String? = null,
) {
    companion object {
        fun from(user: User): UserSummary = UserSummary(
            id = user.id!!,
            fullName = user.fullName,
            email = user.email,
            role = user.role,
            emailVerified = user.emailVerified,
        )
    }
}

fun ResultRow.toUserSummary(): UserSummary = UserSummary(
    id = this[UserTable.id].value,
    fullName = this[UserTable.fullName],
    email = this[UserTable.email],
    role = this[UserTable.role],
    emailVerified = this[UserTable.emailVerified],
)


