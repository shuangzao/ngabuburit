package com.nezha.ngabuburit.ui.profile
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.nezha.ngabuburit.core.animation.Anim
import com.nezha.ngabuburit.data.Repository
import com.nezha.ngabuburit.databinding.FragmentProfileBinding
import com.nezha.ngabuburit.ui.MainActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject
@AndroidEntryPoint class ProfileFragment : Fragment() {
    @Inject lateinit var repo: Repository
    private var _binding: FragmentProfileBinding? = null
    private val binding get() = _binding!!
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View {
        _binding = FragmentProfileBinding.inflate(inflater, container, false); return binding.root
    }
    override fun onViewCreated(view: View, state: Bundle?) {
        Anim.enter(binding.root)
        viewLifecycleOwner.lifecycleScope.launch {
            runCatching { repo.me() }.onSuccess { user ->
                binding.avatar.text = user.name.take(1).uppercase()
                binding.name.text = user.name
                binding.username.text = "@${user.username}"
                binding.coins.text = "${user.coins}\nkoin"
                binding.level.text = "Level ${user.level}\nTeman Ramadhan"
            }
        }
        binding.logout.setOnClickListener {
            Anim.press(it)
            viewLifecycleOwner.lifecycleScope.launch {
                repo.logout(); (activity as? MainActivity)?.onLoggedOut()
            }
        }
    }
    override fun onDestroyView() { super.onDestroyView(); _binding = null }
}
