package com.lomeone.texhol.game.repository

import com.lomeone.texhol.game.entity.GameEntry
import com.lomeone.texhol.game.entity.GameSession
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface GameEntryRepository : JpaRepository<GameEntry, Long> {
    /** 최신 등록이 앞. */
    @Query(
        "select distinct e from GameEntry e join fetch e.player left join fetch e._buyIns " +
            "where e.gameSession = :session order by e.id desc"
    )
    fun findByGameSession(@Param("session") session: GameSession): List<GameEntry>

    fun existsByGameSessionAndPlayer_Id(gameSession: GameSession, playerId: Long): Boolean

    /** 엔티티를 읽지 않고 잠글 게임만 알아낸다. 참가는 게임을 옮기지 않는다. */
    @Query("select e.gameSession.id from GameEntry e where e.id = :id")
    fun findGameSessionId(@Param("id") id: Long): Long?
}
