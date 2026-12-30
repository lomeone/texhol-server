package com.lomeone.texhol.security

import org.springframework.beans.factory.annotation.Value
import org.springframework.graphql.server.WebGraphQlInterceptor
import org.springframework.graphql.server.WebGraphQlRequest
import org.springframework.graphql.server.WebGraphQlResponse
import org.springframework.http.HttpHeaders
import org.springframework.http.ResponseCookie
import org.springframework.stereotype.Component
import reactor.core.publisher.Mono
import java.time.Duration

/**
 * 세션 토큰은 HttpOnly 쿠키로만 주고받는다.
 * 웹은 같은 출처 프록시로 호출한다. 다른 출처에서 쿠키를 실어 부를 수 없는 이유는 SameSite=Lax,
 * form·text/plain 같은 단순 요청의 거부(415), CORS를 열지 않아 실패하는 preflight다.
 */
@Component
class SessionCookieInterceptor(
    @Value("\${texhol.session.cookie-secure:true}") private val secure: Boolean
) : WebGraphQlInterceptor {
    override fun intercept(request: WebGraphQlRequest, chain: WebGraphQlInterceptor.Chain): Mono<WebGraphQlResponse> {
        val token = request.cookies.getFirst(COOKIE_NAME)?.value?.ifEmpty { null }
        if (token != null) {
            request.configureExecutionInput { input, _ ->
                input.graphQLContext.putToken(token)
                input
            }
        }
        return chain.next(request).doOnNext { response ->
            val context = response.executionInput.graphQLContext
            val cookie = when {
                context.issuedToken != null -> cookie(context.issuedToken.orEmpty(), MAX_AGE)
                context.sessionCleared -> cookie("", Duration.ZERO)
                else -> return@doOnNext
            }
            response.responseHeaders.add(HttpHeaders.SET_COOKIE, cookie.toString())
        }
    }

    private fun cookie(value: String, maxAge: Duration): ResponseCookie =
        ResponseCookie.from(COOKIE_NAME, value)
            .httpOnly(true)
            .secure(secure)
            .sameSite("Lax")
            .path("/")
            .maxAge(maxAge)
            .build()

    private companion object {
        const val COOKIE_NAME = "texhol_session"

        /**
         * 만료는 서버가 판단한다. 쿠키는 브라우저를 닫아도 남게만 한다.
         * 로그인 때만 정하므로 계속 써도 30일 뒤에는 다시 로그인한다.
         */
        val MAX_AGE: Duration = Duration.ofDays(30)
    }
}
