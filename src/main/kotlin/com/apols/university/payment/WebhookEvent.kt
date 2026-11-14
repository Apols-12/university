package com.apols.university.payment

import org.jetbrains.exposed.v1.core.dao.id.java.UUIDTable
import org.jetbrains.exposed.v1.javatime.timestamp
import java.time.Instant

object WebHookEventTable: UUIDTable("webhook_events") {
    val provider = varchar("provider", 500).clientDefault { "FLUTTERWAVE" }
    val eventId = varchar("event_id", 200).clientDefault { "" }
    val eventType = varchar("event_type", 100).clientDefault { "" }
    val payload = text("payload").clientDefault { "" }
    val processedAt = timestamp("processed_at").nullable()
    val createdAt = timestamp("created_at").clientDefault { Instant.now() }
    val updatedAt = timestamp("updated_at").clientDefault { Instant.now() }
}
