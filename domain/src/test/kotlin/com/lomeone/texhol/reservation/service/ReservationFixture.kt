package com.lomeone.texhol.reservation.service

import com.lomeone.texhol.account.entity.AccountRole
import com.lomeone.texhol.account.service.Principal
import com.lomeone.texhol.correction.CorrectionLog
import com.lomeone.texhol.correction.CorrectionLogRepository
import com.lomeone.texhol.correction.CorrectionRecorder
import com.lomeone.texhol.game.repository.BuyInRepository
import com.lomeone.texhol.game.service.EntryCorrections
import com.lomeone.texhol.game.service.EntryViews
import com.lomeone.texhol.game.entity.Game
import com.lomeone.texhol.game.entity.GameEntry
import com.lomeone.texhol.game.entity.GameSession
import com.lomeone.texhol.game.entity.ScheduleType
import com.lomeone.texhol.game.repository.GameEntryRepository
import com.lomeone.texhol.game.repository.GameSessionRepository
import com.lomeone.texhol.game.service.EntryOperations
import com.lomeone.texhol.game.service.GameViews
import com.lomeone.texhol.game.service.SessionAccess
import com.lomeone.texhol.idempotency.Idempotency
import com.lomeone.texhol.idempotency.IdempotentRequest
import com.lomeone.texhol.player.entity.Player
import com.lomeone.texhol.player.service.PlayerDirectory
import com.lomeone.texhol.reservation.entity.Reservation
import com.lomeone.texhol.reservation.repository.ReservationRepository
import com.lomeone.texhol.store.entity.Store
import io.mockk.every
import io.mockk.mockk
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Optional

/** 게임 하나와 그 안의 예약·참가를 메모리에 두는 가짜 repository. 닉네임은 대소문자를 구분하지 않는다. */
class ReservationFixture(businessDate: LocalDate = LocalDate.of(2026, 12, 30)) {
    private val clock = Clock.fixed(Instant.parse("2026-12-30T11:00:00Z"), ZoneId.of("Asia/Seoul"))
    private val store = Store("매장", "서울", null, "https://example.com/a.png")
    private val game = Game(store, "데일리", ScheduleType.DAILY, null, null, rebuyLimit = 1)
    val session = GameSession.create(store, game, 1, businessDate)
    val staff = Principal(1, store.id, AccountRole.STAFF)
    val owner = Principal(3, store.id, AccountRole.OWNER)
    val otherStore = Principal(2, store.id + 1, AccountRole.OWNER)

    private var lastEntryId = 0L
    private var lastBuyInId = 0L
    val reservations = mutableListOf<Reservation>()
    val entries = mutableListOf<GameEntry>()
    private val players = mutableMapOf<String, Player>()

    private val reservationRepository = mockk<ReservationRepository>()
    private val entryRepository = mockk<GameEntryRepository>()
    private val sessionRepository = mockk<GameSessionRepository>()
    private val directory = mockk<PlayerDirectory>()
    private val idempotency = mockk<Idempotency>()
    private val views = mockk<GameViews>(relaxed = true)

    val corrections = mutableListOf<CorrectionLog>()
    private val buyInRepository = mockk<BuyInRepository>()
    private val recorder = CorrectionRecorder(
        mockk<CorrectionLogRepository> {
            every { save(any()) } answers { firstArg<CorrectionLog>().also(corrections::add) }
        },
        clock
    )

    val reservationOperations = ReservationOperations(
        reservationRepository, entryRepository, sessionRepository, directory, idempotency, SessionAccess(clock), views,
        recorder
    )
    val entryOperations = EntryOperations(
        entryRepository, reservationRepository, sessionRepository, directory, idempotency, SessionAccess(clock), views,
        EntryViews(), clock
    )
    val entryCorrections = EntryCorrections(
        buyInRepository, entryRepository, reservationRepository, sessionRepository, directory, SessionAccess(clock),
        EntryViews(), views, recorder
    )

    private fun player(nickname: String) =
        players.getOrPut(nickname.lowercase()) { Player(store.id, nickname, id = players.size + 1L) }

    /** ID는 DB가 정하는 값이라 저장할 때 리플렉션으로 채운다. */
    private fun <T : Any> T.withId(id: Long): T = also {
        it.javaClass.getDeclaredField("id").apply { isAccessible = true }.set(it, id)
    }

    init {
        every { sessionRepository.findForUpdate(any()) } returns session
        every { idempotency.once(any<IdempotentRequest>(), any(), any()) } answers { thirdArg<() -> String>().invoke() }
        every { directory.findOrCreate(store.id, any<String>()) } answers { player(secondArg()) }
        every { directory.findOrCreate(store.id, any<Collection<String>>()) } answers {
            secondArg<Collection<String>>().associateWith { player(it) }
        }
        every { reservationRepository.findByGameSession(session) } answers { reservations.toList() }
        every { reservationRepository.lastNumber(session) } answers { reservations.maxOfOrNull { it.number } ?: 0 }
        every { reservationRepository.save(any()) } answers {
            firstArg<Reservation>().withId(reservations.size + 1L).also(reservations::add)
        }
        every { reservationRepository.findAllById(any()) } answers {
            val ids = firstArg<Iterable<Long>>().toSet()
            reservations.filter { it.id in ids }
        }
        every { reservationRepository.findGameSessionId(any()) } returns session.id
        every { reservationRepository.findById(any()) } answers {
            Optional.ofNullable(reservations.find { it.id == firstArg<Long>() })
        }
        every { entryRepository.findByGameSession(session) } answers { entries.reversed() }
        every { entryRepository.existsByGameSessionAndPlayer_Id(session, any()) } answers {
            entries.any { it.player.id == secondArg<Long>() }
        }
        // DB가 저장할 때 주는 결제 기록 ID를 흉내 낸다.
        fun assignBuyInIds() = entries.flatMap { it.buyIns }.filter { it.id == 0L }
            .forEach { it.withId(++lastBuyInId) }
        every { entryRepository.save(any()) } answers {
            firstArg<GameEntry>().withId(++lastEntryId).also(entries::add).also { assignBuyInIds() }
        }
        every { entryRepository.flush() } answers { assignBuyInIds() }
        every { entryRepository.delete(any()) } answers { entries.remove(firstArg<GameEntry>()); Unit }
        every { buyInRepository.findGameSessionId(any()) } answers {
            session.id.takeIf { entries.any { e -> e.buyIns.any { it.id == firstArg<Long>() } } }
        }
        every { buyInRepository.findEntryId(any()) } answers {
            entries.find { e -> e.buyIns.any { it.id == firstArg<Long>() } }?.id
        }
        every { buyInRepository.findById(any()) } answers {
            Optional.ofNullable(entries.flatMap { it.buyIns }.find { it.id == firstArg<Long>() })
        }
        every { entryRepository.findGameSessionId(any()) } returns session.id
        every { entryRepository.findById(any()) } answers {
            Optional.ofNullable(entries.find { it.id == firstArg<Long>() })
        }
    }
}
