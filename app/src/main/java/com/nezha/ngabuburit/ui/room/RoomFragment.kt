package com.nezha.ngabuburit.ui.room
import android.Manifest
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.Toast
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
import androidx.transition.TransitionSet
import com.nezha.ngabuburit.R
import com.nezha.ngabuburit.core.animation.Anim
import com.nezha.ngabuburit.core.animation.giftFloat
import com.nezha.ngabuburit.core.animation.ringPulse
import com.nezha.ngabuburit.core.animation.shimmer
import com.nezha.ngabuburit.core.signaling.SignalingClient
import com.nezha.ngabuburit.data.Repository
import com.nezha.ngabuburit.data.model.RoomDetailResponse
import com.nezha.ngabuburit.databinding.FragmentRoomBinding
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
    private var _binding: FragmentRoomBinding? = null
    private val binding get() = _binding!!
    private val viewModel: RoomViewModel by viewModels()
    private val roomId get() = requireArguments().getLong("roomId")
    private var myId: Long? = null
    private var hostId: Long? = null
    private var hostRingAnim: AnimatorSet? = null
    private var shimmerAnim: ObjectAnimator? = null
    private var micPulse: ObjectAnimator? = null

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
        val seats = SeatAdapter()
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
                putExtra(Intent.EXTRA_TEXT, "Ikut voice room \"$title\" di Ngabuburit, yuk ngabuburit bareng!")
            }, "Bagikan room"))
        }
        binding.gift.setOnClickListener {
            Anim.press(it)
            GiftSheet.newInstance(roomId) { giftName -> playGiftAnimation(giftName) }
                .show(parentFragmentManager, "gift")
        }
        binding.hand.setOnClickListener {
            Anim.press(it)
            val raised = viewModel.toggleHand()
            binding.hand.setBackgroundResource(
                if (raised) R.drawable.bg_control_active else R.drawable.bg_gold_pill)
            signaling.send("hand", JSONObject().put("raised", raised))
            Toast.makeText(requireContext(),
                if (raised) "Tangan diangkat, menunggu host" else "Tangan diturunkan",
                Toast.LENGTH_SHORT).show()
        }
        binding.mic.setOnClickListener {
            Anim.press(it)
            if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 7)
                return@setOnClickListener
            }
            val on = !viewModel.micOn.value
            viewModel.setMic(on)
            signaling.send("mute", JSONObject().put("muted", !on))
            if (on) myId?.let { id -> viewModel.setSpeaking(id) }
            else if (viewModel.speakingId.value == myId) viewModel.setSpeaking(null)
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
        binding.announceMore.setOnClickListener {
            val expanded = binding.announceText.maxLines == Int.MAX_VALUE
            binding.announceText.maxLines = if (expanded) 4 else Int.MAX_VALUE
            binding.announceMore.text = if (expanded) "Baca selengkapnya" else "Tutup"
        }
        binding.emoji.setOnClickListener {
            Anim.press(it)
            binding.chatInput.append("🌙")
        }
        binding.attach.setOnClickListener {
            Anim.press(it)
            Toast.makeText(requireContext(), "Lampiran segera hadir", Toast.LENGTH_SHORT).show()
        }
        val rankClick = View.OnClickListener {
            Anim.press(it)
            val members = (viewModel.room.value as? UiState.Success)?.data?.members.orEmpty()
            val text = if (members.isEmpty()) "Belum ada anggota"
                else members.mapIndexed { i, m -> "${i + 1}. ${m.name} @${m.username}" }.joinToString("\n")
            android.app.AlertDialog.Builder(requireContext())
                .setTitle("Peringkat Room").setMessage(text)
                .setPositiveButton("Tutup", null).show()
        }
        binding.rankHour.setOnClickListener(rankClick)
        binding.rankTop.setOnClickListener(rankClick)
        startLanternSwing()
        viewModel.join(roomId)
        viewLifecycleOwner.lifecycleScope.launch {
            runCatching { repo.me() }.onSuccess { user ->
                myId = user.id; signaling.join(roomId, user.id)
                if (_binding != null) {
                    binding.bannerAvatar.text = user.name.take(1).uppercase()
                    binding.bannerText.text = "${user.name}  masuk ke ruang"
                    Anim.enter(binding.joinBanner)
                }
            }
        }
        signaling.onEvent = { event ->
            activity?.runOnUiThread {
                if (_binding == null) return@runOnUiThread
                when (event.optString("type")) {
                    "speaking" -> viewModel.setSpeaking(event.optString("from").toLongOrNull())
                    "gift" -> playGiftAnimation(event.optString("name").ifBlank { "Gift" })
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
                            Toast.makeText(requireContext(), ui.message, Toast.LENGTH_LONG).show()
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
                    Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
                } }
                launch { viewModel.chat.collect { list ->
                    val wasAtBottom = list.isNotEmpty()
                    chat.submit(list)
                    if (wasAtBottom) binding.chatList.scrollToPosition(list.lastIndex)
                } }
            }
        }
    }

    private fun startLanternSwing() {
        listOf(binding.lanternLeft, binding.lanternRight,
            binding.lanternAnnounceLeft, binding.lanternAnnounceRight).forEachIndexed { i, lantern ->
            lantern.pivotY = 0f
            ObjectAnimator.ofFloat(lantern, View.ROTATION, -3.5f, 3.5f).apply {
                duration = 2100L + i * 260L
                repeatCount = ObjectAnimator.INFINITE
                repeatMode = ObjectAnimator.REVERSE
                start()
            }
        }
        Anim.pulse(binding.crescent).start()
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
        binding.meta.text = "Anggota: ${detail.members.size} · ${room.category}"
        binding.liveBadge.isVisible = room.is_live
        binding.headerAvatar.text = room.host.name.take(1).uppercase()
        binding.rankAvatar.text = room.host.name.take(1).uppercase()
        binding.rankName.text = "${room.host.name} Posisi Teratas"
        if (binding.bannerText.text.isNullOrBlank()) {
            binding.bannerAvatar.text = room.host.name.take(1).uppercase()
            binding.bannerText.text = "${room.host.name}  masuk ke ruang"
        }
        seats.submit(detail.members, room.host.id)
        val listeners = detail.members.filter { it.id != room.host.id && it.seat == null }
        binding.listeners.text = if (listeners.isEmpty()) "Belum ada pendengar lain"
            else listeners.joinToString(", ") { it.name } + " mendengarkan"
        updateHostSpeaking(viewModel.speakingId.value)
    }

    private fun updateHostSpeaking(speakingId: Long?) {
        if (_binding == null) return
        val speaking = speakingId != null && speakingId == hostId
        hostRingAnim?.cancel(); hostRingAnim = null
        if (speaking) hostRingAnim = Anim.ringPulse(binding.crescent)
        else { binding.crescent.scaleX = 1f; binding.crescent.scaleY = 1f; binding.crescent.alpha = 1f }
    }

    private fun updateMic(on: Boolean) {
        if (_binding == null) return
        binding.mic.setBackgroundResource(
            if (on) R.drawable.bg_control_active else R.drawable.bg_gold_pill)
        binding.micIcon.setImageResource(if (on) R.drawable.ic_mic else R.drawable.ic_mic_off)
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
                setColorFilter(if (i % 2 == 0) 0xFFE8C476.toInt() else 0xFFFB7185.toInt())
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
        Toast.makeText(requireContext(), "$giftName terkirim", Toast.LENGTH_SHORT).show()
    }
    private fun FrameLayoutParams(w: Int, h: Int) =
        android.widget.FrameLayout.LayoutParams(w, h)

    override fun onDestroyView() {
        hostRingAnim?.cancel()
        shimmerAnim?.cancel(); micPulse?.cancel()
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
