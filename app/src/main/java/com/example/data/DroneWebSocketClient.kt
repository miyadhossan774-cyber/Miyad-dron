package com.example.data

import android.os.SystemClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.net.URI
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

/**
 * Real OkHttp WebSocket transport streaming ESP32 flight packets at 50Hz (every 20ms).
 * Wire format: T:<throttle>,Y:<yaw>,P:<pitch>,R:<roll>,A:<arm>
 */
class DroneWebSocketClient(
    private val packetProvider: () -> FlightPacket,
    private val onStatusChanged: (ConnectionStatus, String?) -> Unit,
    private val onLinkLost: (reason: String) -> Unit,
    private val onTelemetryStats: (txRateHz: Int, packetsSent: Long) -> Unit,
    private val onInboundMessage: (String) -> Unit,
) {
    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .writeTimeout(2, TimeUnit.SECONDS)
        .pingInterval(5, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .build()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeSocket = AtomicReference<WebSocket?>(null)
    private val totalSent = AtomicLong(0L)
    private var txLoopJob: Job? = null
    @Volatile private var userInitiatedDisconnect = false

    fun connect(rawEndpoint: String) {
        val url = normalizeWebSocketUrl(rawEndpoint)
        if (url == null) {
            onStatusChanged(ConnectionStatus.DISCONNECTED, "Invalid IP:port (use e.g. 192.168.4.1:81)")
            return
        }

        // Tear down any existing socket before opening a new one.
        closeSocketInternal(isUserAction = true)
        userInitiatedDisconnect = false
        totalSent.set(0L)
        onTelemetryStats(0, 0L)
        onStatusChanged(ConnectionStatus.CONNECTING, null)

        val request = try {
            Request.Builder().url(url).build()
        } catch (e: IllegalArgumentException) {
            onStatusChanged(ConnectionStatus.DISCONNECTED, "Invalid URL: ${e.message ?: url}")
            return
        }

        val listener = object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                if (activeSocket.get() !== webSocket) return
                onStatusChanged(ConnectionStatus.CONNECTED, null)
                startTxLoop(webSocket)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                if (activeSocket.get() !== webSocket) return
                onInboundMessage(text.take(64))
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(1000, null)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (activeSocket.compareAndSet(webSocket, null)) {
                    stopTxLoop()
                    val errorMsg = if (userInitiatedDisconnect) null else "Connection closed ($code)"
                    onStatusChanged(ConnectionStatus.DISCONNECTED, errorMsg)
                    if (!userInitiatedDisconnect) {
                        onLinkLost(errorMsg ?: "Socket closed")
                    }
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (activeSocket.compareAndSet(webSocket, null)) {
                    stopTxLoop()
                    val detail = t.message?.take(48)?.ifBlank { null } ?: t.javaClass.simpleName
                    onStatusChanged(ConnectionStatus.DISCONNECTED, "Link error: $detail")
                    if (!userInitiatedDisconnect) {
                        onLinkLost("Link error: $detail")
                    }
                }
            }
        }

        val socket = okHttpClient.newWebSocket(request, listener)
        activeSocket.set(socket)
    }

    fun disconnect() {
        sendImmediateStop()
        closeSocketInternal(isUserAction = true)
        onStatusChanged(ConnectionStatus.DISCONNECTED, null)
    }

    /**
     * Immediately sends a zero-throttle disarmed packet on the active WebSocket.
     */
    fun sendImmediateStop(): Boolean {
        val socket = activeSocket.get() ?: return false
        val zeroPayload = FlightPacket.SafeZero.formatWirePayload()
        val sent = socket.send(zeroPayload)
        if (sent) {
            totalSent.incrementAndGet()
        }
        return sent
    }

    fun sendCommand(command: String): Boolean {
        val socket = activeSocket.get() ?: return false
        return socket.send(command)
    }

    fun shutdown() {
        sendImmediateStop()
        closeSocketInternal(isUserAction = true)
        scope.cancel()
        okHttpClient.dispatcher.executorService.shutdown()
    }

    private fun startTxLoop(webSocket: WebSocket) {
        stopTxLoop()
        txLoopJob = scope.launch {
            var windowStartMs = SystemClock.elapsedRealtime()
            var windowCount = 0
            var nextTickMs = SystemClock.elapsedRealtime()

            while (isActive && activeSocket.get() === webSocket) {
                val payload = packetProvider().formatWirePayload()
                if (webSocket.send(payload)) {
                    totalSent.incrementAndGet()
                    windowCount++
                }

                val nowMs = SystemClock.elapsedRealtime()
                val elapsedWindow = nowMs - windowStartMs
                if (elapsedWindow >= 1000L) {
                    val hz = ((windowCount * 1000L) / elapsedWindow).toInt().coerceIn(0, 60)
                    onTelemetryStats(hz, totalSent.get())
                    windowStartMs = nowMs
                    windowCount = 0
                }

                nextTickMs += TX_INTERVAL_MS
                val sleepMs = nextTickMs - SystemClock.elapsedRealtime()
                if (sleepMs > 0L) {
                    delay(sleepMs)
                } else {
                    // Re-sync clock if coroutine lagged behind more than one frame.
                    nextTickMs = SystemClock.elapsedRealtime()
                    delay(1L)
                }
            }
        }
    }

    private fun stopTxLoop() {
        txLoopJob?.cancel()
        txLoopJob = null
        onTelemetryStats(0, totalSent.get())
    }

    private fun closeSocketInternal(isUserAction: Boolean) {
        userInitiatedDisconnect = isUserAction
        val old = activeSocket.getAndSet(null)
        stopTxLoop()
        old?.close(1000, if (isUserAction) "Client disconnect" else "Reset")
    }

    companion object {
        const val TX_INTERVAL_MS = 20L // 50 Hz

        fun normalizeWebSocketUrl(raw: String): String? {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return null

            val candidate = when {
                trimmed.startsWith("ws://", ignoreCase = true) ||
                    trimmed.startsWith("wss://", ignoreCase = true) -> trimmed
                trimmed.startsWith("http://", ignoreCase = true) ->
                    "ws://" + trimmed.removePrefix("http://").removePrefix("HTTP://")
                trimmed.startsWith("https://", ignoreCase = true) ->
                    "wss://" + trimmed.removePrefix("https://").removePrefix("HTTPS://")
                else -> "ws://$trimmed"
            }

            return try {
                val uri = URI(candidate)
                val host = uri.host ?: return null
                val scheme = uri.scheme?.lowercase() ?: return null
                if (scheme != "ws" && scheme != "wss") return null
                val port = if (uri.port > 0) uri.port else 81
                val path = uri.rawPath.orEmpty()
                "$scheme://$host:$port$path"
            } catch (_: Exception) {
                null
            }
        }
    }
}
