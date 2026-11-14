package com.apols.university.admin

import com.apols.university.document.DocumentRepository
import com.apols.university.document.DocumentStatus
import com.apols.university.ledger.LedgerService
import com.apols.university.payout.PayoutRepository
import com.apols.university.payout.PayoutStatus
import com.apols.university.purchase.PurchaseRepository
import com.apols.university.purchase.PurchaseStatus
import com.apols.university.user.UserRepository
import com.apols.university.user.UserStatus
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

data class AdminStatsResponse(
    val usersTotal: Long,
    val usersActive: Long,
    val usersSuspended: Long,
    val documentsTotal: Long,
    val documentsPublished: Long,
    val documentsPendingReview: Long,
    val paidPurchases: Long,
    val grossSalesXaf: Long,
    val platformRevenueXaf: Long,
    val authorPayableXaf: Long,
    val pendingPayouts: Long,
    val pendingPayoutAmountXaf: Long,
)

@Service
class AdminStatsService(
    private val userRepository: UserRepository,
    private val documentRepository: DocumentRepository,
    private val purchaseRepository: PurchaseRepository,
    private val payoutRepository: PayoutRepository,
    private val ledgerService: LedgerService,
) {
    @Transactional(readOnly = true)
    fun stats(): AdminStatsResponse = AdminStatsResponse(
        usersTotal = userRepository.count(),
        usersActive = userRepository.countByStatus(UserStatus.ACTIVE),
        usersSuspended = userRepository.countByStatus(UserStatus.SUSPENDED),
        documentsTotal = documentRepository.count(),
        documentsPublished = documentRepository.countByStatus(DocumentStatus.PUBLISHED),
        documentsPendingReview = documentRepository.countByStatus(DocumentStatus.PENDING_REVIEW),
        paidPurchases = purchaseRepository.countByStatus(PurchaseStatus.PAID),
        grossSalesXaf = purchaseRepository.sumAmountByStatus(PurchaseStatus.PAID),
        platformRevenueXaf = ledgerService.platformRevenue(),
        authorPayableXaf = ledgerService.authorPayable(),
        pendingPayouts = payoutRepository.countByStatus(PayoutStatus.PENDING) +
            payoutRepository.countByStatus(PayoutStatus.PROCESSING),
        pendingPayoutAmountXaf = payoutRepository.sumAmountByStatus(PayoutStatus.PENDING) +
            payoutRepository.sumAmountByStatus(PayoutStatus.PROCESSING),
    )
}

@RestController
@RequestMapping("/api/v1/admin/stats")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Admin: stats")
class AdminStatsController(
    private val service: AdminStatsService,
) {
    @GetMapping
    @Operation(summary = "Marketplace, revenue and payout totals")
    fun stats(): AdminStatsResponse = service.stats()
}
