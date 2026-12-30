package com.nezha.ngabuburit.ui.room
import android.Manifest
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.MotionEvent
import android.view.ViewGroup
import android.widget.ImageView
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.transition.ChangeBounds
import androidx.transition.ChangeTransform
import androidx.transition.AutoTransition
import androidx.transition.TransitionManager
import androidx.transition.TransitionSet
import com.nezha.ngabuburit.R
import com.nezha.ngabuburit.core.animation.Anim
import com.nezha.ngabuburit.core.animation.giftFloat
import com.nezha.ngabuburit.core.animation.ringPulse
import com.nezha.ngabuburit.core.animation.rotateTo
import com.nezha.ngabuburit.core.animation.shimmer
import com.nezha.ngabuburit.core.animation.waveRings
import com.nezha.ngabuburit.core.signaling.SignalingClient
import com.nezha.ngabuburit.core.voice.VoiceEngine
import com.nezha.ngabuburit.data.model.Member
import com.nezha.ngabuburit.data.Repository
import com.nezha.ngabuburit.data.model.RoomDetailResponse
import com.nezha.ngabuburit.databinding.FragmentRoomBinding
import com.nezha.ngabuburit.ui.common.AppToast
import com.nezha.ngabuburit.ui.common.UiState
import com.nezha.ngabuburit.ui.room.component.AvatarColors
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import org.json.JSONObject
import javax.inject.Inject
import kotlin.random.Random

