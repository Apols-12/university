package com.apols.university.common.web

import com.apols.university.user.dto.Page

data class PageResponse<T>(
    val content: List<T>,
    val page: Int,
    val size: Int,
    val totalElements: Long,
    val totalPages: Int
) {
    companion object {
        fun <T : Any> of(page: Page<T>): PageResponse<T> = PageResponse(
            content = page.content,
            page = page.page,
            size = page.size,
            totalElements = page.totalElements,
            totalPages = page.totalPages
        )
    }
}
