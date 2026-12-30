package com.lomeone.texhol.graphql

import com.lomeone.generated.types.AddReservationsInput
import com.lomeone.generated.types.AddReservationsPayload
import com.lomeone.generated.types.CancelReservationInput
import com.lomeone.generated.types.GameSession
import com.lomeone.generated.types.GameSessionPayload
import com.lomeone.generated.types.Reservation
import com.lomeone.generated.types.UpdateReservationInput
import com.lomeone.texhol.reservation.service.ReservationOperations
import com.lomeone.texhol.reservation.service.ReservationView
import com.lomeone.texhol.security.principal
import com.netflix.graphql.dgs.DgsComponent
import com.netflix.graphql.dgs.DgsData
import com.netflix.graphql.dgs.DgsMutation
import com.netflix.graphql.dgs.InputArgument
import graphql.schema.DataFetchingEnvironment

@DgsComponent
class ReservationDataFetcher(
    private val operations: ReservationOperations
) {
    @DgsData(parentType = "GameSession", field = "reservations")
    fun reservations(environment: DataFetchingEnvironment): List<Reservation> =
        operations.waiting(environment.principal, requireNotNull(environment.getSource<GameSession>()).id.toId())
            .map { it.toGraphQL() }

    @DgsMutation
    fun addReservations(
        @InputArgument input: AddReservationsInput,
        environment: DataFetchingEnvironment
    ): AddReservationsPayload {
        val result = operations.add(
            environment.principal,
            input.clientRequestId,
            input.gameSessionId.toId(),
            input.nicknames,
            input.arrivalTime?.toTime("arrivalTime")
        )
        return AddReservationsPayload(
            gameSession = result.gameSession.toGraphQL(),
            added = result.added.map { it.toGraphQL() },
            rejected = result.rejected.map { it.toGraphQL() }
        )
    }

    @DgsMutation
    fun updateReservation(
        @InputArgument input: UpdateReservationInput,
        environment: DataFetchingEnvironment
    ): GameSessionPayload =
        GameSessionPayload(
            gameSession = operations.update(
                environment.principal,
                input.reservationId.toId(),
                input.nickname,
                input.arrivalTime?.toTime("arrivalTime")
            ).toGraphQL()
        )

    @DgsMutation
    fun cancelReservation(
        @InputArgument input: CancelReservationInput,
        environment: DataFetchingEnvironment
    ): GameSessionPayload =
        GameSessionPayload(
            gameSession = operations.cancel(environment.principal, input.reservationId.toId()).toGraphQL()
        )

    private fun ReservationView.toGraphQL() =
        Reservation(id = id.toString(), number = number, nickname = nickname, arrivalTime = arrivalTime)
}
