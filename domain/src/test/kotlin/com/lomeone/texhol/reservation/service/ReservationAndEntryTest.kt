package com.lomeone.texhol.reservation.service

import com.lomeone.texhol.common.NicknameRejection
import com.lomeone.texhol.common.TexholErrorCode
import com.lomeone.texhol.common.TexholException
import com.lomeone.texhol.game.entity.GameSessionStatus
import com.lomeone.texhol.game.entity.PaymentMethod
import com.lomeone.texhol.reservation.entity.ReservationStatus
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.time.LocalTime

class ReservationAndEntryTest : StringSpec({
    fun ReservationFixture.add(vararg names: String, time: LocalTime? = null) =
        reservationOperations.add(staff, "req", session.id, names.toList(), time)

    fun ReservationFixture.walkIn(vararg names: String) =
        entryOperations.addWalkIns(staff, "req", session.id, names.toList(), PaymentMethod.CASH, 50000)

    fun ReservationFixture.checkIn(id: Long) =
        entryOperations.checkIn(staff, "req", id, PaymentMethod.CARD, 50000)

    fun codeOf(block: () -> Unit) = shouldThrow<TexholException> { block() }.code

    "되는 닉네임만 추가하고 나머지는 이유를 돌려준다" {
        val fixture = ReservationFixture()
        fixture.walkIn("참가자")
        fixture.add("민수")

        val result = fixture.add(" 지영 ", "", "a".repeat(21), "민수", "참가자", "Kim", "kim", time = LocalTime.of(21, 30))

        result.added.map { Triple(it.number, it.nickname, it.arrivalTime) } shouldBe
            listOf(Triple(2, "지영", "21:30"), Triple(3, "Kim", "21:30"))
        result.rejected.map { it.reason } shouldBe listOf(
            NicknameRejection.BLANK, NicknameRejection.TOO_LONG, NicknameRejection.ALREADY_WAITING,
            NicknameRejection.ALREADY_ENTERED, NicknameRejection.ALREADY_WAITING
        )
    }

    "취소한 닉네임은 새 번호로 다시 예약한다" {
        val fixture = ReservationFixture()
        fixture.add("민수")
        fixture.reservationOperations.cancel(fixture.staff, 1)

        fixture.add("민수").added.single().number shouldBe 2
    }

    "접수 중이 아니면 예약을 추가할 수 없다" {
        val fixture = ReservationFixture()
        fixture.session.changeStatus(GameSessionStatus.EARLY_CLOSE, byOwner = false)

        codeOf { fixture.add("민수") } shouldBe TexholErrorCode.GAME_NOT_RECRUITING
        fixture.walkIn("민수").added.size shouldBe 1
    }

    "예약 수정은 다른 대기 예약·참가자와 겹치면 거부하고 자기 자신과는 겹치지 않는다" {
        val fixture = ReservationFixture()
        fixture.add("민수", "지영")
        fixture.walkIn("참가자")
        fun update(name: String) =
            fixture.reservationOperations.update(fixture.staff, 1, name, LocalTime.of(22, 0))

        codeOf { update("지영") } shouldBe TexholErrorCode.DUPLICATE_NICKNAME
        codeOf { update("참가자") } shouldBe TexholErrorCode.DUPLICATE_NICKNAME
        update("민수")

        fixture.reservations.first().arrivalTime shouldBe "22:00"
    }

    "참가했거나 취소한 예약은 수정할 수 없다" {
        val fixture = ReservationFixture()
        fixture.add("민수", "지영")
        fixture.checkIn(1)
        fixture.reservationOperations.cancel(fixture.staff, 2)
        fun update(id: Long, name: String) =
            fixture.reservationOperations.update(fixture.staff, id, name, LocalTime.of(22, 0))

        codeOf { update(1, "민수") } shouldBe TexholErrorCode.RESERVATION_NOT_WAITING
        codeOf { update(2, "지영") } shouldBe TexholErrorCode.RESERVATION_NOT_WAITING
    }

    "표기만 고친 닉네임은 반영하고 거부한 입력은 표기를 바꾸지 않는다" {
        val fixture = ReservationFixture()
        fixture.add("robin")

        fixture.reservationOperations.update(fixture.staff, 1, "Robin", null)
        fixture.add("ROBIN").rejected.single().reason shouldBe NicknameRejection.ALREADY_WAITING

        fixture.reservations.single().player.nickname shouldBe "Robin"
    }

    "참가 등록하면 대기에서 빠지고 바인이 하나 생긴다" {
        val fixture = ReservationFixture()
        fixture.add("민수")

        val entry = fixture.checkIn(1).entry

        entry.fromReservation shouldBe true
        entry.buyIns.single().amount shouldBe 50000
        fixture.reservations.single().status shouldBe ReservationStatus.REGISTERED
        codeOf { fixture.checkIn(1) } shouldBe TexholErrorCode.ALREADY_JOINED
        codeOf { fixture.reservationOperations.cancel(fixture.staff, 1) } shouldBe
            TexholErrorCode.RESERVATION_NOT_WAITING
    }

    "취소한 예약은 참가 등록할 수 없고 다시 취소해도 성공한다" {
        val fixture = ReservationFixture()
        fixture.add("민수")
        fixture.reservationOperations.cancel(fixture.staff, 1)
        fixture.reservationOperations.cancel(fixture.staff, 1)

        codeOf { fixture.checkIn(1) } shouldBe TexholErrorCode.RESERVATION_NOT_WAITING
    }

    "현장 참가는 대기 예약을 참가 처리하고 같은 닉네임은 한 번만 받는다" {
        val fixture = ReservationFixture()
        fixture.add("민수")

        val result = fixture.walkIn("민수", "지영", "지영")

        result.added.map { it.nickname to it.fromReservation }.toSet() shouldBe
            setOf("민수" to true, "지영" to false)
        result.rejected.single().reason shouldBe NicknameRejection.ALREADY_ENTERED
        fixture.reservations.single().status shouldBe ReservationStatus.REGISTERED
    }

    "종료한 게임에는 참가·리바이·아웃을 기록할 수 없다" {
        val fixture = ReservationFixture()
        fixture.add("민수")
        fixture.walkIn("지영")
        fixture.session.changeStatus(GameSessionStatus.CLOSED, byOwner = false)
        val operations = fixture.entryOperations

        codeOf { fixture.walkIn("새손님") } shouldBe TexholErrorCode.GAME_SESSION_CLOSED
        codeOf { fixture.checkIn(1) } shouldBe TexholErrorCode.GAME_SESSION_CLOSED
        codeOf { operations.addRebuy(fixture.staff, "r", 1, PaymentMethod.CASH, 0, false) } shouldBe
            TexholErrorCode.GAME_SESSION_CLOSED
        codeOf { operations.setOut(fixture.staff, 1, true) } shouldBe TexholErrorCode.GAME_SESSION_CLOSED
    }

    "게임 종류의 리바이 한도를 넘으면 확인을 요구한다" {
        val fixture = ReservationFixture()
        fixture.walkIn("지영")
        fun rebuy(allow: Boolean) =
            fixture.entryOperations.addRebuy(fixture.staff, "r", 1, PaymentMethod.POINTS, 30000, allow)

        rebuy(false).entry.rebuyCount shouldBe 1
        codeOf { rebuy(false) } shouldBe TexholErrorCode.REBUY_LIMIT_EXCEEDED
        rebuy(true).entry.rebuyCount shouldBe 2
    }

    "다른 매장의 게임에는 접근할 수 없다" {
        val fixture = ReservationFixture()
        fixture.walkIn("지영")

        codeOf { fixture.entryOperations.setOut(fixture.otherStore, 1, true) } shouldBe TexholErrorCode.NOT_FOUND
        codeOf { fixture.reservationOperations.add(fixture.otherStore, "q", 1, listOf("a"), null) } shouldBe
            TexholErrorCode.NOT_FOUND
    }
})
