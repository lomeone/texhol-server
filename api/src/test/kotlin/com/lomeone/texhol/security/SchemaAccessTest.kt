package com.lomeone.texhol.security

import com.lomeone.texhol.common.TexholErrorCode
import graphql.language.EnumTypeDefinition
import graphql.language.FieldDefinition
import graphql.language.ObjectTypeDefinition
import graphql.schema.idl.SchemaParser
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import java.io.File

class SchemaAccessTest : StringSpec({
    val documents = File("src/main/resources/schema").walk()
        .filter { it.extension == "graphqls" }
        .map { SchemaParser().parse(it) }
        .toList()

    fun rootFields(): List<FieldDefinition> = documents.flatMap { registry ->
        val types = registry.types().values.filterIsInstance<ObjectTypeDefinition>() +
            registry.objectTypeExtensions().values.flatten()
        types.filter { it.name == "Query" || it.name == "Mutation" }.flatMap { it.fieldDefinitions }
    }

    fun fieldsWith(directive: String) = rootFields().filter { it.hasDirective(directive) }.map { it.name }

    "로그인 없이 부를 수 있는 연산은 정해진 것뿐이다" {
        fieldsWith(AuthInstrumentation.PUBLIC) shouldContainExactlyInAnyOrder listOf("login", "logout")
    }

    "스키마의 ErrorCode는 서버가 내는 코드와 같다" {
        val codes = documents.flatMap { registry ->
            registry.types().values.filterIsInstance<EnumTypeDefinition>().filter { it.name == "ErrorCode" }
        }.single().enumValueDefinitions.map { it.name }

        codes shouldContainExactlyInAnyOrder TexholErrorCode.entries.map { it.name }
    }

    "점장 전용 연산" {
        fieldsWith(AuthInstrumentation.OWNER_ONLY) shouldContainExactlyInAnyOrder
            listOf("accounts", "createStaffAccount", "setAccountActive", "createGame", "updateGame")
    }
})
