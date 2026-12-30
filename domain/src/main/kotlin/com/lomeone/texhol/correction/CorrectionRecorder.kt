package com.lomeone.texhol.correction

import com.lomeone.texhol.account.service.Principal
import org.springframework.stereotype.Component
import java.time.Clock
import java.time.LocalDateTime

/** 호출하는 서비스의 트랜잭션 안에서 쓴다. 변경이 취소되면 이력도 남지 않는다. */
@Component
class CorrectionRecorder(
    private val repository: CorrectionLogRepository,
    private val clock: Clock
) {
    fun record(
        principal: Principal,
        gameSessionId: Long,
        action: CorrectionAction,
        targetId: Long,
        before: String,
        after: String?
    ) {
        repository.save(
            CorrectionLog(
                storeId = principal.storeId,
                accountId = principal.accountId,
                gameSessionId = gameSessionId,
                action = action,
                targetId = targetId,
                beforeValue = before,
                afterValue = after,
                createdAt = LocalDateTime.now(clock)
            )
        )
    }
}
