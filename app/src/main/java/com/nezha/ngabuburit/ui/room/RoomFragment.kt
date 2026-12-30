package com.nezha.ngabuburit.ui.room
import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import com.nezha.ngabuburit.core.animation.Anim
import com.nezha.ngabuburit.core.signaling.SignalingClient
import com.nezha.ngabuburit.data.Repository
import com.nezha.ngabuburit.databinding.FragmentRoomBinding
import com.nezha.ngabuburit.ui.common.UiState
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import org.json.JSONObject
import javax.inject.Inject
@AndroidEntryPoint class RoomFragment : Fragment() {
    @Inject lateinit var signaling: SignalingClient
    @Inject lateinit var repo: Repository
    private var _binding: FragmentRoomBinding? = null
    private val binding get() = _binding!!
    private val viewModel: RoomViewModel by viewModels()
    private var micOn = false
    private val roomId get() = requireArguments().getLong("roomId")
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View {
        _binding = FragmentRoomBinding.inflate(inflater, container, false); return binding.root
    }
    override fun onViewCreated(view: View, state: Bundle?) {
        Anim.enter(binding.root)
        val seats = SeatAdapter()
        binding.seatGrid.layoutManager = GridLayoutManager(requireContext(), 4)
        binding.seatGrid.adapter = seats
        val chat = ChatAdapter()
        binding.chatList.layoutManager = LinearLayoutManager(requireContext())
        binding.chatList.adapter = chat
        binding.back.setOnClickListener { Anim.press(it); parentFragmentManager.popBackStack() }
        binding.gift.setOnClickListener {
            Anim.press(it)
            GiftSheet.newInstance(roomId).show(parentFragmentManager, "gift")
        }
        binding.mic.setOnClickListener {
            Anim.press(it)
            if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 7)
                return@setOnClickListener
            }
            micOn = !micOn
            binding.mic.text = if (micOn) "On" else "Mic"
            signaling.send("mute", JSONObject().put("muted", !micOn))
            if (micOn) Anim.pulse(binding.mic).start()
        }
        binding.send.setOnClickListener {
            Anim.press(it)
            val text = binding.chatInput.text.toString().trim()
            if (text.isNotEmpty()) {
                binding.chatInput.text?.clear()
                viewModel.send(roomId, text) {
                    // Gagal kirim: teks kembali, tidak hilang.
                    if (_binding != null && binding.chatInput.text.isNullOrEmpty()) {
                        binding.chatInput.setText(text)
                    }
                }
            }
        }
        binding.title.setOnClickListener { viewModel.join(roomId) }
        viewModel.join(roomId)
        viewLifecycleOwner.lifecycleScope.launch {
            runCatching { repo.me() }.onSuccess { user -> signaling.join(roomId, user.id) }
        }
        signaling.onEvent = { event ->
            activity?.runOnUiThread {
                if (event.optString("type") == "speaking") {
                    seats.setSpeaking(event.optString("from").toLongOrNull())
                }
            }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.room.collect { ui ->
                    when (ui) {
                        is UiState.Success -> {
                            binding.title.text = ui.data.room.title
                            binding.meta.text = "${ui.data.room.category} · ${ui.data.room.listeners} pendengar · @${ui.data.room.host.username}"
                            seats.submit(ui.data.members)
                        }
                        is UiState.Error -> {
                            binding.title.text = "Room belum terhubung"
                            binding.meta.text = ui.message + " Ketuk judul untuk coba lagi."
                            Toast.makeText(requireContext(), ui.message, Toast.LENGTH_LONG).show()
                        }
                        UiState.Loading -> {
                            binding.title.text = "Menghubungkan…"
                            binding.meta.text = "Ke server Ngabuburit"
                        }
                    }
                } }
                launch { viewModel.errors.collect { message ->
                    Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
                } }
                launch { viewModel.chat.collect { list ->
                    chat.submit(list)
                    if (list.isNotEmpty()) binding.chatList.scrollToPosition(list.lastIndex)
                } }
            }
        }
    }
    override fun onDestroyView() {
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
