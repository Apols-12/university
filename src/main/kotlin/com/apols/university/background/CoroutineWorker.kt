package com.apols.university.background

import com.apols.university.bootstrap.AdminSeeder
import com.apols.university.bootstrap.TokenCleanupJob
import com.apols.university.email.EmailOutboxDispatcher
import com.apols.university.payment.PaymentReconciliationJob
import jakarta.annotation.PostConstruct
import jakarta.annotation.PreDestroy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration.Companion.seconds

@Component
class CoroutineWorker(
    private val adminSeeder: AdminSeeder,
    private val tokenCleanupJob: TokenCleanupJob,
    private val emailOutboxDispatcher: EmailOutboxDispatcher,
    private val paymentReconciliationJob: PaymentReconciliationJob
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val log = LoggerFactory.getLogger(javaClass)

    @PostConstruct
    fun start() {
        scope.launch {
            var backoffMs = 30L
            while (isActive) {
                try {
                    adminSeeder.run()
                    tokenCleanupJob.cleanup()
                    emailOutboxDispatcher.dispatch()
                    paymentReconciliationJob.reconcile()
                    delay(backoffMs.seconds)
                    backoffMs = 30L                    // reset after success
                } catch (e: CancellationException) {
                    throw e                             // never swallow cancellation
                } catch (e: Exception) {
                    log.error("Worker loop failed, retrying in {} ms", backoffMs, e)
                    delay(backoffMs.seconds)
                    backoffMs = (backoffMs * 2).coerceAtMost(30_000)
                }
            }

        }
    }

    @PreDestroy
    fun stop() = scope.cancel()
}