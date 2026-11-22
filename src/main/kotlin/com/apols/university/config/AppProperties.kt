package com.apols.university.config

import jakarta.validation.Valid
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotEmpty
import jakarta.validation.constraints.Positive
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.validation.annotation.Validated
import java.time.Duration

@Validated
@ConfigurationProperties(prefix = "app")
data class AppProperties(
    @field:NotBlank
    val baseUrl: String = "http://192.168.1.182:8080",

    @field:NotBlank
    val frontendUrl: String = "http://localhost:3000",

    @field:Valid
    val security: Security = Security(),

    @field:Valid
    val rateLimit: RateLimit = RateLimit(),

    @field:Valid
    val storage: Storage = Storage(),

    @field:Valid
    val flutterwave: Flutterwave = Flutterwave(),

    @field:Valid
    val revenue: Revenue = Revenue(),

    @field:Valid
    val mail: Mail = Mail(),

    @field:Valid
    val bootstrapAdmin: BootstrapAdmin = BootstrapAdmin(),
) {
    data class Security(
        @field:NotBlank
        val jwtSecret: String = "",
        val accessTokenTtl: Duration = Duration.ofMinutes(15),
        val refreshTokenTtl: Duration = Duration.ofDays(30),
        @field:NotBlank
        val issuer: String = "universitypapers",
        @field:NotBlank
        val audience: String = "university-api",
        @field:NotBlank
        val tokenPepper: String = "",
        @field:Min(1)
        @field:Max(50)
        val maxFailedLogins: Int = 5,
        val lockDuration: Duration = Duration.ofMinutes(15),
        @field:NotEmpty
        val corsAllowedOrigins: List<String> = listOf("http://192.168.1.182:3000"),
    )

    data class RateLimit(
        val enabled: Boolean = true,
        @field:Min(1)
        val authRequestsPerMinute: Int = 20,
        @field:Min(1)
        val apiRequestsPerMinute: Int = 120,
    )

    data class Storage(
        val enabled: Boolean = true,
        @field:NotBlank
        val endpoint: String = "http://localhost:9000",
        val localPath: String = "/upload",
        val publicUrl: String = "http://localhost:8080",
        @field:NotBlank
        val accessKey: String = "minioadmin",
        @field:NotBlank
        val secretKey: String = "minioadmin",
        @field:NotBlank
        val bucket: String = "kamerpapers",
        @field:NotBlank
        val region: String = "us-east-1",
        val pathStyle: Boolean = true,
        val createBucket: Boolean = true,
        val presignTtl: Duration = Duration.ofMinutes(10),
        @field:Positive
        val maxUploadBytes: Long = 20L * 1024 * 1024,
        @field:Min(1)
        @field:Max(5000)
        val maxPdfPages: Int = 500,
    )

    data class Flutterwave(
        @field:NotBlank
        val baseUrl: String = "https://api.flutterwave.com/v3",
        val publicKey: String = "",
        val secretKey: String = "",
        val webhookSecretHash: String = "",
        @field:NotBlank
        val redirectUrl: String = "http://localhost:3000/payment/callback",
        val paymentOptions: String = "mobilemoney",
        val timeout: Duration = Duration.ofSeconds(20),
        val transferEnabled: Boolean = true,
        val checkoutTtl: Duration = Duration.ofMinutes(30),
        @field:Min(1)
        @field:Max(500)
        val reconciliationBatchSize: Int = 50,
        val reconciliationMinAge: Duration = Duration.ofMinutes(2),
        val reconciliationMaxAge: Duration = Duration.ofHours(24),
    )

    data class Revenue(
        @field:Min(1)
        @field:Max(9_999)
        val authorShareBps: Int = 7_000,
        @field:Min(1)
        val minPriceXaf: Long = 200,
        @field:Min(1)
        val maxPriceXaf: Long = 500,
        @field:Min(1)
        val minPayoutXaf: Long = 10_000,
    )

    data class Mail(
        @field:NotBlank
        val host: String = "localhost",
        @field:NotBlank
        val port: String = "583",
        @field:NotBlank
        val username: String = "apolsplaform@gmail.com",
        @field:NotBlank
        val password: String = "hcok vntr tjwi mfns",
        @field:NotBlank
        val auth: String = "true",
        @field:NotBlank
        val starttls: String = "true",
        val enabled: Boolean = true,
        @field:NotBlank
        val from: String = "no-reply@univercitypapers.cm",
        @field:NotBlank
        val fromName: String = "UniversityPapers",
        @field:Min(1)
        val maxAttempts: Int = 5,
        @field:Min(1_000)
        val dispatchIntervalMs: Long = 5_000,
    )

    data class BootstrapAdmin(
        val email: String = "apolsng4@gmail.com",
        val password: String = "apols123@@@@",
        val fullName: String = "Platform Admin",
    )
}
