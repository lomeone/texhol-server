package com.lomeone.texhol.game.service

import com.lomeone.texhol.account.service.Principal
import com.lomeone.texhol.common.BatchOutcome
import com.lomeone.texhol.common.Nickname
import com.lomeone.texhol.common.NicknameRejection
import com.lomeone.texhol.common.RejectedNickname
import com.lomeone.texhol.common.TexholErrorCode
import com.lomeone.texhol.common.TexholException
import com.lomeone.texhol.common.TexholTransactional
import com.lomeone.texhol.game.entity.BuyIn
import com.lomeone.texhol.game.entity.BuyInType
import com.lomeone.texhol.game.entity.GameEntry
import com.lomeone.texhol.game.entity.GameEntryStatus
import com.lomeone.texhol.game.entity.GameSession
import com.lomeone.texhol.game.entity.PaymentMethod
import com.lomeone.texhol.game.repository.GameEntryRepository
import com.lomeone.texhol.game.repository.GameSessionRepository
import com.lomeone.texhol.idempotency.Idempotency
import com.lomeone.texhol.idempotency.IdempotentRequest
import com.lomeone.texhol.player.service.PlayerDirectory
import com.lomeone.texhol.reservation.entity.ReservationStatus
import com.lomeone.texhol.reservation.repository.ReservationRepository
import io.github.oshai.kotlinlogging.KotlinLogging
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import java.time.Clock
import java.time.LocalDateTime

/**
 * 참가 등록, 리바이, 아웃, 참가자 조회.
 * 변경은 게임 행을 잠근 뒤 처리한다. 잠근 뒤의 조회가 최신 값을 보도록 READ_COMMITTED를 쓴다.
 */
