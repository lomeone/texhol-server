package com.lomeone.texhol.config

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.data.auditing.DateTimeProvider
import java.time.Clock
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Optional

@Configuration
class ClockConfig {
    /** 영업일과 만료 시각은 서버 위치와 상관없이 한국 시간으로 계산한다. */
    @Bean
    fun clock(): Clock = Clock.system(ZoneId.of("Asia/Seoul"))

    /** 생성·수정 일시도 같은 시계를 쓴다. JVM 기본 시간대(컨테이너는 UTC)에 맡기지 않는다. */
    @Bean
    fun auditDateTimeProvider(clock: Clock): DateTimeProvider =
        DateTimeProvider { Optional.of(LocalDateTime.now(clock)) }
}
