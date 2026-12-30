package com.lomeone.texhol.game.entity

import com.lomeone.common.entity.AuditEntity
import com.lomeone.texhol.common.TexholErrorCode
import com.lomeone.texhol.common.TexholException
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
import java.time.LocalDate
import java.time.LocalTime

/** 특정 영업일의 게임 한 회차. */
@Entity
@Table(
    name = "game_sessions",
    indexes = [
        Index(
            name = "idx_game_sessions_game_id_business_date_session_u1",
            columnList = "game_id, business_date, session",
            unique = true
        ),
        Index(
            name = "idx_game_sessions_store_id_business_date",
            columnList = "store_id, business_date"
        )
    ]
)
class GameSession private constructor(
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "store_id", nullable = false)
    val store: Store,

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "game_id", nullable = false)
    val game: Game,

    /** 부. 같은 영업일·같은 게임 종류 안의 순번. */
    @Column(name = "session")
    val round: Int,

    val businessDate: LocalDate,

    /** 게임 종류의 값을 나중에 바꿔도 이미 연 게임은 그대로다(D-117). */
    val startTime: LocalTime
) : AuditEntity() {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "game_session_id")
    val id: Long = 0L

    @Enumerated(EnumType.STRING)
    var status: GameSessionStatus = GameSessionStatus.RECRUITING
        protected set

    companion object {
        fun create(
            store: Store,
            game: Game,
            round: Int,
            businessDate: LocalDate,
            startTime: LocalTime = game.startTime
        ): GameSession {
            require(game.belongsTo(store)) {
                "Game does not belong to the given Store"
            }
            return GameSession(store, game, round, businessDate, startTime)
        }
    }

    /** 참가·리바이·아웃은 종료 전까지. */
    fun ensureNotClosed() {
        if (status == GameSessionStatus.CLOSED) throw TexholException(TexholErrorCode.GAME_SESSION_CLOSED)
    }

    /** 예약 추가는 접수 중일 때만. */
    fun ensureRecruiting() {
        if (status != GameSessionStatus.RECRUITING) throw TexholException(TexholErrorCode.GAME_NOT_RECRUITING)
    }

    /**
     * 같은 상태를 다시 요청하면 아무것도 하지 않는다(재시도).
     * 종료한 게임은 점장만 `EARLY_CLOSE`로 다시 열 수 있다(D-110).
     */
    fun changeStatus(target: GameSessionStatus, byOwner: Boolean) {
        if (target == status) return
        if (status == GameSessionStatus.CLOSED) {
            if (target != GameSessionStatus.EARLY_CLOSE) {
                throw TexholException(TexholErrorCode.INVALID_STATUS_CHANGE)
            }
            if (!byOwner) throw TexholException(TexholErrorCode.FORBIDDEN)
        }
        this.status = target
    }
}

enum class GameSessionStatus {
    RECRUITING,   // 예약 접수 중
    EARLY_CLOSE,  // 예약 마감
    CLOSED        // 종료
}
