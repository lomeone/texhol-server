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
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.UndeclaredThrowableException
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CompletionException

/** 모든 오류를 `extensions.code`로 바꾼다. 내부 메시지는 응답에 넣지 않는다. */
@Component
class GraphQlExceptionHandler : DataFetcherExceptionHandler {
    private val logger = KotlinLogging.logger {}

    override fun handleException(
        handlerParameters: DataFetcherExceptionHandlerParameters
    ): CompletableFuture<DataFetcherExceptionHandlerResult> {
        val exception = unwrap(handlerParameters.exception)
        val code = codeOf(exception)
        if (code == INTERNAL_ERROR) {
            logger.error(exception) { "Unhandled error: path=${handlerParameters.path}" }
        }
        val error = GraphqlErrorBuilder.newError()
            .message(code)
            .path(handlerParameters.path)
            .location(handlerParameters.sourceLocation)
            .extensions(extensionsOf(code, exception))
            .build()
        return CompletableFuture.completedFuture(DataFetcherExceptionHandlerResult.newResult(error).build())
    }

    private fun extensionsOf(code: String, exception: Throwable): Map<String, Any> {
        val field = (exception as? TexholException)?.detail?.details?.get("field")
        return if (field == null) mapOf("code" to code) else mapOf("code" to code, "field" to field)
    }

    /** DGS가 리졸버를 리플렉션·CompletableFuture로 부르면 원래 예외가 감싸여 온다. */
    private tailrec fun unwrap(exception: Throwable): Throwable {
        val wrapped = exception is InvocationTargetException || exception is CompletionException ||
            exception is UndeclaredThrowableException
        val cause = exception.cause
        return if (wrapped && cause != null) unwrap(cause) else exception
    }

    private fun codeOf(exception: Throwable): String = when (exception) {
        is TexholException -> exception.code.name
        is EunioaException -> codeOf(exception.errorCode.exceptionCategory)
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
