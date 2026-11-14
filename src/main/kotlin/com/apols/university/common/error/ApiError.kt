package com.apols.university.common.error

import java.time.Instant

data class ApiError(
    val timestamp: Instant,
    val status: Int,
    val code: String,
    val message: String,
    val path: String,
    val traceId: String? = null,
    val fieldErrors: List<FieldViolation>? = null,
    val details: Map<String, Any?>? = null,
)

data class FieldViolation(
    val field: String,
    val message: String,
)
