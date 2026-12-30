package com.lomeone.texhol.reservation.service

import com.lomeone.texhol.account.service.Principal
import com.lomeone.texhol.common.BatchOutcome
import com.lomeone.texhol.common.Nickname
import com.lomeone.texhol.common.NicknameRejection
import com.lomeone.texhol.common.RejectedNickname
import com.lomeone.texhol.common.TexholErrorCode
import com.lomeone.texhol.common.TexholException
import com.lomeone.texhol.common.TexholTransactional
import com.lomeone.texhol.correction.CorrectionAction
import com.lomeone.texhol.correction.CorrectionRecorder
import com.lomeone.texhol.game.entity.GameSession
import com.lomeone.texhol.game.repository.GameEntryRepository
import com.lomeone.texhol.game.repository.GameSessionRepository
import com.lomeone.texhol.game.service.GameSessionView
import com.lomeone.texhol.game.service.GameViews
import com.lomeone.texhol.game.service.SessionAccess
import com.lomeone.texhol.idempotency.Idempotency
import com.lomeone.texhol.idempotency.IdempotentRequest
import com.lomeone.texhol.player.service.PlayerDirectory
import com.lomeone.texhol.reservation.entity.Reservation
import com.lomeone.texhol.reservation.entity.ReservationStatus
import com.lomeone.texhol.reservation.repository.ReservationRepository
import io.github.oshai.kotlinlogging.KotlinLogging
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/**
 * 예약 추가·수정·취소·조회.
 * 변경은 게임 행을 잠근 뒤 처리한다. 잠근 뒤의 조회가 최신 값을 보도록 READ_COMMITTED를 쓴다.
 */
