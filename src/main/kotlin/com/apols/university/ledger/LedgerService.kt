package com.apols.university.ledger

import com.apols.university.common.web.PageResponse
import com.apols.university.document.DocumentRepository
import com.apols.university.payout.Payout
import com.apols.university.purchase.dto.Purchase
import com.apols.university.user.UserRepository
import com.apols.university.user.dto.Page
import com.apols.university.user.dto.User
import org.slf4j.LoggerFactory
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.util.UUID

@Service
class LedgerService(
    private val repository: LedgerRepository,
    private val documentRepository: DocumentRepository,
    private val userRepository: UserRepository
) {
    private val log = LoggerFactory.getLogger(javaClass)

    @Transactional
    fun recordSale(purchase: Purchase) {
        val document = documentRepository.findById(purchase.documentId) ?: error("Purchase has no document")
        val author = userRepository.findById(document.authorId) ?: error("Document has no author")

        record(
            author = author,
            account = LedgerAccount.AUTHOR_PAYABLE,
            entryType = LedgerEntryType.SALE_AUTHOR_SHARE,
            amountXaf = purchase.authorShareXaf,
            referenceType = LedgerReferenceType.PURCHASE,
            referenceId = purchase.id!!,
            description = "Author share for ${document.title}",
        )
        record(
            author = null,
            account = LedgerAccount.PLATFORM_REVENUE,
            entryType = LedgerEntryType.SALE_PLATFORM_SHARE,
            amountXaf = purchase.platformShareXaf,
            referenceType = LedgerReferenceType.PURCHASE,
            referenceId = purchase.id,
            description = "Platform share for ${document.courseCode}",
        )
    }

    @Transactional
    fun reservePayout(payout: Payout) {
        val author = userRepository.findById(payout.authorId) ?: error("Payout has no author")
        record(
            author = author,
            account = LedgerAccount.AUTHOR_PAYABLE,
            entryType = LedgerEntryType.PAYOUT_RESERVE,
            amountXaf = -payout.amountXaf,
            referenceType = LedgerReferenceType.PAYOUT,
            referenceId = payout.id!!,
            description = "Payout reservation",
        )
    }

    @Transactional
    fun releasePayout(payout: Payout) {
        val author = userRepository.findById(payout.authorId) ?: error("Payout has no author")
        record(
            author = author,
            account = LedgerAccount.AUTHOR_PAYABLE,
            entryType = LedgerEntryType.PAYOUT_RELEASE,
            amountXaf = payout.amountXaf,
            referenceType = LedgerReferenceType.PAYOUT,
            referenceId = payout.id!!,
            description = "Payout released",
        )
    }

    @Transactional(readOnly = true)
    fun authorBalance(authorId: UUID): Long = repository.authorBalance(authorId)

    @Transactional(readOnly = true)
    fun platformRevenue(): Long = repository.totalForAccount(LedgerAccount.PLATFORM_REVENUE)

    @Transactional(readOnly = true)
    fun authorPayable(): Long = repository.totalForAccount(LedgerAccount.AUTHOR_PAYABLE)

    @Transactional(readOnly = true)
    fun authorEntries(authorId: UUID, page: Int, size: Int): PageResponse<LedgerEntryResponse> {
        val result = repository.findByAuthorIdOrderByCreatedAtDesc(authorId, page, size)
        val final = transform(result)
        return PageResponse.of(final)
    }

    private fun record(
        author: User?,
        account: LedgerAccount,
        entryType: LedgerEntryType,
        amountXaf: Long,
        referenceType: LedgerReferenceType,
        referenceId: UUID,
        description: String,
    ) {
        if (amountXaf == 0L) return
        val exists = repository.existsByEntryTypeAndReferenceTypeAndReferenceIdAndAccountType(
            entryType,
            referenceType,
            referenceId,
            account,
        )
        if (exists) return
        try {
            repository.save(
                LedgerEntry(
                    authorId = author?.id,
                    entryType = entryType,
                    accountType = account,
                    referenceType = referenceType,
                    referenceId = referenceId,
                    description = description,
                    amountXaf = amountXaf,
                )
            )
        } catch (ex: DataIntegrityViolationException) {
            // The unique key is the final idempotency guard if two workers race.
            ex.printStackTrace()
            log.warn("Ledger entry already exists for {} {} {}", entryType, referenceType, referenceId)
        }
    }

    private fun transform(page: Page<LedgerEntry>): Page<LedgerEntryResponse> {
        return Page(
            content = page.content.map { toResponse(it) },
            size = page.size,
            page = page.page,
            totalElements = page.totalElements,
        )
    }
}

private fun toResponse(ledger: LedgerEntry) =  LedgerEntryResponse (
    id = ledger.id!!,
    entryType = ledger.entryType,
    amountXaf = ledger.amountXaf,
    description = ledger.description,
    createdAt = ledger.createdAt
)
data class LedgerEntryResponse(
    val id: UUID,
    val entryType: LedgerEntryType,
    val amountXaf: Long,
    val description: String,
    val createdAt: Instant,
)
