package com.lomeone.texhol.security

import org.springframework.graphql.server.WebGraphQlInterceptor
import org.springframework.graphql.server.WebGraphQlRequest
import org.springframework.graphql.server.WebGraphQlResponse
import org.springframework.http.HttpHeaders
import org.springframework.stereotype.Component
import reactor.core.publisher.Mono

@Component
class BearerTokenInterceptor : WebGraphQlInterceptor {
    override fun intercept(request: WebGraphQlRequest, chain: WebGraphQlInterceptor.Chain): Mono<WebGraphQlResponse> {
        val token = bearerToken(request.headers.getFirst(HttpHeaders.AUTHORIZATION))
        if (token != null) {
            request.configureExecutionInput { input, _ ->
                input.graphQLContext.putToken(token)
                input
            }
        }
        return chain.next(request)
    }

    private fun bearerToken(header: String?): String? =
        header?.takeIf { it.startsWith(PREFIX, ignoreCase = true) }?.substring(PREFIX.length)?.trim()?.ifEmpty { null }

    private companion object {
        const val PREFIX = "Bearer "
    }
}
