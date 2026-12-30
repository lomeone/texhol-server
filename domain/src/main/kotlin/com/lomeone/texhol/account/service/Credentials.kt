package com.lomeone.texhol.account.service

import com.lomeone.texhol.common.TexholErrorCode
import com.lomeone.texhol.common.TexholException

object Credentials {
    const val MIN_PASSWORD_LENGTH = 8

    /** BCrypt는 72바이트까지만 쓴다. */
    const val MAX_PASSWORD_BYTES = 72

    private val LOGIN_ID = Regex("[a-z0-9._-]{3,50}")

    fun normalizeLoginId(loginId: String): String = loginId.trim().lowercase()

    fun isLoginIdFormat(loginId: String): Boolean = LOGIN_ID.matches(loginId)

    fun isTooLong(password: String): Boolean = password.toByteArray().size > MAX_PASSWORD_BYTES

    fun requireValid(loginId: String, password: String) {
        if (!isLoginIdFormat(loginId)) {
            throw TexholException(TexholErrorCode.INVALID_INPUT, mapOf("field" to "loginId"))
        }
        if (password.length < MIN_PASSWORD_LENGTH || isTooLong(password)) {
            throw TexholException(TexholErrorCode.INVALID_INPUT, mapOf("field" to "password"))
        }
    }
}
