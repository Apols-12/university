package com.apols.university.config

import org.slf4j.LoggerFactory
import org.springframework.beans.factory.InitializingBean
import org.springframework.context.annotation.Profile
import org.springframework.stereotype.Component

/**
 * Fails fast on the most dangerous "it booted in production with development
 * defaults" mistakes. It intentionally does not make optional integrations
 * mandatory: the API can still serve the catalogue while Flutterwave or SMTP is
 * being configured, but those gaps are logged loudly.
 */
@Component
@Profile("prod")
class ProductionSafetyCheck(
    private val properties: AppProperties,
) : InitializingBean {
    private val log = LoggerFactory.getLogger(javaClass)

    override fun afterPropertiesSet() {
        val failures = mutableListOf<String>()
        val security = properties.security
        if (security.jwtSecret.length < 32 || security.jwtSecret.contains("dev-only")) {
            failures += "JWT_SECRET is a development/default value"
        }
        if (security.tokenPepper.length < 16 || security.tokenPepper.contains("dev-only")) {
            failures += "TOKEN_PEPPER is a development/default value"
        }
        if (security.corsAllowedOrigins.any { it.contains("localhost") || it == "*" }) {
            log.warn("CORS_ALLOWED_ORIGINS still contains localhost or a wildcard.")
        }
        if (!properties.storage.enabled) {
            failures += "object storage is disabled"
        }
        if (!properties.mail.enabled) {
            failures += "email delivery is disabled"
        }
        check(failures.isEmpty()) {
            "Refusing to start in prod with unsafe configuration: ${failures.joinToString("; ")}"
        }

        if (properties.flutterwave.secretKey.isBlank()) {
            log.warn("FLW_SECRET_KEY is blank: checkout endpoints will return 503 until it is configured.")
        }
        if (properties.flutterwave.webhookSecretHash.isBlank()) {
            log.warn("FLW_WEBHOOK_SECRET_HASH is blank: signed webhooks will be rejected.")
        }
        if (properties.bootstrapAdmin.password.isNotBlank()) {
            log.warn("BOOTSTRAP_ADMIN_PASSWORD is set; remove it after the first administrator is created.")
        }
    }
}
