package com.wrenway.core.auth

import com.wrenway.core.network.CaptchaPayload
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Bridges a suspended authentication call and the Compose Geetest dialog.
 * The network layer reports HTTP 428, the view model calls [request], and the
 * dialog finishes it with [complete] once the user passes verification.
 */
data class CaptchaChallenge(
    val scene: String,
    val captchaId: String,
    internal val result: CompletableDeferred<CaptchaPayload?>,
)

class CaptchaCoordinator {
    private val _challenge = MutableStateFlow<CaptchaChallenge?>(null)
    val challenge: StateFlow<CaptchaChallenge?> = _challenge.asStateFlow()

    suspend fun request(scene: String, captchaId: String): CaptchaPayload? {
        // A newer challenge replaces a stale one; never leave the old caller
        // suspended forever.
        _challenge.value?.result?.complete(null)
        val deferred = CompletableDeferred<CaptchaPayload?>()
        val pending = CaptchaChallenge(scene, captchaId, deferred)
        _challenge.value = pending
        return try {
            withTimeoutOrNull(180_000) { deferred.await() }
        } finally {
            if (_challenge.value === pending) {
                _challenge.value = null
            }
        }
    }

    fun complete(payload: CaptchaPayload?) {
        val current = _challenge.value ?: return
        _challenge.value = null
        current.result.complete(payload)
    }
}
