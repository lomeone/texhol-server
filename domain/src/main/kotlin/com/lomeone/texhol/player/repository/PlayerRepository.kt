package com.lomeone.texhol.player.repository

import com.lomeone.texhol.player.entity.Player
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.time.LocalDateTime

interface PlayerRepository : JpaRepository<Player, Long> {
    fun findByStoreIdAndNickname(storeId: Long, nickname: String): Player?

    /** 다른 게임의 요청이 같은 닉네임을 먼저 만들었어도 실패하지 않는다. */
    @Modifying
    @Query(
        value = "insert into players (store_id, nickname, created_at, updated_at) " +
            "values (:storeId, :nickname, :now, :now) " +
            "on duplicate key update player_id = player_id",
        nativeQuery = true
    )
    fun insertIfAbsent(
        @Param("storeId") storeId: Long,
        @Param("nickname") nickname: String,
        @Param("now") now: LocalDateTime
    )
}
