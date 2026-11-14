package com.apols.university.admin

import com.apols.university.common.web.PageResponse
import com.apols.university.security.UserPrincipal
import com.apols.university.user.Role
import com.apols.university.user.UserStatus
import com.apols.university.user.dto.AdminUserResponse
import com.apols.university.user.dto.UpdateUserRoleRequest
import com.apols.university.user.dto.UpdateUserStatusRequest
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.Size
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.validation.annotation.Validated
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@RestController
@RequestMapping("/api/v1/admin/users")
@Validated
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Admin: users")
class AdminUserController(
    private val service: AdminUserService,
) {
    @GetMapping
    @Operation(summary = "Search and filter users")
    fun list(
        @RequestParam(required = false) @Size(max = 100) q: String?,
        @RequestParam(required = false) role: Role?,
        @RequestParam(required = false) status: UserStatus?,
        @RequestParam(defaultValue = "0") @Min(0) page: Int,
        @RequestParam(defaultValue = "20") @Min(1) @Max(100) size: Int,
    ): PageResponse<AdminUserResponse> = service.list(q, role, status, page, size)

    @GetMapping("/{id}")
    @Operation(summary = "Get a user")
    fun get(@PathVariable id: UUID): AdminUserResponse = service.get(id)

    @PatchMapping("/{id}/status")
    @Operation(summary = "Activate or suspend a user")
    fun updateStatus(
        @AuthenticationPrincipal admin: UserPrincipal,
        @PathVariable id: UUID,
        @Valid @RequestBody request: UpdateUserStatusRequest,
    ): AdminUserResponse = service.updateStatus(admin, id, request.status)

    @PatchMapping("/{id}/role")
    @Operation(summary = "Change a user's role")
    fun updateRole(
        @AuthenticationPrincipal admin: UserPrincipal,
        @PathVariable id: UUID,
        @Valid @RequestBody request: UpdateUserRoleRequest,
    ): AdminUserResponse = service.updateRole(admin, id, request.role)
}
