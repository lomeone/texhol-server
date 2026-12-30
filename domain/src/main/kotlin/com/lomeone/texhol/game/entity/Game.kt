package com.lomeone.texhol.game.entity

import com.lomeone.common.entity.AuditEntity
import com.lomeone.texhol.common.invalidInput
import com.lomeone.texhol.store.entity.Store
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
import java.time.LocalTime

/** 매장이 반복해 여는 게임 종류. */
@Entity
@Table(
    name = "games",
    indexes = [
        Index(
            name = "idx_games_store_id_name_u1",
            columnList = "store_id, name",
            unique = true
        )
    ]
)
class Game(
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "store_id", nullable = false)
    val store: Store,
    name: String,
    scheduleType: ScheduleType,
    dayOfWeek: Int?,
    description: String?,
    startTime: LocalTime = LocalTime.of(19, 0),
    buyInAmount: Int = 0,
    rebuyAmount: Int = 0,
    rebuyLimit: Int? = null,
    minPlayers: Int? = null,
    active: Boolean = true
) : AuditEntity() {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "game_id")
    val id: Long = 0L

    var name: String = name
        protected set

    @Enumerated(EnumType.STRING)
    var scheduleType: ScheduleType = scheduleType
        protected set

    /** WEEKLY일 때만. 0(일)~6(토). */
    var dayOfWeek: Int? = dayOfWeek
        protected set

    var description: String? = description
        protected set

    var startTime: LocalTime = startTime
        protected set

    var buyInAmount: Int = buyInAmount
        protected set

    var rebuyAmount: Int = rebuyAmount
        protected set

    /** null이면 제한 없음. */
    var rebuyLimit: Int? = rebuyLimit
        protected set

    var minPlayers: Int? = minPlayers
        protected set

    var active: Boolean = active
        protected set

    init {
        validate(name, scheduleType, dayOfWeek, description, buyInAmount, rebuyAmount, rebuyLimit, minPlayers)
    }

    fun update(
        name: String,
        scheduleType: ScheduleType,
        dayOfWeek: Int?,
        description: String?,
        startTime: LocalTime,
        buyInAmount: Int,
        rebuyAmount: Int,
        rebuyLimit: Int?,
        minPlayers: Int?,
        active: Boolean
    ) {
        validate(name, scheduleType, dayOfWeek, description, buyInAmount, rebuyAmount, rebuyLimit, minPlayers)
        this.name = name
        this.scheduleType = scheduleType
        this.dayOfWeek = dayOfWeek
        this.description = description
        this.startTime = startTime
        this.buyInAmount = buyInAmount
        this.rebuyAmount = rebuyAmount
        this.rebuyLimit = rebuyLimit
        this.minPlayers = minPlayers
        this.active = active
    }

    fun belongsTo(store: Store): Boolean {
        return if (this.store.id != 0L && store.id != 0L) {
            this.store.id == store.id
        } else {
            this.store === store
        }
    }

    companion object {
        const val MAX_NAME_LENGTH = 30
        const val MAX_DESCRIPTION_LENGTH = 1000
        const val MAX_AMOUNT = 100_000_000
        const val MAX_REBUY_LIMIT = 999
        const val MAX_MIN_PLAYERS = 999

        private fun validate(
            name: String,
            scheduleType: ScheduleType,
            dayOfWeek: Int?,
            description: String?,
            buyInAmount: Int,
            rebuyAmount: Int,
            rebuyLimit: Int?,
            minPlayers: Int?
        ) {
            if (name.isBlank() || name.length > MAX_NAME_LENGTH) throw invalidInput("name")
            val validDay = if (scheduleType == ScheduleType.WEEKLY) dayOfWeek in 0..6 else dayOfWeek == null
            if (!validDay) throw invalidInput("dayOfWeek")
            if ((description?.length ?: 0) > MAX_DESCRIPTION_LENGTH) throw invalidInput("description")
            if (buyInAmount !in 0..MAX_AMOUNT) throw invalidInput("buyInAmount")
            if (rebuyAmount !in 0..MAX_AMOUNT) throw invalidInput("rebuyAmount")
            if (rebuyLimit != null && rebuyLimit !in 0..MAX_REBUY_LIMIT) throw invalidInput("rebuyLimit")
            if (minPlayers != null && minPlayers !in 1..MAX_MIN_PLAYERS) throw invalidInput("minPlayers")
        }
    }
}

enum class ScheduleType {
    DAILY,
    WEEKLY,
    MONTHLY,
    CUSTOM
}
