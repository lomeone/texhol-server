package com.lomeone.texhol.account.service

import com.lomeone.texhol.account.entity.AccountRole
import com.lomeone.texhol.account.repository.AccountSessionRepository
import com.lomeone.texhol.common.TexholTransactional
import org.springframework.stereotype.Service
import java.time.Clock
import java.time.LocalDateTime

@Service
class Authenticate(
    private val accountSessionRepository: AccountSessionRepository,
    private val clock: Clock
) {
    @TexholTransactional
    operator fun invoke(token: String): Principal? {
        val session = accountSessionRepository.findByTokenHash(SessionToken.hash(token)) ?: return null
        val now = LocalDateTime.now(clock)
        if (session.isExpired(now) || !session.account.active) return null

        session.touch(now)
        val account = session.account
        return Principal(accountId = account.id, storeId = account.store.id, role = account.role)
    }
}

/** 요청을 보낸 계정. 매장 범위는 항상 [storeId]로 정한다. */
data class Principal(
    val accountId: Long,
    val storeId: Long,
    val role: AccountRole
)
