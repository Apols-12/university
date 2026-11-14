package com.apols.university.author

import com.apols.university.audit.AuditService
import com.apols.university.author.dto.AuthorApplication
import com.apols.university.author.dto.AuthorApplicationRequest
import com.apols.university.author.dto.AuthorApplicationResponse
import com.apols.university.common.error.ApiException
import com.apols.university.common.error.ConflictException
import com.apols.university.common.error.ErrorCode
import com.apols.university.common.error.NotFoundException
import com.apols.university.common.web.PageResponse
import com.apols.university.config.AppProperties
import com.apols.university.email.EmailOutboxService
import com.apols.university.security.UserPrincipal
import com.apols.university.user.Role
import com.apols.university.user.UserRepository
import com.apols.university.user.UserStatus
import com.apols.university.user.dto.Page
import com.apols.university.user.dto.User
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.Instant
import java.util.UUID

@Service
class AuthorApplicationService(
    private val repository: AuthorApplicationRepository,
    private val userRepository: UserRepository,
    private val emailOutbox: EmailOutboxService,
    private val auditService: AuditService,
    private val properties: AppProperties,
    private val clock: Clock,
) {
    @Transactional
    fun apply(principal: UserPrincipal, request: AuthorApplicationRequest): AuthorApplicationResponse {
        val user = userRepository.findById(principal.id) ?: throw ApiException(ErrorCode.UNAUTHORIZED)
        if (user.status != UserStatus.ACTIVE) throw ApiException(ErrorCode.ACCOUNT_DISABLED)
        if (!user.emailVerified) throw ApiException(ErrorCode.EMAIL_NOT_VERIFIED)
        if (user.role == Role.AUTHOR || user.role == Role.ADMIN) {
            throw ConflictException("You are already an author.")
        }
        if (repository.existsByUserIdAndStatus(user.id, AuthorApplicationStatus.PENDING)) {
            throw ConflictException("You already have an application awaiting review.")
        }
        val application = AuthorApplication(
           userId = user.id,
            university = request.university,
            department = request.department,
            motivation = request.motivation,
            status = AuthorApplicationStatus.PENDING
        )

        repository.save(application)
        auditService.record(
            actor = user,
            action = "AUTHOR_APPLICATION_SUBMITTED",
            entityType = "AUTHOR_APPLICATION",
            entityId = application.id,
        )
        return toResponse(application)
    }

    @Transactional(readOnly = true)
    fun mine(principal: UserPrincipal): AuthorApplicationResponse? =
        repository.findFirstByUserIdOrderByCreatedAtDesc(principal.id)?.let(::toResponse)

    @Transactional(readOnly = true)
    fun adminList(status: AuthorApplicationStatus, page: Int, size: Int): PageResponse<AuthorApplicationResponse> {
        val result = repository.findByStatus(status, size = size, page = page)
        val final = Page(
            content = result.content.map { toResponse(it) },
            page = page,
            size = result.size,
            totalElements = result.totalElements,
        )
        return PageResponse.of(final)
    }

    @Transactional
    fun approve(admin: UserPrincipal, applicationId: UUID): AuthorApplicationResponse {
        val application = repository.findByIdForUpdate(applicationId)
            ?: throw NotFoundException("Application not found.")
        if (application.status != AuthorApplicationStatus.PENDING) {
            throw ConflictException("This application has already been reviewed.")
        }
        val reviewer = actingUser(admin)
        val applicant = userRepository.findById(application.userId) ?: throw NotFoundException("Applicant not found.")
        if (applicant.status != UserStatus.ACTIVE) {
            throw ConflictException("The applicant's account is not active.")
        }
        if (!applicant.emailVerified) {
            throw ConflictException("The applicant has not verified their email address.")
        }
        userRepository.update(applicant.copy(role = Role.AUTHOR))
        repository.update(application.copy(status = AuthorApplicationStatus.APPROVED, reviewedBy = reviewer.id, reviewedAt = Instant.now(clock)))
        emailOutbox.enqueue(
            toEmail = applicant.email,
            subject = "You are now a KamerPapers author",
            template = "templates/email/author-approved",
            variables = mapOf(
                "fullName" to applicant.fullName,
                "dashboardUrl" to "${properties.frontendUrl.trimEnd('/')}/author/documents",
            ),
        )
        auditService.record(
            actor = reviewer,
            action = "AUTHOR_APPLICATION_APPROVED",
            entityType = "AUTHOR_APPLICATION",
            entityId = application.id,
        )
        return toResponse(application)
    }

    @Transactional
    fun reject(admin: UserPrincipal, applicationId: UUID, reason: String): AuthorApplicationResponse {
        val application = repository.findByIdForUpdate(applicationId)
            ?: throw NotFoundException("Application not found.")
        if (application.status != AuthorApplicationStatus.PENDING) {
            throw ConflictException("This application has already been reviewed.")
        }
        val reviewer = actingUser(admin)

        repository.update(application.copy(status = AuthorApplicationStatus.REJECTED, reviewedBy = reviewer.id, reviewedAt = Instant.now(clock), rejectionReason = reason.trim()))
        userRepository.findById(application.userId)?.let { applicant ->
            emailOutbox.enqueue(
                toEmail = applicant.email,
                subject = "Your KamerPapers author application",
                template = "templates/email/author-rejected",
                variables = mapOf(
                    "fullName" to applicant.fullName,
                    "reason" to reason.trim(),
                ),
            )
        }
        auditService.record(
            actor = reviewer,
            action = "AUTHOR_APPLICATION_REJECTED",
            entityType = "AUTHOR_APPLICATION",
            entityId = application.id,
            details = mapOf("reason" to reason.trim()),
        )
        return toResponse(application)
    }

    private fun actingUser(principal: UserPrincipal): User =
        userRepository.findById(principal.id) ?: throw ApiException(ErrorCode.UNAUTHORIZED)

    private fun toResponse(application: AuthorApplication): AuthorApplicationResponse {
        val user = userRepository.findById(application.userId) ?: throw IllegalStateException("Application user is missing")
        return AuthorApplicationResponse(
            id = application.id!!,
            userId = user.id,
            userName = user.fullName,
            userEmail = user.email,
            status = application.status,
            university = application.university,
            department = application.department,
            motivation = application.motivation,
            rejectionReason = application.rejectionReason,
            createdAt = application.createdAt,
            reviewedAt = application.reviewedAt,
        )
    }
}
