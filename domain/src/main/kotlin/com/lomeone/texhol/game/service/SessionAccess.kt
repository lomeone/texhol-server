package com.lomeone.texhol.game.service

import com.lomeone.texhol.account.entity.AccountRole
import com.lomeone.texhol.account.service.Principal
import com.lomeone.texhol.common.BusinessDate
import com.lomeone.texhol.common.TexholErrorCode
import com.lomeone.texhol.common.TexholException
import com.lomeone.texhol.game.entity.GameSession
import org.springframework.stereotype.Component
import java.time.Clock
import java.time.LocalDate

/** 누가 어느 게임을 다룰 수 있는지. 게임을 조회·변경하는 서비스는 모두 여기를 거친다. */
@Component
class SessionAccess(
    private val clock: Clock
) {
    /** 다른 매장의 게임은 없는 것처럼 보인다. 스태프는 현재 영업일만 다룬다. */
    fun check(principal: Principal, session: GameSession?): GameSession {
        if (session == null || session.store.id != principal.storeId) {
            throw TexholException(TexholErrorCode.NOT_FOUND)
        }
        checkDate(principal, session.businessDate)
        return session
    }

    fun checkDate(principal: Principal, date: LocalDate) {
        if (!canRead(principal, date)) throw TexholException(TexholErrorCode.FORBIDDEN)
    }

    fun canRead(principal: Principal, date: LocalDate): Boolean =
        principal.role == AccountRole.OWNER || date == BusinessDate.today(clock)
}
