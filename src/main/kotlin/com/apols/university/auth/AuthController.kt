package com.apols.university.auth

import com.apols.university.auth.dto.AuthResponse
import com.apols.university.auth.dto.ForgotPasswordRequest
import com.apols.university.auth.dto.LoginRequest
import com.apols.university.auth.dto.LogoutRequest
import com.apols.university.auth.dto.MessageResponse
import com.apols.university.auth.dto.RefreshRequest
import com.apols.university.auth.dto.RegisterRequest
import com.apols.university.auth.dto.ResendVerificationRequest
import com.apols.university.auth.dto.ResetPasswordRequest
import com.apols.university.auth.dto.VerifyEmailRequest
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.servlet.http.HttpServletRequest
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Authentication")
class AuthController(
    private val authService: AuthService,
) {
    @PostMapping("/register")
    @Operation(summary = "Create a student account and queue the verification email")
    fun register(
        @Valid @RequestBody request: RegisterRequest,
        httpRequest: HttpServletRequest,
    ): ResponseEntity<MessageResponse> = ResponseEntity
        .status(HttpStatus.ACCEPTED)
        .body(authService.register(request, httpRequest.remoteAddr))

    @PostMapping("/login")
    @Operation(summary = "Authenticate and issue an access/refresh token pair")
    fun login(
        @Valid @RequestBody request: LoginRequest,
        httpRequest: HttpServletRequest,
        @RequestHeader(value = "User-Agent", required = false) userAgent: String?,
    ): AuthResponse = authService.login(request, httpRequest.remoteAddr, userAgent)

    @PostMapping("/refresh")
    @Operation(summary = "Rotate a refresh token and issue a new token pair")
    fun refresh(
        @Valid @RequestBody request: RefreshRequest,
        httpRequest: HttpServletRequest,
        @RequestHeader(value = "User-Agent", required = false) userAgent: String?,
    ): AuthResponse = authService.refresh(request.refreshToken, httpRequest.remoteAddr, userAgent)

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Revoke the refresh-token family")
    fun logout(@Valid @RequestBody request: LogoutRequest) {
        authService.logout(request.refreshToken)
    }

    @GetMapping("/verify-email")
    @Operation(summary = "Verify an email address or confirm an email change")
    fun verifyEmail(@Valid @RequestParam token: String): MessageResponse =
        authService.verifyEmail(token)

    @PostMapping("/resend-verification")
    @Operation(summary = "Resend a verification email (enumeration-safe, rate-limited)")
    fun resendVerification(@Valid @RequestBody request: ResendVerificationRequest): MessageResponse =
        authService.resendVerification(request.email)

    @PostMapping("/forgot-password")
    @Operation(summary = "Request a password reset (enumeration-safe)")
    fun forgotPassword(@Valid @RequestBody request: ForgotPasswordRequest): MessageResponse =
        authService.forgotPassword(request.email)

    @PostMapping("/reset-password")
    @Operation(summary = "Consume a password reset token")
    fun resetPassword(@Valid @RequestBody request: ResetPasswordRequest): MessageResponse =
        authService.resetPassword(request)
}
