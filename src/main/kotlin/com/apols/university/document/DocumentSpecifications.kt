package com.apols.university.document

import com.apols.university.document.dto.Document
import com.apols.university.document.dto.DocumentFilter
import jakarta.persistence.criteria.JoinType
import jakarta.persistence.criteria.Predicate
import org.springframework.data.jpa.domain.Specification

object DocumentSpecifications {
    fun publicFilter(filter: DocumentFilter): Specification<Document> = Specification { root, query, cb ->
        val predicates = mutableListOf<Predicate>()
        predicates += cb.equal(root.get<DocumentStatus>("status"), DocumentStatus.PUBLISHED)

        filter.university?.trim()?.takeIf { it.isNotEmpty() }?.let {
            predicates += cb.equal(cb.lower(root.get("university")), it.lowercase())
        }
        filter.courseCode?.trim()?.takeIf { it.isNotEmpty() }?.let {
            predicates += cb.like(
                cb.lower(root.get("courseCode")),
                "%${escapeLike(it.lowercase())}%",
                '\\',
            )
        }
        filter.level?.let { predicates += cb.equal(root.get<Int>("level"), it) }
        filter.type?.let { predicates += cb.equal(root.get<DocumentType>("type"), it) }
        filter.academicYear?.trim()?.takeIf { it.isNotEmpty() }?.let {
            predicates += cb.equal(root.get<String>("academicYear"), it)
        }
        filter.minPriceXaf?.let {
            predicates += cb.greaterThanOrEqualTo(root.get<Long>("priceXaf"), it)
        }
        filter.maxPriceXaf?.let {
            predicates += cb.lessThanOrEqualTo(root.get<Long>("priceXaf"), it)
        }

        filter.q?.trim()?.takeIf { it.isNotEmpty() }?.let { raw ->
            val pattern = "%${escapeLike(raw.lowercase())}%"
            val tags = root.join<Document, String>("tags", JoinType.LEFT)
            predicates += cb.or(
                cb.like(cb.lower(root.get("title")), pattern, '\\'),
                cb.like(cb.lower(root.get("courseCode")), pattern, '\\'),
                cb.like(cb.lower(root.get("courseTitle")), pattern, '\\'),
                cb.like(cb.lower(root.get("description")), pattern, '\\'),
                cb.like(cb.lower(tags), pattern, '\\'),
            )
            query.distinct(true)
        }

        cb.and(*predicates.toTypedArray())
    }

    private fun escapeLike(value: String): String = value
        .replace("\\", "\\\\")
        .replace("%", "\\%")
        .replace("_", "\\_")
}
