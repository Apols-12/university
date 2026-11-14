package com.apols.university.payment

import com.apols.university.common.error.ApiException
import com.apols.university.common.error.ErrorCode
import com.apols.university.config.AppProperties
import com.fasterxml.jackson.databind.ObjectMapper
import org.slf4j.LoggerFactory
import org.springframework.core.ParameterizedTypeReference
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.http.client.JdkClientHttpRequestFactory
import org.springframework.stereotype.Component
import org.springframework.web.client.RestClient
import org.springframework.web.client.RestClientResponseException
import java.net.http.HttpClient
import java.time.Duration

@Component
class HttpFlutterwaveClient(
    private val properties: AppProperties
) : FlutterwaveClient {
    private val log = LoggerFactory.getLogger(javaClass)
    private val config = properties.flutterwave

    private val restClient: RestClient by lazy {
        val httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build()
        val requestFactory = JdkClientHttpRequestFactory(httpClient).apply {
            setReadTimeout(config.timeout)
        }
        RestClient.builder()
            .baseUrl(config.baseUrl)
            .requestFactory(requestFactory)
            .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer ${config.secretKey}")
            .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
            .defaultHeader(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE)
            .build()
    }

    override fun createCheckout(command: FlutterwaveCheckoutCommand): String {
        requireConfigured()
        val body = mapOf(
            "tx_ref" to command.txRef,
            "amount" to command.amountXaf,
            "currency" to CURRENCY,
            "redirect_url" to command.redirectUrl,
            "payment_options" to command.paymentOptions,
            "customer" to mapOf(
                "templates/email" to command.customerEmail,
                "name" to command.customerName,
                "phonenumber" to command.customerPhone,
            ),
            "customizations" to mapOf(
                "title" to "KamerPapers",
                "description" to command.documentTitle.take(120),
            ),
            "meta" to mapOf(
                "purchase_id" to command.purchaseId,
                "document_id" to command.documentId,
                "buyer_id" to command.buyerId,
            ),
        )
        val response = try {
            restClient.post()
                .uri("/payments")
                .body(body)
                .retrieve()
                .body(object : ParameterizedTypeReference<FlutterwaveResponse<FlutterwavePaymentData>>() {})
        } catch (ex: RestClientResponseException) {
            throw providerError("create checkout", ex)
        } catch (ex: Exception) {
            throw providerError("create checkout", ex)
        }
        val link = response?.data?.link?.takeIf { it.isNotBlank() }
            ?: throw ApiException(ErrorCode.PAYMENT_PROVIDER_ERROR, "Flutterwave did not return a checkout link.")
        return link
    }

    override fun verifyTransaction(transactionId: Long): FlutterwaveTransactionData {
        requireConfigured()
        return try {
            val response = restClient.get()
                .uri("/transactions/{id}/verify", transactionId)
                .retrieve()
                .body(object : ParameterizedTypeReference<FlutterwaveResponse<FlutterwaveTransactionData>>() {})
            response?.data
                ?: throw ApiException(ErrorCode.PAYMENT_PROVIDER_ERROR, "Flutterwave returned no transaction.")
        } catch (ex: ApiException) {
            throw ex
        } catch (ex: RestClientResponseException) {
            throw providerError("verify transaction", ex)
        } catch (ex: Exception) {
            throw providerError("verify transaction", ex)
        }
    }

    override fun verifyByReference(txRef: String): FlutterwaveTransactionData? {
        requireConfigured()
        return try {
            val response = restClient.get()
                .uri { builder -> builder.path("/transactions/verify_by_reference").queryParam("tx_ref", txRef).build() }
                .retrieve()
                .body(object : ParameterizedTypeReference<FlutterwaveResponse<FlutterwaveTransactionData>>() {})
            response?.data
        } catch (ex: RestClientResponseException) {
            if (ex.statusCode.value() == 404) return null
            throw providerError("verify transaction by reference", ex)
        } catch (ex: Exception) {
            throw providerError("verify transaction by reference", ex)
        }
    }

    override fun createTransfer(command: FlutterwaveTransferCommand): FlutterwaveTransferData {
        requireConfigured()
        val body = mapOf(
            "account_bank" to command.network,
            "account_number" to command.phoneNumber.removePrefix("+"),
            "amount" to command.amountXaf,
            "currency" to CURRENCY,
            "beneficiary_name" to command.accountName,
            "narration" to "KamerPapers author payout",
            "reference" to command.reference,
        )
        return try {
            val response = restClient.post()
                .uri("/transfers")
                .body(body)
                .retrieve()
                .body(object : ParameterizedTypeReference<FlutterwaveResponse<FlutterwaveTransferData>>() {})
            response?.data
                ?: throw ApiException(ErrorCode.PAYMENT_PROVIDER_ERROR, "Flutterwave returned no transfer.")
        } catch (ex: ApiException) {
            throw ex
        } catch (ex: RestClientResponseException) {
            throw providerError("create transfer", ex)
        } catch (ex: Exception) {
            throw providerError("create transfer", ex)
        }
    }

    private fun requireConfigured() {
        if (config.secretKey.isBlank()) {
            throw ApiException(
                ErrorCode.SERVICE_UNAVAILABLE,
                "Flutterwave is not configured. Set FLW_SECRET_KEY.",
            )
        }
    }

    private fun providerError(operation: String, ex: Exception): ApiException {
        val status = (ex as? RestClientResponseException)?.statusCode?.value()
        val providerMessage = (ex as? RestClientResponseException)?.responseBodyAsString
            ?.let { body ->
                try {
                    ObjectMapper().readTree(body).path("message").asText(null)
                } catch (ignored: Exception) {
                    null
                }
            }
        log.warn("Flutterwave {} failed (status={}): {}", operation, status, providerMessage ?: ex.message)
        return ApiException(
            ErrorCode.PAYMENT_PROVIDER_ERROR,
            providerMessage?.take(200) ?: "The payment provider could not process the request.",
        )
    }

    companion object {
        private const val CURRENCY = "XAF"
    }
}
