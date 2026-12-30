package com.lomeone.texhol.game.repository

import com.lomeone.texhol.game.entity.Game
import com.lomeone.texhol.game.entity.GameSession
import com.lomeone.texhol.store.entity.Store
import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.time.LocalDate

interface GameSessionRepository : JpaRepository<GameSession, Long> {
    fun findByStoreAndBusinessDate(store: Store, businessDate: LocalDate): List<GameSession>

    /** 게임 안의 변경은 먼저 이 행을 잠근다. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from GameSession s where s.id = :id")
    fun findForUpdate(@Param("id") id: Long): GameSession?

    /** 매장을 먼저 읽지 않도록 ID로 받는다. 잠금 전에 읽으면 그 시점의 스냅샷만 보인다. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from GameSession s where s.store.id = :storeId and s.businessDate = :date order by s.id")
    fun findForUpdateByDate(@Param("storeId") storeId: Long, @Param("date") date: LocalDate): List<GameSession>

    @Query("select coalesce(max(s.round), 0) from GameSession s where s.game = :game and s.businessDate = :date")
    fun lastRound(@Param("game") game: Game, @Param("date") date: LocalDate): Int

    @Query(
        "select s.id as sessionId, " +
            "(select count(r) from Reservation r where r.gameSession = s " +
            "and r.status = com.lomeone.texhol.reservation.entity.ReservationStatus.WAITING) as waiting, " +
            "(select count(e) from GameEntry e where e.gameSession = s) as entries, " +
            "(select count(a) from GameEntry a where a.gameSession = s " +
            "and a.status = com.lomeone.texhol.game.entity.GameEntryStatus.ALIVE) as active, " +
            "(select count(b) from GameEntry t join t._buyInRecords b where t.gameSession = s) as buyIns " +
            "from GameSession s where s in :sessions"
    )
    fun countBySessions(@Param("sessions") sessions: Collection<GameSession>): List<GameSessionCounts>
}

interface GameSessionCounts {
    val sessionId: Long
    val waiting: Long
    val entries: Long
    val active: Long
    val buyIns: Long
}
