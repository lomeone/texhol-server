package com.lomeone.texhol.correction

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Index
import jakarta.persistence.Table
import java.time.LocalDateTime

/** 정정·삭제·취소의 이력(AC-143). 고치거나 지우지 않는다. */
@Entity
@Table(
    name = "correction_logs",
    indexes = [Index(name = "idx_correction_logs_store_id_created_at", columnList = "store_id, created_at")]
)
class CorrectionLog(
    val storeId: Long,
    val accountId: Long,
    val gameSessionId: Long,

    @Enumerated(EnumType.STRING)
    val action: CorrectionAction,

    /** [action]의 대상 ID(결제 기록, 참가, 예약). */
    val targetId: Long,

    val beforeValue: String,

    /** 삭제면 null. */
    val afterValue: String?,

    val createdAt: LocalDateTime
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "correction_log_id")
    val id: Long = 0L
}

enum class CorrectionAction {
    UPDATE_BUY_IN,
    DELETE_REBUY,
    CANCEL_ENTRY,
    RENAME_ENTRY,
    UPDATE_RESERVATION,
    CANCEL_RESERVATION
}
