package com.lomeone.texhol.account.service

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

object SessionToken {
    private val random = SecureRandom()

    fun generate(): String =
        ByteArray(32).also(random::nextBytes).let { Base64.getUrlEncoder().withoutPadding().encodeToString(it) }

    fun hash(token: String): String =
        MessageDigest.getInstance("SHA-256").digest(token.toByteArray()).joinToString("") { "%02x".format(it) }
}
