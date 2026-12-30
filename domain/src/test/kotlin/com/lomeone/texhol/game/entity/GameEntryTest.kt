package com.lomeone.texhol.game.entity

import com.lomeone.texhol.common.TexholErrorCode
import com.lomeone.texhol.common.TexholException
import com.lomeone.texhol.player.entity.Player
import com.lomeone.texhol.store.entity.Store
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.time.LocalDate
import java.time.LocalDateTime

class GameEntryTest : StringSpec({
    val store = Store("매장", "서울", null, "https://example.com/a.png")
    val session = GameSession.create(store, Game(store, "데일리", ScheduleType.DAILY, null, null), 1, LocalDate.of(2026, 12, 30))
    val now = LocalDateTime.of(2026, 12, 30, 20, 0)

    fun entry(amount: Int = 50000) =
        GameEntry.create(session, Player(store.id, "민수", id = 1), null, PaymentMethod.CASH, amount, now)

    fun GameEntry.rebuy(limit: Int?, allow: Boolean = false) =
        addRebuy(PaymentMethod.CARD, 30000, limit, allow, now)

    fun codeOf(block: () -> Unit) = shouldThrow<TexholException> { block() }.code

    "참가하면 바인 기록이 하나 생기고 0원도 저장한다" {
        entry(0).buyIns.map { it.type to it.amount } shouldBe listOf(BuyInType.INITIAL to 0)
    }

    "금액이 범위를 벗어나면 거부한다" {
        shouldThrow<TexholException> { entry(-1) }.detail.details["field"] shouldBe "amount"
        codeOf { entry(100_000_001) } shouldBe TexholErrorCode.INVALID_INPUT
    }

    "한도를 넘는 리바이는 확인해야 기록한다" {
        val entry = entry()
        entry.rebuy(limit = 1)

        codeOf { entry.rebuy(limit = 1) } shouldBe TexholErrorCode.REBUY_LIMIT_EXCEEDED
        entry.rebuy(limit = 1, allow = true)

        entry.rebuyCount shouldBe 2
    }

    "한도 0은 첫 리바이부터 확인하고 null은 제한이 없다" {
        codeOf { entry().rebuy(limit = 0) } shouldBe TexholErrorCode.REBUY_LIMIT_EXCEEDED
        entry().apply { repeat(10) { rebuy(limit = null) } }.rebuyCount shouldBe 10
    }

    "아웃이면 리바이할 수 없고 되돌리면 할 수 있다" {
        val entry = entry().apply { changeOut(true) }

        codeOf { entry.rebuy(limit = null) } shouldBe TexholErrorCode.ENTRY_OUT
        entry.changeOut(false)
        entry.rebuy(limit = null)

        entry.rebuyCount shouldBe 1
    }
})
