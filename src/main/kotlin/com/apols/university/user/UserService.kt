package com.apols.university.user

import com.apols.university.audit.AuditService
import com.apols.university.common.error.ApiException
import com.apols.university.common.error.ErrorCode
import com.apols.university.config.AppProperties
import com.apols.university.document.storage.S3StorageService
import com.apols.university.user.dto.AvatarResponse
import com.apols.university.user.dto.ProfileResponse
import com.apols.university.user.dto.UpdateProfileRequest
import com.apols.university.user.dto.User
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.multipart.MultipartFile
import java.util.UUID

@Service
class UserService(
    private val userRepository: UserRepository,
    private val storage: S3StorageService,
    private val imageService: ImageService,
    private val auditService: AuditService,
    private val properties: AppProperties,
) {
    @Transactional(readOnly = true)
    fun getProfile(userId: UUID): ProfileResponse {
        val user = findUser(userId)
        return toProfile(user)
    }

    @Transactional
    fun updateProfile(userId: UUID, request: UpdateProfileRequest): ProfileResponse {
        val user = findUser(userId)

        userRepository.update(user.copy(
            fullName = request.fullName?.trim() ?: user.fullName,
            phone = request.phone?.trim() ?: user.phone,
            university = request.university?.trim() ?: user.university,
            faculty = request.faculty?.trim() ?: user.faculty,
            department = request.department?.trim() ?: user.department,
            level = request.level ?: user.level,
            bio = request.bio?.trim() ?: user.bio
        ))
        auditService.record(
            actor = user,
            action = "PROFILE_UPDATED",
            entityType = "USER",
            entityId = user.id,
        )
        return toProfile(user)
    }

    @Transactional
    fun uploadAvatar(userId: UUID, file: MultipartFile): AvatarResponse {
        val user = findUser(userId)
        if (file.isEmpty) throw ApiException(ErrorCode.BAD_REQUEST, "Attach an image.")
        val bytes = try {
            file.bytes
        } catch (ex: Exception) {
            ex.printStackTrace()
            throw ApiException(ErrorCode.BAD_REQUEST, "Could not read the uploaded image.")
        }
        val avatar = imageService.sanitizeAvatar(bytes)
        val key = storage.avatarKey(user.id!!)
        storage.put(key, avatar.bytes, avatar.contentType)
        userRepository.update(user.copy(avatarUrl = key))
        return AvatarResponse(
            avatarUrl = storage.presignGet(
                key = key,
                fileName = "avatar.jpg",
                contentType = avatar.contentType,
                inline = true,
                ttl = properties.storage.presignTtl,
            ),
        )
    }

    fun toProfile(user: User): ProfileResponse {
        val avatarUrl = user.avatarUrl?.let { key ->
            try {
                storage.presignGet(
                    key = key,
                    fileName = "avatar.jpg",
                    contentType = "image/jpeg",
                    inline = true,
                    ttl = properties.storage.presignTtl,
                )
            } catch (ex: ApiException) {
                ex.printStackTrace()
                null
            }
        }
        return ProfileResponse(
            id = user.id!!,
            fullName = user.fullName,
            email = user.email,
            phone = user.phone,
            university = user.university,
            faculty = user.faculty,
            department = user.department,
            level = user.level,
            bio = user.bio,
            avatarUrl = avatarUrl,
            role = user.role,
            status = user.status,
            emailVerified = user.emailVerified,
            pendingEmail = user.pendingEmail,
            createdAt = user.createdAt,
        )
    }

    private fun findUser(userId: UUID): User = userRepository.findById(userId) ?: throw ApiException(ErrorCode.UNAUTHORIZED)
}
