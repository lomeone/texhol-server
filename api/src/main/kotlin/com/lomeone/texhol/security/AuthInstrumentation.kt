package com.lomeone.texhol.security

import com.lomeone.texhol.account.entity.AccountRole
import com.lomeone.texhol.account.service.Authenticate
import com.lomeone.texhol.common.TexholErrorCode
import com.lomeone.texhol.common.TexholException
import graphql.execution.instrumentation.InstrumentationState
import graphql.execution.instrumentation.SimplePerformantInstrumentation
import graphql.execution.instrumentation.parameters.InstrumentationFieldFetchParameters
import graphql.schema.DataFetcher
import graphql.schema.DataFetchingEnvironment
import graphql.schema.GraphQLObjectType
import org.springframework.stereotype.Component

/**
 * 최상위 Query·Mutation의 권한을 한곳에서 검사한다.
 * 표시가 없으면 로그인이 필요하므로 새 연산을 추가해도 열리지 않는다.
 */
@Component
class AuthInstrumentation(
    private val authenticate: Authenticate
) : SimplePerformantInstrumentation() {

    override fun instrumentDataFetcher(
        dataFetcher: DataFetcher<*>,
        parameters: InstrumentationFieldFetchParameters,
        state: InstrumentationState?
    ): DataFetcher<*> {
        val environment = parameters.environment
        if (!isRootOperation(environment)) return dataFetcher

        return DataFetcher { env ->
            authorize(env)
            dataFetcher.get(env)
        }
    }

    private fun isRootOperation(environment: DataFetchingEnvironment): Boolean {
        val parent = environment.parentType as? GraphQLObjectType ?: return false
        val schema = environment.graphQLSchema
        if (parent != schema.queryType && parent != schema.mutationType) return false
        // __typename 등 내장 필드. introspection 허용 여부는 설정이 정한다.
        return !environment.fieldDefinition.name.startsWith("__")
    }

    private fun authorize(environment: DataFetchingEnvironment) {
        val field = environment.fieldDefinition
        if (field.hasAppliedDirective(PUBLIC)) return

        val principal = environment.principalOrNull
            ?: environment.token?.let { authenticate(it) }?.also { environment.graphQlContext.putPrincipal(it) }
            ?: throw TexholException(TexholErrorCode.UNAUTHENTICATED)

        if (field.hasAppliedDirective(OWNER_ONLY) && principal.role != AccountRole.OWNER) {
            throw TexholException(TexholErrorCode.FORBIDDEN)
        }
    }

    companion object {
        const val PUBLIC = "public"
        const val OWNER_ONLY = "ownerOnly"
    }
}
