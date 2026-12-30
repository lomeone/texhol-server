package com.lomeone.texhol.config

import com.lomeone.texhol.account.service.PurgeLoginData
import org.springframework.context.annotation.Configuration
import org.springframework.scheduling.annotation.EnableScheduling
import org.springframework.scheduling.annotation.Scheduled

@Configuration
@EnableScheduling
class LoginDataPurgeSchedule(
    private val purgeLoginData: PurgeLoginData
) {
    @Scheduled(initialDelayString = "PT1M", fixedDelayString = "PT1H")
    fun purge() {
        purgeLoginData()
    }
}
