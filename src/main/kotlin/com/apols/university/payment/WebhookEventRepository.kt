package com.apols.university.payment

import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update
import org.springframework.stereotype.Repository
import java.util.UUID
interface WebhookEventRepository  {
    fun save(event: WebHookEvent)
    fun delete(id: UUID)
    fun update(id: UUID, event: WebHookEvent)
    fun findByEventId(eventId: String): WebHookEvent?
}

@Repository
class WebHookEventRepositoryImpl : WebhookEventRepository {
    override fun save(event: WebHookEvent) {
        transaction {
            WebHookEventTable.insert {
                it[provider] = event.provider
                it[eventType] = event.eventType
                it[eventId] = event.eventId
                it[payload] = event.payload
                it[processedAt] = event.processedAt
            }
        }
    }

    override fun delete(id: UUID) {
        transaction {
            WebHookEventTable.deleteWhere { WebHookEventTable.id eq id }
        }
    }

    override fun update(id: UUID, event: WebHookEvent) {
        transaction {
            WebHookEventTable.update({ WebHookEventTable.id eq id }) {
                it[provider] = event.provider
                it[eventType] = event.eventType
                it[eventId] = event.eventId
                it[payload] = event.payload
                it[processedAt] = event.processedAt
                it[updatedAt] = event.updatedAt
            }
        }
    }

    override fun findByEventId(eventId: String): WebHookEvent? = transaction {
            WebHookEventTable.selectAll()
                .where { WebHookEventTable.eventId eq eventId }
                .singleOrNull()?.toWebHookEvent()
        }

}
