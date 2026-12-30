package com.lomeone.texhol.graphql

import com.lomeone.generated.types.AddRebuyInput
import com.lomeone.generated.types.AddWalkInEntriesInput
import com.lomeone.generated.types.AddWalkInEntriesPayload
import com.lomeone.generated.types.BuyIn
import com.lomeone.generated.types.BuyInType
import com.lomeone.generated.types.CheckInReservationInput
import com.lomeone.generated.types.EntryPayload
import com.lomeone.generated.types.GameEntry
import com.lomeone.generated.types.GameEntryStatus
import com.lomeone.generated.types.GameSession
import com.lomeone.generated.types.PaymentMethod
import com.lomeone.generated.types.SetEntryOutInput
import com.lomeone.texhol.game.service.EntryOperations
import com.lomeone.texhol.game.service.EntryResult
import com.lomeone.texhol.game.service.EntryView
import com.lomeone.texhol.security.principal
import com.netflix.graphql.dgs.DgsComponent
import com.netflix.graphql.dgs.DgsData
import com.netflix.graphql.dgs.DgsMutation
import com.netflix.graphql.dgs.InputArgument
import graphql.schema.DataFetchingEnvironment
import com.lomeone.texhol.game.entity.PaymentMethod as Method

@DgsComponent
class EntryDataFetcher(
    private val operations: EntryOperations
) {
    @DgsData(parentType = "GameSession", field = "entries")
    fun entries(environment: DataFetchingEnvironment): List<GameEntry> =
        operations.entries(environment.principal, requireNotNull(environment.getSource<GameSession>()).id.toId())
            .map { it.toGraphQL() }

    @DgsMutation
    fun checkInReservation(
        @InputArgument input: CheckInReservationInput,
        environment: DataFetchingEnvironment
    ): EntryPayload =
        operations.checkIn(
            environment.principal,
            input.clientRequestId,
            input.reservationId.toId(),
            input.paymentMethod.toDomain(),
            input.amount
        ).toGraphQL()

    @DgsMutation
    fun addWalkInEntries(
        @InputArgument input: AddWalkInEntriesInput,
        environment: DataFetchingEnvironment
    ): AddWalkInEntriesPayload {
        val result = operations.addWalkIns(
            environment.principal,
            input.clientRequestId,
            input.gameSessionId.toId(),
            input.nicknames,
            input.paymentMethod.toDomain(),
            input.amount
        )
        return AddWalkInEntriesPayload(
            gameSession = result.gameSession.toGraphQL(),
            added = result.added.map { it.toGraphQL() },
            rejected = result.rejected.map { it.toGraphQL() }
        )
    }

    @DgsMutation
    fun addRebuy(@InputArgument input: AddRebuyInput, environment: DataFetchingEnvironment): EntryPayload =
        operations.addRebuy(
            environment.principal,
            input.clientRequestId,
            input.entryId.toId(),
            input.paymentMethod.toDomain(),
            input.amount,
            input.allowOverLimit == true
        ).toGraphQL()

    @DgsMutation
    fun setEntryOut(@InputArgument input: SetEntryOutInput, environment: DataFetchingEnvironment): EntryPayload =
        operations.setOut(environment.principal, input.entryId.toId(), input.out).toGraphQL()

    private fun PaymentMethod.toDomain() = Method.valueOf(name)

    private fun EntryResult.toGraphQL() =
        EntryPayload(entry = entry.toGraphQL(), gameSession = gameSession.toGraphQL())

    private fun EntryView.toGraphQL() = GameEntry(
        id = id.toString(),
        nickname = nickname,
        status = GameEntryStatus.valueOf(status.name),
        fromReservation = fromReservation,
        buyIns = buyIns.map {
            BuyIn(
                id = it.id.toString(),
                type = BuyInType.valueOf(it.type.name),
                paymentMethod = PaymentMethod.valueOf(it.paymentMethod.name),
                amount = it.amount,
                createdAt = it.createdAt.toGraphQL()
            )
        },
        rebuyCount = rebuyCount,
        createdAt = createdAt.toGraphQL()
    )
}
