package com.apols.university.document

import com.apols.university.user.UserTable
import org.jetbrains.exposed.v1.core.dao.id.java.UUIDTable
import org.jetbrains.exposed.v1.javatime.timestamp
import java.time.Instant

object DocumentTable: UUIDTable("document") {
    val authorId = reference("author_id", UserTable)
    val title = text("title")
    val description = text("description")
    val type = enumeration("type", DocumentType::class).clientDefault { DocumentType.PAST_PAPER }
    val courseCode = varchar("course_code", 30).uniqueIndex()
    val courseTitle = varchar("text", 160)
    val university = varchar("university", 160)
    val faculty = varchar("faculty", 160).nullable()
    val department = varchar("department", 160).nullable()
    val level = integer("level").clientDefault { 100 }
    val academicYear = varchar("academic_year", 9).clientDefault { "" }
    val semester = integer("semester").clientDefault { 1 }
    val priceXaf = long("price_xaf").clientDefault { 0L }
    val objectKey = varchar("object_key", 512)
    val previewKey = varchar("preview_key", 512).nullable()
    var fileSizeBytes = long("file_size_bytes").clientDefault { 0L }
    val pageCount = integer("page_count").clientDefault { 0 }
    val status = enumeration("status", DocumentStatus::class).clientDefault { DocumentStatus.PENDING_REVIEW }
    val rejectionReason = text("rejection_reason").nullable()
    val downloadCount = long("download_count").clientDefault { 0 }
    val ratingSum = long("rating_sum").clientDefault { 0 }
    val ratingCount = long("rating_count").clientDefault { 0 }
    val createdAt = timestamp("created_at").clientDefault { Instant.now() }
    val publishedAt = timestamp("published_At").clientDefault { Instant.now() }
    val tags = text("tags")
    val version = long("version").clientDefault { 0L }
}