@Service
class ReservationOperations(
    private val reservationRepository: ReservationRepository,
    private val gameEntryRepository: GameEntryRepository,
    private val gameSessionRepository: GameSessionRepository,
    private val playerDirectory: PlayerDirectory,
    private val idempotency: Idempotency,
    private val sessionAccess: SessionAccess,
    private val gameViews: GameViews,
    private val recorder: CorrectionRecorder
) {
    private val logger = KotlinLogging.logger {}

    /** 되는 닉네임은 추가하고 안 되는 닉네임은 이유를 돌려준다(AC-124~126). */
    @TexholTransactional(isolation = Isolation.READ_COMMITTED)
    fun add(
        principal: Principal,
        clientRequestId: String,
        gameSessionId: Long,
        nicknames: List<String>,
        arrivalTime: LocalTime?
    ): AddReservationsResult {
        val session = lock(principal, gameSessionId)
        Nickname.checkBatch(nicknames)
        val time = arrivalTime?.format(TIME)
        val request = IdempotentRequest(principal.storeId, clientRequestId, "addReservations")

        val outcome = BatchOutcome.decode(
            idempotency.once(request, listOf(gameSessionId, time) + nicknames) {
                session.ensureRecruiting()
                addAll(session, nicknames, time).encode()
            }
        )

        val byId = reservationRepository.findAllById(outcome.addedIds).associateBy { it.id }
        return AddReservationsResult(
            gameSession = gameViews.of(session),
            added = outcome.addedIds.mapNotNull { byId[it]?.toView() },
            rejected = outcome.rejected
        )
    }

    @TexholTransactional(isolation = Isolation.READ_COMMITTED)
    fun update(principal: Principal, reservationId: Long, nickname: String, arrivalTime: LocalTime?): GameSessionView {
        val (session, reservation) = lockByReservation(principal, reservationId)
        // 참가했거나 취소한 예약은 중복 검사 전에 거른다. 자기 참가 기록에 걸려 다른 오류가 나지 않게 한다.
        reservation.ensureWaiting()
        val typed = Nickname.require(nickname)
        val player = playerDirectory.findOrCreate(principal.storeId, typed)

        val takenByReservation = reservationRepository.findByGameSession(session)
            .any { it.id != reservation.id && it.status == ReservationStatus.WAITING && it.player.id == player.id }
        if (takenByReservation || gameEntryRepository.existsByGameSessionAndPlayer_Id(session, player.id)) {
            throw TexholException(TexholErrorCode.DUPLICATE_NICKNAME)
        }

        val before = reservation.describe()
        player.respell(typed)
        reservation.update(player, arrivalTime?.format(TIME))
        val after = reservation.describe()
        if (before != after) {
            recorder.record(principal, session.id, CorrectionAction.UPDATE_RESERVATION, reservationId, before, after)
        }
        return gameViews.of(session)
    }

    @TexholTransactional(isolation = Isolation.READ_COMMITTED)
    fun cancel(principal: Principal, reservationId: Long): GameSessionView {
        val (session, reservation) = lockByReservation(principal, reservationId)
        val waiting = reservation.status == ReservationStatus.WAITING
        reservation.cancel()
        if (waiting) {
            recorder.record(
                principal, session.id, CorrectionAction.CANCEL_RESERVATION, reservationId, reservation.describe(), null
            )
        }
        return gameViews.of(session)
    }

    /** 대기 중인 예약, 접수 번호순. 볼 수 없는 영업일이면 비어 있다. */
    @TexholTransactional(readOnly = true)
    fun waiting(principal: Principal, gameSessionId: Long): List<ReservationView> {
        val session = gameSessionRepository.findByIdOrNull(gameSessionId)
            ?.takeIf { it.store.id == principal.storeId }
            ?: throw TexholException(TexholErrorCode.NOT_FOUND)
        if (!sessionAccess.canRead(principal, session.businessDate)) return emptyList()

        return reservationRepository.findByGameSession(session)
            .filter { it.status == ReservationStatus.WAITING }
            .map { it.toView() }
    }

    private fun addAll(session: GameSession, raws: List<String>, time: String?): BatchOutcome {
        val nicknames = raws.map(Nickname::normalize)
        val players = playerDirectory.findOrCreate(session.store.id, nicknames.filter { Nickname.rejectionOf(it) == null })
        val waiting = reservationRepository.findByGameSession(session)
            .filter { it.status == ReservationStatus.WAITING }
            .mapTo(mutableSetOf()) { it.player.id }
        val entered = gameEntryRepository.findByGameSession(session).map { it.player.id }.toSet()

        var number = reservationRepository.lastNumber(session)
        val added = mutableListOf<Long>()
        val rejected = mutableListOf<RejectedNickname>()
        for (nickname in nicknames) {
            val reason = Nickname.rejectionOf(nickname) ?: players.getValue(nickname).id.let {
                when {
                    it in entered -> NicknameRejection.ALREADY_ENTERED
                    !waiting.add(it) -> NicknameRejection.ALREADY_WAITING
                    else -> null
                }
            }
            if (reason != null) {
                rejected += RejectedNickname(nickname, reason)
                continue
            }
            val player = players.getValue(nickname).apply { respell(nickname) }
            val reservation = Reservation(session, player, ++number, time)
            added += reservationRepository.save(reservation).id
        }
        logger.info { "Reservations added: gameSessionId=${session.id}, added=${added.size}, rejected=${rejected.size}" }
        return BatchOutcome(added, rejected)
    }

    private fun lock(principal: Principal, gameSessionId: Long): GameSession =
        sessionAccess.check(principal, gameSessionRepository.findForUpdate(gameSessionId))

    /** 게임을 먼저 잠그고 나서 예약을 읽는다. */
    private fun lockByReservation(principal: Principal, reservationId: Long): Pair<GameSession, Reservation> {
        val gameSessionId = reservationRepository.findGameSessionId(reservationId)
            ?: throw TexholException(TexholErrorCode.NOT_FOUND)
        val session = lock(principal, gameSessionId)
        val reservation = reservationRepository.findByIdOrNull(reservationId)
            ?: throw TexholException(TexholErrorCode.NOT_FOUND)
        return session to reservation
    }

    private fun Reservation.describe() = "nickname=${player.nickname}, arrivalTime=$arrivalTime, number=$number"

    private fun Reservation.toView() = ReservationView(id, number, player.nickname, arrivalTime)

    companion object {
        private val TIME = DateTimeFormatter.ofPattern("HH:mm")
    }
}

data class ReservationView(
    val id: Long,
    val number: Int,
    val nickname: String,
    val arrivalTime: String?
)

data class AddReservationsResult(
    val gameSession: GameSessionView,
    val added: List<ReservationView>,
    val rejected: List<RejectedNickname>
)
