package com.apols.university.common.web

import com.apols.university.config.AppProperties
import com.apols.university.document.DocumentRepository
import com.apols.university.document.DocumentStatus
import com.apols.university.document.DocumentType
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

data class PublicConfigResponse(
    val currency: String,
    val flutterwavePublicKey: String,
    val priceMinXaf: Long,
    val priceMaxXaf: Long,
    val authorShareBps: Int,
    val minPayoutXaf: Long,
    val paymentOptions: String,
)

data class PublicFiltersResponse(
    val universities: List<String>,
    val levels: List<Int>,
    val types: List<DocumentType>,
    val semesters: List<Int>,
)

@RestController
@RequestMapping("/api/v1/meta")
@Tag(name = "Public metadata")
class MetaController(
    private val properties: AppProperties,
    private val documentRepository: DocumentRepository,
) {
    @GetMapping("/config")
    @Operation(summary = "Public UI configuration (never includes secret keys)")
    fun config(): PublicConfigResponse = PublicConfigResponse(
        currency = "XAF",
        flutterwavePublicKey = properties.flutterwave.publicKey,
        priceMinXaf = properties.revenue.minPriceXaf,
        priceMaxXaf = properties.revenue.maxPriceXaf,
        authorShareBps = properties.revenue.authorShareBps,
        minPayoutXaf = properties.revenue.minPayoutXaf,
        paymentOptions = properties.flutterwave.paymentOptions,
    )

    @GetMapping("/filters")
    @Operation(summary = "Filter values for the document catalogue")
    fun filters(): PublicFiltersResponse = PublicFiltersResponse(
        universities = documentRepository.findDistinctUniversities(DocumentStatus.PUBLISHED),
        levels = listOf(100, 200, 300, 400, 500, 600, 700),
        types = DocumentType.entries,
        semesters = listOf(1, 2),
    )
}
