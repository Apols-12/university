package com.apols.university.security

import com.apols.university.user.UserRepository
import org.springframework.security.core.userdetails.UserDetails
import org.springframework.security.core.userdetails.UserDetailsService
import org.springframework.security.core.userdetails.UsernameNotFoundException
import org.springframework.stereotype.Service
import java.util.UUID

@Service
class CustomUserDetailsService(
    private val userRepository: UserRepository,
) : UserDetailsService {
    override fun loadUserByUsername(username: String): UserDetails {
        val user = userRepository.findByEmailIgnoreCase(username)
            ?: throw UsernameNotFoundException("User not found")
        return UserPrincipal.from(user)
    }

    fun loadById(id: UUID): UserPrincipal? =
        userRepository.findById(id)?.let(UserPrincipal.Companion::from)
}
