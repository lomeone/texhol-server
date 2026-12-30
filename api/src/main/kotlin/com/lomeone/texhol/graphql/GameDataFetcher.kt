package com.lomeone.texhol.graphql

import com.lomeone.generated.types.BusinessDay
import com.lomeone.generated.types.CloseBusinessDayInput
import com.lomeone.generated.types.Game
import com.lomeone.generated.types.GameInput
import com.lomeone.generated.types.GameSession
import com.lomeone.generated.types.GameSessionPayload
import com.lomeone.generated.types.GameSessionStatus
import com.lomeone.generated.types.OpenGameSessionInput
import com.lomeone.generated.types.ScheduleType
import com.lomeone.generated.types.UpdateGameSessionStatusInput
import com.lomeone.texhol.common.invalidInput
import com.lomeone.texhol.game.service.BusinessDayView
import com.lomeone.texhol.game.service.GameCommand
import com.lomeone.texhol.game.service.GameSessionOperations
import com.lomeone.texhol.game.service.GameSessionView
import com.lomeone.texhol.game.service.GameSettings
import com.lomeone.texhol.game.service.GameView
import com.lomeone.texhol.security.principal
import com.netflix.graphql.dgs.DgsComponent
import com.netflix.graphql.dgs.DgsMutation
import com.netflix.graphql.dgs.DgsQuery
import com.netflix.graphql.dgs.InputArgument
import graphql.schema.DataFetchingEnvironment
import com.lomeone.texhol.game.entity.GameSessionStatus as SessionStatus
import com.lomeone.texhol.game.entity.ScheduleType as Schedule

@DgsComponent
class GameDataFetcher(
    private val operations: GameSessionOperations,
    private val gameSettings: GameSettings
) {
    @DgsQuery
    fun businessDay(environment: DataFetchingEnvironment): BusinessDay =
        operations.currentBusinessDay(environment.principal).toGraphQL()

    @DgsQuery
    fun gameSession(@InputArgument id: String, environment: DataFetchingEnvironment): GameSession =
        operations.get(environment.principal, id.toId()).toGraphQL()

    @DgsQuery
    fun games(@InputArgument includeInactive: Boolean?, environment: DataFetchingEnvironment): List<Game> =
        gameSettings.list(environment.principal.storeId, includeInactive == true).map { it.toGraphQL() }

    @DgsMutation
    fun openGameSession(
        @InputArgument input: OpenGameSessionInput,
        environment: DataFetchingEnvironment
    ): GameSessionPayload =
        GameSessionPayload(
            gameSession = operations.open(
                environment.principal,
                input.clientRequestId,
                input.gameId.toId(),
                input.startTime.toTime("startTime")
            ).toGraphQL()
        )

    @DgsMutation
    fun updateGameSessionStatus(
        @InputArgument input: UpdateGameSessionStatusInput,
        environment: DataFetchingEnvironment
    ): GameSessionPayload =
        GameSessionPayload(
            gameSession = operations.changeStatus(
                environment.principal,
                input.gameSessionId.toId(),
                SessionStatus.valueOf(input.status.name)
            ).toGraphQL()
        )

    @DgsMutation
    fun closeBusinessDay(
        @InputArgument input: CloseBusinessDayInput,
        environment: DataFetchingEnvironment
    ): BusinessDay =
        operations.closeBusinessDay(environment.principal, input.date.toDate("date")).toGraphQL()

    @DgsMutation
    fun createGame(@InputArgument input: GameInput, environment: DataFetchingEnvironment): Game =
        gameSettings.create(environment.principal.storeId, input.toCommand()).toGraphQL()

    @DgsMutation
    fun updateGame(
        @InputArgument id: String,
        @InputArgument input: GameInput,
        environment: DataFetchingEnvironment
    ): Game =
        gameSettings.update(environment.principal.storeId, id.toId(), input.toCommand()).toGraphQL()

    private fun GameInput.toCommand() = GameCommand(
        name = name,
        scheduleType = Schedule.valueOf(scheduleType.name),
        // API는 1(월)~7(일), 저장은 0(일)~6(토)
        dayOfWeek = dayOfWeek?.let { if (it in 1..7) it % 7 else throw invalidInput("dayOfWeek") },
        startTime = startTime.toTime("startTime"),
        buyInAmount = buyInAmount,
        rebuyAmount = rebuyAmount,
        rebuyLimit = rebuyLimit,
        minPlayers = minPlayers,
        description = description,
        active = active
    )

    private fun BusinessDayView.toGraphQL() = BusinessDay(
        date = date.toString(),
        gameSessions = gameSessions.map { it.toGraphQL() }
    )

    private fun GameSessionView.toGraphQL() = GameSession(
        id = id.toString(),
        businessDate = businessDate.toString(),
        game = game.toGraphQL(),
        round = round,
        startTime = startTime.toGraphQL(),
        status = GameSessionStatus.valueOf(status.name),
        waitingCount = waitingCount,
        entryCount = entryCount,
        activeCount = activeCount,
        totalEntries = totalEntries
    )

    private fun GameView.toGraphQL() = Game(
        id = id.toString(),
        name = name,
        scheduleType = ScheduleType.valueOf(scheduleType.name),
        dayOfWeek = dayOfWeek?.let { if (it == 0) 7 else it },
        startTime = startTime.toGraphQL(),
        buyInAmount = buyInAmount,
        rebuyAmount = rebuyAmount,
        rebuyLimit = rebuyLimit,
        minPlayers = minPlayers,
        description = description,
        active = active,
        nextRound = nextRound
    )
}
