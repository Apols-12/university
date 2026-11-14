package com.apols.university.payment

import com.apols.university.common.error.ApiException
import com.apols.university.common.error.ErrorCode
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.servlet.http.HttpServletRequest
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import java.nio.charset.StandardCharsets

@RestController
@RequestMapping("/api/v1/webhooks")
@Tag(name = "Webhooks")
class FlutterwaveWebhookController(
    private val signatureVerifier: FlutterwaveSignatureVerifier,
    private val webhookService: WebhookService,
) {
    @PostMapping("/flutterwave")
    @Operation(summary = "Flutterwave signed webhook endpoint")
    fun flutterwave(
        request: HttpServletRequest,
        @RequestHeader(value = "flutterwave-signature", required = false) signature: String?,
        @RequestHeader(value = "verif-hash", required = false) legacyHash: String?,
    ): ResponseEntity<Map<String, String>> {
        val length = request.contentLengthLong
        if (length > MAX_WEBHOOK_BYTES) {
            throw ApiException(ErrorCode.PAYLOAD_TOO_LARGE)
        }
        val raw = request.inputStream.use { it.readBytes() }
        if (raw.size > MAX_WEBHOOK_BYTES) {
            throw ApiException(ErrorCode.PAYLOAD_TOO_LARGE)
        }
        signatureVerifier.verify(raw, signature, legacyHash)
        webhookService.handle(String(raw, StandardCharsets.UTF_8))
        return ResponseEntity.ok(mapOf("status" to "ok"))
    }

    companion object {
        private const val MAX_WEBHOOK_BYTES = 1_048_576
    }
}