@Service
class EntryOperations(
    private val gameEntryRepository: GameEntryRepository,
    private val reservationRepository: ReservationRepository,
    private val gameSessionRepository: GameSessionRepository,
    private val playerDirectory: PlayerDirectory,
    private val idempotency: Idempotency,
    private val sessionAccess: SessionAccess,
    private val gameViews: GameViews,
    private val clock: Clock
) {
    private val logger = KotlinLogging.logger {}

    /** 대기 예약을 참가 등록한다(AC-131). */
    @TexholTransactional(isolation = Isolation.READ_COMMITTED)
    fun checkIn(
        principal: Principal,
        clientRequestId: String,
        reservationId: Long,
        paymentMethod: PaymentMethod,
        amount: Int
    ): EntryResult {
        val session = lock(principal, reservationRepository.findGameSessionId(reservationId))
        BuyIn.checkAmount(amount)
        val request = IdempotentRequest(principal.storeId, clientRequestId, "checkInReservation")

        val entryId = idempotency.once(request, listOf(reservationId, paymentMethod, amount)) {
            session.ensureNotClosed()
            val reservation = reservationRepository.findByIdOrNull(reservationId)
                ?: throw TexholException(TexholErrorCode.NOT_FOUND)
            if (gameEntryRepository.existsByGameSessionAndPlayer_Id(session, reservation.player.id)) {
                throw TexholException(TexholErrorCode.ALREADY_JOINED)
            }
            reservation.register()
            val entry = gameEntryRepository.save(
                GameEntry.create(session, reservation.player, reservation.id, paymentMethod, amount, now())
            )
            logger.info { "Checked in: reservationId=$reservationId, entryId=${entry.id}" }
            entry.id.toString()
        }.toLong()

        return result(session, entryId)
    }

    /** 현장 참가. 대기 예약이 있는 닉네임은 그 예약이 참가 처리된다(AC-132, AC-133). */
    @TexholTransactional(isolation = Isolation.READ_COMMITTED)
    fun addWalkIns(
        principal: Principal,
        clientRequestId: String,
        gameSessionId: Long,
        nicknames: List<String>,
        paymentMethod: PaymentMethod,
        amount: Int
    ): AddWalkInsResult {
        val session = lock(principal, gameSessionId)
        Nickname.checkBatch(nicknames)
        BuyIn.checkAmount(amount)
        val request = IdempotentRequest(principal.storeId, clientRequestId, "addWalkInEntries")

        val outcome = BatchOutcome.decode(
            idempotency.once(request, listOf(gameSessionId, paymentMethod, amount) + nicknames) {
                session.ensureNotClosed()
                enterAll(session, nicknames, paymentMethod, amount).encode()
            }
        )

        val views = entriesOf(session).associateBy { it.id }
        return AddWalkInsResult(
            gameSession = gameViews.of(session),
            added = outcome.addedIds.mapNotNull { views[it] },
            rejected = outcome.rejected
        )
    }

    @TexholTransactional(isolation = Isolation.READ_COMMITTED)
    fun addRebuy(
        principal: Principal,
        clientRequestId: String,
        entryId: Long,
        paymentMethod: PaymentMethod,
        amount: Int,
        allowOverLimit: Boolean
    ): EntryResult {
        val session = lock(principal, gameEntryRepository.findGameSessionId(entryId))
        BuyIn.checkAmount(amount)
        val request = IdempotentRequest(principal.storeId, clientRequestId, "addRebuy")

        // allowOverLimit은 비교하지 않는다. 한도 오류는 저장 없이 끝나고, 확인한 뒤 같은 키로 다시 보낼 수 있다.
        idempotency.once(request, listOf(entryId, paymentMethod, amount)) {
            session.ensureNotClosed()
            find(entryId).addRebuy(paymentMethod, amount, session.game.rebuyLimit, allowOverLimit, now())
            gameEntryRepository.flush()
            logger.info { "Rebuy added: entryId=$entryId, accountId=${principal.accountId}" }
            entryId.toString()
        }

        return result(session, entryId)
    }

    /** 같은 상태를 다시 보내면 그대로 성공한다(AC-135). */
    @TexholTransactional(isolation = Isolation.READ_COMMITTED)
    fun setOut(principal: Principal, entryId: Long, out: Boolean): EntryResult {
        val session = lock(principal, gameEntryRepository.findGameSessionId(entryId))
        session.ensureNotClosed()
        find(entryId).changeOut(out)
        return result(session, entryId)
    }

    /** 참가자, 최신 등록이 앞. 볼 수 없는 영업일이면 비어 있다. */
    @TexholTransactional(readOnly = true)
    fun entries(principal: Principal, gameSessionId: Long): List<EntryView> {
        val session = gameSessionRepository.findByIdOrNull(gameSessionId)
            ?.takeIf { it.store.id == principal.storeId }
            ?: throw TexholException(TexholErrorCode.NOT_FOUND)
        return if (sessionAccess.canRead(principal, session.businessDate)) entriesOf(session) else emptyList()
    }

    private fun enterAll(session: GameSession, raws: List<String>, method: PaymentMethod, amount: Int): BatchOutcome {
        val nicknames = raws.map(Nickname::normalize)
        val players = playerDirectory.findOrCreate(session.store.id, nicknames.filter { Nickname.rejectionOf(it) == null })
        val waiting = reservationRepository.findByGameSession(session)
            .filter { it.status == ReservationStatus.WAITING }
            .associateBy { it.player.id }
        val entered = gameEntryRepository.findByGameSession(session).mapTo(mutableSetOf()) { it.player.id }

        val added = mutableListOf<Long>()
        val rejected = mutableListOf<RejectedNickname>()
        for (nickname in nicknames) {
            val invalid = Nickname.rejectionOf(nickname)
            if (invalid != null) {
                rejected += RejectedNickname(nickname, invalid)
                continue
            }
            val player = players.getValue(nickname)
            if (!entered.add(player.id)) {
                rejected += RejectedNickname(nickname, NicknameRejection.ALREADY_ENTERED)
                continue
            }
            player.respell(nickname)
            val reservation = waiting[player.id]?.apply { register() }
            val entry = GameEntry.create(session, player, reservation?.id, method, amount, now())
            added += gameEntryRepository.save(entry).id
        }
        logger.info { "Walk-ins added: gameSessionId=${session.id}, added=${added.size}, rejected=${rejected.size}" }
        return BatchOutcome(added, rejected)
    }

    private fun lock(principal: Principal, gameSessionId: Long?): GameSession {
        if (gameSessionId == null) throw TexholException(TexholErrorCode.NOT_FOUND)
        return sessionAccess.check(principal, gameSessionRepository.findForUpdate(gameSessionId))
    }

    private fun find(entryId: Long): GameEntry =
        gameEntryRepository.findByIdOrNull(entryId) ?: throw TexholException(TexholErrorCode.NOT_FOUND)

    private fun result(session: GameSession, entryId: Long) =
        EntryResult(find(entryId).toView(), gameViews.of(session))

    private fun entriesOf(session: GameSession): List<EntryView> =
        gameEntryRepository.findByGameSession(session).map { it.toView() }

    private fun now(): LocalDateTime = LocalDateTime.now(clock)

    private fun GameEntry.toView() = EntryView(
        id = id,
        nickname = player.nickname,
        status = status,
        fromReservation = reservationId != null,
        buyIns = buyIns.map { BuyInView(it.id, it.type, it.paymentMethod, it.amount, it.createdAt) },
        rebuyCount = rebuyCount,
        createdAt = createdAt
    )
}

data class EntryView(
    val id: Long,
    val nickname: String,
    val status: GameEntryStatus,
    val fromReservation: Boolean,
    val buyIns: List<BuyInView>,
    val rebuyCount: Int,
    val createdAt: LocalDateTime
)

data class BuyInView(
    val id: Long,
    val type: BuyInType,
    val paymentMethod: PaymentMethod,
    val amount: Int,
    val createdAt: LocalDateTime
)

data class EntryResult(
    val entry: EntryView,
    val gameSession: GameSessionView
)

data class AddWalkInsResult(
    val gameSession: GameSessionView,
    val added: List<EntryView>,
    val rejected: List<RejectedNickname>
)
