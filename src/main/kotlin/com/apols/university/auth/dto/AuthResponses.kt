package com.apols.university.auth.dto

import com.apols.university.user.dto.UserSummary

data class AuthResponse(
    val accessToken: String,
    val refreshToken: String,
    val tokenType: String = "Bearer",
    val expiresInSeconds: Long,
    val user: UserSummary,
)

data class MessageResponse(
    val message: String,
)
