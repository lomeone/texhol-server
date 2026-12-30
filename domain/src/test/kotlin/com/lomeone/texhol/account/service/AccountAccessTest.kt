package com.lomeone.texhol.account.service

import com.lomeone.texhol.account.entity.Account
import com.lomeone.texhol.account.entity.AccountRole
import com.lomeone.texhol.account.entity.AccountSession
import com.lomeone.texhol.account.repository.AccountRepository
import com.lomeone.texhol.account.repository.AccountSessionRepository
import com.lomeone.texhol.common.TexholErrorCode
import com.lomeone.texhol.common.TexholException
import com.lomeone.texhol.store.entity.Store
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import java.time.Clock
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Optional

class AccountAccessTest : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerLeaf

    val sessionRepository = mockk<AccountSessionRepository>()
    val accountRepository = mockk<AccountRepository>()
    val clock = Clock.fixed(Instant.parse("2026-12-30T12:00:00Z"), ZoneId.of("Asia/Seoul"))
    val now = LocalDateTime.now(clock)
    val store = Store("매장", "서울 관악구", null, "https://example.com/a.png")

    Given("로그인 세션이 있을 때") {
        val account = Account(store, "staff1", "직원", "hash", AccountRole.STAFF)
        val authenticate = Authenticate(sessionRepository, clock)

        When("11시간 전에 로그인한 토큰이면") {
            val session = AccountSession(account, SessionToken.hash("token"), now.minusHours(11))
            every { sessionRepository.findByTokenHash(SessionToken.hash("token")) } returns session

            Then("인증되고 만료가 지금부터 12시간으로 늘어난다") {
                authenticate("token").shouldNotBeNull().role shouldBe AccountRole.STAFF
                session.expiresAt shouldBe now.plusHours(12)
            }
        }

        When("12시간 동안 쓰지 않은 토큰이면") {
            every { sessionRepository.findByTokenHash(any()) } returns
                AccountSession(account, SessionToken.hash("token"), now.minusHours(12))

            Then("인증되지 않는다") {
                authenticate("token").shouldBeNull()
            }
        }

        When("계정이 비활성이면") {
            account.deactivate()
            every { sessionRepository.findByTokenHash(any()) } returns
                AccountSession(account, SessionToken.hash("token"), now)

            Then("인증되지 않는다") {
                authenticate("token").shouldBeNull()
            }
        }
    }

    Given("계정을 비활성화할 때") {
        val setAccountActive = SetAccountActive(accountRepository, sessionRepository)
        val staff = Account(store, "staff1", "직원", "hash", AccountRole.STAFF)
        val owner = Account(store, "owner1", "점장", "hash", AccountRole.OWNER)
        every { accountRepository.findById(1L) } returns Optional.of(staff)
        every { accountRepository.findById(2L) } returns Optional.of(owner)
        every { sessionRepository.deleteByAccount(any()) } just runs

        When("자기 매장의 스태프면") {
            setAccountActive(SetAccountActiveCommand(store.id, 1L, false))

            Then("비활성이 되고 기존 로그인이 지워진다") {
                staff.active shouldBe false
                verify { sessionRepository.deleteByAccount(staff) }
            }
        }

        When("다른 매장의 계정이면") {
            val exception = shouldThrow<TexholException> {
                setAccountActive(SetAccountActiveCommand(store.id + 1, 1L, false))
            }

            Then("NOT_FOUND로 거부한다") {
                exception.code shouldBe TexholErrorCode.NOT_FOUND
                staff.active shouldBe true
            }
        }

        When("점장 계정이면") {
            val exception = shouldThrow<TexholException> {
                setAccountActive(SetAccountActiveCommand(store.id, 2L, false))
            }

            Then("거부한다") {
                exception.code shouldBe TexholErrorCode.FORBIDDEN
                owner.active shouldBe true
            }
        }
    }
})
