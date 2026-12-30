package com.lomeone.texhol.reservation.repository

import com.lomeone.texhol.game.entity.GameSession
import com.lomeone.texhol.reservation.entity.Reservation
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface ReservationRepository : JpaRepository<Reservation, Long> {
    @Query("select r from Reservation r join fetch r.player where r.gameSession = :session order by r.number")
    fun findByGameSession(@Param("session") session: GameSession): List<Reservation>

    /** 엔티티를 읽지 않고 잠글 게임만 알아낸다. 예약은 게임을 옮기지 않는다. */
    @Query("select r.gameSession.id from Reservation r where r.id = :id")
    fun findGameSessionId(@Param("id") id: Long): Long?

    @Query("select coalesce(max(r.number), 0) from Reservation r where r.gameSession = :session")
    fun lastNumber(@Param("session") session: GameSession): Int
}
