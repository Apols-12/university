package com.apols.university.payout

import com.apols.university.common.web.PageResponse
import com.apols.university.document.DocumentRepository
import com.apols.university.ledger.LedgerService
import com.apols.university.payout.dto.AuthorEarningsResponse
import com.apols.university.payout.dto.AuthorSaleResponse
import com.apols.university.purchase.PurchaseRepository
import com.apols.university.purchase.PurchaseStatus
import com.apols.university.purchase.dto.Purchase
import com.apols.university.security.UserPrincipal
import com.apols.university.user.UserRepository
import com.apols.university.user.dto.Page
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class AuthorEarningsService(
    private val purchaseRepository: PurchaseRepository,
    private val payoutRepository: PayoutRepository,
    private val documentRepository : DocumentRepository,
    private val userRepository : UserRepository,
    private val ledgerService: LedgerService,
) {
    @Transactional(readOnly = true)
    fun earnings(principal: UserPrincipal): AuthorEarningsResponse {
        val balance = ledgerService.authorBalance(principal.id)
        val lifetimeSales = purchaseRepository.sumAmountByAuthorIdAndStatus(principal.id, PurchaseStatus.PAID)
        val lifetimeEarnings = purchaseRepository.sumAuthorShareByAuthorId(principal.id, PurchaseStatus.PAID)
        val reserved = payoutRepository.sumAmountByAuthorIdAndStatusIn(
            principal.id,
            listOf(PayoutStatus.PENDING, PayoutStatus.PROCESSING),
        )
        val salesCount = purchaseRepository.countByAuthorIdAndStatus(principal.id, PurchaseStatus.PAID)
        val activePayout = payoutRepository.existsByAuthorIdAndStatusIn(
            principal.id,
            listOf(PayoutStatus.PENDING, PayoutStatus.PROCESSING),
        )
        val recentEntries = ledgerService.authorEntries(principal.id, 0, 10).content
        return AuthorEarningsResponse(
            availableBalanceXaf = balance,
            lifetimeSalesXaf = lifetimeSales,
            lifetimeEarningsXaf = lifetimeEarnings,
            reservedPayoutXaf = reserved,
            salesCount = salesCount,
            activePayout = activePayout,
            recentEntries = recentEntries,
        )
    }

    @Transactional(readOnly = true)
    fun sales(principal: UserPrincipal, page: Int, size: Int): PageResponse<AuthorSaleResponse> {
        val result = purchaseRepository.findByDocumentAuthorId(principal.id, page, size)
        val final = transform(result)
        return PageResponse.of(final)
    }

    private fun transform(page: Page<Purchase>): Page<AuthorSaleResponse> {
        return Page(
            content = page.content.map { toResponse(it) },
            size = page.size,
            page = page.page,
            totalElements = page.totalElements,
        )
    }

    private fun toResponse(purchase: Purchase) = AuthorSaleResponse(
        purchaseId = purchase.id!!,
        documentId = purchase.documentId,
        documentTitle = documentRepository.findById(purchase.documentId)?.title ?: "",
        courseCode = documentRepository.findById(purchase.documentId)?.courseCode ?: "",
        buyerName = userRepository.findById(purchase.buyerId)?.fullName ?: "",
        amountXaf = purchase.amountXaf,
        authorShareXaf = purchase.authorShareXaf,
        status = purchase.status,
        paidAt = purchase.paidAt,
        createdAt = purchase.createdAt,
    )
}
