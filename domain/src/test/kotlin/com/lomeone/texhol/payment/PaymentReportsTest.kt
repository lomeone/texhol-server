package com.lomeone.texhol.payment

import com.lomeone.texhol.account.entity.AccountRole
import com.lomeone.texhol.account.service.Principal
import com.lomeone.texhol.common.TexholErrorCode
import com.lomeone.texhol.common.TexholException
import com.lomeone.texhol.game.entity.BuyInType
import com.lomeone.texhol.game.entity.Game
import com.lomeone.texhol.game.entity.GameSession
import com.lomeone.texhol.game.entity.PaymentMethod
import com.lomeone.texhol.game.entity.ScheduleType
import com.lomeone.texhol.game.repository.BuyInRepository
import com.lomeone.texhol.game.repository.GameSessionRepository
import com.lomeone.texhol.game.service.SessionAccess
import com.lomeone.texhol.store.entity.Store
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Optional

class PaymentReportsTest : StringSpec({
    // 한국 시간 2026-12-30 20:00
    val clock = Clock.fixed(Instant.parse("2026-12-30T11:00:00Z"), ZoneId.of("Asia/Seoul"))
    val yesterday = LocalDate.of(2026, 12, 29)
    val store = Store("매장", "서울", null, "https://example.com/a.png")
    val session = GameSession.create(store, Game(store, "데일리", ScheduleType.DAILY, null, null), 1, yesterday)
    val staff = Principal(1, store.id, AccountRole.STAFF)
    val owner = Principal(2, store.id, AccountRole.OWNER)
    val otherStore = Principal(3, store.id + 1, AccountRole.OWNER)

    val row = object : PaymentRow {
        override val method = PaymentMethod.CASH
        override val type = BuyInType.INITIAL
        override val count = 1L
        override val amount = 50000L
    }
    val buyIns = mockk<BuyInRepository> {
        every { sumByGameSession(session.id) } returns listOf(row)
        every { sumByBusinessDate(store.id, yesterday) } returns listOf(row)
    }
    val sessions = mockk<GameSessionRepository> {
        every { findById(session.id) } returns Optional.of(session)
    }
    val reports = PaymentReports(buyIns, sessions, SessionAccess(clock))

    "스태프에게 지난 영업일의 합계는 모두 0이다" {
        reports.ofGameSession(staff, session.id) shouldBe PaymentSummary()
        reports.ofBusinessDate(staff, yesterday) shouldBe PaymentSummary()
    }

    "점장은 지난 영업일의 합계를 본다" {
        reports.ofGameSession(owner, session.id).total.total shouldBe Tally(1, 50000)
        reports.ofBusinessDate(owner, yesterday).total.total shouldBe Tally(1, 50000)
    }

    "다른 매장의 게임은 없는 것으로 본다" {
        shouldThrow<TexholException> { reports.ofGameSession(otherStore, session.id) }.code shouldBe
            TexholErrorCode.NOT_FOUND
    }
})
