package com.apols.university.document

import com.apols.university.common.error.ApiException
import com.apols.university.common.error.ErrorCode
import com.apols.university.config.AppProperties
import com.apols.university.document.dto.DocumentCreateRequest
import com.apols.university.document.dto.DocumentFilter
import com.apols.university.document.storage.S3StorageService
import com.apols.university.security.UserPrincipal
import com.apols.university.user.Role
import com.apols.university.user.UserRepository
import com.apols.university.user.dto.User
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Import
import org.springframework.context.annotation.Primary
import org.springframework.mock.web.MockMultipartFile
import org.springframework.test.context.ActiveProfiles
import org.springframework.transaction.annotation.Transactional
import java.io.ByteArrayOutputStream
import java.time.Duration
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

@SpringBootTest
@ActiveProfiles("h2")
@Transactional
@Import(DocumentFlowTest.FakeStorageConfig::class)
class DocumentFlowTest {
    @Autowired private lateinit var documentService: DocumentService
    @Autowired private lateinit var userRepository: UserRepository
    @Autowired private lateinit var fakeStorage: FakeStorageService

    @Test
    fun `author uploads a pdf, admin publishes it, and downloads are gated`() {
        val author = userRepository.save(
            User(
                email = "author2@example.cm",
                passwordHash = "hash" ,
                fullName = "Author Two",
                role = Role.AUTHOR,
                emailVerified = true,
                id = UUID.randomUUID(),
                phone = "",
                university = "",
                faculty = "",
                department = "",
                level = 1,
                bio = "",
                avatarUrl = null
            ),
        )
        val buyer = userRepository.save(
            User(
                email = "buyer2@example.cm",
                passwordHash = "hash",
                fullName = "Buyer Two",
                role = Role.STUDENT,
                emailVerified = true,
                id = UUID.randomUUID(),
                phone = "",
                university = "",
                faculty = "",
                department = "",
                level = 1,
                bio = "",
                avatarUrl = null
            )
        )
        val admin = userRepository.save(
            User(
                email = "admin2@example.cm",
                passwordHash = "hash",
                fullName = "Admin Two",
                role = Role.ADMIN,
                emailVerified = true,
                id = UUID.randomUUID(),
                phone = "",
                university = "",
                faculty = "",
                department = "",
                level = 1,
                bio = "",
                avatarUrl = null
            )
        )

        val request = DocumentCreateRequest(
            title = "CSC 302 Past Paper 2025",
            description = "A complete past paper for revision with worked marking scheme and examples.",
            type = DocumentType.PAST_PAPER,
            courseCode = "CSC 302",
            courseTitle = "Operating Systems",
            university = "University of Buea",
            level = 300,
            academicYear = "2024/2025",
            semester = 1,
            priceXaf = 500,
            tags = listOf("operating-systems", "revision"),
        )
        val upload = MockMultipartFile("file", "paper.pdf", "application/pdf", pdfBytes())

        val created = documentService.create(UserPrincipal.from(author), request, upload)
        assertEquals(DocumentStatus.PENDING_REVIEW, created.status)
        assertEquals(2, created.pageCount)
        assertTrue(fakeStorage.objects.keys.any { it.startsWith("documents/") })
        assertTrue(fakeStorage.objects.keys.any { it.startsWith("previews/") })

        val published = documentService.approve(UserPrincipal.from(admin), created.id)
        assertEquals(DocumentStatus.PUBLISHED, published.status)
        assertEquals(1, documentService.search(DocumentFilter(q = "CSC 302"), 0, 20, "newest").totalElements)

        val detail = documentService.getPublic(created.id, UserPrincipal.from(buyer))
        assertEquals(false, detail.purchased)

        val authorDownload = documentService.download(UserPrincipal.from(author), created.id)
        assertTrue(authorDownload.url.contains("documents/"))

        val error = assertFailsWith<ApiException> {
            documentService.download(UserPrincipal.from(buyer), created.id)
        }
        assertEquals(ErrorCode.FORBIDDEN, error.code)
    }

    class FakeStorageService(properties: AppProperties) : S3StorageService(properties) {
        val objects = mutableMapOf<String, ByteArray>()

        override fun put(key: String, bytes: ByteArray, contentType: String) {
            objects[key] = bytes
        }

        override fun get(key: String): ByteArray = objects[key] ?: error("Missing object $key")

        override fun delete(key: String) {
            objects.remove(key)
        }

        override fun presignGet(
            key: String,
            fileName: String,
            contentType: String,
            inline: Boolean,
            ttl: Duration,
        ): String = "https://storage.test/$key?inline=$inline"
    }

    @TestConfiguration
    class FakeStorageConfig {
        @Bean
        @Primary
        fun fakeStorageService(properties: AppProperties): FakeStorageService =
            FakeStorageService(properties)
    }

    private fun pdfBytes(): ByteArray {
        PDDocument().use { document ->
            repeat(2) { document.addPage(PDPage()) }
            val output = ByteArrayOutputStream()
            document.save(output)
            return output.toByteArray()
        }
    }
}
