package com.lomeone.texhol.game.entity

import com.lomeone.common.entity.AuditEntity
import com.lomeone.texhol.common.TexholErrorCode
import com.lomeone.texhol.common.TexholException
import com.lomeone.texhol.common.invalidInput
import com.lomeone.texhol.player.entity.Player
import jakarta.persistence.CascadeType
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
import jakarta.persistence.OneToMany
import jakarta.persistence.OrderBy
import jakarta.persistence.Table
import java.time.LocalDateTime

@Entity
@Table(
    name = "game_entries",
    indexes = [
        Index(
            name = "idx_game_entries_game_session_id_player_id_u1",
            columnList = "game_session_id, player_id",
            unique = true
        ),
        Index(
            name = "idx_game_entries_player_id",
            columnList = "player_id"
        )
    ]
)
class GameEntry protected constructor(
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "game_session_id", nullable = false)
    val gameSession: GameSession,

    player: Player,

    /** 예약에서 온 참가면 그 예약. */
    val reservationId: Long?
) : AuditEntity() {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "game_entry_id")
    val id: Long = 0L

    @Enumerated(EnumType.STRING)
    var status: GameEntryStatus = GameEntryStatus.ALIVE
        protected set

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "player_id")
    var player: Player = player
        protected set

    @OneToMany(mappedBy = "entry", cascade = [CascadeType.ALL], orphanRemoval = true)
    @OrderBy("id")
    private val _buyIns: MutableList<BuyIn> = mutableListOf()
    val buyIns: List<BuyIn> get() = _buyIns.toList()

    val rebuyCount: Int get() = _buyIns.count { it.type == BuyInType.RE_BUY }

    companion object {
        fun create(
            gameSession: GameSession,
            player: Player,
            reservationId: Long?,
            paymentMethod: PaymentMethod,
            amount: Int,
            now: LocalDateTime
        ): GameEntry {
            val entry = GameEntry(gameSession, player, reservationId)
            entry._buyIns.add(BuyIn(entry, BuyInType.INITIAL, paymentMethod, amount, now))
            return entry
        }
    }

    /**
     * [limit]을 넘는 리바이는 [allowOverLimit]을 확인받아야 기록한다(AC-134).
     * [limit]이 null이면 제한이 없고 0이면 첫 리바이부터 확인한다.
     */
    fun addRebuy(paymentMethod: PaymentMethod, amount: Int, limit: Int?, allowOverLimit: Boolean, now: LocalDateTime) {
        if (status != GameEntryStatus.ALIVE) throw TexholException(TexholErrorCode.ENTRY_OUT)
        if (!allowOverLimit && limit != null && rebuyCount >= limit) {
            throw TexholException(TexholErrorCode.REBUY_LIMIT_EXCEEDED)
        }
        _buyIns.add(BuyIn(this, BuyInType.RE_BUY, paymentMethod, amount, now))
    }

    /** 리바이만 지울 수 있다. 바인을 없애려면 참가를 취소한다(AC-140, AC-141). */
    fun deleteRebuy(buyInId: Long) {
        val buyIn = _buyIns.find { it.id == buyInId } ?: throw TexholException(TexholErrorCode.NOT_FOUND)
        if (buyIn.type != BuyInType.RE_BUY) throw invalidInput("buyInId")
        _buyIns.remove(buyIn)
    }

    fun rename(player: Player) {
        this.player = player
    }

    fun changeOut(out: Boolean) {
        this.status = if (out) GameEntryStatus.SIT_OUT else GameEntryStatus.ALIVE
    }
}

enum class GameEntryStatus { ALIVE, SIT_OUT }
