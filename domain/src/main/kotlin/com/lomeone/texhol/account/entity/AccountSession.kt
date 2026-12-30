package com.lomeone.texhol.account.entity

import com.lomeone.common.entity.AuditEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Index
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import java.time.Duration
import java.time.LocalDateTime

/** 로그인 한 건. 토큰 원문은 저장하지 않고 해시만 남긴다. */
@Entity
@Table(
    name = "account_sessions",
    indexes = [
        Index(name = "idx_account_sessions_token_hash_u1", columnList = "token_hash", unique = true),
        Index(name = "idx_account_sessions_account_id", columnList = "account_id")
    ]
)
class AccountSession(
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "account_id", nullable = false)
    val account: Account,

    val tokenHash: String,

    now: LocalDateTime
) : AuditEntity() {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "account_session_id")
    val id: Long = 0L

    var expiresAt: LocalDateTime = now.plus(IDLE_TIMEOUT)
        protected set

    fun isExpired(now: LocalDateTime): Boolean = !now.isBefore(expiresAt)

    /** 마지막 사용 시점부터 [IDLE_TIMEOUT] 동안 유지한다. 쓰기를 줄이려고 [REFRESH_AFTER]가 지났을 때만 늘린다. */
    fun touch(now: LocalDateTime) {
        val extended = now.plus(IDLE_TIMEOUT)
        if (Duration.between(expiresAt, extended) >= REFRESH_AFTER) {
            this.expiresAt = extended
        }
    }

    companion object {
        val IDLE_TIMEOUT: Duration = Duration.ofHours(12)
        val REFRESH_AFTER: Duration = Duration.ofMinutes(5)
    }
}