@AndroidEntryPoint class RoomFragment : Fragment() {
    @Inject lateinit var signaling: SignalingClient
    @Inject lateinit var repo: Repository
    @Inject lateinit var voice: VoiceEngine
    private var _binding: FragmentRoomBinding? = null
    private val binding get() = _binding!!
    private val viewModel: RoomViewModel by viewModels()
    private val roomId get() = requireArguments().getLong("roomId")
    private var myId: Long? = null
    private var hostId: Long? = null
    private var hostRingAnim: AnimatorSet? = null
    private var shimmerAnim: ObjectAnimator? = null
    private var micPulse: ObjectAnimator? = null
    private var hostWaveAnim: AnimatorSet? = null
    private var miniWaveAnim: AnimatorSet? = null
    private var focusChat = false
    private var chatAtBottom = true
    private var lastChatCount = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sharedElementEnterTransition = TransitionSet().apply {
            addTransition(ChangeBounds()); addTransition(ChangeTransform()); duration = 380
        }
    }
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View {
        _binding = FragmentRoomBinding.inflate(inflater, container, false); return binding.root
    }
    override fun onViewCreated(view: View, state: Bundle?) {
        binding.headerAvatar.transitionName = "room-avatar-$roomId"
        binding.title.transitionName = "room-title-$roomId"
        val seats = SeatAdapter { member, position ->
            val detail = (viewModel.room.value as? UiState.Success)?.data
            val iAmHost = myId != null && myId == detail?.room?.host?.id
            when {
                member == null && position > 0 -> {
                    if (iAmHost) {
                        openMembers()
                    } else {
                        val raised = !viewModel.handRaised.value
                        viewModel.toggleHand()
                        updateHandButton(raised)
                        viewModel.hand(roomId, raised, position.toLong())
                        signaling.send("hand", JSONObject().put("raised", raised))
                        AppToast.show(binding.root,
                            if (raised) "Kursi $position diminta, menunggu host" else "Tangan diturunkan")
                    }
                }
                member != null && iAmHost && member.id != myId -> openMemberAction(member)
                member != null -> openMembers()
            }
        }
        binding.seatGrid.layoutManager = GridLayoutManager(requireContext(), 5)
        binding.seatGrid.adapter = seats
        val chat = ChatAdapter()
        binding.chatList.layoutManager = LinearLayoutManager(requireContext())
        binding.chatList.adapter = chat
        binding.back.setOnClickListener { Anim.press(it); parentFragmentManager.popBackStack() }
        binding.share.setOnClickListener {
            Anim.press(it)
            val title = binding.title.text.toString()
            startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                val code = (viewModel.room.value as? UiState.Success)?.data?.room?.invite_code
                putExtra(Intent.EXTRA_TEXT,
                    "Ikut voice room \"$title\" di Ngabuburit!" +
                    if (code.isNullOrBlank()) "" else " Kode undangan: $code")
            }, "Bagikan room"))
        }
        binding.gift.setOnClickListener {
            Anim.press(it)
            GiftSheet.newInstance(roomId) { giftName ->
                playGiftAnimation(giftName)
                signaling.send("gift", JSONObject().put("name", giftName))
                viewModel.join(roomId)
            }
                .show(parentFragmentManager, "gift")
        }
        binding.hand.setOnClickListener {
            Anim.press(it)
            val raised = viewModel.toggleHand()
            updateHandButton(raised)
            viewModel.hand(roomId, raised)
            signaling.send("hand", JSONObject().put("raised", raised))
            AppToast.show(binding.root,
                if (raised) "Tangan diangkat, menunggu host" else "Tangan diturunkan")
        }
        binding.mic.setOnClickListener {
            Anim.press(it)
            if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 7)
                return@setOnClickListener
            }
            val detail = (viewModel.room.value as? UiState.Success)?.data
            val me = detail?.members?.firstOrNull { it.id == myId }
            val seated = me != null && (me.id == detail.room.host.id || me.seat != null)
            val on = !viewModel.micOn.value
            if (on && !seated) {
                AppToast.show(binding.root,
                    "Angkat tangan dulu, host yang menaikkan ke kursi", success = false)
                return@setOnClickListener
            }
            viewModel.setMic(on)
            voice.setMic(on)
            viewModel.mic(roomId, muted = !on)
            signaling.send("mute", JSONObject().put("muted", !on))
            if (!on && viewModel.speakingId.value == myId) viewModel.setSpeaking(null)
        }
        binding.send.setOnClickListener {
            Anim.press(it)
            val text = binding.chatInput.text.toString().trim()
            if (text.isNotEmpty()) {
                binding.chatInput.text?.clear()
                viewModel.send(roomId, text) {
                    if (_binding != null && binding.chatInput.text.isNullOrEmpty()) {
                        binding.chatInput.setText(text)
                    }
                }
            }
        }
        binding.title.setOnClickListener { viewModel.join(roomId) }
        binding.announceText.maxLines = 2
        val toggleAnnounce = View.OnClickListener {
            TransitionManager.beginDelayedTransition(
                binding.root as ViewGroup, AutoTransition().setDuration(300))
            val expanded = binding.announceText.maxLines == Int.MAX_VALUE
            binding.announceText.maxLines = if (expanded) 2 else Int.MAX_VALUE
            binding.announceMore.text = if (expanded) "Baca selengkapnya" else "Tutup"
        }
        binding.announceMore.setOnClickListener(toggleAnnounce)
        binding.announce.setOnClickListener(toggleAnnounce)
        binding.emoji.setOnClickListener {
            Anim.press(it)
            binding.chatInput.append("🙂")
        }
        binding.attach.setOnClickListener {
            Anim.press(it)
            AppToast.show(binding.root, "Lampiran segera hadir", success = false)
        }
        val rankClick = View.OnClickListener { Anim.press(it); openMembers() }
        binding.rankHour.setOnClickListener(rankClick)
        binding.rankTop.setOnClickListener(rankClick)
        binding.more.setOnClickListener {
            Anim.press(it)
            val detail = (viewModel.room.value as? UiState.Success)?.data
            if (detail != null && myId == detail.room.host.id) {
                HostSheet.newInstance(detail.room,
                    onSave = { body ->
                        viewModel.updateRoom(roomId, body)
                        signaling.send("room-update", JSONObject())
                    },
                    onCloseRoom = {
                        viewModel.closeRoom(roomId)
                        signaling.send("room-update", JSONObject().put("closed", true))
                    }).show(parentFragmentManager, "host")
            } else if (detail != null) {
                RoomDetailSheet.newInstance(detail.room) { /* sudah di room */ }
                    .show(parentFragmentManager, "room-detail")
            } else {
                AppToast.show(binding.root, "Room belum terhubung", success = false)
            }
        }
        setupChatCollapse(chat)
        viewModel.join(roomId)
        viewLifecycleOwner.lifecycleScope.launch {
            runCatching { repo.me() }.onSuccess { user ->
                myId = user.id
                voice.onSpeaking = { id ->
                    activity?.runOnUiThread {
                        if (_binding != null) viewModel.setSpeaking(id)
                    }
                }
                voice.onError = { message ->
                    activity?.runOnUiThread {
                        if (_binding != null) AppToast.show(binding.root, message, success = false)
                    }
                }
                voice.start(user.id)
                signaling.join(roomId, user.id)
                if (_binding != null) {
                    binding.bannerAvatar.text = user.name.take(1).uppercase()
                    binding.bannerText.text = "${user.name}  masuk ke ruang"
                    Anim.enter(binding.joinBanner)
                    binding.joinBanner.postDelayed({
                        if (_binding != null && !focusChat) {
                            TransitionManager.beginDelayedTransition(
                                binding.root as ViewGroup, AutoTransition().setDuration(350))
                            binding.joinBanner.isVisible = false
                        }
                    }, 4500)
                }
            }
        }
        signaling.onEvent = { event ->
            activity?.runOnUiThread {
                if (_binding == null) return@runOnUiThread
                when (event.optString("type")) {
                    "joined", "peer-joined", "offer", "answer", "ice", "peer-left" ->
                        voice.onSignal(event)
                    "speaking" -> viewModel.setSpeaking(event.optString("from").toLongOrNull())
                    "gift" -> playGiftAnimation(event.optString("name").ifBlank { "Gift" })
                    "hand", "mute", "room-update", "member-update" -> viewModel.join(roomId)
                    "kicked" -> {
                        if (event.optLong("user_id") == myId) {
                            AppToast.show(binding.root,
                                "Kamu dikeluarkan dari room oleh host", success = false)
                            parentFragmentManager.popBackStack()
                        } else viewModel.join(roomId)
                    }
                }
            }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.room.collect { ui ->
                    when (ui) {
                        is UiState.Success -> showRoom(ui.data, seats)
                        is UiState.Error -> {
                            showSkeleton(false)
                            binding.title.text = "Room belum terhubung"
                            binding.meta.text = ui.message + " Ketuk judul untuk coba lagi."
                            AppToast.show(binding.root, ui.message, success = false)
                        }
                        UiState.Loading -> {
                            binding.title.text = "Menghubungkan…"
                            binding.meta.text = "Ke server Ngabuburit"
                            showSkeleton(true)
                        }
                    }
                } }
                launch { viewModel.speakingId.collect { id ->
                    seats.setSpeaking(id)
                    updateHostSpeaking(id)
                } }
                launch { viewModel.micOn.collect { on -> updateMic(on) } }
                launch { viewModel.errors.collect { message ->
                    AppToast.show(binding.root, message, success = false)
                } }
                launch { viewModel.notices.collect { message ->
                    AppToast.show(binding.root, message)
                    signaling.send("member-update", JSONObject())
                } }
                launch { viewModel.ice.collect { voice.setIce(it) } }
                launch { viewModel.chat.collect { list ->
                    val grew = list.size > lastChatCount
                    lastChatCount = list.size
                    chat.submit(list)
                    binding.chatCount.text = list.size.toString()
                    binding.chatEmpty.isVisible = list.isEmpty()
                    if (list.isNotEmpty() && (chatAtBottom || !grew)) {
                        binding.chatList.scrollToPosition(list.lastIndex)
                        binding.newMsgPill.isVisible = false
                    } else if (grew && list.isNotEmpty()) {
                        binding.newMsgPill.isVisible = true
                        Anim.enter(binding.newMsgPill)
                    }
                } }
            }
        }
    }

    private fun showSkeleton(show: Boolean) {
        binding.skeleton.root.isVisible = show
        binding.seatGrid.isVisible = !show
        shimmerAnim?.cancel(); shimmerAnim = null
        if (show) shimmerAnim = Anim.shimmer(binding.skeleton.root)
    }

    private fun showRoom(detail: RoomDetailResponse, seats: SeatAdapter) {
        showSkeleton(false)
        val room = detail.room
        hostId = room.host.id
        binding.title.text = room.title
        binding.meta.text = buildString {
            append("Anggota: ${detail.members.size} · ${room.category}")
            if (room.locked) append(" · terkunci")
            if (room.slow_mode_seconds > 0) append(" · slow ${room.slow_mode_seconds}d")
            if (room.recording) append(" · ● merekam")
            if (!room.is_live) append(" · ditutup")
        }
        binding.liveBadge.isVisible = room.is_live
        binding.headerAvatar.text = room.host.name.take(1).uppercase()
        val top = detail.members.maxByOrNull { it.score } ?: detail.members.firstOrNull()
        binding.rankAvatar.text = (top?.name ?: room.host.name).take(1).uppercase()
        binding.rankName.text = "${top?.name ?: room.host.name} Posisi Teratas · ${top?.score ?: 0}"
        binding.miniAvatar.text = room.host.name.take(1).uppercase()
        binding.miniTitle.text = room.title
        binding.miniMeta.text = "Anggota: ${detail.members.size} · ${room.category} · ketuk untuk buka panggung"
        if (binding.bannerText.text.isNullOrBlank()) {
            binding.bannerAvatar.text = room.host.name.take(1).uppercase()
            binding.bannerText.text = "${room.host.name}  masuk ke ruang"
        }
        seats.submit(detail.members, room.host.id)
        val listeners = detail.members.filter { it.id != room.host.id && it.seat == null }
        binding.listeners.text = if (listeners.isEmpty()) "Belum ada pendengar lain"
            else listeners.joinToString(", ") { it.name } + " mendengarkan"
        updateHostSpeaking(viewModel.speakingId.value)
        // Sinkron state saya dari server (host bisa membisukan/menurunkan).
        val me = detail.members.firstOrNull { it.id == myId }
        if (me != null) {
            if (me.muted && viewModel.micOn.value) {
                viewModel.setMic(false); voice.setMic(false)
            }
            updateHandButton(me.hand_raised)
            if (me.hand_raised != viewModel.handRaised.value) viewModel.toggleHand()
        } else if (myId != null && room.is_live) {
            AppToast.show(binding.root, "Kamu sudah tidak di room ini", success = false)
        }
        if (!room.is_live) {
            AppToast.show(binding.root, "Room ditutup host", success = false)
            binding.root.postDelayed({
                if (_binding != null) parentFragmentManager.popBackStack()
            }, 1200)
        }
    }

    private fun updateHandButton(raised: Boolean) {
        if (_binding == null) return
        binding.hand.setBackgroundResource(
            if (raised) R.drawable.bg_control_active else R.drawable.bg_control)
        binding.handIcon.setColorFilter(
            if (raised) 0xFFFFFFFF.toInt() else 0xFF000000.toInt())
    }

    private fun openMembers() {
        val detail = (viewModel.room.value as? UiState.Success)?.data ?: return
        val iAmHost = myId == detail.room.host.id
        MembersSheet.newInstance(detail.members, detail.room.host.id) { member ->
            if (iAmHost && member.id != myId) openMemberAction(member)
        }.show(parentFragmentManager, "members")
    }

    private fun openMemberAction(member: Member) {
        val detail = (viewModel.room.value as? UiState.Success)?.data ?: return
        MemberActionSheet.newInstance(member,
            onSeat = { target ->
                if (target.seat != null) {
                    viewModel.memberSeat(roomId, target.id, null)
                } else {
                    val free = (1L..9L).firstOrNull { seat ->
                        detail.members.none { it.seat == seat }
                    } ?: target.requested_seat
                    if (free == null) {
                        AppToast.show(binding.root, "Kursi penuh", success = false)
                    } else viewModel.memberSeat(roomId, target.id, free)
                }
            },
            onMic = { target -> viewModel.memberMute(roomId, target.id, !target.muted) },
            onChatMute = { target ->
                viewModel.memberChatMute(roomId, target.id, !target.chat_muted)
            },
            onKick = { target, ban ->
                viewModel.memberKick(roomId, target.id, ban)
                signaling.send("kicked", JSONObject().put("user_id", target.id))
            }).show(parentFragmentManager, "member-action")
    }

    private fun updateHostSpeaking(speakingId: Long?) {
        if (_binding == null) return
        val speaking = speakingId != null && speakingId == hostId
        hostRingAnim?.cancel(); hostWaveAnim?.cancel(); miniWaveAnim?.cancel(); hostRingAnim = null
        hostWaveAnim?.cancel(); hostWaveAnim = null
        miniWaveAnim?.cancel(); miniWaveAnim = null
        if (speaking) {
            hostRingAnim = Anim.ringPulse(binding.hostRing)
            hostWaveAnim = Anim.waveRings(listOf(binding.hostWave1, binding.hostWave2))
            miniWaveAnim = Anim.waveRings(listOf(binding.miniWave))
        } else {
            binding.hostRing.scaleX = 1f; binding.hostRing.scaleY = 1f
            binding.hostRing.alpha = 0f
            binding.hostWave1.alpha = 0f; binding.hostWave2.alpha = 0f
            binding.miniWave.alpha = 0f
        }
    }

    /** Collapse/expand panggung agar live chat mudah dilihat.
        Ketuk header chat / strip mini, atau geser header ke atas/bawah. */
    private fun setupChatCollapse(chat: ChatAdapter) {
        val toggle = View.OnClickListener { Anim.press(it); setFocusChat(!focusChat) }
        binding.chatHeader.setOnClickListener(toggle)
        binding.miniStage.setOnClickListener { Anim.press(it); setFocusChat(false) }
        var downY = 0f
        binding.chatHeader.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> { downY = event.rawY; false }
                MotionEvent.ACTION_UP -> {
                    val dy = event.rawY - downY
                    if (dy < -48f && !focusChat) { setFocusChat(true); true }
                    else if (dy > 48f && focusChat) { setFocusChat(false); true }
                    else false
                }
                else -> false
            }
        }
        binding.chatInput.setOnFocusChangeListener { _, hasFocus ->
            if (hasFocus && !focusChat) setFocusChat(true)
        }
        binding.chatList.addOnScrollListener(object :
            androidx.recyclerview.widget.RecyclerView.OnScrollListener() {
            override fun onScrolled(
                rv: androidx.recyclerview.widget.RecyclerView, dx: Int, dy: Int
            ) {
                chatAtBottom = !rv.canScrollVertically(1)
                if (chatAtBottom) binding.newMsgPill.isVisible = false
            }
        })
        binding.newMsgPill.setOnClickListener {
            Anim.press(it)
            if (chat.itemCount > 0) {
                binding.chatList.smoothScrollToPosition(chat.itemCount - 1)
            }
            binding.newMsgPill.isVisible = false
            chatAtBottom = true
        }
    }

    private fun setFocusChat(focus: Boolean) {
        if (_binding == null || focusChat == focus) return
        focusChat = focus
        TransitionManager.beginDelayedTransition(
            binding.root as ViewGroup,
            AutoTransition().setDuration(380)
                .setInterpolator(android.view.animation.DecelerateInterpolator()))
        binding.stageSection.isVisible = !focus
        binding.miniStage.isVisible = focus
        binding.chatModeLabel.text = if (focus) "Lihat panggung" else "Fokus chat"
        Anim.rotateTo(binding.chatChevron, if (focus) 180f else 0f)
        if (focus) {
            Anim.enter(binding.miniStage)
            binding.chatList.post {
                if (lastChatCount > 0) binding.chatList.scrollToPosition(lastChatCount - 1)
            }
        }
    }

    private fun updateMic(on: Boolean) {
        if (_binding == null) return
        binding.mic.setBackgroundResource(
            if (on) R.drawable.bg_control_active else R.drawable.bg_control)
        binding.micIcon.setImageResource(if (on) R.drawable.ic_mic else R.drawable.ic_mic_off)
        binding.micIcon.setColorFilter(if (on) 0xFFFFFFFF.toInt() else 0xFF000000.toInt())
        binding.micLabel.text = if (on) "Mic hidup" else "Mic mati"
        micPulse?.cancel(); micPulse = null
        binding.mic.scaleX = 1f; binding.mic.scaleY = 1f
        if (on) micPulse = Anim.pulse(binding.mic).also { it.start() }
    }

    private fun playGiftAnimation(giftName: String) {
        if (_binding == null) return
        val overlay = binding.giftOverlay
        val icons = listOf(R.drawable.ic_heart, R.drawable.ic_sparkles, R.drawable.ic_gift)
        repeat(7) { i ->
            val size = (34 + Random.nextInt(22)) * resources.displayMetrics.density
            val image = ImageView(requireContext()).apply {
                setImageResource(icons[i % icons.size])
                setColorFilter(if (i % 2 == 0) 0xFF000000.toInt() else 0xFF999999.toInt())
                layoutParams = FrameLayoutParams(size.toInt(), size.toInt())
            }
            overlay.addView(image)
            image.post {
                image.x = overlay.width * (0.55f + Random.nextFloat() * 0.3f)
                image.y = overlay.height * 0.72f
                Anim.giftFloat(image, (Random.nextFloat() - 0.5f) * 160f)
                image.postDelayed({ overlay.removeView(image) }, 2100)
            }
        }
        AppToast.show(binding.root, "$giftName terkirim")
    }
    private fun FrameLayoutParams(w: Int, h: Int) =
        android.widget.FrameLayout.LayoutParams(w, h)

    override fun onDestroyView() {
        hostRingAnim?.cancel(); hostWaveAnim?.cancel(); miniWaveAnim?.cancel()
        shimmerAnim?.cancel(); micPulse?.cancel()
        voice.stop()
        signaling.close()
        viewModel.leave(roomId)
        super.onDestroyView(); _binding = null
    }
    companion object {
        fun newInstance(roomId: Long) = RoomFragment().apply {
            arguments = Bundle().apply { putLong("roomId", roomId) }
        }
    }
}
