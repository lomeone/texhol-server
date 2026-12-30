package com.lomeone.texhol.account.service

import com.lomeone.texhol.account.entity.Account
import com.lomeone.texhol.account.entity.AccountRole
import com.lomeone.texhol.account.repository.AccountRepository
import com.lomeone.texhol.common.TexholErrorCode
import com.lomeone.texhol.common.TexholException
import com.lomeone.texhol.common.TexholTransactional
import com.lomeone.texhol.store.repository.StoreRepository
import io.github.oshai.kotlinlogging.KotlinLogging
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service

@Service
class CreateAccount(
    private val accountRepository: AccountRepository,
    private val storeRepository: StoreRepository,
    private val passwordHasher: PasswordHasher
) {
    private val logger = KotlinLogging.logger {}

    @TexholTransactional
    operator fun invoke(command: CreateAccountCommand): Long {
        val loginId = Credentials.normalizeLoginId(command.loginId)
        val name = command.name.trim()
        Credentials.requireValid(loginId, command.password)
        if (name.isEmpty() || name.length > MAX_NAME_LENGTH) {
            throw TexholException(TexholErrorCode.INVALID_INPUT, mapOf("field" to "name"))
        }
        val store = storeRepository.findByIdOrNull(command.storeId)
            ?: throw TexholException(TexholErrorCode.NOT_FOUND)
        if (accountRepository.existsByLoginId(loginId)) {
            throw TexholException(TexholErrorCode.DUPLICATE_LOGIN_ID)
        }
        val newAccount = Account(store, loginId, name, passwordHasher.hash(command.password), command.role)
        val account = try {
            accountRepository.save(newAccount)
        } catch (e: DataIntegrityViolationException) {
            // 위의 검사를 동시에 통과한 요청. 남은 유니크 키는 login_id뿐이다.
            throw TexholException(TexholErrorCode.DUPLICATE_LOGIN_ID)
        }
        logger.info { "Account created: id=${account.id}, storeId=${store.id}, role=${account.role}" }
        return account.id
    }

    private companion object {
        const val MAX_NAME_LENGTH = 50
    }
}

class CreateAccountCommand(
    val storeId: Long,
    val loginId: String,
    val name: String,
    val password: String,
    val role: AccountRole
)
