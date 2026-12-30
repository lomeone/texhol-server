package com.lomeone.texhol.game.service

import com.lomeone.texhol.account.entity.AccountRole
import com.lomeone.texhol.account.service.Principal
import com.lomeone.texhol.common.TexholErrorCode
import com.lomeone.texhol.common.TexholException
import com.lomeone.texhol.game.entity.Game
import com.lomeone.texhol.game.entity.GameSession
import com.lomeone.texhol.game.entity.GameSessionStatus
import com.lomeone.texhol.game.entity.ScheduleType
import com.lomeone.texhol.game.repository.GameRepository
import com.lomeone.texhol.game.repository.GameSessionRepository
import com.lomeone.texhol.idempotency.Idempotency
import com.lomeone.texhol.idempotency.IdempotentRequest
import com.lomeone.texhol.player.entity.Player
import com.lomeone.texhol.reservation.entity.Reservation
import com.lomeone.texhol.reservation.entity.ReservationStatus
import com.lomeone.texhol.reservation.repository.ReservationRepository
import com.lomeone.texhol.store.entity.Store
import com.lomeone.texhol.store.repository.StoreRepository
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.Optional

class GameSessionOperationsTest : StringSpec({
    isolationMode = IsolationMode.InstancePerLeaf

    // 한국 시간 2026-12-31 02:00 → 영업일은 12-30
    val clock = Clock.fixed(Instant.parse("2026-12-30T17:00:00Z"), ZoneId.of("Asia/Seoul"))
    val today = LocalDate.of(2026, 12, 30)
    val store = Store("매장", "서울 관악구", null, "https://example.com/a.png")
    val game = Game(store, "몬스터", ScheduleType.DAILY, null, null)
    val staff = Principal(accountId = 1, storeId = store.id, role = AccountRole.STAFF)
    val owner = Principal(accountId = 2, storeId = store.id, role = AccountRole.OWNER)
    val otherStore = Principal(accountId = 3, storeId = store.id + 1, role = AccountRole.OWNER)

    val gameRepository = mockk<GameRepository>()
    val sessionRepository = mockk<GameSessionRepository>()
    val reservationRepository = mockk<ReservationRepository>()
    val storeRepository = mockk<StoreRepository>()
    val idempotency = mockk<Idempotency>()
    val views = mockk<GameViews>(relaxed = true)
    val operations = GameSessionOperations(
        gameRepository, sessionRepository, reservationRepository, storeRepository, idempotency,
        SessionAccess(clock), views, clock
    )

    val saved = slot<GameSession>()
    every { gameRepository.findForUpdate(10L) } returns game
    every { idempotency.once(any<IdempotentRequest>(), any(), any()) } answers { thirdArg<() -> String>().invoke() }
    every { sessionRepository.lastRound(game, today) } returns 1
    every { sessionRepository.save(capture(saved)) } answers { firstArg() }
    every { sessionRepository.findById(any()) } answers { Optional.of(saved.captured) }
    every { storeRepository.findById(store.id) } returns Optional.of(store)

    fun codeOf(block: () -> Unit) = shouldThrow<TexholException> { block() }.code

    "게임을 열면 현재 영업일의 다음 부가 된다" {
        operations.open(staff, "req", 10L, LocalTime.of(21, 0))

        saved.captured.businessDate shouldBe today
        saved.captured.round shouldBe 2
        saved.captured.startTime shouldBe LocalTime.of(21, 0)
    }

    "다른 매장의 게임 종류는 없는 것으로 본다" {
        codeOf { operations.open(otherStore, "req", 10L, LocalTime.of(21, 0)) } shouldBe TexholErrorCode.NOT_FOUND
        verify(exactly = 0) { sessionRepository.save(any()) }
    }

    "사용 중지한 게임 종류는 열 수 없다" {
        game.update("몬스터", ScheduleType.DAILY, null, null, LocalTime.of(19, 0), 0, 0, null, null, active = false)

        codeOf { operations.open(staff, "req", 10L, LocalTime.of(21, 0)) } shouldBe TexholErrorCode.INACTIVE_GAME
    }

    "스태프는 지난 영업일의 게임을 다룰 수 없고 점장은 할 수 있다" {
        val past = GameSession.create(store, game, 1, today.minusDays(1))
        every { sessionRepository.findForUpdate(5L) } returns past
        every { sessionRepository.findById(5L) } returns Optional.of(past)

        codeOf { operations.get(staff, 5L) } shouldBe TexholErrorCode.FORBIDDEN
        codeOf { operations.changeStatus(staff, 5L, GameSessionStatus.EARLY_CLOSE) } shouldBe TexholErrorCode.FORBIDDEN
        every { reservationRepository.findByGameSession(past) } returns emptyList()
        operations.changeStatus(owner, 5L, GameSessionStatus.CLOSED)

        past.status shouldBe GameSessionStatus.CLOSED
    }

    "영업일 현황의 지난 날짜는 점장만 본다" {
        every { sessionRepository.findByStoreAndBusinessDate(store, any()) } returns emptyList()

        codeOf { operations.businessDay(staff, today.minusDays(1)) } shouldBe TexholErrorCode.FORBIDDEN
        operations.businessDay(staff, today).date shouldBe today
        operations.businessDay(owner, today.minusDays(1)).date shouldBe today.minusDays(1)
    }

    "다른 매장의 게임은 없는 것으로 본다" {
        val session = GameSession.create(store, game, 1, today)
        every { sessionRepository.findForUpdate(5L) } returns session

        codeOf { operations.changeStatus(otherStore, 5L, GameSessionStatus.CLOSED) } shouldBe TexholErrorCode.NOT_FOUND
        session.status shouldBe GameSessionStatus.RECRUITING
    }

    "영업 마감은 남은 게임을 종료하고 대기 예약만 취소한다" {
        val session = GameSession.create(store, game, 1, today)
        val waiting = Reservation(session, Player(store.id, "대기"), 1, null)
        val registered = Reservation(session, Player(store.id, "참가"), 2, null).apply { register() }
        every { sessionRepository.findForUpdateByDate(store.id, today) } returns listOf(session)
        every { reservationRepository.findByGameSession(session) } returns listOf(waiting, registered)

        operations.closeBusinessDay(staff, today)

        session.status shouldBe GameSessionStatus.CLOSED
        waiting.status shouldBe ReservationStatus.CANCELLED
        registered.status shouldBe ReservationStatus.REGISTERED
    }

    "스태프는 직전 영업일까지만 마감하고 미래 영업일은 누구도 마감하지 않는다" {
        every { sessionRepository.findForUpdateByDate(store.id, any()) } returns emptyList()

        operations.closeBusinessDay(staff, today.minusDays(1))
        codeOf { operations.closeBusinessDay(staff, today.minusDays(2)) } shouldBe TexholErrorCode.FORBIDDEN
        operations.closeBusinessDay(owner, today.minusDays(2))
        codeOf { operations.closeBusinessDay(owner, today.plusDays(1)) } shouldBe TexholErrorCode.INVALID_INPUT
    }
})
