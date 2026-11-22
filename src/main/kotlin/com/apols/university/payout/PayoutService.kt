package com.apols.university.payout

import com.apols.university.audit.AuditService
import com.apols.university.common.error.ApiException
import com.apols.university.common.error.ConflictException
import com.apols.university.common.error.ErrorCode
import com.apols.university.common.error.NotFoundException
import com.apols.university.common.web.PageResponse
import com.apols.university.config.AppProperties
import com.apols.university.email.EmailOutboxService
import com.apols.university.ledger.LedgerService
import com.apols.university.payment.FlutterwaveClient
import com.apols.university.payment.FlutterwaveTransferCommand
import com.apols.university.payout.dto.ApprovePayoutRequest
import com.apols.university.payout.dto.PayoutRequest
import com.apols.university.payout.dto.PayoutResponse
import com.apols.university.payout.dto.ResolvePayoutRequest
import com.apols.university.security.UserPrincipal
import com.apols.university.user.Role
import com.apols.university.user.UserRepository
import com.apols.university.user.UserStatus
import com.apols.university.user.dto.Page
import com.apols.university.user.dto.User
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.Instant
import java.util.Locale
import java.util.UUID

@Service
class PayoutService(
    private val payoutRepository: PayoutRepository,
    private val userRepository: UserRepository,
    private val ledgerService: LedgerService,
    private val flutterwaveClient: FlutterwaveClient,
    private val emailOutbox: EmailOutboxService,
    private val auditService: AuditService,
    private val properties: AppProperties,
    private val clock: Clock,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    @Transactional
    fun request(principal: UserPrincipal, request: PayoutRequest): PayoutResponse {
        val author = userRepository.findByIdForUpdate(principal.id)
            ?: throw ApiException(ErrorCode.UNAUTHORIZED)
        if (author.status != UserStatus.ACTIVE) throw ApiException(ErrorCode.ACCOUNT_DISABLED)
        if (!author.emailVerified) throw ApiException(ErrorCode.EMAIL_NOT_VERIFIED)
        if (author.role != Role.AUTHOR) throw ApiException(ErrorCode.FORBIDDEN, "Only authors can request payouts.")
        if (request.amountXaf < properties.revenue.minPayoutXaf) {
            throw ApiException(
                ErrorCode.INSUFFICIENT_BALANCE,
                "The minimum payout is ${properties.revenue.minPayoutXaf} XAF.",
            )
        }
        if (payoutRepository.existsByAuthorIdAndStatusIn(
                author.id,
                listOf(PayoutStatus.PENDING, PayoutStatus.PROCESSING),
            )
        ) {
            throw ConflictException(
                "You already have a payout awaiting completion.",
                ErrorCode.PAYOUT_ALREADY_ACTIVE,
            )
        }
        val balance = ledgerService.authorBalance(author.id)
        if (request.amountXaf > balance) {
            throw ApiException(
                ErrorCode.INSUFFICIENT_BALANCE,
                "Your available balance is $balance XAF.",
            )
        }

        val payout = Payout(
            authorId = author.id,
            amountXaf = request.amountXaf,
            status = PayoutStatus.PENDING,
            network = request.network,
            phoneNumber = request.phoneNumber,
            accountName = request.accountName,
            providerReference = "PAYOUT-${UUID.randomUUID()}"

        )
        val payoutId = payoutRepository.save(payout)
        val savedPayout = payout.copy(id = payoutId)
        ledgerService.reservePayout(savedPayout)
        auditService.record(
            actor = author,
            action = "PAYOUT_REQUESTED",
            entityType = "PAYOUT",
            entityId = savedPayout.id,
            details = mapOf("amountXaf" to payout.amountXaf, "network" to payout.network.name),
        )
        return toResponse(savedPayout)
    }

    @Transactional(readOnly = true)
    fun listMine(principal: UserPrincipal, page: Int, size: Int): PageResponse<PayoutResponse> {
        val result = payoutRepository.findByAuthorId(principal.id, page, size)
        val final = transform(result)
        return PageResponse.of(final)
    }

    @Transactional(readOnly = true)
    fun adminList(status: PayoutStatus?, page: Int, size: Int): PageResponse<PayoutResponse> {
        val result = if (status == null) {
            payoutRepository.findAll(page, size)
        } else {
            payoutRepository.findByStatus(status, page, size)
        }
        val final = transform(result)
        return PageResponse.of(final)
    }

    @Transactional
    fun approve(
        admin: UserPrincipal,
        payoutId: UUID,
        request: ApprovePayoutRequest,
    ): PayoutResponse {
        val payout = lock(payoutId)
        if (payout.status != PayoutStatus.PENDING) {
            throw ConflictException("Only pending payouts can be approved.")
        }
        val reviewer = actingUser(admin)

        if (!properties.flutterwave.transferEnabled) {
            val reference = request.providerReference?.trim()
                ?: throw ApiException(
                    ErrorCode.BAD_REQUEST,
                    "Automated transfers are disabled; provide the mobile-money transfer reference.",
                )
            markPaid(lock(payoutId), reference)
            return toResponse(lock(payoutId))
        }

        if (request.providerReference != null) {
            // An explicit reference is an audited manual transfer.
            markPaid(lock(payoutId), request.providerReference.trim())
            return toResponse(lock(payoutId))
        }

        payoutRepository.update(payout.copy(status = PayoutStatus.PROCESSING, reviewedBy = reviewer.id, reviewedAt = Instant.now(clock)))
        val reference = payout.providerReference ?: "PAYOUT-${payout.id}"
        payoutRepository.update(payout.copy(providerReference = reference))
        try {
            val transfer = flutterwaveClient.createTransfer(
                FlutterwaveTransferCommand(
                    reference = reference,
                    amountXaf = payout.amountXaf,
                    network = payout.network.name,
                    phoneNumber = payout.phoneNumber,
                    accountName = payout.accountName,
                ),
            )

            payoutRepository.update(payout.copy(providerTransferId = transfer.id?.toString()!!))
            when (transfer.status?.lowercase(Locale.ROOT)) {
                "successful", "success" -> markPaid(lock(payoutId), reference)
                "failed", "cancelled" -> failAndRelease(payout, "Flutterwave rejected the transfer.")
                else -> {
                    payoutRepository.update(payout.copy(status = PayoutStatus.PROCESSING, failedReason = "Awaiting provider confirmation."))
                }
            }
        } catch (ex: ApiException) {
            // Never mark a transfer failed on an ambiguous timeout: the money
            // may already be in flight. Keep funds reserved and require an
            // explicit admin resolution against the Flutterwave dashboard.
            log.warn("Payout {} transfer result is ambiguous: {}", payout.id, ex.message)
            payoutRepository.update(payout.copy(status = PayoutStatus.PROCESSING, failedReason = "Transfer result unknown; verify in Flutterwave and resolve manually."))
            auditService.record(
                actor = reviewer,
                action = "PAYOUT_TRANSFER_UNCERTAIN",
                entityType = "PAYOUT",
                entityId = payout.id,
                details = mapOf("message" to ex.message),
            )
        }
        return toResponse(lock(payoutId))
    }

    @Transactional
    fun reject(admin: UserPrincipal, payoutId: UUID, reason: String): PayoutResponse {
        val payout = lock(payoutId)
        if (payout.status != PayoutStatus.PENDING) {
            throw ConflictException("Only pending payouts can be rejected.")
        }
        val reviewer = actingUser(admin)
        payoutRepository.update(payout.copy(status = PayoutStatus.REJECTED, reviewedBy = reviewer.id, reviewedAt = Instant.now(clock), failedReason = reason.trim()))
        ledgerService.releasePayout(payout)
        auditService.record(
            actor = reviewer,
            action = "PAYOUT_REJECTED",
            entityType = "PAYOUT",
            entityId = payout.id,
            details = mapOf("reason" to reason.trim()),
        )
        return toResponse(lock(payoutId))
    }

    @Transactional
    fun resolve(admin: UserPrincipal, payoutId: UUID, request: ResolvePayoutRequest): PayoutResponse {
        val payout = lock(payoutId)
        if (payout.status != PayoutStatus.PROCESSING) {
            throw ConflictException("Only payouts in PROCESSING can be resolved.")
        }
        val reviewer = actingUser(admin)
        when (request.status) {
            PayoutStatus.PAID -> {
                val reference = request.providerReference?.trim()
                    ?: payout.providerReference
                    ?: throw ApiException(ErrorCode.BAD_REQUEST, "A transfer reference is required.")
                markPaid(lock(payoutId), reference)
            }

            PayoutStatus.FAILED, PayoutStatus.REJECTED -> {
                payoutRepository.update(
                    payout.copy(
                        status = request.status,
                        failedReason = request.reason?.trim() ?: "Marked as failed by an administrator.",
                        reviewedBy = reviewer.id,
                        reviewedAt = Instant.now(clock)
                    )
                )
                ledgerService.releasePayout(payout)
                auditService.record(
                    actor = reviewer,
                    action = "PAYOUT_RESOLVED_FAILED",
                    entityType = "PAYOUT",
                    entityId = payout.id,
                    details = mapOf("reason" to payout.failedReason),
                )
            }

            else -> throw ApiException(
                ErrorCode.BAD_REQUEST,
                "A payout can only be resolved as PAID or FAILED.",
            )
        }
        return toResponse(lock(payoutId))
    }

    @Transactional
    fun processTransferWebhook(reference: String, providerStatus: String, transferId: String?) {
        val payout = payoutRepository.findByProviderReferenceForUpdate(reference) ?: run {
            log.warn("Flutterwave transfer webhook references unknown payout {}", reference)
            return
        }
        if (payout.status == PayoutStatus.PAID) return
        when (providerStatus.lowercase(Locale.ROOT)) {
            "successful", "success" -> markPaid(payout, reference, transferId)
            "failed", "cancelled" -> failAndRelease(payout, "Flutterwave reported $providerStatus.")
            else -> Unit
        }
    }

    private fun markPaid(payout: Payout, reference: String, transferId: String? = payout.providerTransferId) {
        payoutRepository.update(payout.copy(
            status = PayoutStatus.PAID,
            providerReference = reference,
            providerTransferId = transferId,
            failedReason = null,
            paidAt = Instant.now(clock),
            reviewedAt = Instant.now(clock)
        ))
        userRepository.findById(payout.authorId)?.let { author ->
            emailOutbox.enqueue(
                toEmail = author.email,
                subject = "Your KamerPapers payout was sent",
                template = "templates/email/payout-paid",
                variables = mapOf(
                    "fullName" to author.fullName,
                    "amountXaf" to payout.amountXaf,
                    "network" to payout.network.name,
                    "phoneNumber" to payout.phoneNumber,
                    "reference" to reference,
                ),
            )
        }
        val author = userRepository.findById(payout.authorId)
        auditService.record(
            actorId = payout.authorId,
            actorEmail = author?.email,
            action = "PAYOUT_PAID",
            entityType = "PAYOUT",
            entityId = payout.id,
            details = mapOf("amountXaf" to payout.amountXaf, "reference" to reference),
        )
    }

    private fun failAndRelease(payout: Payout, reason: String) {
        val user = userRepository.findById(payout.authorId)
        payoutRepository.update(payout.copy(
            status = PayoutStatus.REJECTED,
            failedReason = reason.take(500)
        ))
        ledgerService.releasePayout(payout)
        auditService.record(
            actorId = payout.authorId,
            actorEmail = user?.email,
            action = "PAYOUT_FAILED",
            entityType = "PAYOUT",
            entityId = payout.id,
            details = mapOf("reason" to reason),
        )
    }

    private fun lock(payoutId: UUID): Payout = payoutRepository.findByIdForUpdate(payoutId)
        ?: throw NotFoundException("Payout not found.")

    private fun transform(page: Page<Payout>): Page<PayoutResponse> {
        return Page(
            content = page.content.map { toResponse(it) },
            size = page.size,
            page = page.page,
            totalElements = page.totalElements,
        )
    }
    private fun actingUser(principal: UserPrincipal): User =
        userRepository.findById(principal.id) ?: throw  ApiException(ErrorCode.UNAUTHORIZED)

    private fun toResponse(payout: Payout): PayoutResponse = PayoutResponse(
        id = payout.id!!,
        amountXaf = payout.amountXaf,
        status = payout.status,
        network = payout.network,
        phoneNumber = payout.phoneNumber,
        accountName = payout.accountName,
        providerReference = payout.providerReference,
        failureReason = payout.failedReason,
        createdAt = payout.createdAt,
        paidAt = payout.paidAt,
    )
}
