package com.lomeone.texhol.game.entity

import com.lomeone.texhol.common.invalidInput
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Index
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import java.time.LocalDateTime

/** 결제 한 건(바인 또는 리바이). 금액은 원 단위이고 0원도 저장한다(D-105). */
@Entity
@Table(
    name = "buy_in_records",
    indexes = [Index(name = "idx_buy_in_records_game_entry_id", columnList = "game_entry_id")]
)
class BuyIn(
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "game_entry_id", nullable = false)
    val entry: GameEntry,

    @Enumerated(EnumType.STRING)
    val type: BuyInType,

    paymentMethod: PaymentMethod,

    amount: Int,

    val createdAt: LocalDateTime
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "buy_in_id")
    val id: Long = 0L

    @Enumerated(EnumType.STRING)
    var paymentMethod: PaymentMethod = paymentMethod
        protected set

    var amount: Int = amount
        protected set

    init {
        checkAmount(amount)
    }

    /** 잘못 누른 결제를 고친다. 구분과 시각은 그대로다. */
    fun correct(paymentMethod: PaymentMethod, amount: Int) {
        checkAmount(amount)
        this.paymentMethod = paymentMethod
        this.amount = amount
    }

    companion object {
        fun checkAmount(amount: Int) {
            if (amount !in 0..Game.MAX_AMOUNT) throw invalidInput("amount")
        }
    }
}

enum class BuyInType { INITIAL, RE_BUY }

enum class PaymentMethod { CASH, CARD, POINTS }
