package com.lomeone.texhol.player.service

import com.lomeone.texhol.player.entity.Player
import com.lomeone.texhol.player.repository.PlayerRepository
import org.springframework.stereotype.Component
import java.text.Normalizer
import java.time.Clock
import java.time.LocalDateTime

/**
 * 매장 안에서 닉네임으로 손님을 찾고 없으면 만든다. READ_COMMITTED 트랜잭션에서 쓴다.
 */
@Component
class PlayerDirectory(
    private val playerRepository: PlayerRepository,
    private val clock: Clock
) {
    /**
     * 여러 요청이 서로를 기다리며 멈추지 않도록 같은 순서로 만들고 고친다.
     * DB는 대소문자를 구분하지 않으므로 순서도 접은 값으로 정한다.
     */
    fun findOrCreate(storeId: Long, nicknames: Collection<String>): Map<String, Player> =
        nicknames.distinct().sortedBy(::orderKey).associateWith { findOrCreate(storeId, it) }

    fun findOrCreate(storeId: Long, nickname: String): Player =
        playerRepository.findByStoreIdAndNickname(storeId, nickname) ?: run {
            playerRepository.insertIfAbsent(storeId, nickname, LocalDateTime.now(clock))
            checkNotNull(playerRepository.findByStoreIdAndNickname(storeId, nickname)) { "Player insert had no effect" }
        }

    private fun orderKey(nickname: String): String =
        Normalizer.normalize(nickname, Normalizer.Form.NFKC).lowercase()
}
