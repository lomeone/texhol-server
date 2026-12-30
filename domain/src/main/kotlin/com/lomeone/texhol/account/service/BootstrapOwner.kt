package com.lomeone.texhol.account.service

import com.lomeone.texhol.account.entity.AccountRole
import com.lomeone.texhol.account.repository.AccountRepository
import com.lomeone.texhol.common.TexholErrorCode
import com.lomeone.texhol.common.TexholException
import com.lomeone.texhol.common.TexholTransactional
import com.lomeone.texhol.store.repository.StoreRepository
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service

@Service
class BootstrapOwner(
    private val accountRepository: AccountRepository,
    private val storeRepository: StoreRepository,
    private val createAccount: CreateAccount
) {
    @TexholTransactional
    operator fun invoke(command: BootstrapOwnerCommand) {
        val store = storeRepository.findByIdOrNull(command.storeId)
            ?: throw TexholException(TexholErrorCode.NOT_FOUND, mapOf("storeId" to command.storeId))
        if (accountRepository.existsByStoreAndRole(store, AccountRole.OWNER)) return

        createAccount(
            CreateAccountCommand(command.storeId, command.loginId, command.name, command.password, AccountRole.OWNER)
        )
    }
}

class BootstrapOwnerCommand(
    val storeId: Long,
    val loginId: String,
    val name: String,
    val password: String
)
