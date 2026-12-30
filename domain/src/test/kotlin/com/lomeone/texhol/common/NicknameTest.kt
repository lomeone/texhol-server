package com.lomeone.texhol.common

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class NicknameTest : StringSpec({
    "앞뒤 공백과 제어 문자를 정리한다" {
        Nickname.normalize("  민수\t\n ") shouldBe "민수"
        Nickname.normalize("김\n민수") shouldBe "김 민수"
    }

    "글자 수는 이모지도 한 글자로 센다" {
        Nickname.rejectionOf("😀".repeat(20)) shouldBe null
        Nickname.rejectionOf("😀".repeat(21)) shouldBe NicknameRejection.TOO_LONG
        Nickname.rejectionOf("") shouldBe NicknameRejection.BLANK
    }

    "한 번에 1~50명이고 지나치게 긴 값은 요청째 거부한다" {
        listOf(emptyList(), List(51) { "a$it" }, listOf("a".repeat(201))).forEach {
            shouldThrow<TexholException> { Nickname.checkBatch(it) }.detail.details["field"] shouldBe "nicknames"
        }
    }

    "추가 결과는 문자열로 남겼다가 그대로 되살린다" {
        val outcome = BatchOutcome(
            listOf(3L, 4L),
            listOf(RejectedNickname("", NicknameRejection.BLANK), RejectedNickname("a, b", NicknameRejection.ALREADY_WAITING))
        )

        BatchOutcome.decode(outcome.encode()) shouldBe outcome
        BatchOutcome.decode(BatchOutcome(emptyList(), emptyList()).encode()) shouldBe
            BatchOutcome(emptyList(), emptyList())
    }
})
