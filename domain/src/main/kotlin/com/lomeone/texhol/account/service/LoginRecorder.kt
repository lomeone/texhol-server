package com.lomeone.texhol.account.service

import com.lomeone.texhol.account.entity.AccountSession
import com.lomeone.texhol.account.repository.AccountRepository
import com.lomeone.texhol.account.repository.AccountSessionRepository
import com.lomeone.texhol.account.repository.LoginAttemptRepository
import com.lomeone.texhol.common.TexholTransactional
import io.github.oshai.kotlinlogging.KotlinLogging
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import java.time.Clock
import java.time.LocalDateTime

/** [Login]의 DB 작업. 해시 비교를 사이에 두려고 트랜잭션을 둘로 나눈다. */
@Service
class LoginRecorder(
    private val accountRepository: AccountRepository,
    private val accountSessionRepository: AccountSessionRepository,
    private val loginAttemptRepository: LoginAttemptRepository,
    private val clock: Clock
) {
    private val logger = KotlinLogging.logger {}

    @TexholTransactional
    fun find(loginId: String): LoginCandidate {
        val now = LocalDateTime.now(clock)
        val locked = loginAttemptRepository.findByIdOrNull(loginId)?.isLocked(now) ?: false
        return LoginCandidate(locked, accountRepository.findByLoginId(loginId)?.passwordHash)
    }

    /** 실패도 횟수를 남겨야 하므로 예외를 던지지 않고 결과로 돌려준다. */
    @TexholTransactional
    fun record(loginId: String, passwordMatches: Boolean): LoginResult {
        val now = LocalDateTime.now(clock)
        loginAttemptRepository.ensureExists(loginId, now)
        val attempt = checkNotNull(loginAttemptRepository.findByLoginId(loginId))
        // 비교하는 사이에 다른 요청이 잠갔으면 맞는 비밀번호도 거부한다.
        if (attempt.isLocked(now)) return LoginResult.Locked

        val account = accountRepository.findByLoginId(loginId)
        if (account == null || !passwordMatches || !account.active) {
            attempt.fail(now)
            logger.info { "Login failed: loginId=$loginId" }
            return if (attempt.isLocked(now)) LoginResult.Locked else LoginResult.Failed
        }

        attempt.succeed()
        val token = SessionToken.generate()
        val session = accountSessionRepository.save(AccountSession(account, SessionToken.hash(token), now))
        logger.info { "Logged in: accountId=${account.id}" }
        return LoginResult.Success(token = token, expiresAt = session.expiresAt, account = account)
    }
}

class LoginCandidate(
    val locked: Boolean,
    /** 계정이 없으면 null. */
    val passwordHash: String?
)
