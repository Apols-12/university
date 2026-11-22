package com.apols.university.payment

import com.apols.university.document.DocumentRepository
import com.apols.university.document.DocumentStatus
import com.apols.university.document.DocumentType
import com.apols.university.document.dto.Document
import com.apols.university.ledger.LedgerRepository
import com.apols.university.payout.PayoutNetwork
import com.apols.university.payout.PayoutRepository
import com.apols.university.payout.PayoutService
import com.apols.university.payout.PayoutStatus
import com.apols.university.payout.dto.ApprovePayoutRequest
import com.apols.university.payout.dto.PayoutRequest
import com.apols.university.purchase.PurchaseRepository
import com.apols.university.purchase.PurchaseStatus
import com.apols.university.purchase.dto.CheckoutRequest
import com.apols.university.security.UserPrincipal
import com.apols.university.user.Role
import com.apols.university.user.UserRepository
import com.apols.university.user.dto.User
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Import
import org.springframework.context.annotation.Primary
import org.springframework.stereotype.Service
import org.springframework.test.context.ActiveProfiles
import org.springframework.transaction.annotation.Transactional
import java.math.BigDecimal
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

@SpringBootTest(properties = ["app.revenue.min-payout-xaf=350"])
@ActiveProfiles("h2")
@Transactional
@Import(PaymentFlowTest.FakeFlutterwaveConfig::class)
class PaymentFlowTest {
    @Autowired private lateinit var paymentService: PaymentService
    @Autowired private lateinit var userRepository: UserRepository
    @Autowired private lateinit var documentRepository: DocumentRepository
    @Autowired private lateinit var purchaseRepository: PurchaseRepository
    @Autowired private lateinit var ledgerRepository: LedgerRepository
    @Autowired private lateinit var payoutService: PayoutService
    @Autowired private lateinit var payoutRepository: PayoutRepository
    @Autowired private lateinit var fakeFlutterwave: FakeFlutterwaveClient

    @Test
    fun `verified successful charge records the 70 30 split exactly once`() {
        val author = userRepository.save(
            User(
                email = "author@example.cm",
                passwordHash = "hash",
                fullName = "Author",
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
            )
        )
        val buyer = userRepository.save(
            User(
                email = "buyer@example.cm",
                passwordHash = "hash",
                fullName = "Buyer",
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
        val document = documentRepository.save(
            Document(
                authorId = author.id,
                title = "CSC 301 Past Paper 2025",
                description = "A complete past paper for revision with worked marking scheme.",
                type = DocumentType.PAST_PAPER,
                courseCode = "CSC 301",
                courseTitle = "Data Structures",
                university = "University of Buea",
                department = "Data science",
                level = 300,
                academicYear = "2024/2025",
                semester = 1,
                priceXaf = 500,
                objectKey = "documents/test.pdf",
                previewKey = null,
                fileSizeBytes = 100,
                pageCount = 3,
                status = DocumentStatus.PUBLISHED,
                tags = mutableSetOf("algorithms").joinToString()
            )
        )

        val checkout = paymentService.checkout(
            UserPrincipal.from(buyer),
            CheckoutRequest(documentId = document.id!!),
        )
        val pending = purchaseRepository.findByTxRef(checkout.txRef)
        assertNotNull(pending)

        fakeFlutterwave.transaction = FlutterwaveTransactionData(
            id = 9001,
            txRef = checkout.txRef,
            flwRef = "FLW-REF",
            amount = BigDecimal("500"),
            currency = "XAF",
            status = "successful",
        )

        paymentService.processChargeWebhook(checkout.txRef, 9001L)

        val paid = purchaseRepository.findByTxRef(checkout.txRef)
        assertNotNull(paid)
        assertEquals(PurchaseStatus.PAID, paid.status)
        assertEquals(350, paid.authorShareXaf)
        assertEquals(150, paid.platformShareXaf)
        assertEquals(350, ledgerRepository.authorBalance(author.id))

        // A replay must not create a second set of ledger entries.
        paymentService.processChargeWebhook(checkout.txRef, 9001L)
        assertEquals(350, ledgerRepository.authorBalance(author.id))

        val admin = userRepository.save(
            User(
                email = "admin@example.cm",
                passwordHash = "hash",
                fullName = "Admin",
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
        val payout = payoutService.request(
            UserPrincipal.from(author),
            PayoutRequest(
                amountXaf = 350,
                network = PayoutNetwork.MTN,
                phoneNumber = "+237677123456",
                accountName = "Author",
            ),
        )
        assertEquals(PayoutStatus.PENDING, payout.status)
        assertEquals(0, ledgerRepository.authorBalance(author.id))

        val paidOut = payoutService.approve(
            UserPrincipal.from(admin),
            payout.id,
            ApprovePayoutRequest(providerReference = "MOMO-MANUAL-123"),
        )
        assertEquals(PayoutStatus.PAID, paidOut.status)
        assertEquals(0, ledgerRepository.authorBalance(author.id))
        assertEquals(PayoutStatus.PAID, payoutRepository.findById(payout.id)?.status)
    }

    class FakeFlutterwaveClient : FlutterwaveClient {
        var transaction: FlutterwaveTransactionData? = null

        override fun createCheckout(command: FlutterwaveCheckoutCommand): String =
            "https://checkout.flutterwave.test/abc"

        override fun verifyTransaction(transactionId: Long): FlutterwaveTransactionData =
            transaction ?: error("No fake transaction configured")

        override fun verifyByReference(txRef: String): FlutterwaveTransactionData? = transaction

        override fun createTransfer(command: FlutterwaveTransferCommand): FlutterwaveTransferData =
            error("Not used in this test")
    }

    @TestConfiguration
    class FakeFlutterwaveConfig {
        @Bean
        @Primary
        fun fakeFlutterwaveClient(): FakeFlutterwaveClient = FakeFlutterwaveClient()
    }
}
