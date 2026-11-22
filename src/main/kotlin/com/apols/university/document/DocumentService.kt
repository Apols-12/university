package com.apols.university.document

import com.apols.university.audit.AuditService
import com.apols.university.common.error.ApiException
import com.apols.university.common.error.ConflictException
import com.apols.university.common.error.ErrorCode
import com.apols.university.common.error.NotFoundException
import com.apols.university.common.web.PageResponse
import com.apols.university.config.AppProperties
import com.apols.university.document.dto.AuthorSummary
import com.apols.university.document.dto.Document
import com.apols.university.document.dto.DocumentCreateRequest
import com.apols.university.document.dto.DocumentDetailResponse
import com.apols.university.document.dto.DocumentFilter
import com.apols.university.document.dto.DocumentSummaryResponse
import com.apols.university.document.dto.DocumentUpdateRequest
import com.apols.university.document.dto.DownloadResponse
import com.apols.university.document.storage.StorageService
import com.apols.university.email.EmailOutboxService
import com.apols.university.purchase.PurchaseRepository
import com.apols.university.purchase.PurchaseStatus
import com.apols.university.security.UserPrincipal
import com.apols.university.user.Role
import com.apols.university.user.UserRepository
import com.apols.university.user.UserStatus
import com.apols.university.user.dto.Page
import com.apols.university.user.dto.User
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Pageable
import org.springframework.data.domain.Sort
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.multipart.MultipartFile
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Clock
import java.time.Instant
import java.util.Locale
import java.util.UUID

