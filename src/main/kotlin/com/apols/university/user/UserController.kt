package com.apols.university.user

import com.apols.university.auth.AuthService
import com.apols.university.auth.dto.ChangePasswordRequest
import com.apols.university.auth.dto.MessageResponse
import com.apols.university.security.UserPrincipal
import com.apols.university.user.dto.AvatarResponse
import com.apols.university.user.dto.ChangeEmailRequest
import com.apols.university.user.dto.DeleteAccountRequest
import com.apols.university.user.dto.ProfileResponse
import com.apols.university.user.dto.UpdateProfileRequest
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestPart
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.multipart.MultipartFile

@RestController
@RequestMapping("/api/v1/me")
@Tag(name = "Profile")
class UserController(
    private val userService: UserService,
    private val authService: AuthService,
) {
    @GetMapping
    @Operation(summary = "Get the current user's profile")
    fun profile(@AuthenticationPrincipal principal: UserPrincipal): ProfileResponse =
        userService.getProfile(principal.id)

    @PatchMapping
    @Operation(summary = "Update the current user's profile")
    fun update(
        @AuthenticationPrincipal principal: UserPrincipal,
        @Valid @RequestBody request: UpdateProfileRequest,
    ): ProfileResponse = userService.updateProfile(principal.id, request)

    @PostMapping("/avatar", consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    @Operation(summary = "Upload and sanitize a profile photo")
    fun avatar(
        @AuthenticationPrincipal principal: UserPrincipal,
        @RequestPart("file") file: MultipartFile,
    ): AvatarResponse = userService.uploadAvatar(principal.id, file)

    @PostMapping("/password")
    @Operation(summary = "Change the current password")
    fun changePassword(
        @AuthenticationPrincipal principal: UserPrincipal,
        @Valid @RequestBody request: ChangePasswordRequest,
    ): MessageResponse = authService.changePassword(principal.id, request)

    @PostMapping("/templates/email")
    @Operation(summary = "Request an email change; the new address must be verified")
    fun changeEmail(
        @AuthenticationPrincipal principal: UserPrincipal,
        @Valid @RequestBody request: ChangeEmailRequest,
    ): MessageResponse = authService.requestEmailChange(principal.id, request)

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete the account while retaining financial records")
    fun delete(
        @AuthenticationPrincipal principal: UserPrincipal,
        @Valid @RequestBody request: DeleteAccountRequest,
    ) {
        authService.deleteAccount(principal.id, request.password)
    }
}
