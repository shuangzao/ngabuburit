package com.nezha.ngabuburit.ui.common

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.nezha.ngabuburit.core.animation.Anim
import com.nezha.ngabuburit.databinding.BottomSheetConfirmBinding

/** Sheet konfirmasi reusable (keluar, dsb) pengganti AlertDialog. */
class ConfirmSheet : AppSheet() {
    var onConfirm: (() -> Unit)? = null
    private var _binding: BottomSheetConfirmBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View {
        _binding = BottomSheetConfirmBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, state: Bundle?) {
        super.onViewCreated(view, state)
        val args = requireArguments()
        binding.title.text = args.getString("title")
        binding.message.text = args.getString("message")
        binding.confirm.text = args.getString("confirm") ?: "Ya"
        binding.confirm.setOnClickListener {
            Anim.press(it)
            dismiss()
            onConfirm?.invoke()
        }
        binding.cancel.setOnClickListener { Anim.press(it); dismiss() }
    }

    override fun onDestroyView() { super.onDestroyView(); _binding = null }

    companion object {
        fun newInstance(title: String, message: String, confirm: String, onConfirm: () -> Unit) =
            ConfirmSheet().apply {
                arguments = Bundle().apply {
                    putString("title", title); putString("message", message); putString("confirm", confirm)
                }
                this.onConfirm = onConfirm
            }
    }
}
