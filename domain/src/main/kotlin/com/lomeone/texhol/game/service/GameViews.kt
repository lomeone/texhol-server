package com.lomeone.texhol.game.service

import com.lomeone.texhol.common.BusinessDate
import com.lomeone.texhol.game.entity.Game
import com.lomeone.texhol.game.entity.GameSession
import com.lomeone.texhol.game.entity.GameSessionStatus
import com.lomeone.texhol.game.entity.ScheduleType
import com.lomeone.texhol.game.repository.GameSessionRepository
import org.springframework.stereotype.Component
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime

/** 트랜잭션 밖에서 읽는 값. 지연 로딩 엔티티를 API 계층에 넘기지 않는다. */
data class GameView(
    val id: Long,
    val name: String,
    val scheduleType: ScheduleType,
    val dayOfWeek: Int?,
    val startTime: LocalTime,
    val buyInAmount: Int,
    val rebuyAmount: Int,
    val rebuyLimit: Int?,
    val minPlayers: Int?,
    val description: String?,
    val active: Boolean,
    val nextRound: Int
)

data class GameSessionView(
    val id: Long,
    val businessDate: LocalDate,
    val game: GameView,
    val round: Int,
    val startTime: LocalTime,
    val status: GameSessionStatus,
    val waitingCount: Int,
    val entryCount: Int,
    val activeCount: Int,
    val totalEntries: Int
)

@Component
class GameViews(
    private val gameSessionRepository: GameSessionRepository,
    private val clock: Clock
) {
    fun of(game: Game): GameView = game.toView(gameSessionRepository.lastRound(game, BusinessDate.today(clock)) + 1)

    /** 영업일 시간순, 종료한 게임은 뒤. */
    fun of(sessions: List<GameSession>): List<GameSessionView> {
        if (sessions.isEmpty()) return emptyList()
        val counts = gameSessionRepository.countBySessions(sessions).associateBy { it.sessionId }
        val games = sessions.map { it.game }.distinct().associate { it.id to of(it) }

        return sessions
            .sortedWith(
                compareBy<GameSession> { it.status == GameSessionStatus.CLOSED }
                    .thenBy { BusinessDate.orderOf(it.startTime) }
                    .thenBy { it.game.name }
                    .thenBy { it.round }
            )
            .map { session ->
                val count = counts.getValue(session.id)
                GameSessionView(
                    id = session.id,
                    businessDate = session.businessDate,
                    game = games.getValue(session.game.id),
                    round = session.round,
                    startTime = session.startTime,
                    status = session.status,
                    waitingCount = count.waiting.toInt(),
                    entryCount = count.entries.toInt(),
                    activeCount = count.active.toInt(),
                    totalEntries = count.buyIns.toInt()
                )
            }
    }

    fun of(session: GameSession): GameSessionView = of(listOf(session)).single()

    private fun Game.toView(nextRound: Int) = GameView(
        id, name, scheduleType, dayOfWeek, startTime, buyInAmount, rebuyAmount, rebuyLimit, minPlayers,
        description, active, nextRound
    )
}
