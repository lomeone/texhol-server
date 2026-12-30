package com.lomeone.texhol.security

import com.lomeone.texhol.account.service.PasswordHasher
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import org.springframework.stereotype.Component
import java.util.concurrent.Semaphore

/**
 * BCrypt는 CPU를 오래 쓰고 가상 스레드는 그동안 캐리어를 놓지 않는다.
 * 동시 실행을 코어의 절반으로 묶어 로그인이 몰려도 다른 요청이 처리되게 한다.
 */
@Component
class BCryptPasswordHasher : PasswordHasher {
    private val encoder = BCryptPasswordEncoder()
    private val permits = Semaphore(maxOf(1, Runtime.getRuntime().availableProcessors() / 2), true)

    override fun hash(password: String): String = limited { checkNotNull(encoder.encode(password)) }

    override fun matches(password: String, hash: String): Boolean = limited { encoder.matches(password, hash) }

    private fun <T> limited(block: () -> T): T {
        permits.acquire()
        try {
            return block()
        } finally {
            permits.release()
        }
    }
}
