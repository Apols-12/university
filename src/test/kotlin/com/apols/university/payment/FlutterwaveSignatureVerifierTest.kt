package com.apols.university.payment

import com.apols.university.common.error.ApiException
import com.apols.university.common.error.ErrorCode
import com.apols.university.config.AppProperties
import org.junit.jupiter.api.Test
import java.nio.charset.StandardCharsets
import java.util.Base64
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class FlutterwaveSignatureVerifierTest {
    private val secret = "FLWSECK_TEST-super-secret"
    private val legacy = "dashboard-verif-hash"
    private val body = """{"event":"charge.completed","data":{"id":123,"status":"successful"}}"""
        .toByteArray(StandardCharsets.UTF_8)
    private val verifier = FlutterwaveSignatureVerifier(
        AppProperties(
            flutterwave = AppProperties.Flutterwave(
                secretKey = secret,
                webhookSecretHash = legacy,
            ),
        ),
    )

    @Test
    fun `accepts a valid HMAC signature`() {
        verifier.verify(body, base64Hmac(body), null)
    }

    @Test
    fun `accepts a valid legacy verif-hash`() {
        verifier.verify(body, null, legacy)
    }

    @Test
    fun `rejects an invalid signature`() {
        val error = assertFailsWith<ApiException> {
            verifier.verify(body, "not-the-signature", null)
        }
        assertEquals(ErrorCode.INVALID_WEBHOOK_SIGNATURE, error.code)
    }

    @Test
    fun `rejects a request with no signature at all`() {
        assertFailsWith<ApiException> { verifier.verify(body, null, null) }
    }

    private fun base64Hmac(input: ByteArray): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(secret.toByteArray(StandardCharsets.UTF_8), "HmacSHA256"))
        return Base64.getEncoder().encodeToString(mac.doFinal(input))
    }
}
