package com.apols.university.payment

interface FlutterwaveClient {
    fun createCheckout(command: FlutterwaveCheckoutCommand): String

    fun verifyTransaction(transactionId: Long): FlutterwaveTransactionData

    fun verifyByReference(txRef: String): FlutterwaveTransactionData?

    fun createTransfer(command: FlutterwaveTransferCommand): FlutterwaveTransferData
}
