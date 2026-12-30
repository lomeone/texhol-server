package com.lomeone.texhol.idempotency

import com.lomeone.texhol.common.TexholErrorCode
import com.lomeone.texhol.common.TexholException
import com.lomeone.texhol.common.TexholTransactional
import com.lomeone.texhol.common.invalidInput
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.stereotype.Component
import java.security.MessageDigest
import java.time.Clock
import java.time.Duration
import java.time.LocalDateTime

/**
 * 중복 요청 방지. 호출하는 서비스의 트랜잭션 안에서 쓴다.
 * 호출하는 쪽이 먼저 관련 행을 잠가, 같은 요청이 동시에 와도 하나씩 처리되게 한다.
 */
@Component
class Idempotency(
    private val repository: IdempotencyKeyRepository,
    private val clock: Clock
) {
    /**
     * 처음 보는 [request]면 [execute]를 실행해 결과를 남기고, 다시 온 요청이면 남긴 결과를 돌려준다.
     * [payload]가 앞 요청과 다르면 `REQUEST_ID_CONFLICT`.
     */
    fun once(request: IdempotentRequest, payload: List<Any?>, execute: () -> String): String {
        if (request.key.isBlank() || request.key.length > MAX_KEY_LENGTH) throw invalidInput("clientRequestId")
        val hash = hash(payload)

        repository.findByStoreIdAndRequestKey(request.storeId, request.key)?.let {
            if (it.operation != request.operation || it.requestHash != hash) {
                throw TexholException(TexholErrorCode.REQUEST_ID_CONFLICT)
            }
            return it.result
        }

        val result = execute()
        try {
            repository.save(
                IdempotencyKey(request.storeId, request.key, request.operation, hash, result, LocalDateTime.now(clock))
            )
        } catch (e: DataIntegrityViolationException) {
            // 서로 다른 대상을 잠근 두 요청이 같은 키를 썼다. 트랜잭션은 통째로 취소된다.
            throw TexholException(TexholErrorCode.REQUEST_ID_CONFLICT)
        }
        return result
    }

    @TexholTransactional
    fun purge() {
        repository.deleteCreatedBefore(LocalDateTime.now(clock).minus(RETENTION))
    }

    private fun hash(payload: List<Any?>): String =
        MessageDigest.getInstance("SHA-256")
            .digest(payload.joinToString("\u0000") { it.toString() }.toByteArray())
            .joinToString("") { "%02x".format(it) }

    companion object {
        const val MAX_KEY_LENGTH = 64
        val RETENTION: Duration = Duration.ofDays(7)
    }
}

data class IdempotentRequest(
    val storeId: Long,
    val key: String,
    val operation: String
)
