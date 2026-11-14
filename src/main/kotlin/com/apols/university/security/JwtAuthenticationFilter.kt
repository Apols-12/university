package com.apols.university.security

import com.apols.university.common.error.ApiException
import com.apols.university.user.UserRepository
import com.apols.university.user.UserStatus
import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.slf4j.LoggerFactory
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.stereotype.Component
import org.springframework.web.filter.OncePerRequestFilter

@Component
class JwtAuthenticationFilter(
    private val jwtService: JwtService,
    private val userRepository: UserRepository,
) : OncePerRequestFilter() {
    private val log = LoggerFactory.getLogger(javaClass)

    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain,
    ) {
        val header = request.getHeader("Authorization")
        if (header != null && header.startsWith("Bearer ", ignoreCase = true)) {
            val token = header.substring(7).trim()
            try {
                val claims = jwtService.parse(token)
                val user = userRepository.findById(claims.userId)
                if (user != null && user.status == UserStatus.ACTIVE) {
                    val principal = UserPrincipal.from(user)
                    val authentication = UsernamePasswordAuthenticationToken(
                        principal,
                        null,
                        principal.authorities,
                    )
                    SecurityContextHolder.getContext().authentication = authentication
                }
            } catch (ex: ApiException) {
                log.debug("Rejected bearer token: {}", ex.code)
                SecurityContextHolder.clearContext()
            }
        }
        filterChain.doFilter(request, response)
    }
}
