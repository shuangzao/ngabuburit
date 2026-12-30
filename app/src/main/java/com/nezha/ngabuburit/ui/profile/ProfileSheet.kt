package com.nezha.ngabuburit.ui.profile

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.nezha.ngabuburit.BuildConfig
import com.nezha.ngabuburit.core.animation.Anim
import com.nezha.ngabuburit.databinding.BottomSheetProfileBinding
import com.nezha.ngabuburit.ui.common.AppSheet

/** Sheet pengaturan profil: cek pembaruan + keluar. */
class ProfileSheet : AppSheet() {
    var onCheckUpdate: (() -> Unit)? = null
    var onLogout: (() -> Unit)? = null
    private var _binding: BottomSheetProfileBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View {
        _binding = BottomSheetProfileBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, state: Bundle?) {
        super.onViewCreated(view, state)
        binding.account.text = requireArguments().getString("account").orEmpty()
        binding.version.text = "v${BuildConfig.VERSION_NAME}"
        binding.checkUpdate.setOnClickListener {
            Anim.press(it); dismiss(); onCheckUpdate?.invoke()
        }
        binding.logout.setOnClickListener {
            Anim.press(it); dismiss(); onLogout?.invoke()
        }
    }

    override fun onDestroyView() { super.onDestroyView(); _binding = null }

    companion object {
        fun newInstance(account: String, onCheckUpdate: () -> Unit, onLogout: () -> Unit) =
            ProfileSheet().apply {
                arguments = Bundle().apply { putString("account", account) }
                this.onCheckUpdate = onCheckUpdate
                this.onLogout = onLogout
            }
    }
}
