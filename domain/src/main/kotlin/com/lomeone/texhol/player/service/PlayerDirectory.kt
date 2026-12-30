package com.lomeone.texhol.player.service

import com.lomeone.texhol.player.entity.Player
import com.lomeone.texhol.player.repository.PlayerRepository
import org.springframework.stereotype.Component
import java.time.Clock
import java.time.LocalDateTime

/**
 * 닉네임으로 플레이어를 찾고 없으면 만든다. 대소문자 구분 등 "같은 닉네임"의 기준은 DB collation이다.
 * READ_COMMITTED 트랜잭션에서 쓴다.
 */
@Component
class PlayerDirectory(
    private val playerRepository: PlayerRepository,
    private val clock: Clock
) {
    /** 여러 요청이 서로를 기다리며 멈추지 않도록 닉네임순으로 만든다. */
    fun findOrCreate(nicknames: Collection<String>): Map<String, Player> =
        nicknames.distinct().sorted().associateWith { findOrCreate(it) }

    fun findOrCreate(nickname: String): Player =
        playerRepository.findByNickname(nickname) ?: run {
            playerRepository.insertIfAbsent(nickname, LocalDateTime.now(clock))
            checkNotNull(playerRepository.findByNickname(nickname)) { "Player insert had no effect" }
        }
}
