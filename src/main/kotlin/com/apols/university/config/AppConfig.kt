package com.apols.university.config

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.thymeleaf.TemplateEngine
import org.thymeleaf.spring6.SpringTemplateEngine
import org.thymeleaf.templatemode.TemplateMode
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver
import tools.jackson.databind.ObjectMapper
import java.time.Clock

@Configuration
class AppConfig {
    @Bean
    fun clock(): Clock = Clock.systemUTC()

    @Bean
    fun objectMapper(): ObjectMapper = ObjectMapper()

    @Bean
    fun emailTemplateEngine(): SpringTemplateEngine {
        val resolver = ClassLoaderTemplateResolver().apply {
            prefix = ""          // not "/templates/", not "templates/email/"
            suffix = ".html"
            templateMode = TemplateMode.HTML
            characterEncoding = "UTF-8"
            isCacheable = false            // optional in dev
        }
        return SpringTemplateEngine().apply { setTemplateResolver(resolver) }
    }
}
