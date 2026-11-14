package com.apols.university.bootstrap

import com.apols.university.auth.RefreshTokenRepository
import com.apols.university.auth.VerificationTokenRepository
import org.slf4j.LoggerFactory
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.Instant

@Component
class TokenCleanupJob(
    private val refreshTokenRepository: RefreshTokenRepository,
    private val verificationTokenRepository: VerificationTokenRepository,
    private val clock: Clock,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    @Scheduled(fixedDelay = 21_600_000, initialDelay = 300_000)
    @Transactional
    fun cleanup() {
        val now = Instant.now(clock)
        val refresh = refreshTokenRepository.deleteExpired(now.minusSeconds(86_400))
        val verification = verificationTokenRepository.deleteExpired(now.minusSeconds(86_400))
        if (refresh > 0 || verification > 0) {
            log.info("Removed {} expired refresh tokens and {} verification tokens", refresh, verification)
        }
    }
}
