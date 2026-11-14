package com.apols.university.payment

import com.apols.university.config.AppProperties
import com.apols.university.purchase.PurchaseRepository
import com.apols.university.purchase.PurchaseStatus
import org.slf4j.LoggerFactory
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import java.time.Clock
import java.time.Instant

/**
 * Webhooks are the fast path, not the only path. Every pending checkout is
 * re-queried against Flutterwave so a lost webhook cannot leave a paid buyer
 * without access.
 */
@Component
class PaymentReconciliationJob(
    private val purchaseRepository: PurchaseRepository,
    private val paymentService: PaymentService,
    private val properties: AppProperties,
    private val clock: Clock,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    @Scheduled(fixedDelay = 600_000, initialDelay = 120_000)
    fun reconcile() {
        val now = Instant.now(clock)
        val to = now.minus(properties.flutterwave.reconciliationMinAge)
        val from = now.minus(properties.flutterwave.reconciliationMaxAge)
        if (!to.isAfter(from)) return

        val pending = purchaseRepository.findForReconciliation(
            PurchaseStatus.PENDING,
            from,
            to,
            page = 0,
            size = properties.flutterwave.reconciliationBatchSize
        )
        if (pending.isEmpty()) return
        for ((id, _, _, _, _, _, _, _, txRef) in pending) {
            try {
                paymentService.reconcileOne(txRef)
            } catch (ex: Exception) {
                log.warn("Could not reconcile purchase {}: {}", id, ex.message)
            }
        }
        log.info("Reconciled {} pending purchases", pending.size)
    }
}
