package com.wrenway.core.data

import com.wrenway.core.model.IpInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.InetSocketAddress
import java.net.Proxy
import java.util.Locale
import java.util.concurrent.TimeUnit

class IpInfoRepository {
    private val json = Json { ignoreUnknownKeys = true }

    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .callTimeout(12, TimeUnit.SECONDS)
        .build()

    /**
     * Queries the public egress IP. When a local proxy port is given the request is sent
     * through the mihomo mixed listener, so the result reflects the tunnel egress.
     */
    suspend fun fetch(proxyPort: Int? = null): IpInfo = withContext(Dispatchers.IO) {
        val requestClient = if (proxyPort != null && proxyPort > 0) {
            client.newBuilder()
                .proxy(Proxy(Proxy.Type.HTTP, InetSocketAddress("127.0.0.1", proxyPort)))
                .build()
        } else {
            client
        }

        val request = Request.Builder()
            .url("https://api.ip.sb/geoip")
            .header("User-Agent", "Wrenway/2.0.1 (Android)")
            .get()
            .build()

        requestClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                error("IP 查询失败 (${response.code})")
            }

            val payload = json.decodeFromString(
                IpSbResponse.serializer(),
                response.body?.string().orEmpty(),
            )
            if (payload.ip.isBlank()) {
                error("IP 查询失败")
            }

            val localizedCountry = runCatching {
                Locale("", payload.countryCode).getDisplayCountry(Locale.getDefault())
            }.getOrNull()?.takeIf { it.isNotBlank() } ?: payload.country

            val location = listOf(localizedCountry, payload.region, payload.city)
                .filter { it.isNotBlank() }
                .distinct()
                .joinToString(" · ")

            IpInfo(
                ip = payload.ip,
                countryCode = payload.countryCode,
                country = payload.country,
                isp = payload.isp.ifBlank { payload.organization },
                location = location,
            )
        }
    }
}

@Serializable
private data class IpSbResponse(
    val ip: String = "",
    @SerialName("country_code") val countryCode: String = "",
    val country: String = "",
    val isp: String = "",
    val organization: String = "",
    val region: String = "",
    val city: String = "",
)
