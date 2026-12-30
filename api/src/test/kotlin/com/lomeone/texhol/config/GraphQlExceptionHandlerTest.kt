package com.lomeone.texhol.config

import com.lomeone.texhol.common.TexholErrorCode
import com.lomeone.texhol.common.TexholException
import graphql.execution.DataFetcherExceptionHandlerParameters
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import java.lang.reflect.InvocationTargetException
import java.util.concurrent.CompletionException

class GraphQlExceptionHandlerTest : StringSpec({
    val handler = GraphQlExceptionHandler()

    fun codeOf(exception: Throwable): Any? {
        val parameters = mockk<DataFetcherExceptionHandlerParameters>(relaxed = true)
        every { parameters.exception } returns exception
        return handler.handleException(parameters).join().errors.single().extensions["code"]
    }

    "감싸인 도메인 예외도 원래 코드를 낸다" {
        val cause = TexholException(TexholErrorCode.DUPLICATE_LOGIN_ID)

        codeOf(cause) shouldBe "DUPLICATE_LOGIN_ID"
        codeOf(InvocationTargetException(cause)) shouldBe "DUPLICATE_LOGIN_ID"
        codeOf(CompletionException(InvocationTargetException(cause))) shouldBe "DUPLICATE_LOGIN_ID"
    }

    "알 수 없는 예외는 메시지를 내보내지 않는다" {
        codeOf(IllegalStateException("jdbc:mysql://secret-host")) shouldBe "INTERNAL_ERROR"
    }
})
