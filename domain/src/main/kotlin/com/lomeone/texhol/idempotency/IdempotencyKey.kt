package com.lomeone.texhol.idempotency

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Index
import jakarta.persistence.Table
import java.time.LocalDateTime

/** 처리한 요청 한 건. 같은 `clientRequestId`가 다시 오면 실행하지 않고 [result]를 쓴다. */
@Entity
@Table(
    name = "idempotency_keys",
    indexes = [
        Index(name = "idx_idempotency_keys_store_id_request_key_u1", columnList = "store_id, request_key", unique = true),
        Index(name = "idx_idempotency_keys_created_at", columnList = "created_at")
    ]
)
class IdempotencyKey(
    val storeId: Long,
    val requestKey: String,
    val operation: String,
    val requestHash: String,
    val result: String,
    val createdAt: LocalDateTime
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "idempotency_key_id")
    val id: Long = 0L
}
