package com.lomeone.texhol.idempotency

import com.lomeone.texhol.common.TexholErrorCode
import com.lomeone.texhol.common.TexholException
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import java.time.Clock

class IdempotencyTest : StringSpec({
    isolationMode = IsolationMode.InstancePerLeaf

    val repository = mockk<IdempotencyKeyRepository>()
    val idempotency = Idempotency(repository, Clock.systemUTC())
    val stored = mutableListOf<IdempotencyKey>()
    every { repository.findByStoreIdAndRequestKey(any(), any()) } answers {
        stored.find { it.storeId == firstArg<Long>() && it.requestKey == secondArg<String>() }
    }
    every { repository.save(any()) } answers { firstArg<IdempotencyKey>().also(stored::add) }

    var executed = 0
    fun run(storeId: Long = 1, key: String = "k1", amount: Int = 100) =
        idempotency.once(IdempotentRequest(storeId, key, "addRebuy"), listOf(7L, amount)) { "result-${++executed}" }

    "같은 요청을 다시 보내면 실행하지 않고 처음 결과를 돌려준다" {
        run() shouldBe "result-1"
        run() shouldBe "result-1"
        executed shouldBe 1
    }

    "같은 키에 다른 입력이면 REQUEST_ID_CONFLICT다" {
        run()

        shouldThrow<TexholException> { run(amount = 200) }.code shouldBe TexholErrorCode.REQUEST_ID_CONFLICT
        executed shouldBe 1
    }

    "키는 매장마다 따로다" {
        run(storeId = 1) shouldBe "result-1"
        run(storeId = 2) shouldBe "result-2"
    }

    "빈 키는 거부한다" {
        shouldThrow<TexholException> { run(key = " ") }.code shouldBe TexholErrorCode.INVALID_INPUT
        executed shouldBe 0
    }
})
