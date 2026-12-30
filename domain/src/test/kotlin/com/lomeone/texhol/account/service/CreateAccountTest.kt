package com.lomeone.texhol.account.service

import com.lomeone.texhol.account.entity.Account
import com.lomeone.texhol.account.entity.AccountRole
import com.lomeone.texhol.account.repository.AccountRepository
import com.lomeone.texhol.common.TexholErrorCode
import com.lomeone.texhol.common.TexholException
import com.lomeone.texhol.store.entity.Store
import com.lomeone.texhol.store.repository.StoreRepository
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import org.springframework.dao.DataIntegrityViolationException
import java.util.Optional

class CreateAccountTest : StringSpec({
    val accountRepository = mockk<AccountRepository>()
    val storeRepository = mockk<StoreRepository>()
    val hasher = mockk<PasswordHasher>()
    val createAccount = CreateAccount(accountRepository, storeRepository, hasher)
    val command = CreateAccountCommand(1L, "staff1", "직원", "password123", AccountRole.STAFF)

    every { storeRepository.findById(1L) } returns
        Optional.of(Store("매장", "서울 관악구", null, "https://example.com/a.png"))
    every { hasher.hash(any()) } returns "hash"

    "동시에 같은 아이디를 만들어 유니크 키에 걸려도 DUPLICATE_LOGIN_ID다" {
        every { accountRepository.existsByLoginId("staff1") } returns false
        every { accountRepository.save(any<Account>()) } throws DataIntegrityViolationException("duplicate")

        shouldThrow<TexholException> { createAccount(command) }.code shouldBe TexholErrorCode.DUPLICATE_LOGIN_ID
    }
})
