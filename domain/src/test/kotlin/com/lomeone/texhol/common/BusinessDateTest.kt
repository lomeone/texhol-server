package com.lomeone.texhol.common

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class BusinessDateTest : StringSpec({
    "06:00 전은 전날, 06:00부터 당일이다" {
        BusinessDate.of(LocalDateTime.parse("2026-12-31T05:59:59")) shouldBe LocalDate.parse("2026-12-30")
        BusinessDate.of(LocalDateTime.parse("2026-12-31T06:00:00")) shouldBe LocalDate.parse("2026-12-31")
        BusinessDate.of(LocalDateTime.parse("2027-01-01T00:30:00")) shouldBe LocalDate.parse("2026-12-31")
    }

    "영업일 안에서 00:30은 21:00 뒤다" {
        listOf("00:30", "21:00", "06:00", "05:59").map(LocalTime::parse).sortedBy(BusinessDate::orderOf)
            .map { it.toString() } shouldBe listOf("06:00", "21:00", "00:30", "05:59")
    }
})
