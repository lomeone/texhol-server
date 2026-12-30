package com.lomeone.texhol.game.service

import com.lomeone.texhol.common.TexholErrorCode
import com.lomeone.texhol.common.TexholException
import com.lomeone.texhol.common.TexholTransactional
import com.lomeone.texhol.game.entity.Game
import com.lomeone.texhol.game.entity.ScheduleType
import com.lomeone.texhol.game.repository.GameRepository
import com.lomeone.texhol.store.entity.Store
import com.lomeone.texhol.store.repository.StoreRepository
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import java.time.LocalTime

/** 게임 종류 조회·추가·수정. 지우지 않고 사용 중지한다(AC-148). */
@Service
class GameSettings(
    private val gameRepository: GameRepository,
    private val storeRepository: StoreRepository,
    private val gameViews: GameViews
) {
    @TexholTransactional(readOnly = true)
    fun list(storeId: Long, includeInactive: Boolean): List<GameView> =
        gameRepository.findByStoreOrderById(store(storeId))
            .filter { includeInactive || it.active }
            .map { gameViews.of(it) }

    @TexholTransactional
    fun create(storeId: Long, command: GameCommand): GameView {
        val store = store(storeId)
        val name = command.name.trim()
        if (gameRepository.existsByStoreAndName(store, name)) duplicateName()
        val game = Game(
            store = store,
            name = name,
            scheduleType = command.scheduleType,
            dayOfWeek = command.dayOfWeek,
            description = command.description?.trim()?.ifEmpty { null },
            startTime = command.startTime,
            buyInAmount = command.buyInAmount,
            rebuyAmount = command.rebuyAmount,
            rebuyLimit = command.rebuyLimit,
            minPlayers = command.minPlayers,
            active = command.active
        )
        val saved = try {
            gameRepository.save(game)
        } catch (e: DataIntegrityViolationException) {
            duplicateName()
        }
        return gameViews.of(saved)
    }

    @TexholTransactional
    fun update(storeId: Long, gameId: Long, command: GameCommand): GameView {
        val store = store(storeId)
        val game = gameRepository.findByIdOrNull(gameId)
            ?.takeIf { it.store.id == storeId }
            ?: throw TexholException(TexholErrorCode.NOT_FOUND)
        val name = command.name.trim()
        if (gameRepository.existsByStoreAndNameAndIdNot(store, name, gameId)) duplicateName()
        game.update(
            name = name,
            scheduleType = command.scheduleType,
            dayOfWeek = command.dayOfWeek,
            description = command.description?.trim()?.ifEmpty { null },
            startTime = command.startTime,
            buyInAmount = command.buyInAmount,
            rebuyAmount = command.rebuyAmount,
            rebuyLimit = command.rebuyLimit,
            minPlayers = command.minPlayers,
            active = command.active
        )
        try {
            // 커밋 때 flush되면 동시 수정의 유니크 위반을 여기서 잡지 못한다.
            gameRepository.saveAndFlush(game)
        } catch (e: DataIntegrityViolationException) {
            duplicateName()
        }
        return gameViews.of(game)
    }

    private fun store(storeId: Long): Store =
        storeRepository.findByIdOrNull(storeId) ?: throw TexholException(TexholErrorCode.NOT_FOUND)

    private fun duplicateName(): Nothing = throw TexholException(TexholErrorCode.DUPLICATE_GAME_NAME)
}

data class GameCommand(
    val name: String,
    val scheduleType: ScheduleType,
    /** 0(일)~6(토). */
    val dayOfWeek: Int?,
    val startTime: LocalTime,
    val buyInAmount: Int,
    val rebuyAmount: Int,
    val rebuyLimit: Int?,
    val minPlayers: Int?,
    val description: String?,
    val active: Boolean
)
