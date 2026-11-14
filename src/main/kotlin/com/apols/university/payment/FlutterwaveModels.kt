package com.apols.university.payment

import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import com.fasterxml.jackson.annotation.JsonProperty
import java.math.BigDecimal

@JsonIgnoreProperties(ignoreUnknown = true)
data class FlutterwaveResponse<T>(
    val status: String? = null,
    val message: String? = null,
    val data: T? = null,
)

@JsonIgnoreProperties(ignoreUnknown = true)
data class FlutterwavePaymentData(
    val link: String? = null,
    val status: String? = null,
)

@JsonIgnoreProperties(ignoreUnknown = true)
data class FlutterwaveTransactionData(
    val id: Long? = null,
    @JsonProperty("tx_ref") val txRef: String? = null,
    @JsonProperty("flw_ref") val flwRef: String? = null,
    val amount: BigDecimal? = null,
    val currency: String? = null,
    val status: String? = null,
    val customer: FlutterwaveCustomer? = null,
)

@JsonIgnoreProperties(ignoreUnknown = true)
data class FlutterwaveCustomer(
    val email: String? = null,
    val name: String? = null,
    val phone_number: String? = null,
)

@JsonIgnoreProperties(ignoreUnknown = true)
data class FlutterwaveTransferData(
    val id: Long? = null,
    val reference: String? = null,
    val status: String? = null,
    val amount: BigDecimal? = null,
    val currency: String? = null,
)

data class FlutterwaveCheckoutCommand(
    val txRef: String,
    val amountXaf: Long,
    val customerEmail: String,
    val customerName: String,
    val customerPhone: String?,
    val documentId: String,
    val purchaseId: String,
    val buyerId: String,
    val documentTitle: String,
    val redirectUrl: String,
    val paymentOptions: String,
)

data class FlutterwaveTransferCommand(
    val reference: String,
    val amountXaf: Long,
    val network: String,
    val phoneNumber: String,
    val accountName: String,
)
