package com.apols.university.security

import com.apols.university.common.error.ApiException
import com.apols.university.common.error.ErrorCode
import com.apols.university.config.AppProperties
import com.apols.university.user.Role
import com.apols.university.user.dto.User
import io.jsonwebtoken.Claims
import io.jsonwebtoken.ExpiredJwtException
import io.jsonwebtoken.JwtException
import io.jsonwebtoken.Jwts
import io.jsonwebtoken.security.Keys
import org.springframework.stereotype.Service
import java.nio.charset.StandardCharsets
import java.time.Clock
import java.time.Instant
import java.util.Date
import java.util.UUID
import javax.crypto.SecretKey

data class IssuedAccessToken(
    val token: String,
    val expiresAt: Instant,
    val expiresInSeconds: Long,
)

data class JwtClaims(
    val userId: UUID,
    val email: String,
    val role: Role,
    val jwtId: String,
    val expiresAt: Instant,
)

@Service
class JwtService(
    private val properties: AppProperties,
    private val clock: Clock,
) {
    private val key: SecretKey

    init {
        val secret = properties.security.jwtSecret.toByteArray(StandardCharsets.UTF_8)
        require(secret.size >= 32) {
            "JWT_SECRET must contain at least 32 bytes. Generate one with: openssl rand -base64 48"
        }
        key = Keys.hmacShaKeyFor(secret)
    }

    fun issue(user: User): IssuedAccessToken {
        val now = Instant.now(clock)
        val expiresAt = now.plus(properties.security.accessTokenTtl)
        val jwtId = UUID.randomUUID().toString()
        val token = Jwts.builder()
            .subject(user.id.toString())
            .issuer(properties.security.issuer)
            .audience()
            .add(properties.security.audience)
            .and()
            .claim("templates/email", user.email)
            .claim("user_id", user.id)
            .claim("role", user.role.name)
            .claim("jti", jwtId)
            .issuedAt(Date.from(now))
            .expiration(Date.from(expiresAt))
            .signWith(key, Jwts.SIG.HS256)
            .compact()
        return IssuedAccessToken(
            token = token,
            expiresAt = expiresAt,
            expiresInSeconds = properties.security.accessTokenTtl.seconds,
        )
    }

    fun parse(token: String): JwtClaims {
        try {
            val claims: Claims = Jwts.parser()
                .verifyWith(key)
                .requireIssuer(properties.security.issuer)
                .requireAudience(properties.security.audience)
                .build()
                .parseSignedClaims(token)
                .payload
            val userId = UUID.fromString(claims.get("user_id", String::class.java))
            val email = claims.get("templates/email", String::class.java)
            val role = Role.valueOf(claims.get("role", String::class.java))
            val jwtId = claims.get("jti", String::class.java)
            val expiresAt = claims.expiration.toInstant()
            return JwtClaims(userId, email, role, jwtId, expiresAt)
        } catch (ex: JwtException) {
            val code = if (ex is ExpiredJwtException) {
                ErrorCode.TOKEN_EXPIRED
            } else {
                ErrorCode.TOKEN_INVALID
            }
            throw ApiException(code)
        } catch (ex: IllegalArgumentException) {
            ex.printStackTrace()
            throw ApiException(ErrorCode.TOKEN_INVALID)
        }
    }
}
