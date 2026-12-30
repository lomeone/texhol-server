package com.lomeone.texhol.config

import com.lomeone.texhol.account.service.BootstrapOwner
import com.lomeone.texhol.account.service.BootstrapOwnerCommand
import com.lomeone.texhol.common.TexholException
import io.github.oshai.kotlinlogging.KotlinLogging
import org.springframework.boot.ApplicationArguments
import org.springframework.boot.ApplicationRunner
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Configuration

@ConfigurationProperties("texhol.bootstrap-owner")
data class OwnerBootstrapProperties(
    val storeId: Long? = null,
    val loginId: String? = null,
    val name: String = "점장",
    val password: String? = null
)

/**
 * 매장의 첫 점장 계정을 환경 변수로 만든다(1차는 서비스 운영자 화면이 없다, D-101).
 * 값이 없거나 그 매장에 점장이 이미 있으면 아무것도 하지 않는다.
 */
@Configuration
@EnableConfigurationProperties(OwnerBootstrapProperties::class)
class OwnerBootstrap(
    private val properties: OwnerBootstrapProperties,
    private val bootstrapOwner: BootstrapOwner
) : ApplicationRunner {
    private val logger = KotlinLogging.logger {}

    override fun run(args: ApplicationArguments) {
        val storeId = properties.storeId ?: return
        val loginId = properties.loginId?.ifBlank { null } ?: return
        val password = properties.password?.ifBlank { null } ?: return
        // 매장 하나의 설정 실수로 서버 전체가 멈추지 않게 남기고 넘어간다.
        try {
            bootstrapOwner(BootstrapOwnerCommand(storeId, loginId, properties.name, password))
        } catch (e: TexholException) {
            logger.error { "Owner bootstrap failed: storeId=$storeId, code=${e.code}, detail=${e.detail.details}" }
        }
    }
}
