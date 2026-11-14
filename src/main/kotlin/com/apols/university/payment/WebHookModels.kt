package com.apols.university.payment

import org.jetbrains.exposed.v1.core.ResultRow
import java.time.Instant
import java.util.UUID

data class WebHookEvent(
    val id: UUID? = null,
    val provider: String = "FLUTTERWAVE",
    val eventType: String = "",
    val eventId: String = "",
    val payload: String = "",
    val processedAt: Instant? = Instant.now(),
    val createdAt: Instant = Instant.now(),
    val updatedAt: Instant = Instant.now()
)

fun ResultRow.toWebHookEvent() = WebHookEvent(
    id = this[WebHookEventTable.id].value,
    provider = this[WebHookEventTable.provider],
    eventType = this[WebHookEventTable.eventType],
    eventId = this[WebHookEventTable.eventId],
    payload = this[WebHookEventTable.payload],
    processedAt = this[WebHookEventTable.processedAt],
    createdAt = this[WebHookEventTable.createdAt],
    updatedAt = this[WebHookEventTable.updatedAt]
)