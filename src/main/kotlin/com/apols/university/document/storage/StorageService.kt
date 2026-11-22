package com.apols.university.document.storage

import com.apols.university.common.error.ApiException
import com.apols.university.common.error.ErrorCode
import com.apols.university.config.AppProperties
import jakarta.annotation.PostConstruct
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.nio.file.StandardOpenOption
import java.time.Duration
import java.util.UUID
import org.springframework.context.annotation.Profile

interface StorageService {

    fun put(
        key: String,
        bytes: ByteArray,
        contentType: String
    )

    fun get(
        key: String
    ): ByteArray

    fun delete(
        key: String
    )

    fun presignGet(
        key: String,
        fileName: String,
        contentType: String,
        inline: Boolean = false,
        ttl: Duration = Duration.ofMinutes(10),
    ): String

    fun documentKey(
        authorId: UUID,
        documentId: UUID
    ): String

    fun previewKey(
        documentId: UUID
    ): String

    fun avatarKey(
        userId: UUID
    ): String
}

@Service
@Profile("h2")
class LocalStorageService(
    private val properties: AppProperties,
) : StorageService {

    private val log =
        LoggerFactory.getLogger(javaClass)

    private val root: Path =
        Paths.get(
            properties.storage.localPath
        ).toAbsolutePath()

    @PostConstruct
    fun init() {

        Files.createDirectories(root)

        Files.createDirectories(
            root.resolve("documents")
        )

        Files.createDirectories(
            root.resolve("previews")
        )

        Files.createDirectories(
            root.resolve("avatars")
        )

        log.info(
            "Storage root: {}",
            root
        )
    }

    override fun put(
        key: String,
        bytes: ByteArray,
        contentType: String,
    ) {

        val path =
            root.resolve(key)

        path.parent?.let {
            Files.createDirectories(it)
        }

        Files.write(
            path,
            bytes,
            StandardOpenOption.CREATE,
            StandardOpenOption.TRUNCATE_EXISTING
        )
    }

    override fun get(
        key: String
    ): ByteArray {

        val path =
            root.resolve(key)

        if (!Files.exists(path)) {
            throw ApiException(
                ErrorCode.NOT_FOUND,
                "File not found."
            )
        }

        return Files.readAllBytes(path)
    }

    override fun delete(
        key: String
    ) {
        try {

            Files.deleteIfExists(
                root.resolve(key)
            )

        } catch (ex: Exception) {

            log.warn(
                "Could not delete {}",
                key,
                ex
            )
        }
    }

    /**
     * Returns URL to controller endpoint.
     */
    override fun presignGet(
        key: String,
        fileName: String,
        contentType: String,
        inline: Boolean,
        ttl: Duration,
    ): String {

        return "${properties.storage.publicUrl}/$key"
    }

    override fun documentKey(
        authorId: UUID,
        documentId: UUID,
    ): String =
        "documents/$authorId/$documentId.pdf"

    override fun previewKey(
        documentId: UUID,
    ): String =
        "previews/$documentId.pdf"

    override fun avatarKey(
        userId: UUID,
    ): String =
        "avatars/$userId.jpg"
}