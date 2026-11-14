package com.apols.university.audit

import com.apols.university.audit.AuditLogTable.action
import com.apols.university.audit.AuditLogTable.actorEmail
import com.apols.university.audit.AuditLogTable.actorId
import com.apols.university.audit.AuditLogTable.details
import com.apols.university.audit.AuditLogTable.entityId
import com.apols.university.audit.AuditLogTable.entityType
import com.apols.university.audit.AuditLogTable.ipAddress
import org.jetbrains.exposed.v1.core.ResultRow
import java.util.UUID

data class AuditLog(
    val actorId: UUID? = null,
    val actorEmail: String? = null,
    val action: String,
    val entityType: String,
    val entityId: String? = null,
    val details: String? = null,
    val ipAddress: String? = null,
)

fun ResultRow.toAuditLog() = AuditLog(
    actorId = this[actorId],
    actorEmail = this[actorEmail],
    action = this[action],
    entityType = this[entityType],
    entityId = this[entityId],
    details = this[details],
    ipAddress = this[ipAddress],
)