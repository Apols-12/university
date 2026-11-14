package com.apols.university.common.web

import com.apols.university.common.error.ErrorCode
import com.apols.university.config.AppProperties
import com.apols.university.security.SecurityErrorWriter
import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.core.Ordered
import org.springframework.core.annotation.Order
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import org.springframework.web.filter.OncePerRequestFilter
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/**
 * A process-local fixed-window limiter that protects the auth surface and the
 * general API from accidental or opportunistic floods. In a multi-instance
 * deployment, put a shared limiter (Redis/API gateway) in front of the service
 * as well; this filter intentionally does not pretend to be distributed.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
class RateLimitFilter(
    private val properties: AppProperties,
    private val errorWriter: SecurityErrorWriter,
) : OncePerRequestFilter() {
    private val windows = ConcurrentHashMap<String, Window>()

    override fun shouldNotFilter(request: HttpServletRequest): Boolean {
        if (!properties.rateLimit.enabled) return true
        if (request.method == "OPTIONS") return true
        val path = request.requestURI
        return !path.startsWith("/api/") ||
            path.startsWith("/api/v1/webhooks/")
    }

    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain,
    ) {
        val isAuth = request.requestURI.startsWith("/api/v1/auth/")
        val limit = if (isAuth) {
            properties.rateLimit.authRequestsPerMinute
        } else {
            properties.rateLimit.apiRequestsPerMinute
        }
        val key = "${clientIp(request)}:${if (isAuth) "auth" else "api"}"
        val now = System.currentTimeMillis()
        val window = windows.computeIfAbsent(key) { Window(now) }
        val start = window.start.get()
        if (now - start >= WINDOW_MS && window.start.compareAndSet(start, now)) {
            window.count.set(0)
        }
        val current = window.count.incrementAndGet()
        val remaining = (limit - current).coerceAtLeast(0)
        response.setHeader("X-RateLimit-Limit", limit.toString())
        response.setHeader("X-RateLimit-Remaining", remaining.toString())

        if (current > limit) {
            val retryAfter = ((WINDOW_MS - (now - window.start.get())) / 1000).coerceAtLeast(1)
            response.setHeader("Retry-After", retryAfter.toString())
            errorWriter.write(
                request,
                response,
                ErrorCode.RATE_LIMITED.status,
                ErrorCode.RATE_LIMITED,
            )
            return
        }
        filterChain.doFilter(request, response)
    }

    @Scheduled(fixedDelay = 60_000)
    fun evictStaleWindows() {
        val cutoff = System.currentTimeMillis() - WINDOW_MS * 2
        windows.entries.removeIf { it.value.start.get() < cutoff }
    }

    private fun clientIp(request: HttpServletRequest): String =
        request.remoteAddr?.takeIf { it.isNotBlank() } ?: "unknown"

    private class Window(now: Long) {
        val start = AtomicLong(now)
        val count = AtomicInteger(0)
    }

    companion object {
        private const val WINDOW_MS = 60_000L
    }
}
