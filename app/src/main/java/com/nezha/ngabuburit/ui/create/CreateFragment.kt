package com.nezha.ngabuburit.ui.create
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.nezha.ngabuburit.core.animation.Anim
import com.nezha.ngabuburit.data.Repository
import com.nezha.ngabuburit.databinding.FragmentCreateBinding
import com.nezha.ngabuburit.ui.MainActivity
import com.nezha.ngabuburit.ui.common.userMessage
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject
@AndroidEntryPoint class CreateFragment : Fragment() {
    @Inject lateinit var repo: Repository
    private var _binding: FragmentCreateBinding? = null
    private val binding get() = _binding!!
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View {
        _binding = FragmentCreateBinding.inflate(inflater, container, false); return binding.root
    }
    override fun onViewCreated(view: View, state: Bundle?) {
        Anim.enter(binding.root)
        binding.submit.setOnClickListener {
            Anim.press(it); binding.submit.isEnabled = false
            viewLifecycleOwner.lifecycleScope.launch {
                runCatching {
                    repo.createRoom(
                        binding.titleInput.text.toString().trim(),
                        binding.categoryInput.text.toString().trim().ifBlank { "Ngabuburit" },
                        binding.descInput.text.toString().trim())
                }.onSuccess { room -> (activity as? MainActivity)?.openRoom(room.id) }
                    .onFailure {
                        binding.error.isVisible = true
                        binding.error.text = it.userMessage()
                        binding.submit.isEnabled = true
                    }
            }
        }
    }
    override fun onDestroyView() { super.onDestroyView(); _binding = null }
}
