package com.lomeone.texhol.game.entity

import com.lomeone.texhol.common.TexholErrorCode
import com.lomeone.texhol.common.TexholException
import com.lomeone.texhol.store.entity.Store
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FreeSpec
import io.kotest.matchers.shouldBe
import java.time.LocalDate
import java.time.LocalTime

class GameSessionTest : FreeSpec({
    val store = Store("강남점", "서울 강남구", null, "https://example.com/store.jpg")
    val game = Game(store, "데일리", ScheduleType.DAILY, null, null, startTime = LocalTime.of(20, 0))

    fun session() = GameSession.create(store, game, 1, LocalDate.of(2026, 12, 30))

    fun codeOf(block: () -> Unit) = shouldThrow<TexholException> { block() }.code

    "시작 시간은 게임 종류의 값을 쓰고 열 때 바꿀 수 있다" {
        session().startTime shouldBe LocalTime.of(20, 0)
        GameSession.create(store, game, 2, LocalDate.of(2026, 12, 30), LocalTime.of(22, 30)).startTime shouldBe
            LocalTime.of(22, 30)
    }

    "접수 중과 마감은 오갈 수 있고 둘 다 종료할 수 있다" {
        val session = session()

        session.changeStatus(GameSessionStatus.EARLY_CLOSE, byOwner = false)
        session.changeStatus(GameSessionStatus.RECRUITING, byOwner = false)
        session.changeStatus(GameSessionStatus.CLOSED, byOwner = false)

        session.status shouldBe GameSessionStatus.CLOSED
    }

    "같은 상태를 다시 보내면 그대로 성공한다" {
        val session = session()
        session.changeStatus(GameSessionStatus.CLOSED, byOwner = false)

        session.changeStatus(GameSessionStatus.CLOSED, byOwner = false)

        session.status shouldBe GameSessionStatus.CLOSED
    }

    "종료한 게임은 점장만 예약 마감으로 다시 연다" {
        val session = session()
        session.changeStatus(GameSessionStatus.CLOSED, byOwner = false)

        codeOf { session.changeStatus(GameSessionStatus.EARLY_CLOSE, byOwner = false) } shouldBe
            TexholErrorCode.FORBIDDEN
        codeOf { session.changeStatus(GameSessionStatus.RECRUITING, byOwner = true) } shouldBe
            TexholErrorCode.INVALID_STATUS_CHANGE
        session.changeStatus(GameSessionStatus.EARLY_CLOSE, byOwner = true)

        session.status shouldBe GameSessionStatus.EARLY_CLOSE
    }
})
