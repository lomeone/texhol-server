package com.lomeone.texhol.account.repository

import com.lomeone.texhol.account.entity.Account
import com.lomeone.texhol.account.entity.AccountSession
import org.springframework.data.jpa.repository.JpaRepository
import java.time.LocalDateTime

interface AccountSessionRepository : JpaRepository<AccountSession, Long> {
    fun findByTokenHash(tokenHash: String): AccountSession?
    fun deleteByTokenHash(tokenHash: String)
    fun deleteByAccount(account: Account)
    fun deleteByAccountAndExpiresAtBefore(account: Account, now: LocalDateTime)
}
