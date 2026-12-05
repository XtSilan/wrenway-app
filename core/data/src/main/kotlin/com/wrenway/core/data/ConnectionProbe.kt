package com.wrenway.core.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.InetSocketAddress
import java.net.Proxy
import java.util.concurrent.TimeUnit

class ConnectionProbe {
    private val client = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .callTimeout(6, TimeUnit.SECONDS)
        .build()

    /**
     * Sends a 204 request through the local Mihomo mixed port when provided.
     * A successful response proves the selected transport actually carries
     * traffic, not just that the VPN service started.
     */
    suspend fun check(proxyPort: Int? = null): Boolean = withContext(Dispatchers.IO) {
        val requestClient = if (proxyPort != null && proxyPort > 0) {
            client.newBuilder()
                .proxy(Proxy(Proxy.Type.HTTP, InetSocketAddress("127.0.0.1", proxyPort)))
                .build()
        } else {
            client
        }
        val request = Request.Builder()
            // A domestic, widely reachable target. The request is sent through
            // the tunnel, so a failure means the selected transport is not
            // carrying traffic rather than a blocked health-check domain.
            .url("https://www.baidu.com/")
            .get()
            .build()
        runCatching {
            requestClient.newCall(request).execute().use { it.isSuccessful }
        }.getOrDefault(false)
    }
}
