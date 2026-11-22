package com.apols.university.document

import com.apols.university.author.dto.PageResult
import com.apols.university.document.dto.Document
import com.apols.university.document.dto.DocumentFilter
import com.apols.university.document.dto.toDocument
import com.apols.university.user.UserTable
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.dao.id.EntityID
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greaterEq
import org.jetbrains.exposed.v1.core.lessEq
import org.jetbrains.exposed.v1.core.like
import org.jetbrains.exposed.v1.core.lowerCase
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.core.plus
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update
import org.springframework.stereotype.Repository
import java.util.UUID

interface DocumentRepository {

    fun save(
        document: Document
    ): Document

    fun update(
        document: Document
    ): Boolean

    fun findById(
        id: UUID
    ): Document?

    fun count(): Long
    fun findDetailedById(
        id: UUID
    ): Document?

    fun delete(
        id: UUID
    ): Int

    fun search(
        filter: DocumentFilter,
        page: Int,
        size: Int,
        sort: String?,
    ): PageResult<Document>

    fun findAll(
        page: Int,
        size: Int
    ): PageResult<Document>

    fun findByAuthorId(
        authorId: UUID,
        page: Int,
        size: Int
    ): PageResult<Document>

    fun findByStatus(
        status: DocumentStatus,
        page: Int,
        size: Int
    ): PageResult<Document>

    fun countByStatus(
        status: DocumentStatus
    ): Long

    fun countByAuthorId(
        authorId: UUID
    ): Long

    fun countByAuthorIdAndStatus(
        authorId: UUID,
        status: DocumentStatus
    ): Long

    fun existsByAuthorIdAndStatus(
        authorId: UUID,
        status: DocumentStatus
    ): Boolean

    fun findDistinctUniversities(
        status: DocumentStatus
    ): List<String>

    fun incrementDownloadCount(
        id: UUID
    ): Int

    fun applyRatingDelta(
        id: UUID,
        sumDelta: Long,
        countDelta: Long
    ): Int
}

@Repository
class DocumentRepositoryImpl : DocumentRepository {

    override fun save(
        document: Document,
    ) = transaction {

        val id = DocumentTable.insert {
            it[authorId] =
                EntityID(
                    document.authorId,
                    UserTable
                )

            it[title] = document.title
            it[description] = document.description

            it[type] = document.type

            it[courseCode] =
                document.courseCode

            it[courseTitle] =
                document.courseTitle

            it[university] =
                document.university

            it[faculty] =
                document.faculty

            it[department] =
                document.department

            it[level] =
                document.level

            it[academicYear] =
                document.academicYear

            it[semester] =
                document.semester

            it[priceXaf] =
                document.priceXaf

            it[objectKey] =
                document.objectKey

            it[previewKey] =
                document.previewKey

            it[fileSizeBytes] =
                document.fileSizeBytes

            it[pageCount] =
                document.pageCount

            it[status] =
                document.status

            it[rejectionReason] =
                document.rejectionReason

            it[downloadCount] =
                document.downloadCount

            it[ratingSum] =
                document.ratingSum

            it[ratingCount] =
                document.ratingCount

            it[createdAt] =
                document.createdAt

            it[tags] =
                document.tags

            it[version] =
                document.version
        }[DocumentTable.id].value

        DocumentTable.selectAll().where {
            DocumentTable.id eq id
        }.single().toDocument()
    }

    override fun update(
        document: Document,
    ): Boolean =
        transaction {

            DocumentTable.update(
                where = {
                    (DocumentTable.id eq document.id) and
                            (DocumentTable.version eq document.version)
                }
            ) {

                it[title] = document.title
                it[description] = document.description
                it[type] = document.type

                it[courseCode] =
                    document.courseCode

                it[courseTitle] =
                    document.courseTitle

                it[university] =
                    document.university

                it[faculty] =
                    document.faculty

                it[department] =
                    document.department

                it[level] =
                    document.level

                it[academicYear] =
                    document.academicYear

                it[semester] =
                    document.semester

                it[priceXaf] =
                    document.priceXaf

                it[previewKey] =
                    document.previewKey

                it[fileSizeBytes] =
                    document.fileSizeBytes

                it[pageCount] =
                    document.pageCount

                it[status] =
                    document.status

                it[rejectionReason] =
                    document.rejectionReason

                it[publishedAt] =
                    document.publishedAt

                it[tags] =
                    document.tags

                it[version] =
                    document.version + 1
            } == 1
        }

