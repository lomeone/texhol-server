package com.lomeone.texhol.game.service

import com.lomeone.texhol.game.entity.GameEntry
import org.springframework.stereotype.Component

/** 트랜잭션 안에서 부른다. */
@Component
class EntryViews {
    fun of(entry: GameEntry) = EntryView(
        id = entry.id,
        nickname = entry.player.nickname,
        status = entry.status,
        fromReservation = entry.reservationId != null,
        buyIns = entry.buyIns.map { BuyInView(it.id, it.type, it.paymentMethod, it.amount, it.createdAt) },
        rebuyCount = entry.rebuyCount,
        createdAt = entry.createdAt
    )
}
