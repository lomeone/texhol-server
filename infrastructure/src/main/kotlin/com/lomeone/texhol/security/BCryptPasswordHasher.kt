package com.lomeone.texhol.security

import com.lomeone.texhol.account.service.PasswordHasher
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import org.springframework.stereotype.Component

@Component
class BCryptPasswordHasher : PasswordHasher {
    private val encoder = BCryptPasswordEncoder()

    override fun hash(password: String): String = checkNotNull(encoder.encode(password))

    override fun matches(password: String, hash: String): Boolean = encoder.matches(password, hash)
}
