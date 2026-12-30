package com.nezha.ngabuburit.ui.explore

import android.animation.ObjectAnimator
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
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
import com.nezha.ngabuburit.databinding.FragmentExploreBinding
import com.nezha.ngabuburit.ui.MainActivity
import com.nezha.ngabuburit.ui.common.AppToast
import com.nezha.ngabuburit.ui.common.UiState
import com.nezha.ngabuburit.ui.home.RoomAdapter
import com.nezha.ngabuburit.ui.room.RoomDetailSheet
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint class ExploreFragment : Fragment() {
    private var _binding: FragmentExploreBinding? = null
    private val binding get() = _binding!!
    private val viewModel: ExploreViewModel by viewModels()
    private var shimmerAnim: ObjectAnimator? = null
    private var selectedCategory: String? = null

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View {
        _binding = FragmentExploreBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, state: Bundle?) {
        Anim.enter(binding.root)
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
            AppToast.show(it, "Memuat ulang Explore")
        }
        binding.searchInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = Unit
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {
                binding.clearSearch.isVisible = !s.isNullOrEmpty()
                viewModel.setQuery(s?.toString().orEmpty())
            }
            override fun afterTextChanged(s: Editable?) = Unit
        })
        binding.clearSearch.setOnClickListener {
            Anim.press(it)
            binding.searchInput.text?.clear()
        }
        val chips = listOf(
            binding.chipAll to null,
            binding.chipNgabuburit to "Ngabuburit",
            binding.chipTadarus to "Tadarus",
            binding.chipSahur to "Sahur",
            binding.chipReligi to "Religi",
            binding.chipMusik to "Musik",
            binding.chipSantai to "Santai"
        )
        chips.forEach { (chip, category) ->
            chip.setOnClickListener {
                Anim.press(chip)
                selectedCategory = category
                viewModel.setCategory(category)
                paintChips(chips.map { it.first })
            }
        }
        paintChips(chips.map { it.first })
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
                            binding.resultCount.text = when {
                                ui.data.isEmpty() -> "Tidak ada hasil"
                                selectedCategory != null -> "${ui.data.size} room $selectedCategory"
                                else -> "${ui.data.size} room live"
                            }
                            binding.emptyWrap.isVisible = ui.data.isEmpty()
                            binding.empty.text = "Tidak ada room yang cocok.\nCoba kata kunci atau kategori lain."
                        }
                        is UiState.Error -> {
                            binding.resultCount.text = "Explore"
                            binding.emptyWrap.isVisible = true
                            binding.empty.text = ui.message
                        }
                        UiState.Loading -> {
                            binding.resultCount.text = "Memuat room…"
                            binding.emptyWrap.isVisible = false
                        }
                    }
                }
            }
        }
    }

    private fun paintChips(chips: List<TextView>) {
        val labels = listOf(null, "Ngabuburit", "Tadarus", "Sahur", "Religi", "Musik", "Santai")
        chips.forEachIndexed { index, chip ->
            val active = labels[index] == selectedCategory
            chip.setBackgroundResource(if (active) R.drawable.bg_pill_active else R.drawable.bg_chip)
            chip.setTextColor(ContextCompat.getColor(
                requireContext(), if (active) R.color.on_accent else R.color.text
            ))
            chip.typeface = if (active) android.graphics.Typeface.DEFAULT_BOLD
                else android.graphics.Typeface.DEFAULT
        }
    }

    override fun onResume() { super.onResume(); viewModel.load() }
    override fun onDestroyView() {
        shimmerAnim?.cancel()
        super.onDestroyView(); _binding = null
    }
}
