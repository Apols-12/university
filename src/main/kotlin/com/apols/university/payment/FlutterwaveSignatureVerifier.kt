package com.apols.university.payment

import com.apols.university.common.error.ApiException
import com.apols.university.common.error.ErrorCode
import com.apols.university.config.AppProperties
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.Base64
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

@Component
class FlutterwaveSignatureVerifier(
    private val properties: AppProperties,
) {
    private val log = LoggerFactory.getLogger(javaClass)
    private val config = properties.flutterwave

    fun verify(
        rawBody: ByteArray,
        signature: String?,
        legacyVerifHash: String?,
    ) {
        if (!signature.isNullOrBlank() && config.secretKey.isNotBlank()) {
            val expectedBase64 = hmacBase64(rawBody, config.secretKey)
            val expectedHex = hmacHex(rawBody, config.secretKey)
            val provided = signature.trim()
            if (constantTime(provided, expectedBase64) || constantTime(provided, expectedHex)) {
                return
            }
        }

        if (!legacyVerifHash.isNullOrBlank() && config.webhookSecretHash.isNotBlank()) {
            if (constantTime(legacyVerifHash.trim(), config.webhookSecretHash.trim())) {
                return
            }
        }

        log.warn("Rejected Flutterwave webhook with invalid signature")
        throw ApiException(ErrorCode.INVALID_WEBHOOK_SIGNATURE)
    }

    private fun hmacBase64(body: ByteArray, secret: String): String =
        Base64.getEncoder().encodeToString(hmac(body, secret))

    private fun hmacHex(body: ByteArray, secret: String): String =
        hmac(body, secret).joinToString("") { "%02x".format(it) }

    private fun hmac(body: ByteArray, secret: String): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(secret.toByteArray(StandardCharsets.UTF_8), "HmacSHA256"))
        return mac.doFinal(body)
    }

    private fun constantTime(left: String, right: String): Boolean =
        MessageDigest.isEqual(
            left.toByteArray(StandardCharsets.UTF_8),
            right.toByteArray(StandardCharsets.UTF_8),
        )
}
