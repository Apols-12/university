package com.apols.university.document.dto

import com.apols.university.document.DocumentStatus
import com.apols.university.document.DocumentType
import java.time.Instant
import java.util.UUID

data class AuthorSummary(
    val id: UUID,
    val displayName: String,
)

data class DocumentSummaryResponse(
    val id: UUID,
    val title: String,
    val type: DocumentType,
    val courseCode: String,
    val courseTitle: String,
    val university: String,
    val level: Int,
    val academicYear: String,
    val semester: Int,
    val priceXaf: Long,
    val pageCount: Int,
    val status: DocumentStatus,
    val averageRating: Double?,
    val ratingCount: Long,
    val downloadCount: Long,
    val author: AuthorSummary,
    val previewUrl: String?,
    val createdAt: Instant,
)

data class DocumentDetailResponse(
    val id: UUID,
    val title: String,
    val description: String,
    val type: DocumentType,
    val courseCode: String,
    val courseTitle: String,
    val university: String,
    val faculty: String?,
    val department: String?,
    val level: Int,
    val academicYear: String,
    val semester: Int,
    val priceXaf: Long,
    val pageCount: Int,
    val fileSizeBytes: Long,
    val status: DocumentStatus,
    val rejectionReason: String?,
    val averageRating: Double?,
    val ratingCount: Long,
    val downloadCount: Long,
    val tags: List<String>,
    val author: AuthorSummary,
    val previewUrl: String?,
    val purchased: Boolean,
    val ownDocument: Boolean,
    val createdAt: Instant,
    val publishedAt: Instant?,
)

data class DownloadResponse(
    val url: String,
    val expiresInSeconds: Long,
    val fileName: String,
)

data class DocumentFileResponse(
    val document: DocumentDetailResponse,
    val message: String,
)
