package com.lomeone.texhol.graphql

import com.lomeone.generated.types.CancelEntryInput
import com.lomeone.generated.types.DeleteRebuyInput
import com.lomeone.generated.types.EntryPayload
import com.lomeone.generated.types.GameSessionPayload
import com.lomeone.generated.types.RenameEntryInput
import com.lomeone.generated.types.UpdateBuyInInput
import com.lomeone.texhol.game.service.EntryCorrections
import com.lomeone.texhol.security.principal
import com.netflix.graphql.dgs.DgsComponent
import com.netflix.graphql.dgs.DgsMutation
import com.netflix.graphql.dgs.InputArgument
import graphql.schema.DataFetchingEnvironment

@DgsComponent
class CorrectionDataFetcher(
    private val corrections: EntryCorrections
) {
    @DgsMutation
    fun updateBuyIn(@InputArgument input: UpdateBuyInInput, environment: DataFetchingEnvironment): EntryPayload =
        corrections.updateBuyIn(
            environment.principal,
            input.buyInId.toId(),
            input.paymentMethod.toDomain(),
            input.amount
        ).toGraphQL()

    @DgsMutation
    fun deleteRebuy(@InputArgument input: DeleteRebuyInput, environment: DataFetchingEnvironment): EntryPayload =
        corrections.deleteRebuy(environment.principal, input.buyInId.toId()).toGraphQL()

    @DgsMutation
    fun cancelEntry(@InputArgument input: CancelEntryInput, environment: DataFetchingEnvironment): GameSessionPayload =
        GameSessionPayload(
            gameSession = corrections.cancelEntry(environment.principal, input.entryId.toId()).toGraphQL()
        )

    @DgsMutation
    fun renameEntry(@InputArgument input: RenameEntryInput, environment: DataFetchingEnvironment): EntryPayload =
        corrections.renameEntry(environment.principal, input.entryId.toId(), input.nickname).toGraphQL()
}
