package com.nezha.ngabuburit.ui.home
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.nezha.ngabuburit.core.animation.Anim
import com.nezha.ngabuburit.databinding.FragmentHomeBinding
import com.nezha.ngabuburit.ui.MainActivity
import com.nezha.ngabuburit.ui.common.UiState
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
@AndroidEntryPoint class HomeFragment : Fragment() {
    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!
    private val viewModel: HomeViewModel by viewModels()
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }
    override fun onViewCreated(view: View, state: Bundle?) {
        val adapter = RoomAdapter { room, avatar ->
            (activity as? MainActivity)?.openRoom(room.id, avatar)
        }
        binding.roomList.layoutManager = LinearLayoutManager(requireContext())
        binding.roomList.adapter = adapter
        binding.refresh.setOnClickListener { Anim.press(it); viewModel.load() }
        viewLifecycleOwner.lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect { ui ->
                    binding.loading.isVisible = ui is UiState.Loading
                    when (ui) {
                        is UiState.Success -> {
                            adapter.submit(ui.data)
                            binding.empty.isVisible = ui.data.isEmpty()
                            binding.empty.text = "Belum ada room live. Buat room pertamamu."
                        }
                        is UiState.Error -> {
                            binding.empty.isVisible = true
                            binding.empty.text = ui.message
                        }
                        UiState.Loading -> binding.empty.isVisible = false
                    }
                }
            }
        }
    }
    override fun onResume() { super.onResume(); viewModel.load() }
    override fun onDestroyView() { super.onDestroyView(); _binding = null }
}
