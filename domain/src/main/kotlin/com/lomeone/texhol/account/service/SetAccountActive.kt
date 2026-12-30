package com.lomeone.texhol.account.service

import com.lomeone.texhol.account.entity.AccountRole
import com.lomeone.texhol.account.repository.AccountRepository
import com.lomeone.texhol.account.repository.AccountSessionRepository
import com.lomeone.texhol.common.TexholErrorCode
import com.lomeone.texhol.common.TexholException
import com.lomeone.texhol.common.TexholTransactional
import io.github.oshai.kotlinlogging.KotlinLogging
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service

@Service
class SetAccountActive(
    private val accountRepository: AccountRepository,
    private val accountSessionRepository: AccountSessionRepository
) {
    private val logger = KotlinLogging.logger {}

    @TexholTransactional
    operator fun invoke(command: SetAccountActiveCommand) {
        val account = accountRepository.findByIdOrNull(command.accountId)
            ?.takeIf { it.store.id == command.storeId }
            ?: throw TexholException(TexholErrorCode.NOT_FOUND)
        // 점장 계정은 서비스 운영자만 바꾼다(1차는 화면 없음).
        if (account.role == AccountRole.OWNER) {
            throw TexholException(TexholErrorCode.FORBIDDEN)
        }
        if (command.active) {
            account.activate()
        } else {
            account.deactivate()
            accountSessionRepository.deleteByAccount(account)
        }
        logger.info { "Account active changed: id=${account.id}, active=${account.active}" }
    }
}

data class SetAccountActiveCommand(
    val storeId: Long,
    val accountId: Long,
    val active: Boolean
)
