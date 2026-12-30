package com.lomeone.texhol.player.entity

import com.lomeone.common.entity.AuditEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Index
import jakarta.persistence.Table

/** 매장의 손님. 같은 매장 안에서 닉네임이 같으면 같은 손님이고, "같은"의 기준은 DB collation이다. */
@Entity
@Table(name = "players", indexes = [
    Index(name = "idx_players_store_id_nickname_u1", columnList = "store_id, nickname", unique = true)
])
class Player(
    val storeId: Long,
    nickname: String,
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "player_id")
    val id: Long = 0L
) : AuditEntity() {
    var nickname: String = nickname
        protected set

    init {
        require(nickname.isNotBlank()) { "Player nickname must not be blank" }
    }

    /** 대소문자처럼 표기만 다른 입력을 받아들였을 때 마지막 표기를 따른다. 다른 닉네임으로 바꾸는 것이 아니다. */
    fun respell(nickname: String) {
        this.nickname = nickname
    }
}
