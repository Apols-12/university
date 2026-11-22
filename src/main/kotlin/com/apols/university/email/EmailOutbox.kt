package com.apols.university.email

import org.jetbrains.exposed.v1.core.dao.id.java.UUIDTable
import org.jetbrains.exposed.v1.javatime.timestamp
import java.time.Instant

object EmailOutBoxTable: UUIDTable("email_outbox") {
    val toMail = varchar("to_mail", 200)
    val subject = varchar("subject", 250)
    val template = varchar("template", 120)
    val variables = text("variables").clientDefault { "{}" }
    val status = enumeration("status", EmailStatus::class).clientDefault { EmailStatus.PENDING }
    val attempts = integer("attempts").clientDefault { 0 }
    val lastError = varchar("last_error", 1000).nullable()
    val nextAttemptAt = timestamp("next_attempt_at").clientDefault { Instant.now() }
    val sentAt = timestamp("sent_at").nullable()
    val createdAt = timestamp("created_at").clientDefault { Instant.now() }
    val updatedAt = timestamp("updated_at").nullable()
    val version = long("version").clientDefault { 0L }
}