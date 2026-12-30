package com.lomeone.texhol.game.repository

import com.lomeone.texhol.game.entity.Game
import com.lomeone.texhol.store.entity.Store
import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface GameRepository : JpaRepository<Game, Long> {
    fun findByStoreOrderById(store: Store): List<Game>
    fun existsByStoreAndName(store: Store, name: String): Boolean
    fun existsByStoreAndNameAndIdNot(store: Store, name: String, id: Long): Boolean

    /** 같은 게임 종류의 부 번호를 두 요청이 동시에 정하지 못하게 잠근다. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select g from Game g where g.id = :id")
    fun findForUpdate(@Param("id") id: Long): Game?
}
