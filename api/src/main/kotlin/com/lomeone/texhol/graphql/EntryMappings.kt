package com.lomeone.texhol.graphql

import com.lomeone.generated.types.BuyIn
import com.lomeone.generated.types.BuyInType
import com.lomeone.generated.types.EntryPayload
import com.lomeone.generated.types.GameEntry
import com.lomeone.generated.types.GameEntryStatus
import com.lomeone.generated.types.PaymentMethod
import com.lomeone.texhol.game.service.EntryResult
import com.lomeone.texhol.game.service.EntryView
import com.lomeone.texhol.game.entity.PaymentMethod as Method

internal fun PaymentMethod.toDomain() = Method.valueOf(name)

internal fun EntryResult.toGraphQL() =
    EntryPayload(entry = entry.toGraphQL(), gameSession = gameSession.toGraphQL())

internal fun EntryView.toGraphQL() = GameEntry(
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
