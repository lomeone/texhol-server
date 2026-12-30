package com.lomeone.texhol.account.service

import com.lomeone.texhol.account.entity.Account
import com.lomeone.texhol.account.entity.AccountSession
import com.lomeone.texhol.account.repository.AccountRepository
import com.lomeone.texhol.account.repository.AccountSessionRepository
import com.lomeone.texhol.account.repository.LoginAttemptRepository
import com.lomeone.texhol.common.TexholTransactional
import io.github.oshai.kotlinlogging.KotlinLogging
import org.springframework.stereotype.Service
import java.time.Clock
import java.time.LocalDateTime

@Service
class Login(
    private val accountRepository: AccountRepository,
    private val accountSessionRepository: AccountSessionRepository,
    private val loginAttemptRepository: LoginAttemptRepository,
    private val passwordHasher: PasswordHasher,
    private val clock: Clock
) {
    private val logger = KotlinLogging.logger {}

    /** 없는 아이디도 같은 시간이 걸리게 비교하는 해시. */
    private val unknownAccountHash by lazy { passwordHasher.hash(SessionToken.generate()) }

    /** 실패도 횟수를 남겨야 하므로 예외를 던지지 않고 결과로 돌려준다. */
    @TexholTransactional
    operator fun invoke(command: LoginCommand): LoginResult {
        val loginId = Credentials.normalizeLoginId(command.loginId)
        if (!Credentials.isLoginIdFormat(loginId)) return LoginResult.Failed

        val now = LocalDateTime.now(clock)
        loginAttemptRepository.ensureExists(loginId)
        val attempt = checkNotNull(loginAttemptRepository.findByLoginId(loginId))
        if (attempt.isLocked(now)) return LoginResult.Locked

        val account = accountRepository.findByLoginId(loginId)
        val matches = !Credentials.isTooLong(command.password) &&
            passwordHasher.matches(command.password, account?.passwordHash ?: unknownAccountHash)

        if (account == null || !matches || !account.active) {
            attempt.fail(now)
            logger.info { "Login failed: loginId=$loginId" }
            return if (attempt.isLocked(now)) LoginResult.Locked else LoginResult.Failed
        }

        attempt.succeed()
        accountSessionRepository.deleteByAccountAndExpiresAtBefore(account, now)
        val token = SessionToken.generate()
        val session = accountSessionRepository.save(AccountSession(account, SessionToken.hash(token), now))
        logger.info { "Logged in: accountId=${account.id}" }
        return LoginResult.Success(token = token, expiresAt = session.expiresAt, account = account)
    }
}

class LoginCommand(
    val loginId: String,
    val password: String
)

sealed interface LoginResult {
    class Success(val token: String, val expiresAt: LocalDateTime, val account: Account) : LoginResult
    data object Failed : LoginResult
    data object Locked : LoginResult
}
