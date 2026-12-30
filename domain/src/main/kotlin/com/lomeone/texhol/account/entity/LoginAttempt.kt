package com.lomeone.texhol.account.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Index
import jakarta.persistence.Table
import java.time.Duration
import java.time.LocalDateTime

/**
 * 아이디별 연속 실패 횟수. 없는 아이디도 똑같이 센다.
 * 계정에만 세면 잠금 응답으로 아이디가 있는지 알 수 있다.
 */
@Entity
@Table(
    name = "login_attempts",
    indexes = [Index(name = "idx_login_attempts_last_attempted_at", columnList = "last_attempted_at")]
)
class LoginAttempt(
    @Id
    @Column(name = "login_id")
    val loginId: String
) {
    var failedCount: Int = 0
        protected set

    var lockedUntil: LocalDateTime? = null
        protected set

    /** [ensureExists][com.lomeone.texhol.account.repository.LoginAttemptRepository.ensureExists]가 갱신한다. */
    var lastAttemptedAt: LocalDateTime = LocalDateTime.now()
        protected set

    fun isLocked(now: LocalDateTime): Boolean = lockedUntil?.let { now.isBefore(it) } ?: false

    fun fail(now: LocalDateTime) {
        failedCount += 1
        if (failedCount >= MAX_FAILURES) {
            lockedUntil = now.plus(LOCK_DURATION)
            failedCount = 0
        }
    }

    fun succeed() {
        failedCount = 0
        lockedUntil = null
    }

    companion object {
        const val MAX_FAILURES = 5
        val LOCK_DURATION: Duration = Duration.ofMinutes(15)

        /** 이 시간 동안 시도가 없으면 기록을 지운다. [LOCK_DURATION]보다 길어야 한다. */
        val RETENTION: Duration = Duration.ofHours(24)
    }
}
