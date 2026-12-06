package com.wrenway.feature.devices

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.SystemClock
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import org.json.JSONObject
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.StandardProtocolFamily
import java.net.StandardSocketOptions
import java.nio.ByteBuffer
import java.nio.channels.DatagramChannel
import java.nio.channels.SelectionKey
import java.nio.channels.Selector
import kotlin.concurrent.thread

private const val DiscoveryTag = "WrenwayDiscovery"

data class DiscoveredAgent(
    val sessionId: String,
    val name: String,
    val platform: String,
    val mode: String,
    val agentVersion: String,
)

/**
 * Listens for the Agent's unauthenticated LAN advertisement on UDP 42811.
 * The advertisement contains a pairing session id, never the pairing code.
 */
class AgentDiscoveryClient(private val context: Context) {
    fun listen(): Flow<List<DiscoveredAgent>> = callbackFlow {
        // Some Wi-Fi drivers drop broadcast/multicast frames unless the app
        // holds a multicast lock; without it the Agent is invisible even when
        // the UDP advertisement reaches the phone.
        val wifi = context.applicationContext
            .getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val multicastLock = runCatching {
            wifi?.createMulticastLock("wrenway-agent-discovery")?.apply {
                setReferenceCounted(false)
                acquire()
            }
        }.onFailure { Log.w(DiscoveryTag, "multicast lock failed", it) }.getOrNull()
        val connectivity = context.applicationContext
            .getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        // Android binds app sockets to the default network. When the phone is
        // on a LAN Wi-Fi without internet it keeps mobile data as the default,
        // so the discovery socket never sees packets arriving on wlan0. Create
        // the socket while the process is bound to the Wi-Fi network, then
        // unbind so API calls continue using the normal default network.
        val wifiNetwork = connectivity?.allNetworks?.firstOrNull { network ->
            val caps = connectivity.getNetworkCapabilities(network) ?: return@firstOrNull false
            if (!caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return@firstOrNull false
            val link = connectivity.getLinkProperties(network)
            Log.d(DiscoveryTag, "wifi candidate net=$network iface=${link?.interfaceName} addrs=${link?.linkAddresses}")
            link?.interfaceName == "wlan0"
        }
        val boundToWifi = wifiNetwork != null && runCatching {
            connectivity?.bindProcessToNetwork(wifiNetwork) == true
        }.getOrDefault(false)
        Log.d(DiscoveryTag, "wifiNetwork=$wifiNetwork bound=$boundToWifi")
        val channel = try {
            // DatagramSocket is IPv6 dual-stack on Android and can silently
            // drop the Agent's IPv4 broadcast. A DatagramChannel explicitly
            // opened with StandardProtocolFamily.INET is IPv4-only.
            DatagramChannel.open(StandardProtocolFamily.INET).apply {
                setOption(StandardSocketOptions.SO_REUSEADDR, true)
                setOption(StandardSocketOptions.SO_BROADCAST, true)
                bind(InetSocketAddress(InetAddress.getByName("0.0.0.0"), DiscoveryPort))
                configureBlocking(false)
            }
        } catch (error: Exception) {
            Log.w(DiscoveryTag, "bind UDP $DiscoveryPort failed", error)
            if (boundToWifi) {
                runCatching { connectivity?.bindProcessToNetwork(null) }
            }
            multicastLock?.release()
            close(error)
            return@callbackFlow
        }
        // The socket keeps the Wi-Fi binding it was created with, but the rest
        // of the process must go back to the normal default network so pairing
        // API calls still use mobile data when the LAN Wi-Fi has no internet.
        if (boundToWifi) {
            runCatching { connectivity?.bindProcessToNetwork(null) }
        }
        Log.d(DiscoveryTag, "listening on ${channel.localAddress}")
        val selector = Selector.open()
        channel.register(selector, SelectionKey.OP_READ)
        val seen = LinkedHashMap<String, Pair<DiscoveredAgent, Long>>()
        val worker = thread(name = "wrenway-agent-discovery", isDaemon = true) {
            val buffer = ByteBuffer.allocate(2048)
            while (channel.isOpen) {
                try {
                    if (selector.select(1000) > 0) {
                        selector.selectedKeys().clear()
                        buffer.clear()
                        val sender = channel.receive(buffer) ?: continue
                        Log.d(DiscoveryTag, "packet ${buffer.position()} from $sender")
                        buffer.flip()
                        val data = ByteArray(buffer.remaining())
                        buffer.get(data)
                        val agent = parse(data) ?: continue
                        Log.d(DiscoveryTag, "found ${agent.sessionId} from $sender")
                        seen[agent.sessionId] = agent to SystemClock.elapsedRealtime()
                    }
                    trySend(currentAgents(seen))
                } catch (error: Exception) {
                    if (!channel.isOpen) break
                    Log.w(DiscoveryTag, "receive failed", error)
                }
            }
        }
        awaitClose {
            channel.close()
            selector.close()
            worker.interrupt()
            multicastLock?.release()
        }
    }.flowOn(Dispatchers.IO)

    private fun currentAgents(
        seen: LinkedHashMap<String, Pair<DiscoveredAgent, Long>>,
    ): List<DiscoveredAgent> {
        val now = SystemClock.elapsedRealtime()
        val iterator = seen.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            if (now - entry.value.second > STALE_MILLIS) {
                iterator.remove()
            }
        }
        return seen.values.map { it.first }.sortedBy { it.name }
    }

    private fun parse(data: ByteArray): DiscoveredAgent? {
        return runCatching {
            val json = JSONObject(String(data, Charsets.UTF_8))
            if (json.optString("magic") != "wrenway-agent") return@runCatching null
            val session = json.optString("session").trim()
            if (session.isEmpty()) return@runCatching null
            DiscoveredAgent(
                sessionId = session,
                name = json.optString("name").ifBlank { "Wrenway Agent" },
                platform = json.optString("platform").ifBlank { "windows" },
                mode = json.optString("mode").ifBlank { "code" },
                agentVersion = json.optString("agent_version"),
            )
        }.getOrNull()
    }

    companion object {
        const val DiscoveryPort = 42811
        private const val STALE_MILLIS = 6_000L
    }
}

fun parsePairingPayload(raw: String): Pair<String, String>? {
    val uri = runCatching { android.net.Uri.parse(raw) }.getOrNull() ?: return null
    if (uri.scheme != "wrenway" || uri.host != "pair") return null
    val session = uri.getQueryParameter("s") ?: uri.getQueryParameter("session")
    val secret = uri.getQueryParameter("k") ?: uri.getQueryParameter("secret")
    if (session.isNullOrBlank() || secret.isNullOrBlank()) return null
    return session to secret
}

fun parseLoginPayload(raw: String): Pair<String, String>? {
    val uri = runCatching { android.net.Uri.parse(raw) }.getOrNull() ?: return null
    if (uri.scheme != "wrenway" || uri.host != "login") return null
    val id = uri.getQueryParameter("id")
    val secret = uri.getQueryParameter("secret")
    if (id.isNullOrBlank() || secret.isNullOrBlank()) return null
    return id to secret
}
