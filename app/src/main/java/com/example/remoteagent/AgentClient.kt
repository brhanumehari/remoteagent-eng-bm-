package com.example.remoteagent

import android.os.Build
import android.util.Log
import com.google.gson.Gson
import com.google.gson.JsonObject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import java.util.concurrent.TimeUnit
import kotlin.math.min

/**
 * AgentClient: WebSocket communication layer
 * Handles JSON text frames for commands and binary frames for media
 * Implements reconnection with exponential backoff (1s, 2s, 4s, 8s, max 32s)
 */
class AgentClient(
    private val serverIp: String,
    private val serverPort: Int,
    private val callback: Callback
) : WebSocketListener() {

    private val client = OkHttpClient.Builder()
        .readTimeout(0, TimeUnit.MILLISECONDS) // No timeout for persistent connection
        .build()

    private var webSocket: WebSocket? = null
    private val gson = Gson()
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private var reconnectAttempt = 0
    private var isConnecting = false
    private var shouldReconnect = true

    companion object {
        private const val TAG = "AgentClient"
        private const val BASE_RECONNECT_DELAY = 1000L // 1 second
        private const val MAX_RECONNECT_DELAY = 32000L // 32 seconds
    }

    interface Callback {
        fun onConnected()
        fun onDisconnected()
        fun onError(error: String)
        fun onCommandReceived(command: String, data: Map<String, Any>)
    }

    /**
     * Connect to the WebSocket server
     */
    fun connect() {
        if (isConnecting || webSocket != null) return

        isConnecting = true
        shouldReconnect = true
        reconnectAttempt = 0

        Log.d(TAG, "Connecting to ws://$serverIp:$serverPort")

        val request = Request.Builder()
            .url("ws://$serverIp:$serverPort")
            .build()

        webSocket = client.newWebSocket(request, this)
    }

    /**
     * Disconnect from the server (no reconnect)
     */
    fun disconnect() {
        shouldReconnect = false
        webSocket?.close(1000, "Client disconnect")
        webSocket = null
        isConnecting = false
    }

    /**
     * Send hello message with device info
     */
    suspend fun sendHello() {
        val message = JsonObject().apply {
            addProperty("type", "hello")
            add("data", JsonObject().apply {
                addProperty("device_id", android.provider.Settings.Secure.getString(
                    android.app.Application().contentResolver,
                    android.provider.Settings.Secure.ANDROID_ID
                ))
                addProperty("model", Build.MODEL)
                addProperty("manufacturer", Build.MANUFACTURER)
                addProperty("android_version", Build.VERSION.RELEASE)
            })
        }
        sendTextFrame(message.toString())
    }

    /**
     * Send pong response to ping
     */
    fun sendPong() {
        val message = JsonObject().apply {
            addProperty("type", "pong")
        }
        sendTextFrame(message.toString())
    }

    /**
     * Send sensor/data collection results
     */
    suspend fun sendSensorData(dataType: String, data: Any) {
        val message = JsonObject().apply {
            addProperty("type", "sensor_data")
            addProperty("data_type", dataType)
            addProperty("data", gson.toJsonTree(data))
        }
        sendTextFrame(message.toString())
    }

    /**
     * Send error message to server
     */
    fun sendError(error: String) {
        val message = JsonObject().apply {
            addProperty("type", "error")
            addProperty("message", error)
        }
        sendTextFrame(message.toString())
    }

    /**
     * Send media frame (video JPEG or audio PCM)
     * @param frameType 0x01 for JPEG video, 0x02 for PCM audio
     * @param data Raw bytes (JPEG data or PCM samples)
     */
    fun sendMediaFrame(frameType: Byte, data: ByteArray) {
        val payload = ByteArray(1 + data.size)
        payload[0] = frameType
        System.arraycopy(data, 0, payload, 1, data.size)
        sendBinaryFrame(payload)
    }

    /**
     * Send "stream_stopped" message when media capture ends
     */
    fun sendStreamStopped() {
        val message = JsonObject().apply {
            addProperty("type", "stream_stopped")
        }
        sendTextFrame(message.toString())
    }

    private fun sendTextFrame(message: String) {
        scope.launch {
            val ws = webSocket
            if (ws != null) {
                try {
                    ws.send(message)
                    Log.d(TAG, "Sent: $message")
                } catch (e: Exception) {
                    Log.e(TAG, "Error sending text frame", e)
                }
            } else {
                Log.w(TAG, "WebSocket not connected, dropping message: $message")
            }
        }
    }

    private fun sendBinaryFrame(payload: ByteArray) {
        scope.launch {
            val ws = webSocket
            if (ws != null) {
                try {
                    ws.send(ByteString.of(*payload))
                    Log.d(TAG, "Sent binary frame: ${payload.size} bytes")
                } catch (e: Exception) {
                    Log.e(TAG, "Error sending binary frame", e)
                }
            }
        }
    }

    // WebSocketListener overrides

    override fun onOpen(webSocket: WebSocket, response: okhttp3.Response) {
        Log.d(TAG, "WebSocket opened")
        isConnecting = false
        reconnectAttempt = 0
        callback.onConnected()
    }

    override fun onMessage(webSocket: WebSocket, text: String) {
        Log.d(TAG, "Received text: $text")

        try {
            val json = gson.fromJson(text, JsonObject::class.java)
            val type = json.get("type")?.asString ?: return

            when (type) {
                "ping" -> {
                    // Respond to ping with pong
                    sendPong()
                }
                "command" -> {
                    val command = json.get("command")?.asString ?: return
                    @Suppress("UNCHECKED_CAST")
                    val data = gson.fromJson(json.getAsJsonObject("data"), Map::class.java)
                        as Map<String, Any>? ?: emptyMap()
                    callback.onCommandReceived(command, data)
                }
                else -> {
                    Log.w(TAG, "Unknown message type: $type")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing message", e)
        }
    }

    override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
        // Binary frames from server would be handled here if needed
        Log.d(TAG, "Received binary frame: ${bytes.size} bytes")
    }

    override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
        Log.d(TAG, "WebSocket closing: code=$code reason=$reason")
        webSocket.close(1000, null)
    }

    override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
        Log.d(TAG, "WebSocket closed: code=$code reason=$reason")
        this.webSocket = null
        isConnecting = false
        callback.onDisconnected()

        if (shouldReconnect && code != 1000) {
            scheduleReconnect()
        }
    }

    override fun onFailure(webSocket: WebSocket, t: Throwable, response: okhttp3.Response?) {
        Log.e(TAG, "WebSocket failure", t)
        this.webSocket = null
        isConnecting = false
        callback.onError(t.message ?: "Unknown error")

        if (shouldReconnect) {
            scheduleReconnect()
        }
    }

    private fun scheduleReconnect() {
        // Exponential backoff with jitter
        val delayMs = min(BASE_RECONNECT_DELAY * (1L shl reconnectAttempt), MAX_RECONNECT_DELAY)
        reconnectAttempt++

        Log.d(TAG, "Scheduling reconnect in ${delayMs}ms (attempt $reconnectAttempt)")

        scope.launch {
            delay(delayMs)
            if (shouldReconnect) {
                connect()
            }
        }
    }
}
