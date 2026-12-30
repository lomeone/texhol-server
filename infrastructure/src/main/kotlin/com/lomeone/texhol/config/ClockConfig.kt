package com.lomeone.texhol.config

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import java.time.Clock
import java.time.ZoneId

@Configuration
class ClockConfig {
    /** 영업일과 만료 시각은 서버 위치와 상관없이 한국 시간으로 계산한다. */
    @Bean
    fun clock(): Clock = Clock.system(ZoneId.of("Asia/Seoul"))
}
