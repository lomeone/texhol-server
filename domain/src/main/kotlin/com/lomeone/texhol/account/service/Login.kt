package com.lomeone.texhol.account.service

import com.lomeone.texhol.account.entity.Account
import org.springframework.stereotype.Service
import java.time.LocalDateTime

/**
 * 비밀번호 해시 비교는 느리므로 트랜잭션 밖에서 한다. DB 커넥션과 행 잠금을 쥔 채 계산하면
 * 로그인 요청만으로 다른 API가 느려진다. 잠금 여부는 [LoginRecorder.record]가 잠금을 잡고 다시 본다.
 */
@Service
class Login(
    private val loginRecorder: LoginRecorder,
    private val passwordHasher: PasswordHasher
) {
    /** 없는 아이디도 같은 시간이 걸리게 비교하는 해시. */
    private val unknownAccountHash by lazy { passwordHasher.hash(SessionToken.generate()) }

    operator fun invoke(command: LoginCommand): LoginResult {
        val loginId = Credentials.normalizeLoginId(command.loginId)
        if (!Credentials.isLoginIdFormat(loginId)) return LoginResult.Failed

        val candidate = loginRecorder.find(loginId)
        if (candidate.locked) return LoginResult.Locked

        val matches = !Credentials.isTooLong(command.password) &&
            passwordHasher.matches(command.password, candidate.passwordHash ?: unknownAccountHash)

        return loginRecorder.record(loginId, matches && candidate.passwordHash != null)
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
