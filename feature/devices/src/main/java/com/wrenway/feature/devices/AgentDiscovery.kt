package com.wrenway.feature.devices

import android.os.SystemClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import org.json.JSONObject
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetSocketAddress
import java.net.SocketTimeoutException
import kotlin.concurrent.thread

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
class AgentDiscoveryClient {
    fun listen(): Flow<List<DiscoveredAgent>> = callbackFlow {
        val socket = DatagramSocket(null).apply {
            reuseAddress = true
            bind(InetSocketAddress(DiscoveryPort))
            soTimeout = 1000
        }
        val seen = LinkedHashMap<String, Pair<DiscoveredAgent, Long>>()
        val worker = thread(name = "wrenway-agent-discovery", isDaemon = true) {
            while (!socket.isClosed) {
                try {
                    val buffer = ByteArray(2048)
                    val packet = DatagramPacket(buffer, buffer.size)
                    socket.receive(packet)
                    val agent = parse(packet) ?: continue
                    seen[agent.sessionId] = agent to SystemClock.elapsedRealtime()
                    trySend(currentAgents(seen))
                } catch (_: SocketTimeoutException) {
                    trySend(currentAgents(seen))
                } catch (_: Exception) {
                    if (socket.isClosed) break
                }
            }
        }
        awaitClose {
            socket.close()
            worker.interrupt()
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

    private fun parse(packet: DatagramPacket): DiscoveredAgent? {
        return runCatching {
            val payload = String(packet.data, 0, packet.length)
            val json = JSONObject(payload)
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
