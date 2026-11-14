package com.apols.university.auth

import com.apols.university.common.error.ApiException
import com.apols.university.common.error.ErrorCode

/**
 * Thrown after a rotated refresh token is presented again. The refresh method
 * deliberately does not roll back for this exception, so the family revocation
 * commits even though the caller receives 401.
 */
class TokenReuseException : ApiException(ErrorCode.TOKEN_REUSE)
