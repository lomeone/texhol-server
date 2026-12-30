package com.lomeone.texhol.payment

import com.lomeone.texhol.game.entity.BuyInType
import com.lomeone.texhol.game.entity.PaymentMethod
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

private data class Row(
    override val method: PaymentMethod,
    override val type: BuyInType,
    override val count: Long,
    override val amount: Long
) : PaymentRow

class PaymentSummaryTest : StringSpec({
    "수단·구분별 건수와 금액을 더해 합계를 낸다" {
        val summary = PaymentSummary.of(
            listOf(
                Row(PaymentMethod.CASH, BuyInType.INITIAL, 2, 100000),
                Row(PaymentMethod.CASH, BuyInType.RE_BUY, 1, 30000),
                Row(PaymentMethod.POINTS, BuyInType.INITIAL, 1, 0)
            )
        )

        summary.cash.total shouldBe Tally(3, 130000)
        summary.card.total shouldBe Tally()
        summary.total.buyIn shouldBe Tally(3, 100000)
        summary.total.rebuy shouldBe Tally(1, 30000)
        summary.total.total shouldBe Tally(4, 130000)
    }

    "합계가 32비트를 넘어도 계산한다" {
        val summary = PaymentSummary.of(
            listOf(
                Row(PaymentMethod.CASH, BuyInType.INITIAL, 22, 2_200_000_000),
                Row(PaymentMethod.CARD, BuyInType.RE_BUY, 22, 2_200_000_000)
            )
        )

        summary.total.total shouldBe Tally(44, 4_400_000_000)
    }
})
