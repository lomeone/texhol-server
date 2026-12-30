package com.lomeone.texhol.config

import com.lomeone.eunoia.exception.EunioaException
import com.lomeone.eunoia.exception.ExceptionCategory
import com.lomeone.texhol.common.TexholErrorCode
import com.lomeone.texhol.common.TexholException
import graphql.GraphqlErrorBuilder
import graphql.execution.DataFetcherExceptionHandler
import graphql.execution.DataFetcherExceptionHandlerParameters
import graphql.execution.DataFetcherExceptionHandlerResult
import io.github.oshai.kotlinlogging.KotlinLogging
import org.springframework.stereotype.Component
import java.util.concurrent.CompletableFuture

/** 모든 오류를 `extensions.code`로 바꾼다. 내부 메시지는 응답에 넣지 않는다. */
@Component
class GraphQlExceptionHandler : DataFetcherExceptionHandler {
    private val logger = KotlinLogging.logger {}

    override fun handleException(
        handlerParameters: DataFetcherExceptionHandlerParameters
    ): CompletableFuture<DataFetcherExceptionHandlerResult> {
        val exception = handlerParameters.exception
        val code = codeOf(exception)
        if (code == INTERNAL_ERROR) {
            logger.error(exception) { "Unhandled error: path=${handlerParameters.path}" }
        }
        val error = GraphqlErrorBuilder.newError()
            .message(code)
            .path(handlerParameters.path)
            .location(handlerParameters.sourceLocation)
            .extensions(mapOf("code" to code))
            .build()
        return CompletableFuture.completedFuture(DataFetcherExceptionHandlerResult.newResult(error).build())
    }

    private fun codeOf(exception: Throwable): String = when (exception) {
        is TexholException -> exception.code.name
        is EunioaException -> codeOf(exception.errorCode.exceptionCategory)
        is IllegalArgumentException -> TexholErrorCode.INVALID_INPUT.name
        else -> INTERNAL_ERROR
    }

    private fun codeOf(category: ExceptionCategory): String = when (category) {
        ExceptionCategory.BAD_REQUEST -> TexholErrorCode.INVALID_INPUT.name
        ExceptionCategory.UNAUTHORIZED -> TexholErrorCode.UNAUTHENTICATED.name
        ExceptionCategory.FORBIDDEN -> TexholErrorCode.FORBIDDEN.name
        ExceptionCategory.NOT_FOUND -> TexholErrorCode.NOT_FOUND.name
        else -> INTERNAL_ERROR
    }

    private companion object {
        const val INTERNAL_ERROR = "INTERNAL_ERROR"
    }
}
