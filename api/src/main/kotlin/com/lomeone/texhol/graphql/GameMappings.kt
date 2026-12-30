package com.lomeone.texhol.graphql

import com.lomeone.generated.types.BusinessDay
import com.lomeone.generated.types.Game
import com.lomeone.generated.types.PaymentSummary
import com.lomeone.texhol.game.service.BusinessDayView
import com.lomeone.texhol.payment.MethodSummary
import com.lomeone.texhol.payment.Tally
import com.lomeone.generated.types.MethodSummary as MethodSummaryType
import com.lomeone.generated.types.Tally as TallyType
import com.lomeone.texhol.payment.PaymentSummary as PaymentSummaryView
import com.lomeone.generated.types.GameSession
import com.lomeone.generated.types.GameSessionStatus
import com.lomeone.generated.types.RejectReason
import com.lomeone.generated.types.ScheduleType
import com.lomeone.texhol.common.RejectedNickname
import com.lomeone.texhol.game.service.GameSessionView
import com.lomeone.texhol.game.service.GameView
import com.lomeone.generated.types.RejectedNickname as RejectedNicknameType

/** `reservations`, `entries`, `payments`는 여기서 비워 두고, 선택했을 때 각 data fetcher가 채운다. */
internal fun GameSessionView.toGraphQL() = GameSession(
    id = id.toString(),
    businessDate = businessDate.toString(),
    game = game.toGraphQL(),
    round = round,
    startTime = startTime.toGraphQL(),
    status = GameSessionStatus.valueOf(status.name),
    waitingCount = waitingCount,
    entryCount = entryCount,
    activeCount = activeCount,
    totalEntries = totalEntries,
    reservations = emptyList(),
    entries = emptyList(),
    payments = PaymentSummaryView().toGraphQL()
)

internal fun BusinessDayView.toGraphQL() = BusinessDay(
    date = date.toString(),
    gameSessions = gameSessions.map { it.toGraphQL() },
    payments = PaymentSummaryView().toGraphQL()
)

internal fun PaymentSummaryView.toGraphQL(): PaymentSummary {
    fun Tally.toGraphQL() = TallyType(count = count, amount = amount)
    fun MethodSummary.toGraphQL() =
        MethodSummaryType(buyIn = buyIn.toGraphQL(), rebuy = rebuy.toGraphQL(), total = total.toGraphQL())
    return PaymentSummary(cash = cash.toGraphQL(), card = card.toGraphQL(), points = points.toGraphQL(), total = total.toGraphQL())
}

internal fun GameView.toGraphQL() = Game(
    id = id.toString(),
    name = name,
    scheduleType = ScheduleType.valueOf(scheduleType.name),
    // API는 1(월)~7(일), 저장은 0(일)~6(토)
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

internal fun RejectedNickname.toGraphQL() =
    RejectedNicknameType(nickname = nickname, reason = RejectReason.valueOf(reason.name))
