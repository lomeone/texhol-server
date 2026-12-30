package com.lomeone.texhol.account.repository

import com.lomeone.texhol.account.entity.LoginAttempt
import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface LoginAttemptRepository : JpaRepository<LoginAttempt, String> {
    /** 행이 없으면 만든다. 이미 있으면 배타 잠금을 잡는다(INSERT IGNORE는 공유 잠금이라 교착된다). */
    @Modifying
    @Query(
        value = "INSERT INTO login_attempts (login_id, failed_count) VALUES (:loginId, 0) " +
            "ON DUPLICATE KEY UPDATE login_id = login_id",
        nativeQuery = true
    )
    fun ensureExists(@Param("loginId") loginId: String)

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    fun findByLoginId(loginId: String): LoginAttempt?
}
