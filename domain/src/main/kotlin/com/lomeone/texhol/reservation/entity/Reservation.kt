package com.lomeone.texhol.reservation.entity

import com.lomeone.common.entity.AuditEntity
import com.lomeone.texhol.common.TexholErrorCode
import com.lomeone.texhol.common.TexholException
import com.lomeone.texhol.game.entity.GameSession
import com.lomeone.texhol.player.entity.Player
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

/** 취소해도 지우지 않는다. 같은 닉네임이 다시 예약하면 새 번호의 예약이 된다. */
@Entity
@Table(
    name = "reservations",
    indexes = [
        Index(
            name = "idx_reservations_game_session_id_reservation_number_u1",
            columnList = "game_session_id, reservation_number",
            unique = true
        ),
        Index(
            name = "idx_reservations_player_id",
            columnList = "player_id"
        )
    ]
)
class Reservation(
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "game_session_id", nullable = false)
    val gameSession: GameSession,

    player: Player,

    /** 접수 번호. 게임 안에서 다시 쓰지 않는다. */
    @Column(name = "reservation_number")
    val number: Int,

    arrivalTime: String?
) : AuditEntity() {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "reservation_id")
    val id: Long = 0L

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "player_id")
    var player: Player = player
        protected set

    /** 도착 예정 시각 "HH:mm". null이면 현장. */
    @Column(name = "time")
    var arrivalTime: String? = arrivalTime
        protected set

    @Enumerated(EnumType.STRING)
    var status: ReservationStatus = ReservationStatus.WAITING
        protected set

    fun update(player: Player, arrivalTime: String?) {
        ensureWaiting()
        this.player = player
        this.arrivalTime = arrivalTime
    }

    fun register() {
        ensureWaiting()
        this.status = ReservationStatus.REGISTERED
    }

    /** 참가를 취소하면 원래 번호와 도착 시간으로 대기에 돌아온다(AC-141). */
    fun restore() {
        check(status == ReservationStatus.REGISTERED) { "Only a registered reservation can be restored" }
        this.status = ReservationStatus.WAITING
    }

    /** 참가자의 닉네임을 고치면 그 예약도 같은 손님으로 바꾼다. */
    fun rename(player: Player) {
        this.player = player
    }

    /** 이미 취소한 예약은 그대로 둔다(재시도). 참가한 예약은 취소할 수 없다. */
    fun cancel() {
        if (status == ReservationStatus.CANCELLED) return
        ensureWaiting()
        this.status = ReservationStatus.CANCELLED
    }

    fun ensureWaiting() {
        if (status != ReservationStatus.WAITING) throw TexholException(TexholErrorCode.RESERVATION_NOT_WAITING)
    }
}

enum class ReservationStatus { WAITING, REGISTERED, CANCELLED }
