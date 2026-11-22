package com.apols.university.document.storage

import com.apols.university.common.error.ApiException
import com.apols.university.common.error.ErrorCode
import com.apols.university.config.AppProperties
import jakarta.annotation.PostConstruct
import org.slf4j.LoggerFactory
import org.springframework.context.annotation.Profile
import org.springframework.stereotype.Service
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider
import software.amazon.awssdk.core.sync.RequestBody
import software.amazon.awssdk.regions.Region
import software.amazon.awssdk.services.s3.S3Client
import software.amazon.awssdk.services.s3.S3Configuration
import software.amazon.awssdk.services.s3.model.CreateBucketConfiguration
import software.amazon.awssdk.services.s3.model.CreateBucketRequest
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest
import software.amazon.awssdk.services.s3.model.GetObjectRequest
import software.amazon.awssdk.services.s3.model.HeadBucketRequest
import software.amazon.awssdk.services.s3.model.NoSuchBucketException
import software.amazon.awssdk.services.s3.model.PutObjectRequest
import software.amazon.awssdk.services.s3.model.S3Exception
import software.amazon.awssdk.services.s3.presigner.S3Presigner
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest
import java.net.URI
import java.time.Duration
import java.util.UUID

@Service
@Profile("!h2")
class S3StorageService(
    private val properties: AppProperties,
) : StorageService {
    private val log = LoggerFactory.getLogger(javaClass)
    private val config = properties.storage
    private val s3: S3Client
    private val presigner: S3Presigner

    init {
        val credentials = StaticCredentialsProvider.create(
            AwsBasicCredentials.create(config.accessKey, config.secretKey),
        )
        val serviceConfiguration = S3Configuration.builder()
            .pathStyleAccessEnabled(config.pathStyle)
            .build()
        val clientBuilder = S3Client.builder()
            .region(Region.of(config.region))
            .credentialsProvider(credentials)
            .serviceConfiguration(serviceConfiguration)
        val presignerBuilder = S3Presigner.builder()
            .region(Region.of(config.region))
            .credentialsProvider(credentials)
            .serviceConfiguration(serviceConfiguration)
        if (config.endpoint.isNotBlank()) {
            val endpoint = URI.create(config.endpoint)
            clientBuilder.endpointOverride(endpoint)
            presignerBuilder.endpointOverride(endpoint)
        }
        s3 = clientBuilder.build()
        presigner = presignerBuilder.build()
    }

    @PostConstruct
    fun ensureBucket() {
        if (!config.enabled || !config.createBucket) return
        try {
            s3.headBucket(HeadBucketRequest.builder().bucket(config.bucket).build())
        } catch (ex: NoSuchBucketException) {
            createBucket()
        } catch (ex: S3Exception) {
            if (ex.statusCode() == 404) {
                createBucket()
            } else {
                throw IllegalStateException("Cannot access S3 bucket '${config.bucket}'", ex)
            }
        }
    }

    private fun createBucket() {
        val request = CreateBucketRequest.builder()
            .bucket(config.bucket)
            .apply {
                if (config.region != "us-east-1") {
                    createBucketConfiguration(
                        CreateBucketConfiguration.builder()
                            .locationConstraint(config.region)
                            .build(),
                    )
                }
            }
            .build()
        s3.createBucket(request)
        log.info("Created object-storage bucket {}", config.bucket)
    }

    override fun put(key: String, bytes: ByteArray, contentType: String) {
        requireEnabled()
        s3.putObject(
            PutObjectRequest.builder()
                .bucket(config.bucket)
                .key(key)
                .contentType(contentType)
                .contentLength(bytes.size.toLong())
                .build(),
            RequestBody.fromBytes(bytes),
        )
    }

    override fun get(key: String): ByteArray {
        requireEnabled()
        return s3.getObjectAsBytes(
            GetObjectRequest.builder().bucket(config.bucket).key(key).build(),
        ).asByteArray()
    }

    override fun delete(key: String) {
        if (!config.enabled) return
        try {
            s3.deleteObject(DeleteObjectRequest.builder().bucket(config.bucket).key(key).build())
        } catch (ex: S3Exception) {
            log.warn("Could not delete object {}: {}", key, ex.awsErrorDetails()?.errorMessage())
        }
    }

    override fun presignGet(
        key: String,
        fileName: String,
        contentType: String,
        inline: Boolean,
        ttl: Duration,
    ): String {
        requireEnabled()
        val safeName = fileName
            .replace("\"", "")
            .replace("\r", "")
            .replace("\n", "")
            .take(180)
            .ifBlank { "document.pdf" }
        val disposition = "${if (inline) "inline" else "attachment"}; filename=\"$safeName\""
        val getRequest = GetObjectRequest.builder()
            .bucket(config.bucket)
            .key(key)
            .responseContentType(contentType)
            .responseContentDisposition(disposition)
            .build()
        val presignRequest = GetObjectPresignRequest.builder()
            .signatureDuration(ttl)
            .getObjectRequest(getRequest)
            .build()
        return presigner.presignGetObject(presignRequest).url().toString()
    }

    override fun documentKey(authorId: UUID, documentId: UUID): String =
        "documents/$authorId/$documentId.pdf"

    override fun previewKey(documentId: UUID): String = "previews/$documentId.pdf"

    override fun avatarKey(userId: UUID): String = "avatars/$userId.jpg"

    private fun requireEnabled() {
        if (!config.enabled) {
            throw ApiException(ErrorCode.SERVICE_UNAVAILABLE, "Object storage is not configured.")
        }
    }
}
