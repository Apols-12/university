package com.apols.university

import org.junit.jupiter.api.Test
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.context.ActiveProfiles

@SpringBootTest
@ActiveProfiles("h2")
class ApplicationContextTest {
    @Test
    fun `application context and repositories start`() {
        // If Flyway/JPA mappings, repository query derivation, the security
        // filter chain, or the scheduler configuration are invalid, this fails.
    }
}
