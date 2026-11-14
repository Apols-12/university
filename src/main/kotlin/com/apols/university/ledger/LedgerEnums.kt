package com.apols.university.ledger

enum class LedgerAccount {
    AUTHOR_PAYABLE,
    PLATFORM_REVENUE,
}

enum class LedgerEntryType {
    SALE_AUTHOR_SHARE,
    SALE_PLATFORM_SHARE,
    PAYOUT_RESERVE,
    PAYOUT_RELEASE,
    REFUND_AUTHOR_REVERSAL,
    REFUND_PLATFORM_REVERSAL,
    ADJUSTMENT,
}

enum class LedgerReferenceType {
    PURCHASE,
    PAYOUT,
    REFUND,
    MANUAL,
}
