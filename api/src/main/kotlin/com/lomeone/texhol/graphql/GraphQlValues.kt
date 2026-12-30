package com.lomeone.texhol.graphql

import com.lomeone.texhol.common.TexholErrorCode
import com.lomeone.texhol.common.TexholException
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val SEOUL: ZoneId = ZoneId.of("Asia/Seoul")

/** 숫자가 아닌 ID는 없는 대상과 같다. */
fun String.toId(): Long = toLongOrNull() ?: throw TexholException(TexholErrorCode.NOT_FOUND)

/** 한국 시간으로 저장한 값을 `+09:00`이 붙은 문자열로 내보낸다. */
fun LocalDateTime.toGraphQL(): String =
    atZone(SEOUL).toOffsetDateTime().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)
