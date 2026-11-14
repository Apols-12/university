package com.apols.university.config

import com.apols.university.common.error.ErrorCode
import com.apols.university.common.web.RateLimitFilter
import com.apols.university.security.JwtAuthenticationFilter
import com.apols.university.security.SecurityErrorWriter
import com.fasterxml.jackson.databind.SerializationFeature
import com.fasterxml.jackson.databind.json.JsonMapper
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.HttpMethod
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.security.web.SecurityFilterChain
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter
import org.springframework.web.cors.CorsConfiguration
import org.springframework.web.cors.CorsConfigurationSource
import org.springframework.web.cors.UrlBasedCorsConfigurationSource
import tools.jackson.databind.ObjectMapper

@Configuration
@EnableMethodSecurity
class SecurityConfig(
    private val jwtAuthenticationFilter: JwtAuthenticationFilter,
    private val rateLimitFilter: RateLimitFilter,
    private val errorWriter: SecurityErrorWriter,
    private val properties: AppProperties,
) {

    @Bean
    fun passwordEncoder(): PasswordEncoder = Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8()

    @Bean
    fun securityFilterChain(http: HttpSecurity): SecurityFilterChain {
        http
            .csrf { it.disable() }
            .cors { it.configurationSource(corsConfigurationSource()) }
            .sessionManagement { it.sessionCreationPolicy(SessionCreationPolicy.STATELESS) }
            .requestCache { it.disable() }
            .formLogin { it.disable() }
            .httpBasic { it.disable() }
            .logout { it.disable() }
            .authorizeHttpRequests { auth ->
                auth.requestMatchers("/api/v1/auth/**").permitAll()
                auth.requestMatchers("/api/v1/webhooks/**").permitAll()
                auth.requestMatchers(
                    HttpMethod.GET,
                    "/api/v1/documents",
                    "/api/v1/documents/*",
                    "/api/v1/documents/*/preview",
                    "/api/v1/documents/*/reviews",
                ).permitAll()
                auth.requestMatchers(HttpMethod.GET, "/api/v1/reviews/**").permitAll()
                auth.requestMatchers(HttpMethod.GET, "/api/v1/meta/**").permitAll()
                auth.requestMatchers(
                    "/actuator/health/**",
                    "/actuator/info",
                    "/v3/api-docs/**",
                    "/swagger-ui/**",
                    "/swagger-ui.html",
                ).permitAll()
                auth.requestMatchers("/api/v1/admin/**").hasRole("ADMIN")
                auth.anyRequest().authenticated()
            }
            .exceptionHandling {
                it.authenticationEntryPoint { request, response, _ ->
                    errorWriter.write(request, response, ErrorCode.UNAUTHORIZED.status, ErrorCode.UNAUTHORIZED)
                }
                it.accessDeniedHandler { request, response, _ ->
                    errorWriter.write(request, response, ErrorCode.FORBIDDEN.status, ErrorCode.FORBIDDEN)
                }
            }
            .headers { headers ->
                headers.frameOptions { it.deny() }
                headers.contentTypeOptions { }
                headers.referrerPolicy { it.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.NO_REFERRER) }
                headers.permissionsPolicyHeader { it.policy("geolocation=(), microphone=(), camera=()") }
            }
            // Both insert before the same known filter, so the limiter ends up
            // first and the JWT filter runs immediately before authentication.
            .addFilterBefore(rateLimitFilter, UsernamePasswordAuthenticationFilter::class.java)
            .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter::class.java)
        return http.build()
    }

    @Bean
    fun corsConfigurationSource(): CorsConfigurationSource {
        val config = CorsConfiguration().apply {
            allowedOrigins = properties.security.corsAllowedOrigins
            allowedMethods = listOf("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
            allowedHeaders = listOf("Authorization", "Content-Type", "Accept", "X-Request-Id", "Idempotency-Key")
            exposedHeaders = listOf("X-Request-Id", "Retry-After", "X-RateLimit-Limit", "X-RateLimit-Remaining")
            allowCredentials = false
            maxAge = 3600
        }
        val source = UrlBasedCorsConfigurationSource()
        source.registerCorsConfiguration("/api/**", config)
        source.registerCorsConfiguration("/actuator/**", config)
        return source
    }
}
