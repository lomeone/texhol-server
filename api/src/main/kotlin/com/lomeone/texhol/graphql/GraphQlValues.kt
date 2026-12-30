package com.lomeone.texhol.graphql

import com.lomeone.texhol.common.TexholErrorCode
import com.lomeone.texhol.common.TexholException
import com.lomeone.texhol.common.invalidInput
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

private val SEOUL: ZoneId = ZoneId.of("Asia/Seoul")

/** 숫자가 아닌 ID는 없는 대상과 같다. */
fun String.toId(): Long = toLongOrNull() ?: throw TexholException(TexholErrorCode.NOT_FOUND)

/** 한국 시간으로 저장한 값을 `+09:00`이 붙은 문자열로 내보낸다. */
fun LocalDateTime.toGraphQL(): String =
    atZone(SEOUL).toOffsetDateTime().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)

private val TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
private val TIME_FORMAT = Regex("\\d{2}:\\d{2}")
private val DATE_FORMAT = Regex("\\d{4}-\\d{2}-\\d{2}")

fun LocalTime.toGraphQL(): String = format(TIME)

/** "HH:mm". 아니면 [field]의 `INVALID_INPUT`. */
fun String.toTime(field: String): LocalTime = parse(field, TIME_FORMAT) { LocalTime.parse(it, TIME) }

/** "YYYY-MM-DD". 아니면 [field]의 `INVALID_INPUT`. */
fun String.toDate(field: String): LocalDate = parse(field, DATE_FORMAT, LocalDate::parse)

private fun <T> String.parse(field: String, format: Regex, parser: (String) -> T): T {
    if (!format.matches(this)) throw invalidInput(field)
    return try {
        parser(this)
    } catch (e: DateTimeParseException) {
        throw invalidInput(field)
    }
}
