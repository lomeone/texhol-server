package com.lomeone.texhol.account.repository

import com.lomeone.texhol.account.entity.Account
import com.lomeone.texhol.account.entity.AccountRole
import com.lomeone.texhol.store.entity.Store
import org.springframework.data.jpa.repository.JpaRepository

interface AccountRepository : JpaRepository<Account, Long> {
    fun findByLoginId(loginId: String): Account?
    fun findByStoreOrderById(store: Store): List<Account>
    fun existsByLoginId(loginId: String): Boolean
    fun existsByStoreAndRole(store: Store, role: AccountRole): Boolean
}
