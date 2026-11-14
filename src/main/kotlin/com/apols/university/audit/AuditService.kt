package com.apols.university.audit

import com.apols.university.user.dto.User
import com.fasterxml.jackson.databind.ObjectMapper
import org.jetbrains.exposed.v1.jdbc.insert
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Service
class AuditService(
    private val repository: AuditLogRepository
) {
    private val log = LoggerFactory.getLogger(javaClass)

    @Transactional
    fun record(
        actor: User? = null,
        actorId: UUID? = actor?.id,
        actorEmail: String? = actor?.email,
        action: String,
        entityType: String,
        entityId: Any? = null,
        details: Map<String, Any?> = emptyMap(),
        ipAddress: String? = null,
    ) {
        try {
            AuditLogTable.insert {
                it[this.actorId] = actorId
                it[this.actorEmail] = actorEmail
                it[this.action] = action
                it[this.entityType] = entityType
                it[this.entityId] = entityId?.toString()
                it[this.details] = details.takeIf { d -> d.isNotEmpty() }
                    ?.let { t -> ObjectMapper().writeValueAsString(t) }
                it[this.ipAddress] = ipAddress
            }


        } catch (ex: Exception) {
            // Audit must never break the user-facing operation.
            log.error("Failed to persist audit event {}", action, ex)
        }
    }
}
