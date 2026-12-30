package com.lomeone.texhol.common

import com.lomeone.eunoia.exception.ErrorCode
import com.lomeone.eunoia.exception.EunioaException
import com.lomeone.eunoia.exception.ExceptionCategory
import com.lomeone.eunoia.exception.ExceptionDetail

/** GraphQL 응답의 `errors[].extensions.code`로 그대로 나가는 오류 코드. */
enum class TexholErrorCode(val category: ExceptionCategory) {
    UNAUTHENTICATED(ExceptionCategory.UNAUTHORIZED),
    FORBIDDEN(ExceptionCategory.FORBIDDEN),
    NOT_FOUND(ExceptionCategory.NOT_FOUND),
    INVALID_INPUT(ExceptionCategory.BAD_REQUEST),
    LOGIN_FAILED(ExceptionCategory.UNAUTHORIZED),
    LOGIN_LOCKED(ExceptionCategory.UNAUTHORIZED),
    DUPLICATE_LOGIN_ID(ExceptionCategory.BAD_REQUEST),
    DUPLICATE_GAME_NAME(ExceptionCategory.BAD_REQUEST),
    INACTIVE_GAME(ExceptionCategory.BAD_REQUEST),
    INVALID_STATUS_CHANGE(ExceptionCategory.BAD_REQUEST),
    REQUEST_ID_CONFLICT(ExceptionCategory.BAD_REQUEST)
}

class TexholException(
    val code: TexholErrorCode,
    detail: Map<String, Any> = mapOf()
) : EunioaException(
    message = code.name,
    errorCode = ErrorCode(code = code.name, exceptionCategory = code.category),
    detail = ExceptionDetail(detail)
)

/** 입력 하나가 잘못됐다. [field]는 GraphQL 입력 이름이고 응답의 `extensions.field`로 나간다. */
fun invalidInput(field: String): TexholException =
    TexholException(TexholErrorCode.INVALID_INPUT, mapOf("field" to field))
