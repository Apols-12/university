package com.apols.university.security

import com.apols.university.common.error.ApiError
import com.apols.university.common.error.ErrorCode
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.slf4j.MDC
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.stereotype.Component
import tools.jackson.databind.ObjectMapper
import java.time.Instant

@Component
class SecurityErrorWriter(private val objectMapper: ObjectMapper) {
    fun write(
        request: HttpServletRequest,
        response: HttpServletResponse,
        status: HttpStatus,
        code: ErrorCode,
        message: String = code.defaultMessage,
    ) {
        if (response.isCommitted) return
        response.status = status.value()
        response.contentType = MediaType.APPLICATION_JSON_VALUE
        response.characterEncoding = "UTF-8"
        response.setHeader("Cache-Control", "no-store")
        val body = ApiError(
            timestamp = Instant.now(),
            status = status.value(),
            code = code.name,
            message = message,
            path = request.requestURI,
            traceId = MDC.get("requestId"),
        )
        objectMapper.writeValue(response.writer, body)
    }
}
