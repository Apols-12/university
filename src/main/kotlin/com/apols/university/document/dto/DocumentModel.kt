package com.apols.university.document.dto

import com.apols.university.document.DocumentStatus
import com.apols.university.document.DocumentTable
import com.apols.university.document.DocumentType
import org.jetbrains.exposed.v1.core.ResultRow
import java.time.Instant
import java.util.UUID

data class Document(
    val id: UUID? = null,
    val authorId: UUID,
    val title: String,
    val description: String,
    val type: DocumentType,
    val courseCode: String,
    val courseTitle: String,
    val university: String,
    val faculty: String? = null,
    val department: String?,
    val level: Int,
    val academicYear: String,
    val semester: Int,
    val priceXaf: Long,
    val objectKey: String = "",
    val previewKey: String? = null,
    val fileSizeBytes: Long,
    val pageCount: Int,
    val status: DocumentStatus,
    val rejectionReason: String? = null,
    val downloadCount: Long = 0L,
    val ratingSum: Long = 0L,
    val ratingCount: Long = 0L,
    val createdAt: Instant = Instant.now(),
    val publishedAt: Instant? = null,
    val tags: String,
    val version: Long = 0L,
)

fun ResultRow.toDocument() =
    Document(
        id = this[DocumentTable.id].value,
        authorId = this[DocumentTable.authorId].value,
        title = this[DocumentTable.title],
        description = this[DocumentTable.description],
        type = this[DocumentTable.type],
        courseCode = this[DocumentTable.courseCode],
        courseTitle = this[DocumentTable.courseTitle],
        university = this[DocumentTable.university],
        faculty = this[DocumentTable.faculty],
        department = this[DocumentTable.department],
        level = this[DocumentTable.level],
        academicYear = this[DocumentTable.academicYear],
        semester = this[DocumentTable.semester],
        priceXaf = this[DocumentTable.priceXaf],
        objectKey = this[DocumentTable.objectKey],
        previewKey = this[DocumentTable.previewKey],
        fileSizeBytes = this[DocumentTable.fileSizeBytes],
        pageCount = this[DocumentTable.pageCount],
        status = this[DocumentTable.status],
        rejectionReason = this[DocumentTable.rejectionReason],
        downloadCount = this[DocumentTable.downloadCount],
        ratingSum = this[DocumentTable.ratingSum],
        ratingCount = this[DocumentTable.ratingCount],
        createdAt = this[DocumentTable.createdAt],
        publishedAt = this[DocumentTable.publishedAt],
        tags = this[DocumentTable.tags],
        version = this[DocumentTable.version]
    )