package com.apols.university.user.dto

import com.apols.university.common.error.ApiException
import com.apols.university.document.storage.S3StorageService
import com.apols.university.user.Role
import com.apols.university.user.UserStatus
import com.apols.university.user.UserTable
import jakarta.validation.constraints.Email
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size
import org.jetbrains.exposed.v1.core.ResultRow
import java.time.Instant
import java.util.UUID

data class ProfileResponse(
    val id: UUID,
    val fullName: String,
    val email: String,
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
    val pendingEmail: String?,
    val createdAt: Instant,
)

fun ResultRow.toProfile(): ProfileResponse {
    val avatarUrl = this[UserTable.avatarUrl]?.let { key ->
        ""
    }
    return ProfileResponse(
        id = this[UserTable.id].value,
        fullName = this[UserTable.fullName],
        email = this[UserTable.email],
        phone = this[UserTable.phone],
        university = this[UserTable.university],
        faculty = this[UserTable.faculty],
        department = this[UserTable.department],
        level = this[UserTable.level],
        bio = this[UserTable.bio],
        avatarUrl = avatarUrl,
        role = this[UserTable.role],
        status = this[UserTable.status],
        emailVerified = this[UserTable.emailVerified],
        pendingEmail = this[UserTable.pending_email],
        createdAt = this[UserTable.createdAt],
    )
}

data class UpdateProfileRequest(
    @field:Size(min = 2, max = 120)
    val fullName: String? = null,

    @field:Pattern(
        regexp = "^\\+237[6-9]\\d{8}$",
        message = "Phone number must be a Cameroonian number in the form +2376XXXXXXXX.",
    )
    val phone: String? = null,

    @field:Size(min = 2, max = 160)
    val university: String? = null,

    @field:Size(min = 2, max = 160)
    val faculty: String? = null,

    @field:Size(min = 2, max = 160)
    val department: String? = null,

    @field:Min(100)
    @field:Max(700)
    val level: Int? = null,

    @field:Size(max = 1000)
    val bio: String? = null,
)

data class ChangeEmailRequest(
    @field:NotBlank
    @field:Email
    @field:Size(max = 320)
    val newEmail: String,

    @field:NotBlank
    @field:Size(max = 128)
    val password: String,
)

data class DeleteAccountRequest(
    @field:NotBlank
    @field:Size(max = 128)
    val password: String,
)

data class AvatarResponse(
    val avatarUrl: String,
)

data class AdminUserResponse(
    val id: UUID,
    val fullName: String,
    val email: String,
    val phone: String?,
    val university: String?,
    val role: Role,
    val status: UserStatus,
    val emailVerified: Boolean,
    val createdAt: Instant,
    val lastLoginAt: Instant?,
)

data class UpdateUserStatusRequest(
    @field:NotNull
    val status: UserStatus,
)

data class UpdateUserRoleRequest(
    @field:NotNull
    val role: Role,
)
