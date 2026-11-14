package com.apols.university.email

import com.fasterxml.jackson.databind.ObjectMapper
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.Instant

@Service
class EmailOutboxService(
    private val repository: EmailOutboxRepository,
    private val clock: Clock
) {
    /**
     * Writes the email in the same transaction as the business operation. A
     * scheduled dispatcher owns delivery and retries, so an SMTP outage cannot
     * roll back a registration or a purchase.
     */

    @Transactional
    fun enqueue(
        toEmail: String,
        subject: String,
        template: String,
        variables: Map<String, Any?>,
    ) {
        val now = Instant.now(clock)
        repository.save(
            EmailOutbox(
                toMail = toEmail,
                subject = subject,
                template = template,
                variables = ObjectMapper().writeValueAsString(variables),
                status = EmailStatus.PENDING,
                nextAttemptAt = now
            )
        )
    }
}
