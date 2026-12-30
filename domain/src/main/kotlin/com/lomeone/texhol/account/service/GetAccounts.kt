package com.lomeone.texhol.account.service

import com.lomeone.texhol.account.entity.Account
import com.lomeone.texhol.account.repository.AccountRepository
import com.lomeone.texhol.common.TexholErrorCode
import com.lomeone.texhol.common.TexholException
import com.lomeone.texhol.common.TexholTransactional
import com.lomeone.texhol.store.repository.StoreRepository
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service

@Service
class GetAccounts(
    private val accountRepository: AccountRepository,
    private val storeRepository: StoreRepository
) {
    @TexholTransactional(readOnly = true)
    fun byStore(storeId: Long): List<Account> {
        val store = storeRepository.findByIdOrNull(storeId)
            ?: throw TexholException(TexholErrorCode.NOT_FOUND)
        return accountRepository.findByStoreOrderById(store).onEach { it.store.name }
    }

    @TexholTransactional(readOnly = true)
    fun byId(accountId: Long): Account {
        val account = accountRepository.findByIdOrNull(accountId)
            ?: throw TexholException(TexholErrorCode.NOT_FOUND)
        // 트랜잭션 밖(GraphQL 변환)에서 매장을 읽을 수 있게 초기화한다.
        account.store.name
        return account
    }
}
