package com.lomeone.texhol.account.service

import com.lomeone.texhol.account.entity.LoginAttempt
import com.lomeone.texhol.account.repository.AccountSessionRepository
import com.lomeone.texhol.account.repository.LoginAttemptRepository
import com.lomeone.texhol.common.TexholTransactional
import org.springframework.stereotype.Service
import java.time.Clock
import java.time.LocalDateTime

/** 만료된 세션과 오래된 로그인 실패 기록을 지운다. 없는 아이디의 시도도 행이 남기 때문이다. */
@Service
class PurgeLoginData(
    private val accountSessionRepository: AccountSessionRepository,
    private val loginAttemptRepository: LoginAttemptRepository,
    private val clock: Clock
) {
    @TexholTransactional
    operator fun invoke() {
        val now = LocalDateTime.now(clock)
        accountSessionRepository.deleteExpired(now)
        loginAttemptRepository.deleteLastAttemptedBefore(now.minus(LoginAttempt.RETENTION))
    }
}
