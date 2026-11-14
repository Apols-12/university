package com.apols.university.payment

import com.apols.university.config.AppProperties
import org.springframework.stereotype.Component

data class RevenueSplit(
    val authorXaf: Long,
    val platformXaf: Long,
) {
    val totalXaf: Long get() = authorXaf + platformXaf
}

@Component
class RevenueSplitCalculator(
    private val properties: AppProperties,
) {
    fun split(amountXaf: Long): RevenueSplit {
        require(amountXaf > 0) { "Amount must be positive" }
        val bps = properties.revenue.authorShareBps
        require(bps in 1..9_999) { "Author share must be between 1 and 9999 basis points" }
        val author = amountXaf * bps / 10_000
        return RevenueSplit(
            authorXaf = author,
            platformXaf = amountXaf - author,
        )
    }
}