@Service
class DocumentService(
    private val documentRepository: DocumentRepository,
    private val userRepository: UserRepository,
    private val purchaseRepository: PurchaseRepository,
    private val storage: StorageService,
    private val pdfService: PdfService,
    private val emailOutbox: EmailOutboxService,
    private val auditService: AuditService,
    private val properties: AppProperties,
    private val clock: Clock,
) {
    @Transactional
    fun create(
        principal: UserPrincipal,
        request: DocumentCreateRequest,
        file: MultipartFile,
    ): DocumentDetailResponse {
        val author = requireAuthor(principal.id)
        validatePrice(request.priceXaf)
        validateAcademicYear(request.academicYear)
        validatePdfContentType(file)
        val bytes = readBytes(file)
        val pdf = pdfService.validateAndBuildPreview(bytes)
        val tags = sanitizeTags(request.tags)

        val documentId = UUID.randomUUID()
        val objectKey = storage.documentKey(author.id, documentId)
        val previewKey = storage.previewKey(documentId)

        storage.put(objectKey, bytes, "application/pdf")
        try {
            storage.put(previewKey, pdf.previewBytes, "application/pdf")
            val document = Document(
                authorId = author.id,
                title = request.title,
                description = request.description,
                type = request.type,
                courseCode = request.courseCode.trim().uppercase(Locale.ROOT),
                courseTitle = request.courseTitle.trim(),
                university = request.university.trim(),
                faculty = request.faculty?.trim()?.takeIf { it.isNotEmpty() },
                department = request.department?.trim()?.takeIf { it.isNotEmpty() },
                level = request.level,
                academicYear = request.academicYear.trim(),
                semester = request.semester,
                priceXaf = request.priceXaf,
                objectKey = objectKey,
                previewKey = previewKey,
                fileSizeBytes = pdf.sizeBytes,
                pageCount = pdf.pageCount,
                tags = tags.joinToString(),
                status = DocumentStatus.PENDING_REVIEW
            )

            val savedDocument = documentRepository.save(document)
            auditService.record(
                actor = author,
                action = "DOCUMENT_SUBMITTED",
                entityType = "DOCUMENT",
                entityId = savedDocument.id,
            )
            return toDetail(savedDocument, principal, purchased = false)
        } catch (ex: Exception) {
            storage.delete(objectKey)
            storage.delete(previewKey)
            throw ex
        }
    }

    @Transactional
    fun update(
        principal: UserPrincipal,
        documentId: UUID,
        request: DocumentUpdateRequest,
    ): DocumentDetailResponse {
        val document = findOwned(principal.id, documentId)
        if (document.status == DocumentStatus.SUSPENDED) {
            throw ApiException(ErrorCode.FORBIDDEN, "A suspended document cannot be edited.")
        }

        request.title?.let { documentRepository.update( document.copy(title = it.trim())) }
        request.description?.let { documentRepository.update( document.copy(description = it.trim())) }
        request.type?.let { documentRepository.update(document.copy(type = it)) }
        request.courseCode?.let { documentRepository.update(document.copy(courseCode = it.trim().uppercase(Locale.ROOT))) }
        request.courseTitle?.let { documentRepository.update(document.copy(courseTitle = it.trim())) }
        request.university?.let { documentRepository.update(document.copy(university = it.trim())) }
        request.faculty?.let { documentRepository.update(document.copy(faculty = it.trim().takeIf(String::isNotEmpty))) }
        request.department?.let { documentRepository.update(document.copy(department = it.trim().takeIf(String::isNotEmpty))) }
        request.level?.let { documentRepository.update(document.copy(level = it)) }
        request.academicYear?.let {
            validateAcademicYear(it)
            documentRepository.update(document.copy(academicYear = it.trim()))
        }
        request.semester?.let { documentRepository.update(document.copy(semester = it)) }
        request.priceXaf?.let {
            validatePrice(it)
            documentRepository.update(document.copy(priceXaf = it))
        }
        request.tags?.let { documentRepository.update(document.copy(tags = sanitizeTags(it).joinToString())) }

        if (document.status == DocumentStatus.REJECTED) {
            documentRepository.save(document.copy(status = DocumentStatus.PENDING_REVIEW, rejectionReason = null, publishedAt = null))
        }
        auditService.record(
            actor = userRepository.findById(document.authorId),
            action = "DOCUMENT_UPDATED",
            entityType = "DOCUMENT",
            entityId = document.id,
        )
        return toDetail(document, principal, purchased = false)
    }

    @Transactional
    fun replaceFile(
        principal: UserPrincipal,
        documentId: UUID,
        file: MultipartFile,
    ): DocumentDetailResponse {
        val document = findOwned(principal.id, documentId)
        if (document.status == DocumentStatus.SUSPENDED) {
            throw ApiException(ErrorCode.FORBIDDEN, "A suspended document cannot be edited.")
        }
        val paidSales = purchaseRepository.countByDocumentIdAndStatus(documentId, PurchaseStatus.PAID)
        if (document.status == DocumentStatus.PUBLISHED && paidSales > 0) {
            throw ConflictException(
                "This document already has buyers. Publish a new version as a separate document instead.",
                ErrorCode.DOCUMENT_HAS_SALES,
            )
        }

        validatePdfContentType(file)
        val newBytes = readBytes(file)
        val pdf = pdfService.validateAndBuildPreview(newBytes)
        val objectKey = document.objectKey
        val oldPreviewKey = document.previewKey
        val oldBytes = storage.get(objectKey)
        val oldPreview = oldPreviewKey?.let { storage.get(it) }
        val previewKey = storage.previewKey(document.id!!)

        storage.put(objectKey, newBytes, "application/pdf")
        try {
            storage.put(previewKey, pdf.previewBytes, "application/pdf")
            documentRepository.update(document.copy(previewKey = previewKey, fileSizeBytes = pdf.sizeBytes, pageCount = pdf.pageCount, status = DocumentStatus.PENDING_REVIEW, rejectionReason = null, publishedAt = null))
        } catch (ex: Exception) {
            // Restore the previous bytes so a failed database write does not
            // silently replace a document with unreviewed content.
            storage.put(objectKey, oldBytes, "application/pdf")
            if (oldPreview != null) {
                storage.put(oldPreviewKey, oldPreview, "application/pdf")
            }
            throw ex
        }
        auditService.record(
            actor = userRepository.findById(document.authorId),
            action = "DOCUMENT_FILE_REPLACED",
            entityType = "DOCUMENT",
            entityId = document.id,
        )
        return toDetail(document, principal, purchased = false)
    }

    @Transactional
    fun delete(principal: UserPrincipal, documentId: UUID) {
        val document = findOwned(principal.id, documentId)
        val paidSales = purchaseRepository.countByDocumentIdAndStatus(documentId, PurchaseStatus.PAID)
        if (paidSales > 0) {
            throw ConflictException(
                "This document has sales and must remain available to buyers.",
                ErrorCode.DOCUMENT_HAS_SALES,
            )
        }
        purchaseRepository.deleteByDocumentId(documentId)
        val objectKey = document.objectKey
        val previewKey = document.previewKey
        documentRepository.delete(document.id!!)
        storage.delete(objectKey)
        previewKey?.let(storage::delete)
        auditService.record(
            actorId = principal.id,
            actorEmail = principal.email,
            action = "DOCUMENT_DELETED",
            entityType = "DOCUMENT",
            entityId = documentId,
        )
    }

    @Transactional(readOnly = true)
    fun search(filter: DocumentFilter, page: Int, size: Int, sort: String?): PageResponse<DocumentSummaryResponse> {
        if (filter.minPriceXaf != null && filter.maxPriceXaf != null &&
            filter.minPriceXaf > filter.maxPriceXaf
        ) {
            throw ApiException(ErrorCode.BAD_REQUEST, "minPriceXaf must not exceed maxPriceXaf.")
        }
        val result = documentRepository.search(filter, page, size, sort)
        val final = Page(
            content = result.content.map { toSummary(it) },
            totalElements = result.totalElements,
            size = result.size,
            page = result.page,
        )
        return PageResponse.of(final)
    }

    @Transactional(readOnly = true)
    fun getPublic(documentId: UUID, principal: UserPrincipal?): DocumentDetailResponse {
        val document = documentRepository.findDetailedById(documentId)
            ?: throw NotFoundException("Document not found.")
        if (document.status != DocumentStatus.PUBLISHED) {
            throw NotFoundException("Document not found.")
        }
        val purchased = principal != null && purchaseRepository.existsByBuyerIdAndDocumentIdAndStatus(
            principal.id,
            documentId,
            PurchaseStatus.PAID,
        )
        return toDetail(document, principal, purchased)
    }

    @Transactional(readOnly = true)
    fun preview(documentId: UUID): DownloadResponse {
        val document = documentRepository.findDetailedById(documentId)
            ?: throw NotFoundException("Document not found.")
        if (document.status != DocumentStatus.PUBLISHED) {
            throw NotFoundException("Document not found.")
        }
        val previewKey = document.previewKey ?: throw NotFoundException("No preview is available.")
        val url = storage.presignGet(
            key = previewKey,
            fileName = "${fileBaseName(document)}-preview.pdf",
            contentType = "application/pdf",
            inline = true,
        )
        return DownloadResponse(url, properties.storage.presignTtl.seconds, "${fileBaseName(document)}-preview.pdf")
    }

    @Transactional
    fun download(principal: UserPrincipal, documentId: UUID): DownloadResponse {
        val document = documentRepository.findDetailedById(documentId)
            ?: throw NotFoundException("Document not found.")
        val isOwner = document.authorId == principal.id
        val isAdmin = principal.role == Role.ADMIN
        if (document.status != DocumentStatus.PUBLISHED && !isOwner && !isAdmin) {
            throw NotFoundException("Document not found.")
        }
        if (!isOwner && !isAdmin && !purchaseRepository.existsByBuyerIdAndDocumentIdAndStatus(
                principal.id,
                documentId,
                PurchaseStatus.PAID,
            )
        ) {
            throw ApiException(ErrorCode.FORBIDDEN, "Purchase this document before downloading it.")
        }

        val fileName = "${fileBaseName(document)}.pdf"
        val url = storage.presignGet(document.objectKey, fileName, "application/pdf", inline = false)
        documentRepository.incrementDownloadCount(documentId)
        auditService.record(
            actorId = principal.id,
            actorEmail = principal.email,
            action = "DOCUMENT_DOWNLOADED",
            entityType = "DOCUMENT",
            entityId = documentId,
            ipAddress = null,
        )
        return DownloadResponse(url, properties.storage.presignTtl.seconds, fileName)
    }

    @Transactional(readOnly = true)
    fun listMine(principal: UserPrincipal, page: Int, size: Int): PageResponse<DocumentSummaryResponse> {
        requireAuthor(principal.id)
        val result = documentRepository.findByAuthorId(principal.id, page, size)
        val final = Page(
            content = result.content.map { toSummary(it) },
            size = result.size,
            page = result.page,
            totalElements = result.totalElements,
        )
        return PageResponse.of(final)
    }

    @Transactional(readOnly = true)
    fun getMine(principal: UserPrincipal, documentId: UUID): DocumentDetailResponse {
        val document = documentRepository.findDetailedById(documentId)
            ?: throw NotFoundException("Document not found.")
        if (document.authorId != principal.id) throw NotFoundException("Document not found.")
        return toDetail(document, principal, purchased = false)
    }

    @Transactional(readOnly = true)
    fun getForAdmin(documentId: UUID): DocumentDetailResponse {
        val document = documentRepository.findDetailedById(documentId)
            ?: throw NotFoundException("Document not found.")
        return toDetail(document, null, purchased = false)
    }

    @Transactional(readOnly = true)
    fun listForAdmin(status: DocumentStatus?, page: Int, size: Int): PageResponse<DocumentSummaryResponse> {
        val result = if (status == null) {
            documentRepository.findAll(page, size)
        } else {
            documentRepository.findByStatus(status, page, size)
        }
        val final = Page(
            content = result.content.map { toSummary(it) },
            size = result.size,
            page = result.page,
            totalElements = result.totalElements,
        )
        return PageResponse.of(final)
    }

    @Transactional
    fun approve(admin: UserPrincipal, documentId: UUID): DocumentDetailResponse {
        val document = documentRepository.findDetailedById(documentId)
            ?: throw NotFoundException("Document not found.")
        if (document.status == DocumentStatus.PUBLISHED) {
            return toDetail(document, admin, purchased = false)
        }
        if (document.status == DocumentStatus.SUSPENDED) {
            throw ConflictException("Restore the document before approving it.")
        }
        if (userRepository.findById(document.authorId)?.status != UserStatus.ACTIVE) {
            throw ConflictException("The author's account is not active.")
        }
        val published = document.copy(
            status = DocumentStatus.PUBLISHED,
            rejectionReason = null,
            publishedAt = Instant.now(clock),
        )
        documentRepository.update(published)
        userRepository.findById(document.authorId)?.let { author ->
            emailOutbox.enqueue(
                toEmail = author.email,
                subject = "Your document is live on KamerPapers",
                template = "templates/email/document-approved",
                variables = mapOf(
                    "fullName" to author.fullName,
                    "documentTitle" to document.title,
                    "documentUrl" to "${properties.frontendUrl.trimEnd('/')}/documents/${document.id}",
                ),
            )
        }
        auditService.record(
            actor = adminUser(admin),
            action = "DOCUMENT_APPROVED",
            entityType = "DOCUMENT",
            entityId = document.id,
        )
        return toDetail(published, admin, purchased = false)
    }

    @Transactional
    fun reject(admin: UserPrincipal, documentId: UUID, reason: String): DocumentDetailResponse {
        val document = documentRepository.findDetailedById(documentId)
            ?: throw NotFoundException("Document not found.")
        if (document.status != DocumentStatus.PENDING_REVIEW) {
            throw ConflictException("Only documents awaiting review can be rejected.")
        }

        documentRepository.update(document.copy(status = DocumentStatus.REJECTED, rejectionReason = reason.trim(), publishedAt = null))
        userRepository.findById(document.authorId)?.let { author ->
            emailOutbox.enqueue(
                toEmail = author.email,
                subject = "Your KamerPapers submission needs changes",
                template = "templates/email/document-rejected",
                variables = mapOf(
                    "fullName" to author.fullName,
                    "documentTitle" to document.title,
                    "reason" to reason.trim(),
                    "documentsUrl" to "${properties.frontendUrl.trimEnd('/')}/author/documents",
                ),
            )
        }
        auditService.record(
            actor = adminUser(admin),
            action = "DOCUMENT_REJECTED",
            entityType = "DOCUMENT",
            entityId = document.id,
            details = mapOf("reason" to reason.trim()),
        )
        return toDetail(document, admin, purchased = false)
    }

    @Transactional
    fun suspend(admin: UserPrincipal, documentId: UUID, reason: String): DocumentDetailResponse {
        val document = documentRepository.findDetailedById(documentId)
            ?: throw NotFoundException("Document not found.")
        if (document.status == DocumentStatus.SUSPENDED) {
            return toDetail(document, admin, purchased = false)
        }

        documentRepository.update(document.copy(status = DocumentStatus.SUSPENDED, rejectionReason = reason.trim()))
        auditService.record(
            actor = adminUser(admin),
            action = "DOCUMENT_SUSPENDED",
            entityType = "DOCUMENT",
            entityId = document.id,
            details = mapOf("reason" to reason.trim()),
        )
        return toDetail(document, admin, purchased = false)
    }

    private fun findOwned(authorId: UUID, documentId: UUID): Document {
        val document = documentRepository.findDetailedById(documentId)
            ?: throw NotFoundException("Document not found.")
        if (document.authorId != authorId) throw NotFoundException("Document not found.")
        return document
    }

    private fun requireAuthor(userId: UUID): User {
        val user = userRepository.findById(userId)?: throw ApiException(ErrorCode.UNAUTHORIZED)
        if (user.status != UserStatus.ACTIVE) throw ApiException(ErrorCode.ACCOUNT_DISABLED)
        if (user.role != Role.AUTHOR && user.role != Role.ADMIN) {
            throw ApiException(ErrorCode.FORBIDDEN, "Apply to become an author before uploading documents.")
        }
        if (!user.emailVerified) throw ApiException(ErrorCode.EMAIL_NOT_VERIFIED)
        return user
    }

    private fun adminUser(principal: UserPrincipal): User =
        userRepository.findById(principal.id)?: throw ApiException(ErrorCode.UNAUTHORIZED)

    private fun validatePrice(priceXaf: Long) {
        if (priceXaf < properties.revenue.minPriceXaf || priceXaf > properties.revenue.maxPriceXaf) {
            throw ApiException(
                ErrorCode.PRICE_OUT_OF_RANGE,
                "Price must be between ${properties.revenue.minPriceXaf} and ${properties.revenue.maxPriceXaf} XAF.",
            )
        }
    }

    private fun validateAcademicYear(value: String) {
        val match = Regex("^(\\d{4})/(\\d{4})$").matchEntire(value.trim())
            ?: throw ApiException(ErrorCode.VALIDATION_ERROR, "Academic year must look like 2024/2025.")
        val start = match.groupValues[1].toInt()
        val end = match.groupValues[2].toInt()
        if (end != start + 1) {
            throw ApiException(ErrorCode.VALIDATION_ERROR, "Academic year must span two consecutive years.")
        }
    }

    private fun validatePdfContentType(file: MultipartFile) {
        if (file.isEmpty) throw ApiException(ErrorCode.BAD_REQUEST, "Attach a PDF file.")
        val type = file.contentType?.lowercase(Locale.ROOT)
        if (type != null && type != "application/pdf" && type != "application/octet-stream") {
            throw ApiException(ErrorCode.UNSUPPORTED_MEDIA_TYPE, "Only PDF files are accepted.")
        }
        if (file.size > properties.storage.maxUploadBytes) {
            throw ApiException(ErrorCode.PAYLOAD_TOO_LARGE)
        }
    }

    private fun readBytes(file: MultipartFile): ByteArray = try {
        file.bytes
    } catch (ex: Exception) {
        ex.printStackTrace()
        throw ApiException(ErrorCode.BAD_REQUEST, "Could not read the uploaded file.")
    }

    private fun sanitizeTags(raw: List<String>): List<String> {
        val tags = raw
            .map { it.trim().lowercase(Locale.ROOT) }
            .filter { it.isNotEmpty() }
            .distinct()
        if (tags.size > 10) throw ApiException(ErrorCode.VALIDATION_ERROR, "At most 10 tags are allowed.")
        tags.forEach {
            if (it.length !in 2..40) {
                throw ApiException(ErrorCode.VALIDATION_ERROR, "Each tag must be 2-40 characters.")
            }
        }
        return tags
    }

    private fun toSummary(document: Document): DocumentSummaryResponse {
        val author = userRepository.findById(document.authorId) ?: throw IllegalStateException("Document author is missing")
        return DocumentSummaryResponse(
            id = document.id!!,
            title = document.title,
            type = document.type,
            courseCode = document.courseCode,
            courseTitle = document.courseTitle,
            university = document.university,
            level = document.level,
            academicYear = document.academicYear,
            semester = document.semester,
            priceXaf = document.priceXaf,
            pageCount = document.pageCount,
            status = document.status,
            averageRating = averageRating(document.ratingSum, document.ratingCount),
            ratingCount = document.ratingCount,
            downloadCount = document.downloadCount,
            author = AuthorSummary(author.id, author.fullName),
            previewUrl = previewUrl(document),
            createdAt = document.createdAt,
        )
    }

    private fun toDetail(
        document: Document,
        principal: UserPrincipal?,
        purchased: Boolean,
    ): DocumentDetailResponse {
        val author = userRepository.findById(document.authorId) ?: throw IllegalStateException("Document author is missing")
        return DocumentDetailResponse(
            id = document.id ?: UUID.randomUUID(),
            title = document.title,
            description = document.description,
            type = document.type,
            courseCode = document.courseCode,
            courseTitle = document.courseTitle,
            university = document.university,
            faculty = document.faculty,
            department = document.department,
            level = document.level,
            academicYear = document.academicYear,
            semester = document.semester,
            priceXaf = document.priceXaf,
            pageCount = document.pageCount,
            fileSizeBytes = document.fileSizeBytes,
            status = document.status,
            rejectionReason = document.rejectionReason,
            averageRating = averageRating(document.ratingSum, document.ratingCount),
            ratingCount = document.ratingCount,
            downloadCount = document.downloadCount,
            tags = document.tags.split(","),
            author = AuthorSummary(author.id, author.fullName),
            previewUrl = previewUrl(document),
            purchased = purchased,
            ownDocument = principal?.id == author.id,
            createdAt = document.createdAt,
            publishedAt = document.publishedAt,
        )
    }

    private fun previewUrl(document: Document): String? {
        if (document.status != DocumentStatus.PUBLISHED || document.previewKey == null) return null
        return try {
            storage.presignGet(
                key = document.previewKey,
                fileName = "${fileBaseName(document)}-preview.pdf",
                contentType = "application/pdf",
                inline = true,
            )
        } catch (ex: ApiException) {
            ex.printStackTrace()
            null
        }
    }

    private fun averageRating(sum: Long, count: Long): Double? {
        if (count <= 0) return null
        return BigDecimal.valueOf(sum)
            .divide(BigDecimal.valueOf(count), 2, RoundingMode.HALF_UP)
            .toDouble()
    }

    private fun fileBaseName(document: Document): String =
        "${document.courseCode}-${document.academicYear.replace('/', '-')}"

    private fun pageRequest(page: Int, size: Int, sort: String?): Pageable {
        val safePage = page.coerceAtLeast(0)
        val safeSize = size.coerceIn(1, 50)
        val order = when (sort?.lowercase(Locale.ROOT)) {
            "price_asc", "price-asc" -> Sort.by(Sort.Direction.ASC, "priceXaf")
            "price_desc", "price-desc" -> Sort.by(Sort.Direction.DESC, "priceXaf")
            "rating", "top_rated" -> Sort.by(Sort.Direction.DESC, "ratingSum")
            "downloads", "popular" -> Sort.by(Sort.Direction.DESC, "downloadCount")
            else -> Sort.by(Sort.Direction.DESC, "createdAt")
        }
        return PageRequest.of(safePage, safeSize, order)
    }
}
