package com.nezha.ngabuburit.core.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import com.nezha.ngabuburit.core.signaling.SignalingClient
import com.nezha.ngabuburit.data.model.IceResponse
import dagger.hilt.android.qualifiers.ApplicationContext
import org.json.JSONArray
import org.json.JSONObject
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.DataChannel
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpReceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Audio WebRTC mesh antar pembicara room. Signaling lewat WebSocket VPS,
 * STUN/TURN Cloudflare dari /api/ice (kredensial TURN berumur pendek).
 * Mic hanya hidup bila host/pembicara menghidupkannya; pendengar menerima saja.
 */
@Singleton class VoiceEngine @Inject constructor(
    @ApplicationContext private val context: Context,
    private val signaling: SignalingClient
) {
    var onSpeaking: ((Long?) -> Unit)? = null
    var onError: ((String) -> Unit)? = null

    private var factory: PeerConnectionFactory? = null
    private var audioSource: AudioSource? = null
    private var localTrack: AudioTrack? = null
    private val peers = ConcurrentHashMap<String, PeerConnection>()
    private val pendingIce = ConcurrentHashMap<String, MutableList<IceCandidate>>()
    private var iceServers: List<PeerConnection.IceServer> =
        listOf(PeerConnection.IceServer.builder("stun:stun.cloudflare.com:3478").createIceServer())
    private var myId: Long = 0
    private var micOn = false
    private var statsThread: Thread? = null
    @Volatile private var running = false

    fun setIce(response: IceResponse) {
        val parsed = response.ice_servers.mapNotNull { server ->
            val urls = when (val u = server.urls) {
                is String -> listOf(u)
                is List<*> -> u.filterIsInstance<String>()
                else -> emptyList()
            }
            if (urls.isEmpty()) null else {
                val builder = PeerConnection.IceServer.builder(urls)
                server.username?.let { builder.setUsername(it) }
                server.credential?.let { builder.setPassword(it) }
                builder.createIceServer()
            }
        }
        if (parsed.isNotEmpty()) iceServers = parsed
    }

    fun start(myId: Long) {
        this.myId = myId
        if (factory != null) return
        runCatching {
            PeerConnectionFactory.initialize(
                PeerConnectionFactory.InitializationOptions.builder(context)
                    .setEnableInternalTracer(false).createInitializationOptions())
            factory = PeerConnectionFactory.builder().createPeerConnectionFactory()
            val constraints = MediaConstraints().apply {
                mandatory.add(MediaConstraints.KeyValuePair("googEchoCancellation", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("googNoiseSuppression", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("googAutoGainControl", "true"))
            }
            audioSource = factory!!.createAudioSource(constraints)
            localTrack = factory!!.createAudioTrack("ngabuburit-audio", audioSource)
            localTrack?.setEnabled(false)
            requestAudioFocus()
            running = true
            startStats()
        }.onFailure {
            io.sentry.Sentry.captureException(it)
            onError?.invoke("Audio gagal disiapkan")
        }
    }

    fun setMic(on: Boolean) {
        micOn = on
        localTrack?.setEnabled(on)
        if (!on) onSpeaking?.invoke(null)
    }

    /** Event signaling: joined/peers, peer-joined, offer, answer, ice, peer-left. */
    fun onSignal(event: JSONObject) {
        when (event.optString("type")) {
            "joined" -> {
                val arr: JSONArray = event.optJSONArray("peers") ?: JSONArray()
                for (i in 0 until arr.length()) {
                    val peer = arr.optString(i)
                    if (peer.isNotBlank() && peer != myId.toString()) createPeer(peer, offer = true)
                }
            }
            "peer-joined" -> Unit // peer baru yang membuat offer ke kita
            "offer" -> {
                val from = event.optString("from")
                val pc = createPeer(from, offer = false) ?: return
                val sdp = SessionDescription(SessionDescription.Type.OFFER, event.optString("sdp"))
                pc.setRemoteDescription(setObserver {
                    flushIce(from, pc)
                    pc.createAnswer(sdpObserver { answer ->
                        if (answer != null) pc.setLocalDescription(setObserver {
                            signaling.send("answer", JSONObject()
                                .put("to", from).put("sdp", answer.description))
                        }, answer)
                    }, MediaConstraints())
                }, sdp)
            }
            "answer" -> {
                val from = event.optString("from")
                val pc = peers[from] ?: return
                pc.setRemoteDescription(setObserver { flushIce(from, pc) },
                    SessionDescription(SessionDescription.Type.ANSWER, event.optString("sdp")))
            }
            "ice" -> {
                val from = event.optString("from")
                val candidate = IceCandidate(
                    event.optString("sdpMid"), event.optInt("sdpMLineIndex"),
                    event.optString("candidate"))
                val pc = peers[from]
                if (pc == null || pc.remoteDescription == null) {
                    pendingIce.getOrPut(from) { mutableListOf() }.add(candidate)
                } else pc.addIceCandidate(candidate)
            }
            "peer-left" -> closePeer(event.optString("peer"))
        }
    }

    private fun flushIce(peer: String, pc: PeerConnection) {
        pendingIce.remove(peer)?.forEach { pc.addIceCandidate(it) }
    }

    private fun createPeer(peer: String, offer: Boolean): PeerConnection? {
        peers[peer]?.let { return it }
        val f = factory ?: return null
        val config = PeerConnection.RTCConfiguration(iceServers).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
        }
        val pc = f.createPeerConnection(config, object : PeerConnection.Observer {
            override fun onIceCandidate(candidate: IceCandidate) {
                signaling.send("ice", JSONObject().put("to", peer)
                    .put("sdpMid", candidate.sdpMid)
                    .put("sdpMLineIndex", candidate.sdpMLineIndex)
                    .put("candidate", candidate.sdp))
            }
            override fun onAddTrack(receiver: RtpReceiver, streams: Array<out MediaStream>) {
                (receiver.track() as? AudioTrack)?.setEnabled(true)
            }
            override fun onIceConnectionChange(state: PeerConnection.IceConnectionState) {
                if (state == PeerConnection.IceConnectionState.FAILED) {
                    onError?.invoke("Koneksi suara ke peserta gagal")
                }
            }
            override fun onSignalingChange(state: PeerConnection.SignalingState) {}
            override fun onIceConnectionReceivingChange(receiving: Boolean) {}
            override fun onIceGatheringChange(state: PeerConnection.IceGatheringState) {}
            override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>) {}
            override fun onAddStream(stream: MediaStream) {
                stream.audioTracks.forEach { it.setEnabled(true) }
            }
            override fun onRemoveStream(stream: MediaStream) {}
            override fun onDataChannel(channel: DataChannel) {}
            override fun onRenegotiationNeeded() {}
        }) ?: return null
        localTrack?.let { pc.addTrack(it, listOf("ngabuburit-stream")) }
        peers[peer] = pc
        if (offer) {
            val constraints = MediaConstraints().apply {
                mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            }
            pc.createOffer(sdpObserver { sdp ->
                if (sdp != null) pc.setLocalDescription(setObserver {
                    signaling.send("offer", JSONObject()
                        .put("to", peer).put("sdp", sdp.description))
                }, sdp)
            }, constraints)
        }
        return pc
    }

    private fun startStats() {
        statsThread = Thread {
            while (running) {
                try { Thread.sleep(600) } catch (_: InterruptedException) { break }
                if (!running) break
                // Level mic sendiri dari statistik outbound; remote dari inbound.
                var loudest: Long? = null
                var loudestLevel = 0.08
                peers.forEach { (peer, pc) ->
                    pc.getStats { report ->
                        report.statsMap.values.forEach { stat ->
                            val level = (stat.members["audioLevel"] as? Number)?.toDouble()
                            if (level != null && level > loudestLevel) {
                                loudestLevel = level
                                loudest = if (stat.type == "outbound-rtp") myId
                                    else peer.toLongOrNull()
                            }
                        }
                    }
                }
                if (micOn && peers.isEmpty()) loudest = myId
                onSpeaking?.invoke(loudest)
                loudest?.let {
                    signaling.send("speaking", JSONObject().put("speaking", true))
                }
            }
        }.apply { isDaemon = true; start() }
    }

    private fun closePeer(peer: String) {
        peers.remove(peer)?.close()
        pendingIce.remove(peer)
    }

    fun stop() {
        running = false
        statsThread?.interrupt(); statsThread = null
        peers.keys.toList().forEach { closePeer(it) }
        localTrack?.dispose(); localTrack = null
        audioSource?.dispose(); audioSource = null
        factory?.dispose(); factory = null
        micOn = false
    }

    private fun requestAudioFocus() {
        val manager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        manager.mode = AudioManager.MODE_IN_COMMUNICATION
        manager.isSpeakerphoneOn = true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
            manager.requestAudioFocus(
                AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                    .setAudioAttributes(attrs).build())
        }
    }

    private class SimpleSdpObserver(
        private val onSdp: ((SessionDescription?) -> Unit)? = null,
        private val onSet: (() -> Unit)? = null
    ) : SdpObserver {
        override fun onCreateSuccess(sdp: SessionDescription?) { onSdp?.invoke(sdp) }
        override fun onSetSuccess() { onSet?.invoke() }
        override fun onCreateFailure(error: String?) {}
        override fun onSetFailure(error: String?) {}
    }

    private fun sdpObserver(onSdp: (SessionDescription?) -> Unit) =
        SimpleSdpObserver(onSdp = onSdp)

    private fun setObserver(onSet: () -> Unit) = SimpleSdpObserver(onSet = onSet)
}
