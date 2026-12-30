package com.lomeone.texhol.payment

import com.lomeone.texhol.account.service.Principal
import com.lomeone.texhol.common.TexholErrorCode
import com.lomeone.texhol.common.TexholException
import com.lomeone.texhol.common.TexholTransactional
import com.lomeone.texhol.game.repository.BuyInRepository
import com.lomeone.texhol.game.repository.GameSessionRepository
import com.lomeone.texhol.game.service.SessionAccess
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import java.time.LocalDate

/** 게임·영업일의 결제 합계. 볼 수 없는 영업일(스태프의 지난 날짜)은 모두 0이다. */
@Service
class PaymentReports(
    private val buyInRepository: BuyInRepository,
    private val gameSessionRepository: GameSessionRepository,
    private val sessionAccess: SessionAccess
) {
    @TexholTransactional(readOnly = true)
    fun ofGameSession(principal: Principal, gameSessionId: Long): PaymentSummary {
        val session = gameSessionRepository.findByIdOrNull(gameSessionId)
            ?.takeIf { it.store.id == principal.storeId }
            ?: throw TexholException(TexholErrorCode.NOT_FOUND)
        if (!sessionAccess.canRead(principal, session.businessDate)) return PaymentSummary()

        return PaymentSummary.of(buyInRepository.sumByGameSession(gameSessionId))
    }

    @TexholTransactional(readOnly = true)
    fun ofBusinessDate(principal: Principal, date: LocalDate): PaymentSummary {
        if (!sessionAccess.canRead(principal, date)) return PaymentSummary()

        return PaymentSummary.of(buyInRepository.sumByBusinessDate(principal.storeId, date))
    }
}
