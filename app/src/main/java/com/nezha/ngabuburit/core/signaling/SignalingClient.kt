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
    fun join(roomId: Long, peerId: Long) {
        close()
        val request = Request.Builder().url(BuildConfig.WS_URL).build()
        socket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                webSocket.send(JSONObject().put("type", "join")
                    .put("room", roomId.toString()).put("peer", peerId.toString()).toString())
            }
            override fun onMessage(webSocket: WebSocket, text: String) {
                runCatching { onEvent?.invoke(JSONObject(text)) }
            }
        })
    }
    fun send(type: String, extra: JSONObject = JSONObject()) {
        socket?.send(extra.put("type", type).toString())
    }
    fun close() { socket?.close(1000, null); socket = null }
}
