package com.apols.university.auth

import com.apols.university.audit.AuditService
import com.apols.university.auth.dto.AuthResponse
import com.apols.university.auth.dto.ChangePasswordRequest
import com.apols.university.auth.dto.LoginRequest
import com.apols.university.auth.dto.MessageResponse
import com.apols.university.auth.dto.RefreshToken
import com.apols.university.auth.dto.RegisterRequest
import com.apols.university.auth.dto.ResetPasswordRequest
import com.apols.university.auth.dto.VerificationToken
import com.apols.university.common.error.ApiException
import com.apols.university.common.error.ErrorCode
import com.apols.university.config.AppProperties
import com.apols.university.email.EmailOutboxService
import com.apols.university.security.JwtService
import com.apols.university.security.TokenHasher
import com.apols.university.user.Role
import com.apols.university.user.UserRepository
import com.apols.university.user.UserStatus
import com.apols.university.user.dto.ChangeEmailRequest
import com.apols.university.user.dto.User
import com.apols.university.user.dto.UserSummary
import org.slf4j.LoggerFactory
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.util.Locale
import java.util.UUID

@Service
class AuthService(
    private val userRepository: UserRepository,
    private val verificationTokenRepository: VerificationTokenRepository,
    private val refreshTokenRepository: RefreshTokenRepository,
    private val passwordEncoder: PasswordEncoder,
    private val jwtService: JwtService,
    private val tokenHasher: TokenHasher,
    private val emailOutbox: EmailOutboxService,
    private val auditService: AuditService,
    private val properties: AppProperties,
    private val clock: Clock,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    // Used to keep response timing roughly constant for unknown accounts.
    private val dummyPasswordHash: String? by lazy {
        passwordEncoder.encode("dummy-password-value-123")
    }

    @Transactional
    fun register(request: RegisterRequest, ipAddress: String?): MessageResponse {
        val email = normalizeEmail(request.email)
        val existing = userRepository.findByEmailIgnoreCase(email)
        if (existing != null) {
            if (existing.status == UserStatus.ACTIVE && !existing.emailVerified) {
                resendVerificationIfCooledDown(existing)
            }
            return MessageResponse(GENERIC_REGISTRATION_MESSAGE)
        }

        val user = User(
            id = UUID.randomUUID(),
            email = email,
            passwordHash = passwordEncoder.encode(request.password)!!,
            fullName = request.fullName.trim(),
            phone = request.phone?.trim(),
            university = request.university?.trim()?.takeIf { it.isNotEmpty() },
            department = request.department?.trim()?.takeIf { it.isNotEmpty() },
            faculty = request.faculty?.trim()?.takeIf { it.isNotEmpty() },
            level = request.level,
            bio = request.bio,
            avatarUrl = null,
            role = Role.STUDENT,
            status = UserStatus.ACTIVE,
            emailVerified = false
            )
        val userResponse = userRepository.save(user)

        issueVerification(
            user = userResponse,
            type = VerificationTokenType.EMAIL_VERIFICATION,
            toEmail = user.email,
            ttl = EMAIL_VERIFICATION_TTL,
            subject = "Verify your University papers email",
            template = "templates/email/verify-email",
            urlVariable = "verificationUrl",
            url = "${properties.baseUrl.trimEnd('/')}/api/v1/auth/verify-email?token=",
        )
        auditService.record(
            actor = user,
            action = "USER_REGISTERED",
            entityType = "USER",
            entityId = user.id,
            ipAddress = ipAddress,
        )
        return MessageResponse(GENERIC_REGISTRATION_MESSAGE)
    }

    @Transactional
    fun login(request: LoginRequest, ipAddress: String?, userAgent: String?): AuthResponse {
        val email = normalizeEmail(request.email)
        val now = Instant.now(clock)
        val user = userRepository.findByEmailIgnoreCase(email)
        if (user == null) {
            passwordEncoder.matches(request.password, dummyPasswordHash)
            throw ApiException(ErrorCode.INVALID_CREDENTIALS)
        }

        if (user.status != UserStatus.ACTIVE) {
            throw ApiException(ErrorCode.ACCOUNT_DISABLED)
        }

        if ((user.lockedUntil != null) && user.lockedUntil.isAfter(now)) {
            throw ApiException(
                ErrorCode.ACCOUNT_LOCKED,
                "Too many failed attempts. Try again at ${user.lockedUntil}.",
            )
        }

        if (!passwordEncoder.matches(request.password, user.passwordHash)) {
            userRepository.update(user.copy(failedLoginAttempts = user.failedLoginAttempts + 1 ))
            if (user.failedLoginAttempts >= properties.security.maxFailedLogins) {
                userRepository.update(user.copy(lockedUntil = now.plus(properties.security.lockDuration), failedLoginAttempts = 0))
            }

            auditService.record(
                actorId = user.id,
                actorEmail = user.email,
                action = "LOGIN_FAILED",
                entityType = "USER",
                entityId = user.id,
                ipAddress = ipAddress,
            )
            throw ApiException(ErrorCode.INVALID_CREDENTIALS)
        }
        userRepository.update(user.copy(failedLoginAttempts = 0, lockedUntil = null, lastLoginAt = now))
        auditService.record(
            actor = user,
            action = "LOGIN_SUCCEEDED",
            entityType = "USER",
            entityId = user.id,
            ipAddress = ipAddress,
        )
        return issueSession(user, familyId = UUID.randomUUID(), ipAddress = ipAddress, userAgent = userAgent).response
    }

    @Transactional(noRollbackFor = [TokenReuseException::class])
    fun refresh(rawToken: String, ipAddress: String?, userAgent: String?): AuthResponse {
        val now = Instant.now(clock)
        val existing = refreshTokenRepository.findByTokenHashForUpdate(tokenHasher.hash(rawToken))
            ?: throw ApiException(ErrorCode.TOKEN_INVALID)
        val user = userRepository.findById(existing.userId)

        if (existing.revokedAt != null) {
            // A rotated token being presented again means the token family leaked.
            refreshTokenRepository.revokeFamily(existing.familyId, now)
            auditService.record(
                actorId = user?.id,
                actorEmail = user?.email,
                action = "REFRESH_TOKEN_REUSE",
                entityType = "REFRESH_TOKEN",
                entityId = existing.id,
                ipAddress = ipAddress,
            )
            throw TokenReuseException()
        }
        existing.expiresAt?.isAfter(now)?.let {
            if (!it) {
                throw ApiException(ErrorCode.TOKEN_EXPIRED)
            }
        }
        user ?: throw ApiException(ErrorCode.TOKEN_INVALID)
        if (user.status != UserStatus.ACTIVE) {
            throw ApiException(ErrorCode.ACCOUNT_DISABLED)
        }

        val issued = issueSession(user, existing.familyId, ipAddress, userAgent)

        refreshTokenRepository.update(existing.copy(revokedAt = now, replacedByTokenId = issued.refreshTokenId))
        return issued.response
    }

    @Transactional
    fun logout(rawToken: String) {
        val existing = refreshTokenRepository.findByTokenHash(tokenHasher.hash(rawToken)) ?: return
        refreshTokenRepository.revokeFamily(existing.familyId, Instant.now(clock))
    }

    @Transactional
    fun verifyEmail(rawToken: String): MessageResponse {
        val now = Instant.now(clock)
        val token = verificationTokenRepository.findByTokenHashForUpdate(tokenHasher.hash(rawToken))
            ?: throw ApiException(ErrorCode.TOKEN_INVALID)
        if (token.usedAt != null) throw ApiException(ErrorCode.TOKEN_INVALID)
        if (!token.expiresAt.isAfter(now)) throw ApiException(ErrorCode.TOKEN_EXPIRED)
        if (token.type != VerificationTokenType.EMAIL_VERIFICATION && token.type != VerificationTokenType.EMAIL_CHANGE) {
            throw ApiException(ErrorCode.TOKEN_INVALID)
        }
        val user = userRepository.findById(token.userId) ?: throw ApiException(ErrorCode.TOKEN_INVALID)

        when (token.type) {
            VerificationTokenType.EMAIL_VERIFICATION -> {
                if (!user.emailVerified) {
                    userRepository.save(user.copy(emailVerified = true, emailVerifiedAt = now))
                }
            }

            VerificationTokenType.PASSWORD_RESET -> throw ApiException(ErrorCode.TOKEN_INVALID)

            VerificationTokenType.EMAIL_CHANGE -> {
                val pendingEmail = user.pendingEmail ?: throw ApiException(ErrorCode.TOKEN_INVALID)
                val other = userRepository.findByEmailIgnoreCase(pendingEmail)
                if (other != null && other.id != user.id) {
                    throw ApiException(ErrorCode.EMAIL_ALREADY_REGISTERED)
                }
                userRepository.update(user.copy(email = pendingEmail, emailVerified = true, emailVerifiedAt = now, pendingEmail = null))
                refreshTokenRepository.revokeAllForUser(user.id, now)
            }

        }

        verificationTokenRepository.update(token.copy(usedAt = now))
        auditService.record(
            actor = user,
            action = if (token.type == VerificationTokenType.EMAIL_CHANGE) "EMAIL_CHANGED" else "EMAIL_VERIFIED",
            entityType = "USER",
            entityId = user.id,
        )
        return MessageResponse("Your email address has been verified.")
    }

    @Transactional
    fun resendVerification(rawEmail: String): MessageResponse {
        val user = userRepository.findByEmailIgnoreCase(normalizeEmail(rawEmail))
        if (user != null && user.status == UserStatus.ACTIVE && !user.emailVerified) {
            resendVerificationIfCooledDown(user)
        }
        return MessageResponse("If the account needs verification, a new message has been sent.")
    }

    @Transactional
    fun forgotPassword(rawEmail: String): MessageResponse {
        val user = userRepository.findByEmailIgnoreCase(normalizeEmail(rawEmail))
        if (user != null && user.status == UserStatus.ACTIVE) {
            issueVerification(
                user = user,
                type = VerificationTokenType.PASSWORD_RESET,
                toEmail = user.email,
                ttl = PASSWORD_RESET_TTL,
                subject = "Reset your KamerPapers password",
                template = "templates/email/reset-password",
                urlVariable = "resetUrl",
                url = "${properties.frontendUrl.trimEnd('/')}/api/v1/auth/reset-password?token=",
                extraVariables = mapOf("expiresMinutes" to PASSWORD_RESET_TTL.toMinutes()),
            )
        }
        return MessageResponse("If the account exists, a password reset message has been sent.")
    }

    @Transactional
    fun resetPassword(request: ResetPasswordRequest): MessageResponse {
        val now = Instant.now(clock)
        val token = verificationTokenRepository.findByTokenHashForUpdate(tokenHasher.hash(request.token))
            ?: throw ApiException(ErrorCode.TOKEN_INVALID)
        if (token.type != VerificationTokenType.PASSWORD_RESET) throw ApiException(ErrorCode.TOKEN_INVALID)
        if (token.usedAt != null) throw ApiException(ErrorCode.TOKEN_INVALID)
        if (!token.expiresAt.isAfter(now)) throw ApiException(ErrorCode.TOKEN_EXPIRED)
        val user = userRepository.findById(token.userId) ?: throw ApiException(ErrorCode.TOKEN_INVALID)
        if (passwordEncoder.matches(request.newPassword, user.passwordHash)) {
            throw ApiException(ErrorCode.BAD_REQUEST, "Choose a password you have not used before.")
        }

        userRepository.update(user.copy(passwordHash = passwordEncoder.encode(request.newPassword) ?: "", failedLoginAttempts = 0, lockedUntil = null))

        verificationTokenRepository.update(token.copy(usedAt = now))
        refreshTokenRepository.revokeAllForUser(user.id, now)
        auditService.record(
            actorId = user.id,
            actorEmail = user.email,
            action = "PASSWORD_RESET",
            entityType = "USER",
            entityId = user.id,
        )
        return MessageResponse("Your password has been reset. Sign in with your new password.")
    }

    @Transactional
    fun requestEmailChange(userId: UUID, request: ChangeEmailRequest): MessageResponse {
        val user = userRepository.findById(userId) ?: throw ApiException(ErrorCode.UNAUTHORIZED)
        if (user.status != UserStatus.ACTIVE) throw ApiException(ErrorCode.ACCOUNT_DISABLED)
        if (!passwordEncoder.matches(request.password, user.passwordHash)) {
            throw ApiException(ErrorCode.INVALID_CREDENTIALS, "The current password is incorrect.")
        }
        val newEmail = normalizeEmail(request.newEmail)
        if (newEmail == user.email) {
            throw ApiException(ErrorCode.BAD_REQUEST, "That is already your email address.")
        }
        val other = userRepository.findByEmailIgnoreCase(newEmail)
        if (other != null && other.id != user.id) {
            throw ApiException(ErrorCode.EMAIL_ALREADY_REGISTERED)
        }

        userRepository.update(user.copy(email = newEmail))
        issueVerification(
            user = user,
            type = VerificationTokenType.EMAIL_CHANGE,
            toEmail = newEmail,
            ttl = EMAIL_VERIFICATION_TTL,
            subject = "Confirm your new KamerPapers email",
            template = "templates/email/verify-email-change",
            urlVariable = "verificationUrl",
            url = "${properties.frontendUrl.trimEnd('/')}/api/v1/auth/verify-email?token=",
        )
        auditService.record(
            actor = user,
            action = "EMAIL_CHANGE_REQUESTED",
            entityType = "USER",
            entityId = user.id,
            details = mapOf("newEmail" to newEmail),
        )
        return MessageResponse("Check the new inbox to confirm the change.")
    }

    @Transactional
    fun deleteAccount(userId: UUID, password: String) {
        val user = userRepository.findById(userId) ?: throw ApiException(ErrorCode.UNAUTHORIZED)
        if (!passwordEncoder.matches(password, user.passwordHash)) {
            throw ApiException(ErrorCode.INVALID_CREDENTIALS, "The password is incorrect.")
        }
        if (user.role == Role.ADMIN && userRepository.countByRole(Role.ADMIN) <= 1) {
            throw ApiException(ErrorCode.CONFLICT, "The last administrator cannot delete their account.")
        }
        val now = Instant.now(clock)
        val originalEmail = user.email
        val delete = user.copy(
            status = UserStatus.DELETED,
            email = "deleted-${user.id}@invalid.local",
            passwordHash = passwordEncoder.encode(tokenHasher.newToken()) ?: "",

            fullName = "Deleted account",
            phone = null,
            university = null,
            faculty = null,
            department = null ,
            level = null,
            bio = null,
            avatarUrl = null,
            emailVerified = false,
            emailVerifiedAt = null,
            pendingEmail = null ,
            failedLoginAttempts = 0 ,
            lockedUntil = null
        )

        userRepository.update(delete)
        refreshTokenRepository.revokeAllForUser(user.id, now)
        auditService.record(
            actorId = user.id,
            actorEmail = originalEmail,
            action = "ACCOUNT_DELETED",
            entityType = "USER",
            entityId = user.id,
        )
    }

    @Transactional
    fun changePassword(userId: UUID, request: ChangePasswordRequest): MessageResponse {
        val user = userRepository.findById(userId) ?: throw ApiException(ErrorCode.UNAUTHORIZED)
        if (!passwordEncoder.matches(request.currentPassword, user.passwordHash)) {
            throw ApiException(ErrorCode.INVALID_CREDENTIALS, "The current password is incorrect.")
        }
        if (passwordEncoder.matches(request.newPassword, user.passwordHash)) {
            throw ApiException(ErrorCode.BAD_REQUEST, "Choose a password you have not used before.")
        }
        userRepository.update(user.copy(passwordHash = passwordEncoder.encode(request.newPassword) ?: ""))
        refreshTokenRepository.revokeAllForUser(user.id, Instant.now(clock))
        auditService.record(
            actor = user,
            action = "PASSWORD_CHANGED",
            entityType = "USER",
            entityId = user.id,
        )
        return MessageResponse("Password changed. Existing sessions have been revoked.")
    }

    private fun issueVerification(
        user: User,
        type: VerificationTokenType,
        toEmail: String,
        ttl: Duration,
        subject: String,
        template: String,
        urlVariable: String,
        url: String,
        extraVariables: Map<String, Any?> = emptyMap(),
    ) {
        val now = Instant.now(clock)

        verificationTokenRepository.invalidateActive(user.id, type, now)
        val rawToken = tokenHasher.newToken()
        val token = VerificationToken(
            userId = user.id,
            type = type,
            tokenHash = tokenHasher.hash(rawToken),
            expiresAt = now.plus(ttl),
        )

        verificationTokenRepository.save(token)

        val variables = mutableMapOf<String, Any?>(
            "fullName" to user.fullName,
            urlVariable to "$url$rawToken",
            "expiresHours" to ttl.toHours(),
            "supportEmail" to properties.mail.from,
        )
        variables.putAll(extraVariables)
        emailOutbox.enqueue(toEmail, subject, template, variables)
    }

    private fun resendVerificationIfCooledDown(user: User) {
        val now = Instant.now(clock)
        val latest = verificationTokenRepository
            .findLatestActiveToken(
                user.id,
                VerificationTokenType.EMAIL_VERIFICATION,
            )
        if (latest != null && latest.createdAt!!.isAfter(now.minus(RESEND_COOLDOWN))) {
            return
        }
        issueVerification(
            user = user,
            type = VerificationTokenType.EMAIL_VERIFICATION,
            toEmail = user.email,
            ttl = EMAIL_VERIFICATION_TTL,
            subject = "Verify your KamerPapers email",
            template = "templates/email/verify-email",
            urlVariable = "verificationUrl",
            url = "${properties.baseUrl.trimEnd('/')}/api/v1/auth/verify-email?token=",
        )
    }

    private fun issueSession(
        user: User,
        familyId: UUID,
        ipAddress: String?,
        userAgent: String?,
    ): IssuedSession {
        val now = Instant.now(clock)
        val access = jwtService.issue(user)
        val rawRefresh = tokenHasher.newToken(48)
        val refresh = RefreshToken(
            userId = user.id,
            tokenHash = tokenHasher.hash(rawRefresh),
            familyId = familyId,
            expiresAt = now.plus(properties.security.refreshTokenTtl),
            ipAddress = ipAddress?.take(64),
            userAgent = userAgent?.take(64)
        )
        val refreshToken = refreshTokenRepository.save(refresh)
        return IssuedSession(
            response = AuthResponse(
                accessToken = access.token,
                refreshToken = rawRefresh,
                expiresInSeconds = access.expiresInSeconds,
                user = UserSummary.from(user),
            ),
            refreshTokenId = refreshToken.id!!,
        )
    }

    private data class IssuedSession(
        val response: AuthResponse,
        val refreshTokenId: UUID,
    )

    companion object {
        private const val GENERIC_REGISTRATION_MESSAGE =
            "If the address can be registered, a verification email is on its way."
        private val EMAIL_VERIFICATION_TTL: Duration = Duration.ofHours(24)
        private val PASSWORD_RESET_TTL: Duration = Duration.ofHours(1)
        private val RESEND_COOLDOWN: Duration = Duration.ofMinutes(1)

        fun normalizeEmail(email: String): String = email.trim().lowercase(Locale.ROOT)
    }
}
