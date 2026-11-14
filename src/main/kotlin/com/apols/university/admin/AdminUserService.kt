package com.apols.university.admin

import com.apols.university.audit.AuditService
import com.apols.university.common.error.ApiException
import com.apols.university.common.error.ErrorCode
import com.apols.university.common.web.PageResponse
import com.apols.university.security.UserPrincipal
import com.apols.university.user.Role
import com.apols.university.user.UserRepository
import com.apols.university.user.UserStatus
import com.apols.university.user.dto.AdminUserResponse
import com.apols.university.user.dto.Page
import com.apols.university.user.dto.User
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Service
class AdminUserService(
    private val userRepository: UserRepository,
    private val auditService: AuditService,
) {
    @Transactional(readOnly = true)
    fun list(
        q: String?,
        role: Role?,
        status: UserStatus?,
        page: Int,
        size: Int,
    ): PageResponse<AdminUserResponse> {
        val result = userRepository.search(q?.trim()?.takeIf { it.isNotEmpty() }, role, status, size = size, page = page)
        val final = Page(
            content = result.content.map { toResponse(it) },
            page = result.page,
            totalElements = result.totalElements,
            size = result.size,
        )
        return PageResponse.of(final)
    }

    @Transactional(readOnly = true)
    fun get(userId: UUID): AdminUserResponse =
        toResponse(userRepository.findById(userId) ?: throw ApiException(ErrorCode.NOT_FOUND, "User not found."))

    @Transactional
    fun updateStatus(admin: UserPrincipal, userId: UUID, status: UserStatus): AdminUserResponse {
        val target = find(userId)
        if (target.id == admin.id && status != UserStatus.ACTIVE) {
            throw ApiException(ErrorCode.CONFLICT, "You cannot suspend your own administrator account.")
        }
        if (status == UserStatus.DELETED) {
            throw ApiException(ErrorCode.BAD_REQUEST, "Use the account deletion flow instead.")
        }
        if (target.role == Role.ADMIN && status != UserStatus.ACTIVE &&
            userRepository.countByRole(Role.ADMIN) <= 1
        ) {
            throw ApiException(ErrorCode.CONFLICT, "The last administrator cannot be suspended.")
        }

        userRepository.update(target.copy(status = status))
        if (status != UserStatus.ACTIVE) {
            auditService.record(
                actor = actingUser(admin),
                action = "USER_SUSPENDED",
                entityType = "USER",
                entityId = target.id,
            )
        } else {
            auditService.record(
                actor = actingUser(admin),
                action = "USER_REACTIVATED",
                entityType = "USER",
                entityId = target.id,
            )
        }
        return toResponse(target)
    }

    @Transactional
    fun updateRole(admin: UserPrincipal, userId: UUID, role: Role): AdminUserResponse {
        val target = find(userId)
        if (target.id == admin.id) {
            throw ApiException(ErrorCode.CONFLICT, "You cannot change your own role.")
        }
        if (target.role == Role.ADMIN && role != Role.ADMIN &&
            userRepository.countByRole(Role.ADMIN) <= 1
        ) {
            throw ApiException(ErrorCode.CONFLICT, "The last administrator cannot be demoted.")
        }
        if (role == Role.ADMIN && !target.emailVerified) {
            throw ApiException(ErrorCode.BAD_REQUEST, "Verify the user's email before granting admin access.")
        }
        val previous = target.role
        userRepository.update(target.copy(role = role))
        auditService.record(
            actor = actingUser(admin),
            action = "USER_ROLE_CHANGED",
            entityType = "USER",
            entityId = target.id,
            details = mapOf("from" to previous.name, "to" to role.name),
        )
        return toResponse(target)
    }

    private fun find(userId: UUID): User = userRepository.findById(userId) ?: throw ApiException(ErrorCode.NOT_FOUND, "User not found.")

    private fun actingUser(principal: UserPrincipal): User = userRepository.findById(principal.id) ?: throw ApiException(ErrorCode.UNAUTHORIZED)

    private fun toResponse(user: User): AdminUserResponse = AdminUserResponse(
        id = user.id,
        fullName = user.fullName,
        email = user.email,
        phone = user.phone,
        university = user.university,
        role = user.role,
        status = user.status,
        emailVerified = user.emailVerified,
        createdAt = user.createdAt,
        lastLoginAt = user.lastLoginAt,
    )
}