    override fun count(): Long =
        DocumentTable.selectAll().count()


    override fun delete(
        id: UUID,
    ): Int =
        transaction {

            DocumentTable.deleteWhere {
                DocumentTable.id eq id
            }
        }

    override fun findById(
        id: UUID,
    ): Document? =
        transaction {

            DocumentTable
                .selectAll()
                .where {
                    DocumentTable.id eq id
                }
                .singleOrNull()
                ?.toDocument()
        }

    override fun findDetailedById(
        id: UUID,
    ): Document? =
        transaction {
            DocumentTable
                .join(
                    UserTable,
                    JoinType.INNER,
                    additionalConstraint = {
                        DocumentTable.authorId eq UserTable.id
                    }
                )
                .selectAll()
                .where {
                    DocumentTable.id eq id
                }
                .singleOrNull()
                ?.toDocument()
        }

    override fun search(
        filter: DocumentFilter,
        page: Int,
        size: Int,
        sort: String?,
    ): PageResult<Document> =
        transaction {

            var criteria: Op<Boolean> =
                DocumentTable.status eq DocumentStatus.PUBLISHED

            filter.q?.trim()?.takeIf { it.isNotBlank() }?.let { q ->

                val pattern = "%${q.lowercase()}%"

                criteria = criteria and (
                        DocumentTable.title
                            .lowerCase()
                            .like(pattern) or

                                DocumentTable.courseCode
                                    .lowerCase()
                                    .like(pattern) or

                                DocumentTable.courseTitle
                                    .lowerCase()
                                    .like(pattern)
                        )
            }

            filter.university?.let {
                criteria = criteria and
                        (DocumentTable.university eq it)
            }

            filter.faculty?.let {
                criteria = criteria and
                        (DocumentTable.faculty eq it)
            }

            filter.department?.let {
                criteria = criteria and
                        (DocumentTable.department eq it)
            }

            filter.type?.let {
                criteria = criteria and
                        (DocumentTable.type eq it)
            }

            filter.level?.let {
                criteria = criteria and
                        (DocumentTable.level eq it)
            }

            filter.semester?.let {
                criteria = criteria and
                        (DocumentTable.semester eq it)
            }

            filter.minPriceXaf?.let {
                criteria = criteria and
                        (DocumentTable.priceXaf greaterEq it)
            }

            filter.maxPriceXaf?.let {
                criteria = criteria and
                        (DocumentTable.priceXaf lessEq it)
            }

            val total =
                DocumentTable
                    .selectAll()
                    .where { criteria }
                    .count()

            val query =
                DocumentTable
                    .selectAll()
                    .where { criteria }

            when (sort?.lowercase()) {

                "price_asc",
                "price-asc" -> {
                    query.orderBy(
                        DocumentTable.priceXaf,
                        SortOrder.ASC
                    )
                }

                "price_desc",
                "price-desc" -> {
                    query.orderBy(
                        DocumentTable.priceXaf,
                        SortOrder.DESC
                    )
                }

                "rating",
                "top_rated" -> {
                    query.orderBy(
                        DocumentTable.ratingSum,
                        SortOrder.DESC
                    )
                }

                "downloads",
                "popular" -> {
                    query.orderBy(
                        DocumentTable.downloadCount,
                        SortOrder.DESC
                    )
                }

                else -> {
                    query.orderBy(
                        DocumentTable.createdAt,
                        SortOrder.DESC
                    )
                }
            }

            val rows =
                query
                    .limit(size)
                    .offset(
                        (page * size).toLong()
                    )
                    .map {
                        it.toDocument()
                    }

            PageResult(
                content = rows,
                page = page,
                size = size,
                totalElements = total,
            )
        }

