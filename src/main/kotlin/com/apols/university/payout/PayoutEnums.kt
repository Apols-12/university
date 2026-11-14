package com.apols.university.payout

enum class PayoutStatus {
    PENDING,
    PROCESSING,
    PAID,
    FAILED,
    REJECTED,
}

enum class PayoutNetwork {
    MTN,
    ORANGE,
}
