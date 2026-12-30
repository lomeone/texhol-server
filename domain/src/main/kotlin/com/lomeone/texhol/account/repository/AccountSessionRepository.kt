package com.lomeone.texhol.account.repository

import com.lomeone.texhol.account.entity.Account
import com.lomeone.texhol.account.entity.AccountSession
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.time.LocalDateTime

/** 삭제는 벌크 쿼리로 한다. 조회한 뒤 한 건씩 지우면 동시에 지워진 행 때문에 트랜잭션이 실패한다. */
interface AccountSessionRepository : JpaRepository<AccountSession, Long> {
    fun findByTokenHash(tokenHash: String): AccountSession?

    @Modifying
    @Query("delete from AccountSession s where s.tokenHash = :tokenHash")
    fun deleteByTokenHash(@Param("tokenHash") tokenHash: String): Int

    @Modifying
    @Query("delete from AccountSession s where s.account = :account")
    fun deleteByAccount(@Param("account") account: Account): Int

    @Modifying
    @Query("delete from AccountSession s where s.expiresAt < :now")
    fun deleteExpired(@Param("now") now: LocalDateTime): Int
}
