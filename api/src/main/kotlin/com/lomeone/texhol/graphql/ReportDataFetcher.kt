package com.lomeone.texhol.graphql

import com.lomeone.generated.types.BusinessDay
import com.lomeone.generated.types.GameSession
import com.lomeone.generated.types.PaymentSummary
import com.lomeone.texhol.game.service.GameSessionOperations
import com.lomeone.texhol.payment.PaymentReports
import com.lomeone.texhol.security.principal
import com.netflix.graphql.dgs.DgsComponent
import com.netflix.graphql.dgs.DgsData
import com.netflix.graphql.dgs.DgsQuery
import com.netflix.graphql.dgs.InputArgument
import graphql.schema.DataFetchingEnvironment

@DgsComponent
class ReportDataFetcher(
    private val operations: GameSessionOperations,
    private val reports: PaymentReports
) {
    @DgsQuery
    fun businessReport(@InputArgument date: String, environment: DataFetchingEnvironment): BusinessDay =
        operations.businessDay(environment.principal, date.toDate("date")).toGraphQL()

    @DgsData(parentType = "GameSession", field = "payments")
    fun gameSessionPayments(environment: DataFetchingEnvironment): PaymentSummary =
        reports.ofGameSession(environment.principal, requireNotNull(environment.getSource<GameSession>()).id.toId())
            .toGraphQL()

    @DgsData(parentType = "BusinessDay", field = "payments")
    fun businessDayPayments(environment: DataFetchingEnvironment): PaymentSummary =
        reports.ofBusinessDate(
            environment.principal,
            requireNotNull(environment.getSource<BusinessDay>()).date.toDate("date")
        ).toGraphQL()
}
