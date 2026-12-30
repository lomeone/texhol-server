package com.lomeone.texhol.security

import com.lomeone.texhol.account.service.Principal
import com.lomeone.texhol.common.TexholErrorCode
import com.lomeone.texhol.common.TexholException
import graphql.GraphQLContext
import graphql.schema.DataFetchingEnvironment

private const val TOKEN_KEY = "texhol.token"
private const val PRINCIPAL_KEY = "texhol.principal"
private const val ISSUED_TOKEN_KEY = "texhol.issuedToken"
private const val SESSION_CLEARED_KEY = "texhol.sessionCleared"

fun GraphQLContext.putToken(token: String) {
    put(TOKEN_KEY, token)
}

fun GraphQLContext.putPrincipal(principal: Principal) {
    put(PRINCIPAL_KEY, principal)
}

/** 응답에 세션 쿠키를 심는다. */
fun GraphQLContext.issueSession(token: String) {
    put(ISSUED_TOKEN_KEY, token)
}

/** 응답에서 세션 쿠키를 지운다. */
fun GraphQLContext.clearSession() {
    put(SESSION_CLEARED_KEY, true)
}

val GraphQLContext.issuedToken: String?
    get() = get<String>(ISSUED_TOKEN_KEY)

val GraphQLContext.sessionCleared: Boolean
    get() = getOrDefault(SESSION_CLEARED_KEY, false)

val DataFetchingEnvironment.token: String?
    get() = graphQlContext.get<String>(TOKEN_KEY)

val DataFetchingEnvironment.principalOrNull: Principal?
    get() = graphQlContext.get<Principal>(PRINCIPAL_KEY)

/** [AuthInstrumentation]을 지난 연산에서만 부른다. */
val DataFetchingEnvironment.principal: Principal
    get() = principalOrNull ?: throw TexholException(TexholErrorCode.UNAUTHENTICATED)
