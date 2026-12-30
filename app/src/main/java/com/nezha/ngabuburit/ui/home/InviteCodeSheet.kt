package com.nezha.ngabuburit.ui.home

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.lifecycle.lifecycleScope
import com.nezha.ngabuburit.core.animation.Anim
import com.nezha.ngabuburit.data.Repository
import com.nezha.ngabuburit.databinding.BottomSheetInviteBinding
import com.nezha.ngabuburit.ui.common.AppSheet
import com.nezha.ngabuburit.ui.common.AppToast
import com.nezha.ngabuburit.ui.common.userMessage
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Gabung room terkunci memakai kode undangan dari host. */
@AndroidEntryPoint class InviteCodeSheet : AppSheet() {
    var onJoined: ((Long) -> Unit)? = null
    @Inject lateinit var repo: Repository
    private var _binding: BottomSheetInviteBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View {
        _binding = BottomSheetInviteBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, state: Bundle?) {
        super.onViewCreated(view, state)
        binding.joinCode.setOnClickListener {
            Anim.press(it)
            val code = binding.codeInput.text.toString().trim()
            if (code.isEmpty()) {
                AppToast.show(binding.root, "Kode undangan kosong", success = false)
                return@setOnClickListener
            }
            viewLifecycleOwner.lifecycleScope.launch {
                runCatching { repo.joinByCode(code) }
                    .onSuccess { detail -> dismiss(); onJoined?.invoke(detail.room.id) }
                    .onFailure {
                        if (_binding != null) {
                            AppToast.show(binding.root, it.userMessage(), success = false)
                        }
                    }
            }
        }
    }

    override fun onDestroyView() { super.onDestroyView(); _binding = null }

    companion object {
        fun newInstance(onJoined: (Long) -> Unit) = InviteCodeSheet().apply {
            this.onJoined = onJoined
        }
    }
}
