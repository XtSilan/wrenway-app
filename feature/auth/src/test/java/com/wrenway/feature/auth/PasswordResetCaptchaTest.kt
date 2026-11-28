package com.wrenway.feature.auth

import com.wrenway.core.auth.CaptchaChallenge
import com.wrenway.core.auth.CaptchaCoordinator
import com.wrenway.core.auth.CaptchaRetry
import com.wrenway.core.network.ApiException
import com.wrenway.core.network.CaptchaConfigDto
import com.wrenway.core.network.CaptchaPayload
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/**
 * Regression tests for the password reset flow: the control plane rejects a
 * replayed Geetest lot_number, so verify and reset must not share one payload.
 */
class PasswordResetCaptchaTest {

    private val firstPayload = CaptchaPayload("lot-1", "output-1", "pass-1", "1000")
    private val secondPayload = CaptchaPayload("lot-2", "output-2", "pass-2", "2000")

    @Test
    fun `verification and reset each obtain their own captcha payload`() = runBlocking {
        val coordinator = CaptchaCoordinator()
        val retry = CaptchaRetry(coordinator) {
            CaptchaConfigDto(enabled = true, captchaId = "captcha-id")
        }
        val seen = mutableListOf<CaptchaPayload?>()

        val job = launch(Dispatchers.Default) {
            resetPasswordWithFreshCaptcha(
                retry = retry,
                email = "user@example.com",
                code = "123456",
                newPassword = "new-password",
                verify = { _, _, captcha ->
                    seen += captcha
                    if (captcha == null) throw captchaRequired()
                    "reset-token"
                },
                reset = { _, token, _, captcha ->
                    assertEquals("reset-token", token)
                    seen += captcha
                    if (captcha == null) throw captchaRequired()
                },
            )
        }

        awaitChallenge(coordinator)
        coordinator.complete(firstPayload)
        awaitChallenge(coordinator)
        coordinator.complete(secondPayload)
        job.join()

        assertEquals(listOf(null, firstPayload, null, secondPayload), seen)
        assertNotEquals(seen[1], seen[3])
    }

    @Test
    fun `reset needs no second challenge when the server does not ask for one`() = runBlocking {
        val coordinator = CaptchaCoordinator()
        val retry = CaptchaRetry(coordinator) {
            CaptchaConfigDto(enabled = true, captchaId = "captcha-id")
        }
        val seen = mutableListOf<CaptchaPayload?>()

        val job = launch(Dispatchers.Default) {
            resetPasswordWithFreshCaptcha(
                retry = retry,
                email = "user@example.com",
                code = "123456",
                newPassword = "new-password",
                verify = { _, _, captcha ->
                    seen += captcha
                    if (captcha == null) throw captchaRequired()
                    "reset-token"
                },
                reset = { _, token, _, captcha ->
                    assertEquals("reset-token", token)
                    seen += captcha
                },
            )
        }

        awaitChallenge(coordinator)
        coordinator.complete(firstPayload)
        withTimeout(5_000) { job.join() }

        assertEquals(listOf(null, firstPayload, null), seen)
    }

    private fun captchaRequired(): ApiException = ApiException(
        statusCode = 428,
        code = null,
        message = "captcha required",
        captchaRequired = true,
        scene = "password_reset",
    )

    private suspend fun awaitChallenge(coordinator: CaptchaCoordinator): CaptchaChallenge =
        withTimeout(5_000) {
            while (coordinator.challenge.value == null) delay(10)
            coordinator.challenge.value!!
        }
}
