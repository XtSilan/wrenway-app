package com.wrenway.core.auth

import com.wrenway.core.network.ApiException
import com.wrenway.core.network.CaptchaConfigDto
import com.wrenway.core.network.CaptchaPayload

/**
 * Runs one authentication call and, when the control plane answers 428, shows
 * the Geetest dialog and retries once with the collected payload.
 *
 * A captcha payload is single-use on the server (replay guard by lot_number),
 * so every server call that may require verification must go through its own
 * [run]. Do not wrap two calls in one [run].
 */
class CaptchaRetry(
    private val coordinator: CaptchaCoordinator,
    private val loadConfig: suspend () -> CaptchaConfigDto?,
) {
    suspend fun <T> run(block: suspend (CaptchaPayload?) -> T): T {
        return try {
            block(null)
        } catch (error: ApiException) {
            if (!error.captchaRequired) throw error
            val config = loadConfig()
            if (config == null || !config.enabled || config.captchaId.isBlank()) {
                throw IllegalStateException("行为验证未配置，请联系管理员")
            }
            val payload = coordinator.request(error.scene.orEmpty(), config.captchaId)
                ?: throw IllegalStateException("已取消行为验证")
            block(payload)
        }
    }
}
