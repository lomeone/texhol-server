package com.lomeone.texhol.config

import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.web.cors.CorsConfiguration
import org.springframework.web.cors.UrlBasedCorsConfigurationSource
import org.springframework.web.filter.CorsFilter

/** 허용 목록이 비어 있으면 다른 origin의 브라우저 호출은 모두 막힌다. */
@Configuration
class CorsConfig(
    @Value("\${texhol.cors.allowed-origins:}") private val allowedOrigins: List<String>
) {
    @Bean
    fun corsFilter(): CorsFilter {
        val source = UrlBasedCorsConfigurationSource()
        val origins = allowedOrigins.map(String::trim).filter(String::isNotEmpty)
        if (origins.isNotEmpty()) {
            source.registerCorsConfiguration("/graphql", CorsConfiguration().apply {
                this.allowedOrigins = origins
                allowedMethods = listOf("POST")
                allowedHeaders = listOf("Authorization", "Content-Type")
            })
        }
        return CorsFilter(source)
    }
}
