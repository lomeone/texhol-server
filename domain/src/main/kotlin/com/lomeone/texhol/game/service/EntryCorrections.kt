package com.lomeone.texhol.game.service

import com.lomeone.texhol.account.service.Principal
import com.lomeone.texhol.common.Nickname
import com.lomeone.texhol.common.TexholErrorCode
import com.lomeone.texhol.common.TexholException
import com.lomeone.texhol.common.TexholTransactional
import com.lomeone.texhol.correction.CorrectionAction
import com.lomeone.texhol.correction.CorrectionRecorder
import com.lomeone.texhol.game.entity.BuyIn
import com.lomeone.texhol.game.entity.GameEntry
import com.lomeone.texhol.game.entity.GameSession
import com.lomeone.texhol.game.entity.PaymentMethod
import com.lomeone.texhol.game.repository.BuyInRepository
import com.lomeone.texhol.game.repository.GameEntryRepository
import com.lomeone.texhol.game.repository.GameSessionRepository
import com.lomeone.texhol.player.service.PlayerDirectory
import com.lomeone.texhol.reservation.entity.ReservationStatus
import com.lomeone.texhol.reservation.repository.ReservationRepository
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation

/**
 * 결제 수정, 리바이 삭제, 참가 취소, 닉네임 수정(AC-139~143).
 * 종료한 게임은 점장이 재개한 뒤에 고친다. 모든 변경은 이력을 남긴다.
 */
@Service
class EntryCorrections(
    private val buyInRepository: BuyInRepository,
    private val gameEntryRepository: GameEntryRepository,
    private val reservationRepository: ReservationRepository,
    private val gameSessionRepository: GameSessionRepository,
    private val playerDirectory: PlayerDirectory,
    private val sessionAccess: SessionAccess,
    private val entryViews: EntryViews,
    private val gameViews: GameViews,
    private val recorder: CorrectionRecorder
) {
    @TexholTransactional(isolation = Isolation.READ_COMMITTED)
    fun updateBuyIn(principal: Principal, buyInId: Long, paymentMethod: PaymentMethod, amount: Int): EntryResult {
        val session = lock(principal, buyInRepository.findGameSessionId(buyInId))
        val buyIn = buyInRepository.findByIdOrNull(buyInId) ?: notFound()
        val before = buyIn.describe()
        buyIn.correct(paymentMethod, amount)
        val after = buyIn.describe()
        // 같은 값을 다시 보낸 것은 정정이 아니다(재시도).
        if (before != after) {
            recorder.record(principal, session.id, CorrectionAction.UPDATE_BUY_IN, buyInId, before, after)
        }
        return result(session, buyIn.entry)
    }

    @TexholTransactional(isolation = Isolation.READ_COMMITTED)
    fun deleteRebuy(principal: Principal, buyInId: Long): EntryResult {
        val session = lock(principal, buyInRepository.findGameSessionId(buyInId))
        val entry = find(buyInRepository.findEntryId(buyInId) ?: notFound())
        val before = entry.buyIns.find { it.id == buyInId }?.describeRemoved() ?: notFound()
        entry.deleteRebuy(buyInId)
        gameEntryRepository.flush()
        recorder.record(principal, session.id, CorrectionAction.DELETE_REBUY, buyInId, before, null)
        return result(session, entry)
    }

    /** 참가와 결제 기록을 지운다. 예약에서 온 참가면 예약이 대기로 돌아온다. */
    @TexholTransactional(isolation = Isolation.READ_COMMITTED)
    fun cancelEntry(principal: Principal, entryId: Long): GameSessionView {
        val session = lock(principal, gameEntryRepository.findGameSessionId(entryId))
        val entry = find(entryId)
        val before = "nickname=${entry.player.nickname}, status=${entry.status}, createdAt=${entry.createdAt}, " +
            "reservationId=${entry.reservationId}, buyIns=[${entry.buyIns.joinToString("; ") { it.describeRemoved() }}]"
        entry.reservationId
            ?.let { reservationRepository.findByIdOrNull(it) }
            ?.takeIf { it.status == ReservationStatus.REGISTERED }
            ?.restore()
        gameEntryRepository.delete(entry)
        gameEntryRepository.flush()
        recorder.record(principal, session.id, CorrectionAction.CANCEL_ENTRY, entryId, before, null)
        return gameViews.of(session)
    }

    /** 그 게임의 다른 참가자·대기 예약과 겹치면 거부한다(AC-142). */
    @TexholTransactional(isolation = Isolation.READ_COMMITTED)
    fun renameEntry(principal: Principal, entryId: Long, nickname: String): EntryResult {
        val session = lock(principal, gameEntryRepository.findGameSessionId(entryId))
        val typed = Nickname.require(nickname)
        val entry = find(entryId)
        val before = entry.player.nickname
        val player = playerDirectory.findOrCreate(principal.storeId, typed)

        if (player.id != entry.player.id) {
            val waiting = reservationRepository.findByGameSession(session)
                .any { it.status == ReservationStatus.WAITING && it.player.id == player.id }
            if (waiting || gameEntryRepository.existsByGameSessionAndPlayer_Id(session, player.id)) {
                throw TexholException(TexholErrorCode.DUPLICATE_NICKNAME)
            }
        }

        player.respell(typed)
        entry.rename(player)
        entry.reservationId?.let { reservationRepository.findByIdOrNull(it) }?.rename(player)
        if (before != typed) {
            recorder.record(principal, session.id, CorrectionAction.RENAME_ENTRY, entryId, before, typed)
        }
        return result(session, entry)
    }

    private fun lock(principal: Principal, gameSessionId: Long?): GameSession {
        if (gameSessionId == null) notFound()
        return sessionAccess.check(principal, gameSessionRepository.findForUpdate(gameSessionId))
            .also { it.ensureNotClosed() }
    }

    private fun find(entryId: Long): GameEntry = gameEntryRepository.findByIdOrNull(entryId) ?: notFound()

    private fun result(session: GameSession, entry: GameEntry) =
        EntryResult(entryViews.of(entry), gameViews.of(session))

    private fun BuyIn.describe() = "type=$type, method=$paymentMethod, amount=$amount"

    private fun BuyIn.describeRemoved() = "${describe()}, createdAt=$createdAt"

    private fun notFound(): Nothing = throw TexholException(TexholErrorCode.NOT_FOUND)
}
