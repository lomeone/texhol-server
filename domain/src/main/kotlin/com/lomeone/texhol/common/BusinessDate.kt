package com.lomeone.texhol.common

import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** 새벽까지 이어지는 영업을 하나로 묶는 날짜. 한국 시간 [BOUNDARY] 전은 전날이다(D-111). */
object BusinessDate {
    val BOUNDARY: LocalTime = LocalTime.of(6, 0)

    fun today(clock: Clock): LocalDate = of(LocalDateTime.now(clock))

    fun of(dateTime: LocalDateTime): LocalDate =
        dateTime.toLocalDate().let { if (dateTime.toLocalTime() < BOUNDARY) it.minusDays(1) else it }

    /** 영업일 안의 시간순 정렬 키. 00:30은 21:00 뒤에 온다. */
    fun orderOf(time: LocalTime): Int = Math.floorMod(time.toSecondOfDay() - BOUNDARY.toSecondOfDay(), SECONDS_PER_DAY)

    private const val SECONDS_PER_DAY = 24 * 60 * 60
}
