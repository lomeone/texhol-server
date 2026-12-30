package com.lomeone.texhol.idempotency

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.time.LocalDateTime

interface IdempotencyKeyRepository : JpaRepository<IdempotencyKey, Long> {
    fun findByStoreIdAndRequestKey(storeId: Long, requestKey: String): IdempotencyKey?

    @Modifying
    @Query("delete from IdempotencyKey k where k.createdAt < :cutoff")
    fun deleteCreatedBefore(@Param("cutoff") cutoff: LocalDateTime): Int
}
