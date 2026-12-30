package com.lomeone.texhol.common

/** 손님 닉네임의 입력 규칙. */
object Nickname {
    const val MAX_LENGTH = 20
    const val MAX_PER_REQUEST = 50

    /** 이보다 긴 값은 닉네임을 넣으려던 것이 아니라고 보고 요청 전체를 거부한다. */
    private const val MAX_INPUT_LENGTH = 200

    fun normalize(raw: String): String =
        raw.map { if (it.isISOControl()) ' ' else it }.joinToString("").trim()

    fun rejectionOf(nickname: String): NicknameRejection? = when {
        nickname.isEmpty() -> NicknameRejection.BLANK
        nickname.codePointCount(0, nickname.length) > MAX_LENGTH -> NicknameRejection.TOO_LONG
        else -> null
    }

    /** 한 명짜리 입력. 틀리면 [field]의 `INVALID_INPUT`. */
    fun require(raw: String, field: String = "nickname"): String =
        normalize(raw).also { if (rejectionOf(it) != null) throw invalidInput(field) }

    fun checkBatch(raws: List<String>) {
        if (raws.size !in 1..MAX_PER_REQUEST || raws.any { it.length > MAX_INPUT_LENGTH }) {
            throw invalidInput("nicknames")
        }
    }
}

enum class NicknameRejection { BLANK, TOO_LONG, ALREADY_WAITING, ALREADY_ENTERED }
