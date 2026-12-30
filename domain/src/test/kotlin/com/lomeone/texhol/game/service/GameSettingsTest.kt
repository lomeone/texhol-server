package com.lomeone.texhol.game.service

import com.lomeone.texhol.common.TexholException
import com.lomeone.texhol.game.entity.Game
import com.lomeone.texhol.game.entity.ScheduleType
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import com.lomeone.texhol.store.entity.Store

class GameSettingsTest : StringSpec({
    val store = Store("매장", "서울 관악구", null, "https://example.com/a.png")

    fun fieldOf(
        name: String = "몬스터",
        type: ScheduleType = ScheduleType.DAILY,
        day: Int? = null,
        description: String? = null,
        buyIn: Int = 0,
        rebuy: Int = 0,
        limit: Int? = null,
        min: Int? = null
    ) = shouldThrow<TexholException> {
        Game(store, name, type, day, description, buyInAmount = buyIn, rebuyAmount = rebuy, rebuyLimit = limit, minPlayers = min)
    }.detail.details["field"]

    "틀린 값은 어느 입력인지 알려 준다" {
        fieldOf(name = " ") shouldBe "name"
        fieldOf(name = "가".repeat(31)) shouldBe "name"
        fieldOf(type = ScheduleType.WEEKLY) shouldBe "dayOfWeek"
        fieldOf(day = 1) shouldBe "dayOfWeek"
        fieldOf(description = "a".repeat(1001)) shouldBe "description"
        fieldOf(buyIn = -1) shouldBe "buyInAmount"
        fieldOf(rebuy = 100_000_001) shouldBe "rebuyAmount"
        fieldOf(limit = -1) shouldBe "rebuyLimit"
        fieldOf(min = 0) shouldBe "minPlayers"
    }

    "0원과 리바이 한도 0은 허용한다" {
        Game(store, "프리롤", ScheduleType.DAILY, null, null, buyInAmount = 0, rebuyLimit = 0).rebuyLimit shouldBe 0
    }
})
