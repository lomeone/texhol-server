package com.lomeone.texhol.game.service

import com.lomeone.texhol.account.entity.AccountRole
import com.lomeone.texhol.account.service.Principal
import com.lomeone.texhol.common.BusinessDate
import com.lomeone.texhol.common.TexholErrorCode
import com.lomeone.texhol.common.TexholException
import com.lomeone.texhol.common.TexholTransactional
import com.lomeone.texhol.common.invalidInput
import com.lomeone.texhol.game.entity.GameSession
import com.lomeone.texhol.game.entity.GameSessionStatus
import com.lomeone.texhol.game.repository.GameRepository
import com.lomeone.texhol.game.repository.GameSessionRepository
import com.lomeone.texhol.idempotency.Idempotency
import com.lomeone.texhol.idempotency.IdempotentRequest
import com.lomeone.texhol.reservation.entity.ReservationStatus
import com.lomeone.texhol.reservation.repository.ReservationRepository
import com.lomeone.texhol.store.repository.StoreRepository
import io.github.oshai.kotlinlogging.KotlinLogging
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime

/**
 * 게임 열기, 상태 변경, 영업 마감, 영업일·게임 조회.
 * 변경하는 트랜잭션은 잠금 조회(`findForUpdate…`)를 가장 먼저 한다(MySQL REPEATABLE READ).
 */
@Service
class GameSessionOperations(
    private val gameRepository: GameRepository,
    private val gameSessionRepository: GameSessionRepository,
    private val reservationRepository: ReservationRepository,
    private val storeRepository: StoreRepository,
    private val idempotency: Idempotency,
    private val sessionAccess: SessionAccess,
    private val gameViews: GameViews,
    private val clock: Clock
) {
    private val logger = KotlinLogging.logger {}

    /** 부 번호는 서버가 정한다. 같은 영업일·같은 게임 종류의 마지막 부 + 1. */
    @TexholTransactional
    fun open(principal: Principal, clientRequestId: String, gameId: Long, startTime: LocalTime): GameSessionView {
        val game = gameRepository.findForUpdate(gameId)
            ?.takeIf { it.store.id == principal.storeId }
            ?: throw TexholException(TexholErrorCode.NOT_FOUND)
        val request = IdempotentRequest(principal.storeId, clientRequestId, "openGameSession")

        val sessionId = idempotency.once(request, listOf(gameId, startTime)) {
            if (!game.active) throw TexholException(TexholErrorCode.INACTIVE_GAME)
            val date = BusinessDate.today(clock)
            val round = gameSessionRepository.lastRound(game, date) + 1
            val session = gameSessionRepository.save(GameSession.create(game.store, game, round, date, startTime))
            logger.info { "Game opened: gameSessionId=${session.id}, date=$date, round=$round" }
            session.id.toString()
        }.toLong()

        val session = gameSessionRepository.findByIdOrNull(sessionId)
            ?: throw TexholException(TexholErrorCode.NOT_FOUND)
        return gameViews.of(session)
    }

    @TexholTransactional
    fun changeStatus(principal: Principal, gameSessionId: Long, status: GameSessionStatus): GameSessionView {
        val session = sessionAccess.check(principal, gameSessionRepository.findForUpdate(gameSessionId))
        session.changeStatus(status, byOwner = principal.role == AccountRole.OWNER)
        if (status == GameSessionStatus.CLOSED) cancelWaitingReservations(session)
        logger.info { "Game status changed: gameSessionId=$gameSessionId, status=$status, accountId=${principal.accountId}" }
        return gameViews.of(session)
    }

    /**
     * 그 영업일의 남은 게임을 모두 종료하고 대기 예약을 취소한다(AC-123).
     * 06:00 전에 띄운 화면에서 누를 수 있게 스태프도 직전 영업일까지 마감할 수 있다.
     */
    @TexholTransactional
    fun closeBusinessDay(principal: Principal, date: LocalDate): BusinessDayView {
        val today = BusinessDate.today(clock)
        if (date > today) throw invalidInput("date")
        if (principal.role != AccountRole.OWNER && date < today.minusDays(1)) {
            throw TexholException(TexholErrorCode.FORBIDDEN)
        }
        // 잠금 조회가 이 트랜잭션의 첫 조회여야 한다. 기다리는 동안 커밋된 게임과 예약까지 보고 마감한다.
        val sessions = gameSessionRepository.findForUpdateByDate(principal.storeId, date)
        sessions.filter { it.status != GameSessionStatus.CLOSED }.forEach {
            it.changeStatus(GameSessionStatus.CLOSED, byOwner = principal.role == AccountRole.OWNER)
            cancelWaitingReservations(it)
        }
        logger.info { "Business day closed: storeId=${principal.storeId}, date=$date, accountId=${principal.accountId}" }
        return BusinessDayView(date, gameViews.of(sessions))
    }

    @TexholTransactional(readOnly = true)
    fun currentBusinessDay(principal: Principal): BusinessDayView {
        val store = storeRepository.findByIdOrNull(principal.storeId)
            ?: throw TexholException(TexholErrorCode.NOT_FOUND)
        val today = BusinessDate.today(clock)
        return BusinessDayView(today, gameViews.of(gameSessionRepository.findByStoreAndBusinessDate(store, today)))
    }

    /** 영업일 현황(S-04). 지난 날짜는 점장만(AC-146). */
    @TexholTransactional(readOnly = true)
    fun businessDay(principal: Principal, date: LocalDate): BusinessDayView {
        sessionAccess.checkDate(principal, date)
        val store = storeRepository.findByIdOrNull(principal.storeId)
            ?: throw TexholException(TexholErrorCode.NOT_FOUND)
        return BusinessDayView(date, gameViews.of(gameSessionRepository.findByStoreAndBusinessDate(store, date)))
    }

    @TexholTransactional(readOnly = true)
    fun get(principal: Principal, gameSessionId: Long): GameSessionView =
        gameViews.of(sessionAccess.check(principal, gameSessionRepository.findByIdOrNull(gameSessionId)))

    private fun cancelWaitingReservations(session: GameSession) {
        reservationRepository.findByGameSession(session)
            .filter { it.status == ReservationStatus.WAITING }
            .forEach { it.cancel() }
    }
}

data class BusinessDayView(
    val date: LocalDate,
    val gameSessions: List<GameSessionView>
)
