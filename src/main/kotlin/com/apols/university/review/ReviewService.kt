package com.apols.university.review

import com.apols.university.audit.AuditService
import com.apols.university.common.error.ApiException
import com.apols.university.common.error.ConflictException
import com.apols.university.common.error.ErrorCode
import com.apols.university.common.error.NotFoundException
import com.apols.university.common.web.PageResponse
import com.apols.university.document.DocumentRepository
import com.apols.university.document.DocumentStatus
import com.apols.university.payout.Payout
import com.apols.university.payout.dto.PayoutResponse
import com.apols.university.purchase.PurchaseRepository
import com.apols.university.purchase.PurchaseStatus
import com.apols.university.review.dto.ReviewRequest
import com.apols.university.review.dto.ReviewResponse
import com.apols.university.security.UserPrincipal
import com.apols.university.user.UserRepository
import com.apols.university.user.UserStatus
import com.apols.university.user.dto.Page
import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Service
class ReviewService(
    private val reviewRepository: ReviewRepository,
    private val userRepository: UserRepository,
    private val documentRepository: DocumentRepository,
    private val purchaseRepository: PurchaseRepository,
    private val auditService: AuditService,
) {
    @Transactional
    fun create(principal: UserPrincipal, documentId: UUID, request: ReviewRequest): ReviewResponse {
        if (!principal.emailVerified) throw ApiException(ErrorCode.EMAIL_NOT_VERIFIED)
        if (principal.status != UserStatus.ACTIVE) throw ApiException(ErrorCode.ACCOUNT_DISABLED)
        val document = documentRepository.findById(documentId) ?: throw NotFoundException("Document not found.")

        if (document.status != DocumentStatus.PUBLISHED) throw NotFoundException("Document not found.")
        if (document.authorId == principal.id) {
            throw ApiException(ErrorCode.FORBIDDEN, "You cannot review your own document.")
        }
        val purchase = purchaseRepository.findFirstByBuyerIdAndDocumentIdAndStatusInOrderByCreatedAtDesc(
            principal.id,
            documentId,
            listOf(PurchaseStatus.PAID),
        ) ?: throw ApiException(ErrorCode.FORBIDDEN, "Only buyers can review this document.")
        if (reviewRepository.existsByDocumentIdAndBuyerId(documentId, principal.id)) {
            throw ConflictException("You have already reviewed this document.")
        }

        val review = Review(
            purchaseId = purchase.id!!,
            documentId = purchase.documentId,
            buyerId = purchase.buyerId,
            rating = request.rating,
            comment = request.comment?.trim()?.takeIf { it.isNotEmpty() }
        )

        reviewRepository.save(review)
        documentRepository.applyRatingDelta(documentId, request.rating.toLong(), 1)
        val buyer = userRepository.findById(purchase.buyerId)
        auditService.record(
            actor = buyer,
            action = "REVIEW_CREATED",
            entityType = "REVIEW",
            entityId = review.id,
            details = mapOf("documentId" to documentId.toString(), "rating" to request.rating),
        )
        return toResponse(review)
    }

    @Transactional
    fun update(principal: UserPrincipal, reviewId: UUID, request: ReviewRequest): ReviewResponse {
        val review = reviewRepository.findByIdAndBuyerId(reviewId, principal.id)
            ?: throw NotFoundException("Review not found.")
        val previous = review.rating
        reviewRepository.update(review.copy(
            rating = request.rating,
            comment = request.comment?.trim()?.takeIf { it.isNotEmpty() }
        ))
        val documentId = review.documentId ?: throw IllegalStateException("Review has no document")
        documentRepository.applyRatingDelta(documentId, (request.rating - previous).toLong(), 0)
        val buyer = userRepository.findById(review.buyerId)
        auditService.record(
            actor = buyer,
            action = "REVIEW_UPDATED",
            entityType = "REVIEW",
            entityId = review.id,
            details = mapOf("rating" to request.rating),
        )
        return toResponse(review)
    }

    @Transactional
    fun delete(principal: UserPrincipal, reviewId: UUID) {
        val review = reviewRepository.findByIdAndBuyerId(reviewId, principal.id)
            ?: throw NotFoundException("Review not found.")
        val documentId = review.documentId ?: throw IllegalStateException("Review has no document")
        reviewRepository.delete(review.id!!)
        documentRepository.applyRatingDelta(documentId, -review.rating.toLong(), -1)
        auditService.record(
            actorId = principal.id,
            actorEmail = principal.email,
            action = "REVIEW_DELETED",
            entityType = "REVIEW",
            entityId = reviewId,
        )
    }

    @Transactional(readOnly = true)
    fun list(documentId: UUID, page: Int, size: Int): PageResponse<ReviewResponse> {
        val document = documentRepository.findById(documentId) ?: throw NotFoundException("Document not found.")
        if (document.status != DocumentStatus.PUBLISHED) throw NotFoundException("Document not found.")
        val result = reviewRepository.findByDocumentId(documentId, page, size)
        val final = transform(result)
        return PageResponse.of(final)
    }

    private fun transform(page: Page<Review>): Page<ReviewResponse> {
        return Page(
            content = page.content.map { toResponse(it) },
            size = page.size,
            page = page.page,
            totalElements = page.totalElements,
        )
    }
    private fun toResponse(review: Review): ReviewResponse = ReviewResponse(
        id = review.id!!,
        documentId = review.documentId,
        rating = review.rating,
        comment = review.comment,
        buyerName = userRepository.findById(review.buyerId)?.fullName ?: "Deleted buyer",
        createdAt = review.createdAt,
        updatedAt = review.updatedAt,
    )
}
