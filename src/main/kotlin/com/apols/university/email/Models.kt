package com.apols.university.email

import org.jetbrains.exposed.v1.core.ResultRow
import java.time.Instant
import java.util.UUID

data class EmailOutbox(
    val id: UUID? = null,
    val toMail: String,
    val subject: String,
    val template: String,
    val variables: String,
    val status: EmailStatus,
    val attempts: Int = 0,
    val lastError: String? = null,
    val nextAttemptAt: Instant,
    val sentAt: Instant? = null,
    val createdAt: Instant = Instant.now(),
    val updatedAt: Instant? = null,
    val version: Long = 0,
)

fun ResultRow.toEmailOutbox() =
    EmailOutbox(
        id = this[EmailOutBoxTable.id].value,
        toMail = this[EmailOutBoxTable.toMail],
        subject = this[EmailOutBoxTable.subject],
        template = this[EmailOutBoxTable.template],
        variables = this[EmailOutBoxTable.variables],
        status = this[EmailOutBoxTable.status],
        attempts = this[EmailOutBoxTable.attempts],
        lastError = this[EmailOutBoxTable.lastError],
        nextAttemptAt = this[EmailOutBoxTable.nextAttemptAt],
        sentAt = this[EmailOutBoxTable.sentAt],
        createdAt = this[EmailOutBoxTable.createdAt],
        updatedAt = this[EmailOutBoxTable.updatedAt],
        version = this[EmailOutBoxTable.version]
    )