package com.lomeone.texhol.account.service

import com.lomeone.texhol.account.repository.AccountSessionRepository
import com.lomeone.texhol.common.TexholTransactional
import org.springframework.stereotype.Service

@Service
class Logout(
    private val accountSessionRepository: AccountSessionRepository
) {
    @TexholTransactional
    operator fun invoke(token: String) {
        accountSessionRepository.deleteByTokenHash(SessionToken.hash(token))
    }
}