    override fun findAll(
        page: Int,
        size: Int,
    ): PageResult<Document> =
        transaction {
            val total =
                DocumentTable
                    .selectAll()
                    .count()

            val rows =
                DocumentTable
                    .selectAll()
                    .orderBy(
                        DocumentTable.createdAt,
                        SortOrder.DESC
                    )
                    .limit(size)
                    .offset(
                        (page * size).toLong()
                    )
                    .map {
                        it.toDocument()
                    }

            PageResult(
                content = rows,
                page = page,
                size = size,
                totalElements = total
            )
        }

    override fun findByAuthorId(
        authorId: UUID,
        page: Int,
        size: Int,
    ): PageResult<Document> =
        transaction {

            val total =
                DocumentTable
                    .selectAll()
                    .where {
                        DocumentTable.authorId eq authorId
                    }
                    .count()

            val rows =
                DocumentTable
                    .selectAll()
                    .where {
                        DocumentTable.authorId eq authorId
                    }
                    .orderBy(
                        DocumentTable.createdAt,
                        SortOrder.DESC
                    )
                    .limit(size)
                    .offset(
                        (page * size).toLong()
                    )
                    .map {
                        it.toDocument()
                    }

            PageResult(
                content = rows,
                page = page,
                size = size,
                totalElements = total
            )
        }

    override fun findByStatus(
        status: DocumentStatus,
        page: Int,
        size: Int,
    ): PageResult<Document> =
        transaction {

            val total =
                DocumentTable
                    .selectAll()
                    .where {
                        DocumentTable.status eq status
                    }
                    .count()

            val rows =
                DocumentTable
                    .selectAll()
                    .where {
                        DocumentTable.status eq status
                    }
                    .orderBy(
                        DocumentTable.createdAt,
                        SortOrder.DESC
                    )
                    .limit(size)
                    .offset(
                        (page * size).toLong()
                    )
                    .map {
                        it.toDocument()
                    }

            PageResult(
                content = rows,
                page = page,
                size = size,
                totalElements = total
            )
        }

    override fun countByStatus(
        status: DocumentStatus,
    ): Long =
        transaction {

            DocumentTable
                .selectAll()
                .where {
                    DocumentTable.status eq status
                }
                .count()
        }

    override fun countByAuthorId(
        authorId: UUID,
    ): Long =
        transaction {

            DocumentTable
                .selectAll()
                .where {
                    DocumentTable.authorId eq authorId
                }
                .count()
        }

    override fun countByAuthorIdAndStatus(
        authorId: UUID,
        status: DocumentStatus,
    ): Long =
        transaction {

            DocumentTable
                .selectAll()
                .where {
                    (DocumentTable.authorId eq authorId) and
                            (DocumentTable.status eq status)
                }
                .count()
        }

    override fun existsByAuthorIdAndStatus(
        authorId: UUID,
        status: DocumentStatus,
    ): Boolean =
        transaction {
            DocumentTable
                .selectAll()
                .where {
                    (DocumentTable.authorId eq authorId) and
                            (DocumentTable.status eq status)
                }
                .limit(1)
                .any()
        }

    override fun findDistinctUniversities(
        status: DocumentStatus,
    ): List<String> =
        transaction {

            DocumentTable
                .selectAll().where {
                    DocumentTable.status eq status
                }
                .withDistinct()
                .orderBy(
                    DocumentTable.university
                )
                .map {
                    it[DocumentTable.university]
                }
        }

    override fun incrementDownloadCount(
        id: UUID,
    ): Int =
        transaction {

            DocumentTable.update({
                DocumentTable.id eq id
            }) {

                it.update(
                    DocumentTable.downloadCount,
                    DocumentTable.downloadCount + 1
                )
            }
        }

    override fun applyRatingDelta(
        id: UUID,
        sumDelta: Long,
        countDelta: Long,
    ): Int =
        transaction {
            DocumentTable.update({
                DocumentTable.id eq id
            }) {
                it.update(
                    DocumentTable.ratingSum,
                    DocumentTable.ratingSum + sumDelta
                )
                it.update(
                    DocumentTable.ratingCount,
                    DocumentTable.ratingCount + countDelta
                )
            }
        }
}
