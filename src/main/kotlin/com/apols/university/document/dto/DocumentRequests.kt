package com.apols.university.document.dto

import com.apols.university.document.DocumentType
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size

private const val ACADEMIC_YEAR_REGEX = "^\\d{4}/\\d{4}$"
private const val COURSE_CODE_REGEX = "^[A-Za-z0-9 .-]{3,30}$"

data class DocumentCreateRequest(
    @field:NotBlank
    @field:Size(min = 5, max = 160)
    val title: String,

    @field:NotBlank
    @field:Size(min = 30, max = 5000)
    val description: String,

    @field:NotNull
    val type: DocumentType,

    @field:NotBlank
    @field:Pattern(regexp = COURSE_CODE_REGEX, message = "Use a valid course code, for example CSC 301.")
    val courseCode: String,

    @field:NotBlank
    @field:Size(min = 3, max = 160)
    val courseTitle: String,

    @field:NotBlank
    @field:Size(min = 2, max = 160)
    val university: String,

    @field:Size(min = 2, max = 160)
    val faculty: String? = null,

    @field:Size(min = 2, max = 160)
    val department: String? = null,

    @field:NotNull
    @field:Min(100)
    @field:Max(700)
    val level: Int,

    @field:NotBlank
    @field:Pattern(regexp = ACADEMIC_YEAR_REGEX, message = "Academic year must look like 2024/2025.")
    val academicYear: String,

    @field:NotNull
    @field:Min(1)
    @field:Max(2)
    val semester: Int,

    @field:NotNull
    @field:Min(200)
    @field:Max(500)
    val priceXaf: Long,

    @field:Size(max = 10)
    val tags: List<String> = emptyList(),
)

data class DocumentUpdateRequest(
    @field:Size(min = 5, max = 160)
    val title: String? = null,

    @field:Size(min = 30, max = 5000)
    val description: String? = null,

    val type: DocumentType? = null,

    @field:Pattern(regexp = COURSE_CODE_REGEX, message = "Use a valid course code, for example CSC 301.")
    val courseCode: String? = null,

    @field:Size(min = 3, max = 160)
    val courseTitle: String? = null,

    @field:Size(min = 2, max = 160)
    val university: String? = null,

    @field:Size(min = 2, max = 160)
    val faculty: String? = null,

    @field:Size(min = 2, max = 160)
    val department: String? = null,

    @field:Min(100)
    @field:Max(700)
    val level: Int? = null,

    @field:Pattern(regexp = ACADEMIC_YEAR_REGEX, message = "Academic year must look like 2024/2025.")
    val academicYear: String? = null,

    @field:Min(1)
    @field:Max(2)
    val semester: Int? = null,

    @field:Min(200)
    @field:Max(500)
    val priceXaf: Long? = null,

    @field:Size(max = 10)
    val tags: List<String>? = null,
)

data class DocumentModerationRequest(
    @field:NotBlank
    @field:Size(min = 3, max = 1000)
    val reason: String,
)

data class DocumentFilter(
    val q: String? = null,
    val university: String? = null,
    val faculty: String? = null,
    val department: String? = null,
    val courseCode: String? = null,
    val semester: Int? = null,
    val level: Int? = null,
    val type: DocumentType? = null,
    val academicYear: String? = null,
    val minPriceXaf: Long? = null,
    val maxPriceXaf: Long? = null,
)
