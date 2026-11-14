package com.apols.university.email

import com.apols.university.config.AppProperties
import com.fasterxml.jackson.core.type.TypeReference
import com.fasterxml.jackson.databind.ObjectMapper
import org.slf4j.LoggerFactory
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import org.thymeleaf.context.Context
import org.thymeleaf.spring6.SpringTemplateEngine
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.util.Locale

@Component
class EmailOutboxDispatcher(
    private val repository: EmailOutboxRepository,
    private val sender: EmailSender,
    private val emailTemplateEngine: SpringTemplateEngine,
    private val properties: AppProperties,
    private val clock: Clock,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    @Transactional
    fun dispatch() {
        val now = Instant.now(clock)
        repository.resetStuck(
            sending = EmailStatus.SENDING,
            pending = EmailStatus.PENDING,
            cutoff = now.minus(STUCK_AFTER),
            now = now,
        )
        val due = repository.findDueForUpdate(
            EmailStatus.PENDING,
            now,
            BATCH_SIZE,
        )
        for (item in due) {
            repository.update(item.copy(status = EmailStatus.SENDING))
            try {
                val variables: Map<String, Any?> = ObjectMapper().readValue(
                    item.variables,
                    object : TypeReference<Map<String, Any?>>() {},
                )
                val context = Context(Locale.ENGLISH)
                context.setVariables(variables)
                val html = emailTemplateEngine.process(item.template, context)
                sender.send(item.toMail, item.subject, html)
                repository.update(item.copy(status = EmailStatus.SENT, sentAt = Instant.now(clock), lastError = null))

            } catch (ex: Exception) {
                repository.update(item.copy(attempts = item.attempts + 1, lastError = (ex.message ?: ex.javaClass.simpleName).take(1000)))
                if (item.attempts >= properties.mail.maxAttempts) {
                    repository.update(item.copy(status = EmailStatus.FAILED))
                    log.error("Giving up on outbox email {} to {}", item.id, item.toMail, ex)
                } else {
                    repository.update(item.copy(status = EmailStatus.PENDING, nextAttemptAt = Instant.now(clock).plusSeconds(backoffSeconds(item.attempts))))
                }
            }
        }
    }

    private fun backoffSeconds(attempt: Int): Long {
        val exponent = (attempt - 1).coerceIn(0, 6)
        return (30L shl exponent).coerceAtMost(3_600L)
    }

    companion object {
        private const val BATCH_SIZE = 25
        private val STUCK_AFTER = Duration.ofMinutes(10)
    }
}
