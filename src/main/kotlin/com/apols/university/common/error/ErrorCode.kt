package com.apols.university.common.error

import org.springframework.http.HttpStatus

enum class ErrorCode(
    val status: HttpStatus,
    val defaultMessage: String,
) {
    VALIDATION_ERROR(HttpStatus.BAD_REQUEST, "The request contains invalid fields."),
    BAD_REQUEST(HttpStatus.BAD_REQUEST, "The request could not be processed."),
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "Authentication is required."),
    INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "Invalid email or password."),
    TOKEN_EXPIRED(HttpStatus.UNAUTHORIZED, "The session has expired. Please sign in again."),
    TOKEN_INVALID(HttpStatus.UNAUTHORIZED, "The session is invalid. Please sign in again."),
    TOKEN_REUSE(HttpStatus.UNAUTHORIZED, "Session reuse was detected. All sessions were revoked."),
    INVALID_WEBHOOK_SIGNATURE(HttpStatus.UNAUTHORIZED, "Invalid webhook signature."),
    FORBIDDEN(HttpStatus.FORBIDDEN, "You are not allowed to perform this action."),
    EMAIL_NOT_VERIFIED(HttpStatus.FORBIDDEN, "Verify your email address before continuing."),
    ACCOUNT_DISABLED(HttpStatus.FORBIDDEN, "This account is not available."),
    NOT_FOUND(HttpStatus.NOT_FOUND, "The requested resource was not found."),
    EMAIL_ALREADY_REGISTERED(HttpStatus.CONFLICT, "An account with this email already exists."),
    CONFLICT(HttpStatus.CONFLICT, "The request conflicts with existing data."),
    ALREADY_PURCHASED(HttpStatus.CONFLICT, "You already own this document."),
    DOCUMENT_NOT_AVAILABLE(HttpStatus.CONFLICT, "This document is not available for purchase."),
    DOCUMENT_HAS_SALES(HttpStatus.CONFLICT, "Documents with sales cannot be deleted."),
    PAYOUT_ALREADY_ACTIVE(HttpStatus.CONFLICT, "You already have a payout in progress."),
    UNPROCESSABLE_ENTITY(HttpStatus.UNPROCESSABLE_ENTITY, "The request could not be processed."),
    PRICE_OUT_OF_RANGE(HttpStatus.UNPROCESSABLE_ENTITY, "The price is outside the allowed range."),
    INSUFFICIENT_BALANCE(HttpStatus.UNPROCESSABLE_ENTITY, "Your available balance is too low."),
    PAYLOAD_TOO_LARGE(HttpStatus.PAYLOAD_TOO_LARGE, "The uploaded file is too large."),
    UNSUPPORTED_MEDIA_TYPE(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Unsupported file type."),
    RATE_LIMITED(HttpStatus.TOO_MANY_REQUESTS, "Too many requests. Please try again shortly."),
    ACCOUNT_LOCKED(HttpStatus.LOCKED, "Too many failed attempts. Try again later."),
    PAYMENT_PROVIDER_ERROR(HttpStatus.BAD_GATEWAY, "The payment provider is unavailable."),
    SERVICE_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "The service is temporarily unavailable."),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "An unexpected error occurred."),
}
