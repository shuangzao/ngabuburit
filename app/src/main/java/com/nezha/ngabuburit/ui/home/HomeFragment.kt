package com.nezha.ngabuburit.ui.home

import android.animation.ObjectAnimator
import android.graphics.Typeface
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.nezha.ngabuburit.R
import com.nezha.ngabuburit.core.animation.Anim
import com.nezha.ngabuburit.core.animation.shimmer
import com.nezha.ngabuburit.databinding.FragmentHomeBinding
import com.nezha.ngabuburit.ui.MainActivity
import com.nezha.ngabuburit.ui.common.AppToast
import com.nezha.ngabuburit.ui.common.UiState
import com.nezha.ngabuburit.ui.room.RoomDetailSheet
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint class HomeFragment : Fragment() {
    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!
    private val viewModel: HomeViewModel by viewModels()
    private var shimmerAnim: ObjectAnimator? = null
    private var liveTab = false

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, state: Bundle?) {
        val adapter = RoomAdapter(
            onClick = { room, avatar, title -> (activity as? MainActivity)?.openRoom(room.id, avatar, title) },
            onMore = { room ->
                RoomDetailSheet.newInstance(room) { id ->
                    (activity as? MainActivity)?.openRoom(id)
                }.show(parentFragmentManager, "room-detail")
            }
        )
        binding.roomList.layoutManager = LinearLayoutManager(requireContext())
        binding.roomList.adapter = adapter
        binding.refresh.setOnClickListener {
            Anim.press(it)
            viewModel.load()
            AppToast.show(it, "Memuat ulang room")
        }
        binding.inviteCode.setOnClickListener {
            Anim.press(it)
            InviteCodeSheet.newInstance { id ->
                (activity as? MainActivity)?.openRoom(id)
            }.show(parentFragmentManager, "invite-code")
        }
        binding.tabAll.setOnClickListener { selectTab(live = false) }
        binding.tabLive.setOnClickListener { selectTab(live = true) }
        selectTab(live = false, animate = false)
        viewLifecycleOwner.lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect { ui ->
                    val loading = ui is UiState.Loading
                    binding.skeleton.root.isVisible = loading
                    shimmerAnim?.cancel(); shimmerAnim = null
                    if (loading) shimmerAnim = Anim.shimmer(binding.skeleton.root)
                    when (ui) {
                        is UiState.Success -> {
                            adapter.submit(ui.data)
                            binding.emptyWrap.isVisible = ui.data.isEmpty()
                            binding.empty.text = if (liveTab)
                                "Belum ada room yang live.\nCoba tab Untukmu atau buat room."
                            else "Belum ada room live.\nBuat room pertamamu."
                        }
                        is UiState.Error -> {
                            binding.emptyWrap.isVisible = true
                            binding.empty.text = ui.message
                        }
                        UiState.Loading -> binding.emptyWrap.isVisible = false
                    }
                }
            }
        }
    }

    private fun selectTab(live: Boolean, animate: Boolean = true) {
        liveTab = live
        viewModel.setLiveOnly(live)
        val text = ContextCompat.getColor(requireContext(), R.color.text)
        val muted = ContextCompat.getColor(requireContext(), R.color.muted)
        binding.tabAllLabel.setTextColor(if (live) muted else text)
        binding.tabLiveLabel.setTextColor(if (live) text else muted)
        binding.tabAllLabel.typeface = if (live) Typeface.DEFAULT else Typeface.DEFAULT_BOLD
        binding.tabLiveLabel.typeface = if (live) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        binding.tabAllIndicator.animate().alpha(if (live) 0f else 1f)
            .setDuration(if (animate) 220 else 0).start()
        binding.tabLiveIndicator.animate().alpha(if (live) 1f else 0f)
            .setDuration(if (animate) 220 else 0).start()
        if (animate) Anim.press(if (live) binding.tabLiveLabel else binding.tabAllLabel)
    }

    override fun onResume() { super.onResume(); viewModel.load() }
    override fun onDestroyView() {
        shimmerAnim?.cancel()
        super.onDestroyView(); _binding = null
    }
}
