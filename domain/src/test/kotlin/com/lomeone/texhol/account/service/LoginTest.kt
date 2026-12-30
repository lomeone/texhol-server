package com.lomeone.texhol.account.service

import com.lomeone.texhol.account.entity.Account
import com.lomeone.texhol.account.entity.AccountRole
import com.lomeone.texhol.account.entity.AccountSession
import com.lomeone.texhol.account.entity.LoginAttempt
import com.lomeone.texhol.account.repository.AccountRepository
import com.lomeone.texhol.account.repository.AccountSessionRepository
import com.lomeone.texhol.account.repository.LoginAttemptRepository
import com.lomeone.texhol.store.entity.Store
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.slot
import io.mockk.verify
import java.time.Clock
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Optional

class LoginTest : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerLeaf

    val accountRepository = mockk<AccountRepository>()
    val sessionRepository = mockk<AccountSessionRepository>()
    val attemptRepository = mockk<LoginAttemptRepository>()
    val hasher = object : PasswordHasher {
        override fun hash(password: String) = "hashed:$password"
        override fun matches(password: String, hash: String) = hash == "hashed:$password"
    }
    val clock = Clock.fixed(Instant.parse("2026-12-30T12:00:00Z"), ZoneId.of("Asia/Seoul"))
    val recorder = LoginRecorder(accountRepository, sessionRepository, attemptRepository, clock)
    val login = Login(recorder, hasher)

    val store = Store("매장", "서울 관악구", null, "https://example.com/a.png")
    val account = Account(store, "staff1", "직원", "hashed:password123", AccountRole.STAFF)
    val attempt = LoginAttempt("staff1")
    val saved = slot<AccountSession>()

    every { attemptRepository.ensureExists(any(), any()) } just runs
    every { attemptRepository.findById(any()) } returns Optional.of(attempt)
    every { attemptRepository.findByLoginId(any()) } returns attempt
    every { accountRepository.findByLoginId("staff1") } returns account
    every { sessionRepository.save(capture(saved)) } answers { firstArg() }

    Given("올바른 비밀번호일 때") {
        When("대문자와 공백이 섞인 아이디로 로그인하면") {
            val result = login(LoginCommand(" Staff1 ", "password123"))

            Then("토큰 해시만 저장한 12시간짜리 세션이 생긴다") {
                val success = result.shouldBeInstanceOf<LoginResult.Success>()
                saved.captured.tokenHash shouldBe SessionToken.hash(success.token)
                success.expiresAt.toString() shouldBe "2026-12-31T09:00"
            }
        }
    }

    Given("틀린 비밀번호일 때") {
        When("4번까지 시도하면") {
            val results = (1..4).map { login(LoginCommand("staff1", "wrong")) }

            Then("모두 실패이고 잠기지 않는다") {
                results.all { it == LoginResult.Failed } shouldBe true
            }
        }

        When("5번 시도한 뒤 올바른 비밀번호를 넣으면") {
            val results = (1..5).map { login(LoginCommand("staff1", "wrong")) }
            val after = login(LoginCommand("staff1", "password123"))

            Then("5번째부터 잠기고 올바른 비밀번호도 거부한다") {
                results.last() shouldBe LoginResult.Locked
                after shouldBe LoginResult.Locked
                verify(exactly = 0) { sessionRepository.save(any()) }
            }
        }
    }

    Given("없는 아이디일 때") {
        every { accountRepository.findByLoginId("nobody") } returns null

        When("5번 시도하면") {
            val results = (1..5).map { login(LoginCommand("nobody", "password123")) }

            Then("있는 아이디와 똑같이 실패하다가 잠긴다") {
                results.take(4).all { it == LoginResult.Failed } shouldBe true
                results.last() shouldBe LoginResult.Locked
            }
        }
    }

    Given("해시를 비교하는 사이에 다른 요청이 계정을 잠갔을 때") {
        val lockingHasher = object : PasswordHasher by hasher {
            override fun matches(password: String, hash: String): Boolean {
                repeat(LoginAttempt.MAX_FAILURES) { attempt.fail(LocalDateTime.now(clock)) }
                return true
            }
        }

        When("올바른 비밀번호로 로그인하면") {
            val result = Login(recorder, lockingHasher)(LoginCommand("staff1", "password123"))

            Then("세션을 만들지 않고 거부한다") {
                result shouldBe LoginResult.Locked
                verify(exactly = 0) { sessionRepository.save(any()) }
            }
        }
    }

    Given("비활성 계정일 때") {
        account.deactivate()

        When("올바른 비밀번호로 로그인하면") {
            val result = login(LoginCommand("staff1", "password123"))

            Then("실패한다") {
                result shouldBe LoginResult.Failed
            }
        }
    }
})
