package com.apols.university.bootstrap

import com.apols.university.config.AppProperties
import com.apols.university.user.Role
import com.apols.university.user.UserRepository
import com.apols.university.user.UserStatus
import com.apols.university.user.dto.User
import org.slf4j.LoggerFactory
import org.springframework.boot.ApplicationArguments
import org.springframework.boot.ApplicationRunner
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.util.UUID

@Component
class AdminSeeder(
    private val properties: AppProperties,
    private val userRepository: UserRepository,
    private val passwordEncoder: PasswordEncoder,
) : ApplicationRunner {
    private val log = LoggerFactory.getLogger(javaClass)

    @Transactional
    override fun run(args: ApplicationArguments) {
        val config = properties.bootstrapAdmin
        if (config.email.isBlank() && config.password.isBlank()) {
            if (userRepository.countByRole(Role.ADMIN) == 0L) {
                log.warn("No administrator exists. Set BOOTSTRAP_ADMIN_EMAIL and BOOTSTRAP_ADMIN_PASSWORD once.")
            }
            return
        }
        if (config.email.isBlank() || config.password.isBlank()) {
            throw IllegalStateException("Both BOOTSTRAP_ADMIN_EMAIL and BOOTSTRAP_ADMIN_PASSWORD must be set.")
        }
        if (config.password.length < 10) {
            throw IllegalStateException("BOOTSTRAP_ADMIN_PASSWORD must be at least 10 characters.")
        }
        if (userRepository.countByRole(Role.ADMIN) > 0) return

        val email = config.email.trim().lowercase()
        if (userRepository.findByEmailIgnoreCase(email) != null) {
            log.warn("Bootstrap admin email {} already belongs to a non-admin account; refusing to promote it.", email)
            return
        }
        val admin = User(
            id = UUID.randomUUID(),
            email = email,
            fullName = config.fullName.trim().ifBlank { "Platform Admin" },
            passwordHash = passwordEncoder.encode(config.password) ?: "",
            role = Role.ADMIN,
            status = UserStatus.ACTIVE,
            emailVerified = true,
            createdAt = Instant.now(),
            emailVerifiedAt = Instant.now(),
            phone = "TODO",
            university = "TODO",
            faculty = "TODO",
            department = "TODO",
            level = 1,
            bio = "TODO",
            avatarUrl = "TODO",
            pendingEmail = "TODO",
            failedLoginAttempts = 0,
            version = 0
        )
        userRepository.save(admin)
        log.info("Bootstrap administrator {} created. Remove the bootstrap password from the environment.", email)
    }
}
