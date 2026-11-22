package com.apols.university.payment

import com.apols.university.audit.AuditService
import com.apols.university.common.error.ApiException
import com.apols.university.common.error.ConflictException
import com.apols.university.common.error.ErrorCode
import com.apols.university.common.error.NotFoundException
import com.apols.university.common.web.PageResponse
import com.apols.university.config.AppProperties
import com.apols.university.document.DocumentRepository
import com.apols.university.document.DocumentStatus
import com.apols.university.email.EmailOutboxService
import com.apols.university.ledger.LedgerService
import com.apols.university.purchase.PurchaseRepository
import com.apols.university.purchase.PurchaseStatus
import com.apols.university.purchase.dto.CheckoutRequest
import com.apols.university.purchase.dto.CheckoutResponse
import com.apols.university.purchase.dto.PaymentStatusResponse
import com.apols.university.purchase.dto.Purchase
import com.apols.university.purchase.dto.PurchaseResponse
import com.apols.university.security.UserPrincipal
import com.apols.university.user.UserRepository
import com.apols.university.user.UserStatus
import com.apols.university.user.dto.Page
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.math.BigDecimal
import java.time.Clock
import java.time.Instant
import java.util.Locale
import java.util.UUID

@Service
class PaymentService(
    private val purchaseRepository: PurchaseRepository,
    private val documentRepository: DocumentRepository,
    private val userRepository: UserRepository,
    private val flutterwaveClient: FlutterwaveClient,
    private val splitCalculator: RevenueSplitCalculator,
    private val ledgerService: LedgerService,
    private val emailOutbox: EmailOutboxService,
    private val auditService: AuditService,
    private val properties: AppProperties,
    private val clock: Clock,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    @Transactional
    fun checkout(principal: UserPrincipal, request: CheckoutRequest): CheckoutResponse {
        val buyer = userRepository.findById(principal.id) ?: throw  ApiException(ErrorCode.UNAUTHORIZED)
        if (buyer.status != UserStatus.ACTIVE) throw ApiException(ErrorCode.ACCOUNT_DISABLED)
        if (!buyer.emailVerified) throw ApiException(ErrorCode.EMAIL_NOT_VERIFIED)

        val document = documentRepository.findDetailedById(request.documentId)
            ?: throw NotFoundException("Document not found.")
        if (document.status != DocumentStatus.PUBLISHED) {
            throw ConflictException("This document is not available for purchase.", ErrorCode.DOCUMENT_NOT_AVAILABLE)
        }
        if (document.authorId == buyer.id) {
            throw ConflictException("You cannot purchase your own document.")
        }
        if (purchaseRepository.existsByBuyerIdAndDocumentIdAndStatus(
                buyer.id!!,
                document.id!!,
                PurchaseStatus.PAID,
            )
        ) {
            throw ConflictException("You already own this document.", ErrorCode.ALREADY_PURCHASED)
        }

        val now = Instant.now(clock)
        val active = purchaseRepository.findFirstByBuyerIdAndDocumentIdAndStatusInOrderByCreatedAtDesc(
            buyer.id,
            document.id,
            listOf(PurchaseStatus.PENDING, PurchaseStatus.PAID),
        )
        if (active?.status == PurchaseStatus.PAID) {
            throw ConflictException("You already own this document.", ErrorCode.ALREADY_PURCHASED)
        }
        if (active?.checkOutUrl != null &&
            active.checkOutExpiredAt != null && active.checkOutExpiredAt.isAfter(now)
        ) {
            return active.toCheckoutResponse()
        }
        if (active != null) {
            purchaseRepository.update(active.copy(status = PurchaseStatus.FAILED, failureReason = "Checkout expired before payment was confirmed."))
        }

        val split = splitCalculator.split(document.priceXaf)
        val purchase = Purchase(
            buyerId = buyer.id,
            documentId = document.id,
            amountXaf = document.priceXaf,
            authorShareXaf = split.authorXaf,
            platformShareXaf = split.platformXaf,
            status = PurchaseStatus.PENDING,
            provider = "FLUTTERWAVE",
            txRef = newTxRef(),
            checkOutExpiredAt = now.plus(properties.flutterwave.checkoutTtl)
        )
        val savedPurchase = purchaseRepository.save(purchase)

        val checkoutUrl = flutterwaveClient.createCheckout(
            FlutterwaveCheckoutCommand(
                txRef = savedPurchase.txRef,
                amountXaf = savedPurchase.amountXaf,
                customerEmail = buyer.email,
                customerName = buyer.fullName,
                customerPhone = request.phoneNumber ?: buyer.phone,
                documentId = document.id.toString(),
                purchaseId = savedPurchase.id.toString(),
                buyerId = buyer.id.toString(),
                documentTitle = document.title,
                redirectUrl = properties.flutterwave.redirectUrl,
                paymentOptions = properties.flutterwave.paymentOptions,
            ),
        )
        purchaseRepository.update(savedPurchase.copy(checkOutUrl = checkoutUrl))
        auditService.record(
            actor = buyer,
            action = "CHECKOUT_INITIATED",
            entityType = "PURCHASE",
            entityId = savedPurchase.id,
            details = mapOf("documentId" to document.id.toString(), "amountXaf" to savedPurchase.amountXaf),
        )
        return savedPurchase.copy(checkOutUrl = checkoutUrl).toCheckoutResponse()
    }

    @Transactional(readOnly = true)
    fun listMine(principal: UserPrincipal, page: Int, size: Int): PageResponse<PurchaseResponse> {
        val result = purchaseRepository.findByBuyerId(principal.id, page, size)
        val final = transform(result)
        return PageResponse.of(final)
    }

    @Transactional(readOnly = true)
    fun status(principal: UserPrincipal, purchaseId: UUID): PaymentStatusResponse {
        val purchase = purchaseRepository.findById(purchaseId) ?: throw NotFoundException("Purchase not found.")
        if (purchase.buyerId != principal.id) throw NotFoundException("Purchase not found.")
        return PaymentStatusResponse(
            purchaseId = purchase.id!!,
            txRef = purchase.txRef,
            status = purchase.status,
            amountXaf = purchase.amountXaf,
            paidAt = purchase.paidAt,
            checkoutUrl = purchase.checkOutUrl,
            failureReason = purchase.failureReason,
        )
    }

    /**
     * Called by the webhook after signature verification. The payload is never
     * trusted for payment state: the transaction is re-fetched from Flutterwave.
     */
    @Transactional
    fun processChargeWebhook(txRef: String, transactionId: Long) {
        val purchase = purchaseRepository.findByTxRefForUpdate(txRef) ?: run {
            log.warn("Flutterwave webhook references unknown tx_ref {}", txRef)
            return
        }
        if (purchase.status == PurchaseStatus.PAID) return
        val transaction = flutterwaveClient.verifyTransaction(transactionId)
        applyTransaction(purchase, transaction, transactionId)
    }

    /**
     * Used by the reconciliation job, which is essential when a webhook is lost.
     */
    @Transactional
    fun reconcileOne(txRef: String) {
        val purchase = purchaseRepository.findByTxRefForUpdate(txRef) ?: return
        if (purchase.status != PurchaseStatus.PENDING) return
        val transaction = flutterwaveClient.verifyByReference(txRef) ?: return
        applyTransaction(purchase, transaction, transaction.id)
    }

    private fun applyTransaction(
        purchase: Purchase,
        transaction: FlutterwaveTransactionData,
        fallbackTransactionId: Long?,
    ) {
        val txRef = transaction.txRef
        if (txRef != null && txRef != purchase.txRef) {
            log.error("Flutterwave tx_ref mismatch for purchase {}: {}", purchase.id, txRef)
            return
        }
        val status = transaction.status?.lowercase(Locale.ROOT)
        if (status == "failed" || status == "cancelled") {
            markFailed(purchase, "Flutterwave reported ${transaction.status}.")
            return
        }
        if (status != "successful") return

        val amountMatches = transaction.amount != null &&
            transaction.amount.compareTo(BigDecimal.valueOf(purchase.amountXaf)) == 0
        val currencyMatches = transaction.currency?.equals("XAF", ignoreCase = true) == true
        if (!amountMatches || !currencyMatches) {
            purchaseRepository.update(purchase.copy(
                failureReason = "Provider amount/currency mismatch; manual review required."
            ))
            val buyer = userRepository.findById(purchase.buyerId)
            auditService.record(
                actorId = purchase.buyerId,
                actorEmail = buyer?.email,
                action = "PAYMENT_MISMATCH",
                entityType = "PURCHASE",
                entityId = purchase.id,
                details = mapOf(
                    "expectedAmount" to purchase.amountXaf,
                    "providerAmount" to transaction.amount?.toPlainString(),
                    "providerCurrency" to transaction.currency,
                ),
            )
            log.error(
                "Payment mismatch for purchase {} expected {} XAF, got {} {}",
                purchase.id,
                purchase.amountXaf,
                transaction.amount,
                transaction.currency,
            )
            return
        }

        if (purchase.status == PurchaseStatus.PAID) return
        purchaseRepository.update(purchase.copy(
            status = PurchaseStatus.PAID,
            paidAt = Instant.now(clock),
            providerTransactionId = (transaction.id ?: fallbackTransactionId)?.toString(),
            providerReference = transaction.flwRef,
            failureReason = null
            ))
        ledgerService.recordSale(purchase)

        val buyer = userRepository.findById(purchase.buyerId)
        val document = documentRepository.findById(purchase.documentId)
        if (buyer != null && document != null) {
            emailOutbox.enqueue(
                toEmail = buyer.email,
                subject = "Your KamerPapers purchase is ready",
                template = "templates/email/purchase-receipt",
                variables = mapOf(
                    "buyerName" to buyer.fullName,
                    "documentTitle" to document.title,
                    "courseCode" to document.courseCode,
                    "amountXaf" to purchase.amountXaf,
                    "purchaseId" to purchase.id.toString(),
                    "libraryUrl" to "${properties.frontendUrl.trimEnd('/')}/library",
                ),
            )
        }
        auditService.record(
            actorId = buyer?.id,
            actorEmail = buyer?.email,
            action = "PAYMENT_CONFIRMED",
            entityType = "PURCHASE",
            entityId = purchase.id,
            details = mapOf(
                "amountXaf" to purchase.amountXaf,
                "providerTransactionId" to purchase.providerTransactionId,
            ),
        )
    }

    @Transactional
    fun markFailed(txRef: String, reason: String) {
        val purchase = purchaseRepository.findByTxRefForUpdate(txRef) ?: return
        markFailed(purchase, reason)
    }

    private fun markFailed(purchase: Purchase, reason: String) {
        if (purchase.status != PurchaseStatus.PENDING) return
        purchaseRepository.update(purchase.copy(
            status = PurchaseStatus.FAILED,
            failureReason = reason.take(500)
        ))
        val buyer = userRepository.findById(purchase.buyerId)
        auditService.record(
            actorId = purchase.buyerId,
            actorEmail = buyer?.email,
            action = "PAYMENT_FAILED",
            entityType = "PURCHASE",
            entityId = purchase.id,
            details = mapOf("reason" to reason.take(500)),
        )
    }

    private fun toResponse(purchase: Purchase): PurchaseResponse {
        val document = documentRepository.findById(purchase.documentId) ?: error("Purchase has no document")
        return PurchaseResponse(
            id = purchase.id!!,
            documentId = document.id!!,
            documentTitle = document.title,
            courseCode = document.courseCode,
            amountXaf = purchase.amountXaf,
            status = purchase.status,
            downloadAvailable = purchase.status == PurchaseStatus.PAID,
            paidAt = purchase.paidAt,
            createdAt = purchase.createdAt,
        )
    }

    private fun Purchase.toCheckoutResponse(): CheckoutResponse = CheckoutResponse(
        purchaseId = id!!,
        txRef = txRef,
        checkoutUrl = checkOutUrl ?: throw ApiException(
            ErrorCode.PAYMENT_PROVIDER_ERROR,
            "Checkout link is not available yet.",
        ),
        amountXaf = amountXaf,
        expiresAt = checkOutExpiredAt ?: Instant.now(clock),
        statusUrl = "${properties.baseUrl.trimEnd('/')}/api/v1/purchases/$id",
    )

    private fun transform(page: Page<Purchase>): Page<PurchaseResponse> {
        return Page(
            content = page.content.map { toResponse(it) },
            size = page.size,
            page = page.page,
            totalElements = page.totalElements,
        )
    }
    private fun newTxRef(): String = "KP-${UUID.randomUUID().toString().replace("-", "").take(24)}"
}
