package com.apols.university.common.error

open class ApiException(
    val code: ErrorCode,
    override val message: String = code.defaultMessage,
    val details: Map<String, Any?> = emptyMap(),
) : RuntimeException(message)

class NotFoundException(message: String = ErrorCode.NOT_FOUND.defaultMessage) :
    ApiException(ErrorCode.NOT_FOUND, message)

class ForbiddenException(message: String = ErrorCode.FORBIDDEN.defaultMessage) :
    ApiException(ErrorCode.FORBIDDEN, message)

class ConflictException(
    message: String = ErrorCode.CONFLICT.defaultMessage,
    code: ErrorCode = ErrorCode.CONFLICT,
) : ApiException(code, message)
