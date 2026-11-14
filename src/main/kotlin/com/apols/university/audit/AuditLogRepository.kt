package com.apols.university.audit

import com.apols.university.user.UserTable
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.springframework.stereotype.Repository
import java.util.UUID

interface AuditLogRepository {
    fun save(auditLog: AuditLog)
    fun getAll(): List<AuditLog>
    fun getById(id: UUID): AuditLog?
}

@Repository
class AuditLogRepositoryImpl : AuditLogRepository {
    override fun save(auditLog: AuditLog) {
        AuditLogTable.insert {
            it[actorId] = auditLog.actorId
            it[actorEmail] = auditLog.actorEmail
            it[action] = auditLog.action
            it[entityType] = auditLog.entityType
            it[entityId] = auditLog.entityId
            it[details] = auditLog.details
            it[ipAddress] = auditLog.ipAddress
        }
    }
    override fun getAll(): List<AuditLog> = UserTable.selectAll().map {
        it.toAuditLog()
    }

    override fun getById(id: UUID): AuditLog? = AuditLogTable.selectAll().where { AuditLogTable.id eq id }.singleOrNull()?.toAuditLog()
}
