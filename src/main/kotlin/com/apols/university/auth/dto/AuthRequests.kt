package com.apols.university.auth.dto

import jakarta.validation.constraints.Email
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size

private const val PASSWORD_REGEX = "^(?=.*[A-Za-z])(?=.*\\d).{10,128}$"
private const val PASSWORD_MESSAGE = "Password must be 10-128 characters and contain at least one letter and one digit."
private const val CAMEROON_PHONE_REGEX = "^\\+237[6-9]\\d{8}$"
private const val PHONE_MESSAGE = "Phone number must be a Cameroonian number in the form +2376XXXXXXXX."

data class RegisterRequest(
    @field:NotBlank
    @field:Size(min = 2, max = 120)
    val fullName: String,
    @field:NotBlank
    @field:Email
    @field:Size(max = 320)
    val email: String,
    @field:NotBlank
    @field:Pattern(regexp = PASSWORD_REGEX, message = PASSWORD_MESSAGE)
    val password: String,
    @field:Pattern(regexp = CAMEROON_PHONE_REGEX, message = PHONE_MESSAGE)
    val phone: String? = null,
    @field:Size(max = 160)
    val university: String? = null,
    @field:Size(max = 260)
    val faculty: String? = null,
    @field:Size(max = 260)
    val department: String? = null,
    val level: Int? = null,
    @field:Size(max = 500)
    val bio: String? = null,
)

data class LoginRequest(
    @field:NotBlank
    @field:Email
    @field:Size(max = 320)
    val email: String,

    @field:NotBlank
    @field:Size(max = 128)
    val password: String,
)

data class RefreshRequest(
    @field:NotBlank
    @field:Size(max = 512)
    val refreshToken: String,
)

data class LogoutRequest(
    @field:NotBlank
    @field:Size(max = 512)
    val refreshToken: String,
)

data class VerifyEmailRequest(
    @field:NotBlank
    @field:Size(max = 512)
    val token: String,
)

data class ResendVerificationRequest(
    @field:NotBlank
    @field:Email
    @field:Size(max = 320)
    val email: String,
)

data class ForgotPasswordRequest(
    @field:NotBlank
    @field:Email
    @field:Size(max = 320)
    val email: String,
)

data class ResetPasswordRequest(
    @field:NotBlank
    @field:Size(max = 512)
    val token: String,

    @field:NotBlank
    @field:Pattern(regexp = PASSWORD_REGEX, message = PASSWORD_MESSAGE)
    val newPassword: String,
)

data class ChangePasswordRequest(
    @field:NotBlank
    @field:Size(max = 128)
    val currentPassword: String,

    @field:NotBlank
    @field:Pattern(regexp = PASSWORD_REGEX, message = PASSWORD_MESSAGE)
    val newPassword: String,
)
