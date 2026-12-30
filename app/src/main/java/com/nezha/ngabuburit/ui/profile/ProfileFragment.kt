package com.nezha.ngabuburit.ui.profile

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.nezha.ngabuburit.core.animation.Anim
import com.nezha.ngabuburit.core.update.Updater
import com.nezha.ngabuburit.data.Repository
import com.nezha.ngabuburit.databinding.FragmentProfileBinding
import com.nezha.ngabuburit.ui.MainActivity
import com.nezha.ngabuburit.ui.common.AppToast
import com.nezha.ngabuburit.ui.common.ConfirmSheet
import com.nezha.ngabuburit.ui.room.component.AvatarColors
import android.widget.TextView
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint class ProfileFragment : Fragment() {
    @Inject lateinit var repo: Repository
    private var _binding: FragmentProfileBinding? = null
    private val binding get() = _binding!!
    private var accountLabel = ""

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View {
        _binding = FragmentProfileBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, state: Bundle?) {
        Anim.enter(binding.root)
        viewLifecycleOwner.lifecycleScope.launch {
            runCatching { repo.me() }.onSuccess { user ->
                if (_binding == null) return@onSuccess
                binding.avatar.text = user.name.take(1).uppercase()
                binding.avatar.background = AvatarColors.background(user.id)
                binding.name.text = user.name
                binding.username.text = "@${user.username}"
                binding.coins.text = "${user.coins}\nkoin"
                binding.level.text = "Level ${user.level}\nTeman Ngabuburit"
                accountLabel = "${user.name}  @${user.username}"
            }.onFailure {
                if (_binding != null) AppToast.show(binding.root, "Profil belum terhubung", success = false)
            }
        }
        loadHistory()
        binding.shareProfile.setOnClickListener {
            Anim.press(it)
            val label = accountLabel.ifBlank { "Ngabuburit" }
            startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, "Ikut ngobrol bareng $label di Ngabuburit!")
            }, "Bagikan profil"))
        }
        binding.settings.setOnClickListener {
            Anim.press(it)
            ProfileSheet.newInstance(
                account = accountLabel,
                onCheckUpdate = { checkUpdate() },
                onLogout = { confirmLogout() }
            ).show(parentFragmentManager, "profile-settings")
        }
        binding.logout.setOnClickListener {
            Anim.press(it)
            confirmLogout()
        }
    }

    private fun loadHistory() {
        viewLifecycleOwner.lifecycleScope.launch {
            runCatching { repo.history() }.onSuccess { history ->
                if (_binding == null) return@onSuccess
                binding.historyList.removeAllViews()
                if (history.isEmpty()) {
                    binding.historyList.addView(TextView(requireContext()).apply {
                        text = "Belum pernah gabung room."
                        setTextColor(0xFF777777.toInt()); textSize = 14f
                        setPadding(0, 28, 0, 0)
                    })
                }
                history.distinctBy { it.room.id }.take(20).forEach { entry ->
                    val room = entry.room
                    binding.historyList.addView(TextView(requireContext()).apply {
                        text = buildString {
                            append(room.title)
                            append(if (room.is_live) "  ·  LIVE" else "  ·  ditutup")
                            append("\n@${room.host.username} · ${room.category} · gabung ${entry.joined_at.take(16)}")
                        }
                        setTextColor(0xFF000000.toInt()); textSize = 14f
                        setLineSpacing(0f, 1.3f); setPadding(0, 30, 0, 30)
                        if (room.is_live) setOnClickListener {
                            Anim.press(this)
                            (activity as? MainActivity)?.openRoom(room.id)
                        }
                    })
                }
            }
        }
    }

    private fun checkUpdate() {
        Updater.check(requireContext(), viewLifecycleOwner.lifecycleScope, parentFragmentManager, force = true) {
            if (_binding != null) AppToast.show(binding.root, "Sudah versi terbaru")
        }
    }

    private fun confirmLogout() {
        ConfirmSheet.newInstance(
            title = "Keluar dari Ngabuburit?",
            message = "Kamu harus masuk lagi untuk ikut voice room.",
            confirm = "Keluar"
        ) {
            viewLifecycleOwner.lifecycleScope.launch {
                repo.logout()
                (activity as? MainActivity)?.onLoggedOut()
            }
        }.show(parentFragmentManager, "confirm-logout")
    }

    override fun onDestroyView() { super.onDestroyView(); _binding = null }
}
