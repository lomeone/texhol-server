package com.lomeone.texhol.game.repository

import com.lomeone.texhol.game.entity.BuyIn
import com.lomeone.texhol.payment.PaymentRow
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.time.LocalDate

interface BuyInRepository : JpaRepository<BuyIn, Long> {
    /** 엔티티를 읽지 않고 잠글 게임만 알아낸다. */
    @Query("select b.entry.gameSession.id from BuyIn b where b.id = :id")
    fun findGameSessionId(@Param("id") id: Long): Long?

    @Query("select b.entry.id from BuyIn b where b.id = :id")
    fun findEntryId(@Param("id") id: Long): Long?

    @Query(
        "select b.paymentMethod as method, b.type as type, count(b) as count, sum(b.amount) as amount " +
            "from BuyIn b where b.entry.gameSession.id = :gameSessionId group by b.paymentMethod, b.type"
    )
    fun sumByGameSession(@Param("gameSessionId") gameSessionId: Long): List<PaymentRow>

    @Query(
        "select b.paymentMethod as method, b.type as type, count(b) as count, sum(b.amount) as amount " +
            "from BuyIn b where b.entry.gameSession.store.id = :storeId " +
            "and b.entry.gameSession.businessDate = :date group by b.paymentMethod, b.type"
    )
    fun sumByBusinessDate(@Param("storeId") storeId: Long, @Param("date") date: LocalDate): List<PaymentRow>
}
