package com.nezha.ngabuburit.core.signaling
import com.nezha.ngabuburit.BuildConfig
import okhttp3.*
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton
/** Klien WebSocket signaling WebRTC ke VPS. STUN/TURN Cloudflare dari /api/ice. */
@Singleton class SignalingClient @Inject constructor(private val client: OkHttpClient) {
    private var socket: WebSocket? = null
    var onEvent: ((JSONObject) -> Unit)? = null
    var onFailure: ((Throwable) -> Unit)? = null
    private var roomId: Long = 0
    private var peerId: Long = 0
    private var closedByUser = false
    private var retries = 0
    fun join(roomId: Long, peerId: Long) {
        this.roomId = roomId; this.peerId = peerId; closedByUser = false; retries = 0
        connect()
    }
    private fun connect() {
        socket?.close(1000, null)
        val request = Request.Builder().url(BuildConfig.WS_URL).build()
        socket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                retries = 0
                webSocket.send(JSONObject().put("type", "join")
                    .put("room", roomId.toString()).put("peer", peerId.toString()).toString())
            }
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                io.sentry.Sentry.captureException(t)
                onFailure?.invoke(t)
                // Sambung ulang terbatas selama masih di room.
                if (!closedByUser && retries < 5) {
                    retries++
                    Thread { Thread.sleep(2000L * retries); if (!closedByUser) connect() }.start()
                }
            }
            override fun onMessage(webSocket: WebSocket, text: String) {
                runCatching { onEvent?.invoke(JSONObject(text)) }
            }
        })
    }
    fun send(type: String, extra: JSONObject = JSONObject()) {
        socket?.send(extra.put("type", type).toString())
    }
    fun close() { closedByUser = true; socket?.close(1000, null); socket = null }
}
