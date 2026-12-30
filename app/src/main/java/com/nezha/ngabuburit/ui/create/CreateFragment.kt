package com.nezha.ngabuburit.ui.create

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.nezha.ngabuburit.R
import com.nezha.ngabuburit.core.animation.Anim
import com.nezha.ngabuburit.data.Repository
import com.nezha.ngabuburit.databinding.FragmentCreateBinding
import com.nezha.ngabuburit.ui.MainActivity
import com.nezha.ngabuburit.ui.common.AppToast
import com.nezha.ngabuburit.ui.common.userMessage
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint class CreateFragment : Fragment() {
    @Inject lateinit var repo: Repository
    private var _binding: FragmentCreateBinding? = null
    private val binding get() = _binding!!
    private var selectedCategory = "Ngabuburit"

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View {
        _binding = FragmentCreateBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, state: Bundle?) {
        Anim.enter(binding.root)
        val chips = listOf(
            binding.catNgabuburit to "Ngabuburit",
            binding.catTadarus to "Tadarus",
            binding.catSahur to "Sahur",
            binding.catReligi to "Religi",
            binding.catMusik to "Musik",
            binding.catSantai to "Santai"
        )
        chips.forEach { (chip, category) ->
            chip.setOnClickListener {
                Anim.press(chip)
                selectedCategory = category
                binding.categoryInput.text?.clear()
                paintChips(chips)
            }
        }
        paintChips(chips)
        binding.submit.setOnClickListener {
            Anim.press(it)
            val title = binding.titleInput.text.toString().trim()
            if (title.isBlank()) {
                binding.error.isVisible = true
                binding.error.text = "Judul room wajib diisi."
                AppToast.show(it, "Judul room wajib diisi", success = false)
                return@setOnClickListener
            }
            binding.error.isVisible = false
            binding.submit.isEnabled = false
            binding.submit.text = "Membuat room…"
            viewLifecycleOwner.lifecycleScope.launch {
                runCatching {
                    repo.createRoom(
                        title,
                        binding.categoryInput.text.toString().trim().ifBlank { selectedCategory },
                        binding.descInput.text.toString().trim()
                    )
                }.onSuccess { room ->
                    AppToast.show(binding.root, "Room live")
                    (activity as? MainActivity)?.openRoom(room.id)
                }.onFailure { error ->
                    if (_binding != null) {
                        binding.error.isVisible = true
                        binding.error.text = error.userMessage()
                        binding.submit.isEnabled = true
                        binding.submit.text = "Mulai Live"
                    }
                    AppToast.show(binding.root, error.userMessage(), success = false)
                }
            }
        }
    }

    private fun paintChips(chips: List<Pair<TextView, String>>) {
        chips.forEach { (chip, category) ->
            val active = category == selectedCategory
            chip.setBackgroundResource(if (active) R.drawable.bg_pill_active else R.drawable.bg_chip)
            chip.setTextColor(ContextCompat.getColor(
                requireContext(), if (active) R.color.on_accent else R.color.text
            ))
            chip.typeface = if (active) android.graphics.Typeface.DEFAULT_BOLD
                else android.graphics.Typeface.DEFAULT
        }
    }

    override fun onDestroyView() { super.onDestroyView(); _binding = null }
}
