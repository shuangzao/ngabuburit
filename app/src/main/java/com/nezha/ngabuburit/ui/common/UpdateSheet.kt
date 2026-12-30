package com.nezha.ngabuburit.ui.common

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.nezha.ngabuburit.core.animation.Anim
import com.nezha.ngabuburit.core.update.Updater
import com.nezha.ngabuburit.databinding.BottomSheetUpdateBinding

/** Sheet modal pembaruan aplikasi, pengganti AlertDialog updater. */
class UpdateSheet : AppSheet() {
    private var _binding: BottomSheetUpdateBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View {
        _binding = BottomSheetUpdateBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, state: Bundle?) {
        super.onViewCreated(view, state)
        val name = requireArguments().getString("name").orEmpty()
        val apkUrl = requireArguments().getString("apkUrl").orEmpty()
        binding.title.text = "Versi baru $name"
        binding.message.text = "Ngabuburit $name sudah tersedia. Unduh dan pasang sekarang?"
        binding.download.setOnClickListener {
            Anim.press(it)
            Updater.download(requireContext(), name, apkUrl)
            AppToast.show(it, "Mengunduh Ngabuburit $name")
            dismiss()
        }
        binding.later.setOnClickListener { Anim.press(it); dismiss() }
    }

    override fun onDestroyView() { super.onDestroyView(); _binding = null }

    companion object {
        fun newInstance(name: String, apkUrl: String) = UpdateSheet().apply {
            arguments = Bundle().apply { putString("name", name); putString("apkUrl", apkUrl) }
        }
    }
}
