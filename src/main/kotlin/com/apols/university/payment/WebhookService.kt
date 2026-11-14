package com.apols.university.payment

import com.apols.university.common.error.ApiException
import com.apols.university.common.error.ErrorCode
import com.apols.university.payout.PayoutService
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.time.Clock
import java.time.Instant

@Service
class WebhookService(
    private val eventRepository: WebhookEventRepository,
    private val paymentService: PaymentService,
    private val payoutService: PayoutService,
    private val clock: Clock,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    @Transactional
    fun handle(rawBody: String) {
        val root = try {
            ObjectMapper().readTree(rawBody)
        } catch (ex: Exception) {
            ex.printStackTrace()
            throw ApiException(ErrorCode.BAD_REQUEST, "Invalid webhook payload.")
        }
        val eventName = root.path("event").asText("unknown").take(100)
        val data: JsonNode = root.path("data")
        val eventId = eventId(eventName, data)

        if (eventRepository.findByEventId(eventId) != null) {
            log.debug("Ignoring duplicate Flutterwave webhook {}", eventId)
            return
        }

        val event = WebHookEvent(
            provider = "FLUTTERWAVE",
            eventId = eventId,
            eventType = eventName,
            payload = rawBody
        )
        eventRepository.save(event)

        when (eventName) {
            "charge.completed" -> handleCharge(data)
            "transfer.completed" -> handleTransfer(data)
            else -> log.debug("Ignoring Flutterwave event {}", eventName)
        }

        eventRepository.update(event.id!!, event.copy(processedAt = Instant.now(clock)))
    }

    private fun handleCharge(data: JsonNode) {
        val txRef = data.path("tx_ref").asText("")
        val transactionId = data.path("id").asLong(0)
        if (txRef.isBlank() || transactionId <= 0) {
            log.warn("Flutterwave charge webhook is missing tx_ref or transaction id")
            return
        }
        paymentService.processChargeWebhook(txRef, transactionId)
    }

    private fun handleTransfer(data: JsonNode) {
        val reference = data.path("reference").asText("")
        val status = data.path("status").asText("")
        val transferId = data.path("id").asText(null)
        if (reference.isBlank() || status.isBlank()) {
            log.warn("Flutterwave transfer webhook is missing reference or status")
            return
        }
        payoutService.processTransferWebhook(reference, status, transferId)
    }

    private fun eventId(eventName: String, data: JsonNode): String {
        val raw = buildString {
            append(eventName)
            append(':')
            append(data.path("id").asText("na"))
            append(':')
            append(data.path("status").asText(""))
            append(':')
            append(data.path("tx_ref").asText(data.path("reference").asText("")))
        }
        if (raw.length <= 200) return raw
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(raw.toByteArray(StandardCharsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        return "${raw.take(40)}:$digest"
    }
}
