package com.lomeone.texhol.security

import com.lomeone.texhol.account.service.Principal
import com.lomeone.texhol.common.TexholErrorCode
import com.lomeone.texhol.common.TexholException
import graphql.GraphQLContext
import graphql.schema.DataFetchingEnvironment

private const val TOKEN_KEY = "texhol.token"
private const val PRINCIPAL_KEY = "texhol.principal"

fun GraphQLContext.putToken(token: String) {
    put(TOKEN_KEY, token)
}

fun GraphQLContext.putPrincipal(principal: Principal) {
    put(PRINCIPAL_KEY, principal)
}

val DataFetchingEnvironment.token: String?
    get() = graphQlContext.get<String>(TOKEN_KEY)

val DataFetchingEnvironment.principalOrNull: Principal?
    get() = graphQlContext.get<Principal>(PRINCIPAL_KEY)

/** [AuthInstrumentation]을 지난 연산에서만 부른다. */
val DataFetchingEnvironment.principal: Principal
    get() = principalOrNull ?: throw TexholException(TexholErrorCode.UNAUTHENTICATED)
