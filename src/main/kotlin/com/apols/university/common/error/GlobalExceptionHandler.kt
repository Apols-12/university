package com.apols.university.common.error

import jakarta.servlet.http.HttpServletRequest
import jakarta.validation.ConstraintViolationException
import org.slf4j.LoggerFactory
import org.slf4j.MDC
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.http.converter.HttpMessageNotReadableException
import org.springframework.security.access.AccessDeniedException
import org.springframework.security.core.AuthenticationException
import org.springframework.web.HttpRequestMethodNotSupportedException
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.MissingServletRequestParameterException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException
import org.springframework.web.multipart.MaxUploadSizeExceededException
import org.springframework.web.servlet.resource.NoResourceFoundException
import java.time.Instant

@RestControllerAdvice
class GlobalExceptionHandler {
    private val log = LoggerFactory.getLogger(javaClass)

    @ExceptionHandler(ApiException::class)
    fun handleApiException(ex: ApiException, request: HttpServletRequest): ResponseEntity<ApiError> =
        response(
            ex.code.status,
            ex.code,
            ex.message,
            request,
            details = ex.details.takeIf { it.isNotEmpty() },
        )

    @ExceptionHandler(MethodArgumentNotValidException::class)
    fun handleValidation(
        ex: MethodArgumentNotValidException,
        request: HttpServletRequest,
    ): ResponseEntity<ApiError> {
        val violations = ex.bindingResult.fieldErrors
            .map { FieldViolation(it.field, it.defaultMessage ?: "Invalid value") }
            .sortedBy { it.field }
        return response(
            HttpStatus.BAD_REQUEST,
            ErrorCode.VALIDATION_ERROR,
            ErrorCode.VALIDATION_ERROR.defaultMessage,
            request,
            fieldErrors = violations,
        )
    }

    @ExceptionHandler(ConstraintViolationException::class)
    fun handleConstraintViolation(
        ex: ConstraintViolationException,
        request: HttpServletRequest,
    ): ResponseEntity<ApiError> {
        val violations = ex.constraintViolations
            .map { FieldViolation(it.propertyPath.toString(), it.message) }
            .sortedBy { it.field }
        return response(
            HttpStatus.BAD_REQUEST,
            ErrorCode.VALIDATION_ERROR,
            ErrorCode.VALIDATION_ERROR.defaultMessage,
            request,
            fieldErrors = violations,
        )
    }

    @ExceptionHandler(
        HttpMessageNotReadableException::class,
        MethodArgumentTypeMismatchException::class,
        MissingServletRequestParameterException::class,
    )
    fun handleUnreadable(ex: Exception, request: HttpServletRequest): ResponseEntity<ApiError> =
        response(HttpStatus.BAD_REQUEST, ErrorCode.BAD_REQUEST, "Malformed or missing request data.", request)

    @ExceptionHandler(MaxUploadSizeExceededException::class)
    fun handleUploadTooLarge(ex: MaxUploadSizeExceededException, request: HttpServletRequest): ResponseEntity<ApiError> =
        response(HttpStatus.PAYLOAD_TOO_LARGE, ErrorCode.PAYLOAD_TOO_LARGE, request = request)

    @ExceptionHandler(NoResourceFoundException::class)
    fun handleNoResource(ex: NoResourceFoundException, request: HttpServletRequest): ResponseEntity<ApiError> =
        response(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND, request = request)

    @ExceptionHandler(HttpRequestMethodNotSupportedException::class)
    fun handleMethodNotAllowed(
        ex: HttpRequestMethodNotSupportedException,
        request: HttpServletRequest,
    ): ResponseEntity<ApiError> =
        response(HttpStatus.METHOD_NOT_ALLOWED, ErrorCode.BAD_REQUEST, "HTTP method not allowed.", request)

    @ExceptionHandler(DataIntegrityViolationException::class)
    fun handleDataIntegrity(
        ex: DataIntegrityViolationException,
        request: HttpServletRequest,
    ): ResponseEntity<ApiError> {
        log.warn("Database constraint violation on {}: {}", request.requestURI, ex.mostSpecificCause.message)
        return response(
            HttpStatus.CONFLICT,
            ErrorCode.CONFLICT,
            "The request conflicts with existing data.",
            request,
        )
    }

    @ExceptionHandler(AccessDeniedException::class)
    fun handleAccessDenied(ex: AccessDeniedException, request: HttpServletRequest): ResponseEntity<ApiError> =
        response(HttpStatus.FORBIDDEN, ErrorCode.FORBIDDEN, request = request)

    @ExceptionHandler(AuthenticationException::class)
    fun handleAuthentication(ex: AuthenticationException, request: HttpServletRequest): ResponseEntity<ApiError> =
        response(HttpStatus.UNAUTHORIZED, ErrorCode.UNAUTHORIZED, request = request)

    @ExceptionHandler(Exception::class)
    fun handleUnexpected(ex: Exception, request: HttpServletRequest): ResponseEntity<ApiError> {
        log.error("Unhandled exception for {} {}", request.method, request.requestURI, ex)
        return response(HttpStatus.INTERNAL_SERVER_ERROR, ErrorCode.INTERNAL_ERROR, request = request)
    }

    private fun response(
        status: HttpStatus,
        code: ErrorCode,
        message: String = code.defaultMessage,
        request: HttpServletRequest,
        fieldErrors: List<FieldViolation>? = null,
        details: Map<String, Any?>? = null,
    ): ResponseEntity<ApiError> {
        val body = ApiError(
            timestamp = Instant.now(),
            status = status.value(),
            code = code.name,
            message = message,
            path = request.requestURI,
            traceId = MDC.get("requestId"),
            fieldErrors = fieldErrors?.ifEmpty { null },
            details = details,
        )
        return ResponseEntity.status(status).body(body)
    }
}
