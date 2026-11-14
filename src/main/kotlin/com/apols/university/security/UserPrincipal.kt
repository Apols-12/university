package com.apols.university.security

import com.apols.university.user.Role
import com.apols.university.user.UserStatus
import com.apols.university.user.dto.User
import org.springframework.security.core.GrantedAuthority
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.core.userdetails.UserDetails
import java.util.UUID

class UserPrincipal(
    val id: UUID,
    val email: String,
    private val passwordHash: String,
    val role: Role,
    val status: UserStatus,
    val emailVerified: Boolean,
) : UserDetails {
    override fun getAuthorities(): Collection<GrantedAuthority> =
        listOf(SimpleGrantedAuthority("ROLE_${role.name}"))

    override fun getPassword(): String = passwordHash

    override fun getUsername(): String = email

    override fun isAccountNonExpired(): Boolean = true

    override fun isAccountNonLocked(): Boolean = true

    override fun isCredentialsNonExpired(): Boolean = true

    override fun isEnabled(): Boolean = status == UserStatus.ACTIVE

    companion object {
        fun from(user: User): UserPrincipal = UserPrincipal(
            id = user.id!!,
            email = user.email,
            passwordHash = user.passwordHash,
            role = user.role,
            status = user.status,
            emailVerified = user.emailVerified,
        )
    }
}
