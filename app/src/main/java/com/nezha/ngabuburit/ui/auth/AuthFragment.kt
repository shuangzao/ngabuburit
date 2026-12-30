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
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.nezha.ngabuburit.BuildConfig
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
        binding.googleButton.setOnClickListener {
            Anim.press(it)
            loginWithGoogle()
        }
        viewLifecycleOwner.lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect { ui ->
                    binding.submit.isEnabled = ui !is UiState.Loading
                    binding.googleButton.isEnabled = ui !is UiState.Loading
                    binding.googleButton.alpha = if (ui is UiState.Loading) 0.5f else 1f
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
    /** Login Google via Credential Manager; ID token diverifikasi backend. */
    private fun loginWithGoogle() {
        val clientId = BuildConfig.GOOGLE_WEB_CLIENT_ID
        if (clientId.isBlank()) {
            AppToast.show(binding.root,
                "Login Google belum dikonfigurasi di Google Console", success = false)
            return
        }
        val option = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(clientId)
            .setAutoSelectEnabled(false)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(option)
            .build()
        viewLifecycleOwner.lifecycleScope.launch {
            runCatching {
                CredentialManager.create(requireContext())
                    .getCredential(requireActivity(), request)
            }.onSuccess { result ->
                val credential = runCatching {
                    GoogleIdTokenCredential.createFrom(result.credential.data)
                }.getOrNull()
                if (credential != null) viewModel.google(credential.idToken)
                else if (_binding != null) AppToast.show(binding.root,
                    "Kredensial Google tidak dikenali", success = false)
            }.onFailure { e ->
                if (_binding != null && e is GetCredentialException) {
                    AppToast.show(binding.root,
                        "Login Google dibatalkan atau tidak tersedia", success = false)
                }
            }
        }
    }
    override fun onDestroyView() { super.onDestroyView(); _binding = null }
}
