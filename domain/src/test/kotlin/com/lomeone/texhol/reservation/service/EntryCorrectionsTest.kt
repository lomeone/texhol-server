package com.lomeone.texhol.reservation.service

import com.lomeone.texhol.common.TexholErrorCode
import com.lomeone.texhol.common.TexholException
import com.lomeone.texhol.correction.CorrectionAction
import com.lomeone.texhol.game.entity.GameSessionStatus
import com.lomeone.texhol.game.entity.PaymentMethod
import com.lomeone.texhol.reservation.entity.ReservationStatus
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.time.LocalDate
import java.time.LocalTime

class EntryCorrectionsTest : StringSpec({
    fun ReservationFixture.walkIn(vararg names: String) =
        entryOperations.addWalkIns(staff, "w", session.id, names.toList(), PaymentMethod.CASH, 50000)

    fun codeOf(block: () -> Unit) = shouldThrow<TexholException> { block() }.code

    "결제를 고치면 이력에 전후 값이 남고 같은 값을 다시 보내면 남지 않는다" {
        val fixture = ReservationFixture()
        val buyInId = fixture.walkIn("민수").added.single().buyIns.single().id
        fun update() = fixture.entryCorrections.updateBuyIn(fixture.staff, buyInId, PaymentMethod.CARD, 40000)

        update().entry.buyIns.single().let { it.paymentMethod to it.amount } shouldBe (PaymentMethod.CARD to 40000)
        update()

        fixture.corrections.single().let { listOf(it.action, it.accountId, it.beforeValue, it.afterValue) } shouldBe
            listOf(
                CorrectionAction.UPDATE_BUY_IN, fixture.staff.accountId,
                "type=INITIAL, method=CASH, amount=50000", "type=INITIAL, method=CARD, amount=40000"
            )
    }

    "리바이만 지울 수 있다" {
        val fixture = ReservationFixture()
        val entry = fixture.walkIn("민수").added.single()
        val rebuy = fixture.entryOperations.addRebuy(fixture.staff, "r", entry.id, PaymentMethod.CASH, 30000, false)
            .entry.buyIns.last()

        codeOf { fixture.entryCorrections.deleteRebuy(fixture.staff, entry.buyIns.single().id) } shouldBe
            TexholErrorCode.INVALID_INPUT
        fixture.entryCorrections.deleteRebuy(fixture.staff, rebuy.id).entry.rebuyCount shouldBe 0
        codeOf { fixture.entryCorrections.deleteRebuy(fixture.staff, rebuy.id) } shouldBe TexholErrorCode.NOT_FOUND
    }

    "예약에서 온 참가를 취소하면 예약이 원래 번호와 도착 시간으로 대기에 돌아온다" {
        val fixture = ReservationFixture()
        fixture.reservationOperations.add(fixture.staff, "a", fixture.session.id, listOf("민수"), LocalTime.of(21, 0))
        val entry = fixture.entryOperations.checkIn(fixture.staff, "c", 1, PaymentMethod.CASH, 50000).entry

        fixture.entryCorrections.cancelEntry(fixture.staff, entry.id)

        fixture.entries shouldBe emptyList()
        fixture.reservations.single().let { Triple(it.status, it.number, it.arrivalTime) } shouldBe
            Triple(ReservationStatus.WAITING, 1, "21:00")
        fixture.corrections.single().action shouldBe CorrectionAction.CANCEL_ENTRY
    }

    "닉네임 수정은 다른 참가자·대기 예약과 겹치면 거부하고 연결된 예약도 함께 고친다" {
        val fixture = ReservationFixture()
        fixture.reservationOperations.add(fixture.staff, "a", fixture.session.id, listOf("민수", "대기"), null)
        val entry = fixture.entryOperations.checkIn(fixture.staff, "c", 1, PaymentMethod.CASH, 0).entry
        fixture.walkIn("지영")
        fun rename(name: String) = fixture.entryCorrections.renameEntry(fixture.staff, entry.id, name)

        codeOf { rename("지영") } shouldBe TexholErrorCode.DUPLICATE_NICKNAME
        codeOf { rename("대기") } shouldBe TexholErrorCode.DUPLICATE_NICKNAME
        rename("민호").entry.nickname shouldBe "민호"

        fixture.reservations.first().player.nickname shouldBe "민호"
    }

    "스태프는 지난 영업일의 기록을 고칠 수 없고 점장은 할 수 있다" {
        val fixture = ReservationFixture(businessDate = LocalDate.of(2026, 12, 29))
        val entry = fixture.entryOperations
            .addWalkIns(fixture.owner, "w", fixture.session.id, listOf("민수"), PaymentMethod.CASH, 50000).added.single()
        val buyInId = entry.buyIns.single().id
        val corrections = fixture.entryCorrections

        codeOf { corrections.updateBuyIn(fixture.staff, buyInId, PaymentMethod.CARD, 1) } shouldBe TexholErrorCode.FORBIDDEN
        codeOf { corrections.cancelEntry(fixture.staff, entry.id) } shouldBe TexholErrorCode.FORBIDDEN
        codeOf { corrections.renameEntry(fixture.staff, entry.id, "x") } shouldBe TexholErrorCode.FORBIDDEN
        corrections.updateBuyIn(fixture.owner, buyInId, PaymentMethod.CARD, 1).entry.buyIns.single().amount shouldBe 1
    }

    "종료한 게임은 재개한 뒤에 고친다" {
        val fixture = ReservationFixture()
        val entry = fixture.walkIn("민수").added.single()
        fixture.session.changeStatus(GameSessionStatus.CLOSED, byOwner = false)
        val corrections = fixture.entryCorrections

        codeOf { corrections.updateBuyIn(fixture.staff, entry.buyIns.single().id, PaymentMethod.CARD, 1) } shouldBe
            TexholErrorCode.GAME_SESSION_CLOSED
        codeOf { corrections.cancelEntry(fixture.staff, entry.id) } shouldBe TexholErrorCode.GAME_SESSION_CLOSED
        codeOf { corrections.renameEntry(fixture.staff, entry.id, "x") } shouldBe TexholErrorCode.GAME_SESSION_CLOSED
    }
})
