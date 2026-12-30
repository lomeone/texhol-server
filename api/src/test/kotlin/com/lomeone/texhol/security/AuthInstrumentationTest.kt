package com.lomeone.texhol.security

import com.lomeone.texhol.account.entity.AccountRole
import com.lomeone.texhol.account.service.Authenticate
import com.lomeone.texhol.account.service.Principal
import com.lomeone.texhol.config.GraphQlExceptionHandler
import graphql.ExecutionInput
import graphql.ExecutionResult
import graphql.GraphQL
import graphql.schema.DataFetcher
import graphql.schema.idl.RuntimeWiring
import graphql.schema.idl.SchemaGenerator
import graphql.schema.idl.SchemaParser
import graphql.schema.idl.TypeRuntimeWiring
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk

class AuthInstrumentationTest : StringSpec({
    isolationMode = IsolationMode.InstancePerLeaf

    val authenticate = mockk<Authenticate>()
    every { authenticate(any()) } returns null
    every { authenticate("staff") } returns Principal(accountId = 1, storeId = 1, role = AccountRole.STAFF)
    every { authenticate("owner") } returns Principal(accountId = 2, storeId = 1, role = AccountRole.OWNER)

    val sdl = """
        directive @public on FIELD_DEFINITION
        directive @ownerOnly on FIELD_DEFINITION
        type Query { open: String @public  plain: String  owner: String @ownerOnly }
        type Mutation { change: String }
    """
    val called = mutableListOf<String>()
    fun fetcher(name: String) = DataFetcher { called.add(name); name }
    val wiring = RuntimeWiring.newRuntimeWiring()
        .type(TypeRuntimeWiring.newTypeWiring("Query")
            .dataFetcher("open", fetcher("open"))
            .dataFetcher("plain", fetcher("plain"))
            .dataFetcher("owner", fetcher("owner")))
        .type(TypeRuntimeWiring.newTypeWiring("Mutation").dataFetcher("change", fetcher("change")))
        .build()
    val graphQl = GraphQL.newGraphQL(SchemaGenerator().makeExecutableSchema(SchemaParser().parse(sdl), wiring))
        .instrumentation(AuthInstrumentation(authenticate))
        .defaultDataFetcherExceptionHandler(GraphQlExceptionHandler())
        .build()

    fun execute(query: String, token: String? = null): ExecutionResult {
        val input = ExecutionInput.newExecutionInput(query).build()
        token?.let { input.graphQLContext.putToken(it) }
        return graphQl.execute(input)
    }
    fun ExecutionResult.codes() = errors.map { it.extensions["code"] }

    "@public은 토큰 없이 부를 수 있다" {
        execute("{ open }").codes().shouldBeEmpty()
    }

    "표시가 없는 필드는 로그인이 필요하고 리졸버를 부르지 않는다" {
        execute("{ plain }").codes() shouldContainExactly listOf("UNAUTHENTICATED")
        execute("mutation { change }").codes() shouldContainExactly listOf("UNAUTHENTICATED")
        execute("{ plain }", "expired").codes() shouldContainExactly listOf("UNAUTHENTICATED")
        called.shouldBeEmpty()
    }

    "별칭과 프래그먼트로도 우회할 수 없다" {
        execute("{ a: plain ...F } fragment F on Query { b: owner }").codes() shouldContainExactly
            listOf("UNAUTHENTICATED", "UNAUTHENTICATED")
        called.shouldBeEmpty()
    }

    "스태프는 @ownerOnly를 부를 수 없다" {
        execute("{ plain }", "staff").codes().shouldBeEmpty()
        execute("{ owner }", "staff").codes() shouldContainExactly listOf("FORBIDDEN")
        called shouldContainExactly listOf("plain")
    }

    "점장은 @ownerOnly를 부를 수 있다" {
        val result = execute("{ owner }", "owner")

        result.codes().shouldBeEmpty()
        result.getData<Map<String, Any>>()["owner"] shouldBe "owner"
    }
})
