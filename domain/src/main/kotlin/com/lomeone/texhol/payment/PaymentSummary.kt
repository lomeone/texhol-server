package com.lomeone.texhol.payment

import com.lomeone.texhol.game.entity.BuyInType
import com.lomeone.texhol.game.entity.PaymentMethod

/** 금액 합계는 Long이다. 한 건이 1억 원까지라 몇십 건이면 Int를 넘는다. */
data class Tally(val count: Int = 0, val amount: Long = 0) {
    operator fun plus(other: Tally) = Tally(count + other.count, Math.addExact(amount, other.amount))
}

data class MethodSummary(val buyIn: Tally = Tally(), val rebuy: Tally = Tally()) {
    val total: Tally get() = buyIn + rebuy

    operator fun plus(other: MethodSummary) = MethodSummary(buyIn + other.buyIn, rebuy + other.rebuy)
}

/** 결제 수단별 바인·리바이의 건수와 금액(AC-145). */
data class PaymentSummary(
    val cash: MethodSummary = MethodSummary(),
    val card: MethodSummary = MethodSummary(),
    val points: MethodSummary = MethodSummary()
) {
    val total: MethodSummary get() = cash + card + points

    companion object {
        fun of(rows: List<PaymentRow>): PaymentSummary {
            fun summary(method: PaymentMethod): MethodSummary {
                fun tally(type: BuyInType) = rows
                    .filter { it.method == method && it.type == type }
                    .fold(Tally()) { sum, row -> sum + Tally(row.count.toInt(), row.amount) }
                return MethodSummary(tally(BuyInType.INITIAL), tally(BuyInType.RE_BUY))
            }
            return PaymentSummary(summary(PaymentMethod.CASH), summary(PaymentMethod.CARD), summary(PaymentMethod.POINTS))
        }
    }
}

/** DB에서 수단·구분별로 묶은 한 줄. */
interface PaymentRow {
    val method: PaymentMethod
    val type: BuyInType
    val count: Long
    val amount: Long
}
