package com.nezha.ngabuburit.ui.auth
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
import com.nezha.ngabuburit.core.animation.Anim
import com.nezha.ngabuburit.databinding.FragmentAuthBinding
import com.nezha.ngabuburit.ui.MainActivity
import com.nezha.ngabuburit.ui.common.AppToast
import com.nezha.ngabuburit.ui.common.UiState
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
@AndroidEntryPoint class AuthFragment : Fragment() {
    private var _binding: FragmentAuthBinding? = null
    private val binding get() = _binding!!
    private val viewModel: AuthViewModel by viewModels()
    private var registerMode = false
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View {
        _binding = FragmentAuthBinding.inflate(inflater, container, false); return binding.root
    }
    override fun onViewCreated(view: View, state: Bundle?) {
        Anim.enter(binding.root)
        binding.toggleMode.setOnClickListener {
            registerMode = !registerMode
            binding.nameInput.isVisible = registerMode
            binding.submit.text = if (registerMode) "Daftar" else "Masuk"
            binding.toggleMode.text = if (registerMode) "Sudah punya akun? Masuk" else "Belum punya akun? Daftar"
            Anim.enter(binding.nameInput)
        }
        binding.submit.setOnClickListener {
            Anim.press(it)
            val username = binding.usernameInput.text.toString().trim()
            val password = binding.passwordInput.text.toString()
            if (registerMode) viewModel.register(
                binding.nameInput.text.toString().trim(), username, password)
            else viewModel.login(username, password)
        }
        viewLifecycleOwner.lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect { ui ->
                    binding.submit.isEnabled = ui !is UiState.Loading
                    when (ui) {
                        is UiState.Success -> {
                            AppToast.show(binding.root, "Selamat datang di Ngabuburit")
                            (activity as? MainActivity)?.onLoggedIn()
                        }
                        is UiState.Error -> {
                            binding.error.isVisible = true; binding.error.text = ui.message
                            AppToast.show(binding.root, ui.message, success = false)
                        }
                        else -> binding.error.isVisible = false
                    }
                }
            }
        }
    }
    override fun onDestroyView() { super.onDestroyView(); _binding = null }
}
