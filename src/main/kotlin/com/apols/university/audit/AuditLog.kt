package com.apols.university.audit

import org.jetbrains.exposed.v1.core.dao.id.java.UUIDTable
import org.jetbrains.exposed.v1.core.java.javaUUID
object AuditLogTable: UUIDTable("audit_logs") {
    val actorId = javaUUID("actor_id").nullable()
    val actorEmail = varchar("actor_email", 360).nullable()
    val action = varchar("action", 80)
    val entityType = varchar("entity_type", 60)
    val entityId = varchar("entity_id", 64).nullable()
    val details = text("details").nullable()
    val ipAddress = varchar("ip_address", 64).nullable()
}