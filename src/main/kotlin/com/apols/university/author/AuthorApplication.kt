package com.apols.university.author

import com.apols.university.user.UserTable
import org.jetbrains.exposed.v1.core.dao.id.java.UUIDTable
import org.jetbrains.exposed.v1.javatime.timestamp
import java.time.Instant

object AuthorApplicationTable: UUIDTable("author_applications") {
    val userId = reference("user_id", UserTable)
    val status = enumeration("status", AuthorApplicationStatus::class).clientDefault { AuthorApplicationStatus.PENDING }
    val university = varchar("university", 160)
    val department = varchar("department", 160)
    val motivation = text("motivation")
    val reviewedBy = reference("reviewed_by", UserTable).nullable()
    val reviewedAt = timestamp("reviewed_at").nullable()
    val rejectionReason = text("rejection_reason").nullable()
    val createdAt = timestamp("created_at").clientDefault { Instant.now() }
    val version = long("version").clientDefault { 0L }
}
