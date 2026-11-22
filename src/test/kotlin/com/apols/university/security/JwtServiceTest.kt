package com.apols.university.security

import com.apols.university.common.error.ApiException
import com.apols.university.common.error.ErrorCode
import com.apols.university.config.AppProperties
import com.apols.university.user.Role
import com.apols.university.user.UserStatus
import com.apols.university.user.dto.User
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class JwtServiceTest {
    private val now = Instant.now()
    private val properties = AppProperties(
        security = AppProperties.Security(
            jwtSecret = "test-secret-that-is-long-enough-for-hs256-0123456789",
            accessTokenTtl = Duration.ofMinutes(15),
            issuer = "kamerpapers-test",
            audience = "kamerpapers-test-api",
            tokenPepper = "test-pepper",
        ),
    )

    private fun user(): User = User(
        email = "student@example.cm",
        passwordHash = "hash",
        fullName = "Test Student",
        role = Role.STUDENT,
        status = UserStatus.ACTIVE,
        emailVerified = true,
        id = UUID.randomUUID(),
        phone = "",
        university = "",
        faculty = "",
        department = "",
        level = 1,
        bio = "",
        avatarUrl = null
    )

    @Test
    fun `issues and parses an access token`() {
        val service = JwtService(properties, Clock.fixed(now, ZoneOffset.UTC))
        val student = user()
        val issued = service.issue(student)
        val claims = service.parse(issued.token)

        assertEquals(student.id, claims.userId)
        assertEquals("student@example.cm", claims.email)
        assertEquals(Role.STUDENT, claims.role)
        assertEquals(
            now.plus(Duration.ofMinutes(15)).truncatedTo(ChronoUnit.SECONDS),
            claims.expiresAt,
        )
        assertEquals(900, issued.expiresInSeconds)
    }

    @Test
    fun `rejects a tampered token`() {
        val service = JwtService(properties, Clock.fixed(now, ZoneOffset.UTC))
        val token = service.issue(user()).token
        val tampered = token.dropLast(1) + if (token.last() == 'a') "b" else "a"

        val error = assertFailsWith<ApiException> { service.parse(tampered) }
        assertEquals(ErrorCode.TOKEN_INVALID, error.code)
    }

    @Test
    fun `rejects an expired token`() {
        val oldClock = Clock.fixed(now.minus(Duration.ofHours(2)), ZoneOffset.UTC)
        val token = JwtService(properties, oldClock).issue(user()).token
        val current = JwtService(properties, Clock.fixed(now, ZoneOffset.UTC))

        val error = assertFailsWith<ApiException> { current.parse(token) }
        assertEquals(ErrorCode.TOKEN_EXPIRED, error.code)
    }
}
