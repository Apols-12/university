package com.apols.university.user

import com.apols.university.common.error.ApiException
import com.apols.university.common.error.ErrorCode
import org.springframework.stereotype.Service
import java.awt.Color
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO

data class SanitizedAvatar(
    val bytes: ByteArray,
    val contentType: String = "image/jpeg",
    val extension: String = "jpg",
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false

        other as SanitizedAvatar

        if (!bytes.contentEquals(other.bytes)) return false
        if (contentType != other.contentType) return false
        if (extension != other.extension) return false

        return true
    }

    override fun hashCode(): Int {
        var result = bytes.contentHashCode()
        result = 31 * result + contentType.hashCode()
        result = 31 * result + extension.hashCode()
        return result
    }
}

@Service
class ImageService {
    fun sanitizeAvatar(input: ByteArray): SanitizedAvatar {
        if (input.isEmpty()) throw ApiException(ErrorCode.BAD_REQUEST, "The image is empty.")
        if (input.size > MAX_AVATAR_BYTES) throw ApiException(ErrorCode.PAYLOAD_TOO_LARGE)
        val image = try {
            ImageIO.read(ByteArrayInputStream(input))
        } catch (ex: Exception) {
            ex.printStackTrace()
            null
        } ?: throw ApiException(ErrorCode.UNSUPPORTED_MEDIA_TYPE, "Upload a JPEG or PNG image.")

        if (image.width < 16 || image.height < 16 || image.width > MAX_DIMENSION || image.height > MAX_DIMENSION) {
            throw ApiException(
                ErrorCode.UNPROCESSABLE_ENTITY,
                "Avatar dimensions must be between 16x16 and 4000x4000 pixels.",
            )
        }

        val side = minOf(image.width, image.height)
        val x = (image.width - side) / 2
        val y = (image.height - side) / 2
        val square = image.getSubimage(x, y, side, side)
        val target = BufferedImage(AVATAR_SIZE, AVATAR_SIZE, BufferedImage.TYPE_INT_RGB)
        val graphics = target.createGraphics()
        try {
            graphics.color = Color.WHITE
            graphics.fillRect(0, 0, AVATAR_SIZE, AVATAR_SIZE)
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC)
            graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
            graphics.drawImage(square, 0, 0, AVATAR_SIZE, AVATAR_SIZE, null)
        } finally {
            graphics.dispose()
        }

        val output = ByteArrayOutputStream()
        if (!ImageIO.write(target, "jpg", output)) {
            throw ApiException(ErrorCode.UNSUPPORTED_MEDIA_TYPE, "Could not process the image.")
        }
        return SanitizedAvatar(output.toByteArray())
    }

    companion object {
        private const val MAX_AVATAR_BYTES = 2 * 1024 * 1024
        private const val MAX_DIMENSION = 4_000
        private const val AVATAR_SIZE = 512
    }
}
