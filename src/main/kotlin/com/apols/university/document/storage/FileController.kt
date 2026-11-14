package com.apols.university.document.storage

import com.apols.university.config.AppProperties
import jakarta.servlet.http.HttpServletRequest
import org.springframework.core.io.Resource
import org.springframework.core.io.UrlResource
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.server.ResponseStatusException
import java.nio.file.Files
import java.nio.file.Paths

@RestController
@RequestMapping("/files")
class FileController(
    private val properties: AppProperties,
) {

    private val root =
        Paths.get(
            properties.storage.localPath
        )

    @GetMapping("/**")
    fun serve(
        request: HttpServletRequest,
    ): ResponseEntity<Resource> {

        val path = request.requestURI
            .substring("/files/".length)

        val file =
            root.resolve(path)

        if (!Files.exists(file)) {
            throw ResponseStatusException(
                HttpStatus.NOT_FOUND
            )
        }

        val resource =
            UrlResource(
                file.toUri()
            )

        return ResponseEntity.ok()
            .body(resource)
    }
}