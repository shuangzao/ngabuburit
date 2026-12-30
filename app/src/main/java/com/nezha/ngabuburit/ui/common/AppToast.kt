package com.nezha.ngabuburit.ui.common

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import com.nezha.ngabuburit.R
import com.nezha.ngabuburit.databinding.ComponentToastBinding

/**
 * Toast Threads: pill putih melayang di bawah, ikon + teks hitam,
 * masuk/keluar animasi. Menggantikan Toast sistem di seluruh aplikasi.
 */
object AppToast {
    private var current: View? = null

    fun show(context: Context, message: String, success: Boolean = true) {
        val activity = context.findActivity() ?: return
        show(activity, message, success)
    }

    fun show(view: View, message: String, success: Boolean = true) {
        val activity = view.context.findActivity() ?: return
        show(activity, message, success)
    }

    private fun show(activity: Activity, message: String, success: Boolean) {
        val decor = activity.window.decorView as? ViewGroup ?: return
        current?.let { old ->
            old.animate().cancel()
            (old.parent as? ViewGroup)?.removeView(old)
        }
        val binding = ComponentToastBinding.inflate(LayoutInflater.from(activity), decor, false)
        binding.toastText.text = message
        binding.toastIcon.setImageResource(if (success) R.drawable.ic_check else R.drawable.ic_info)
        val density = activity.resources.displayMetrics.density
        val params = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            bottomMargin = (96 * density).toInt()
            leftMargin = (24 * density).toInt()
            rightMargin = (24 * density).toInt()
        }
        val toast = binding.root
        toast.layoutParams = params
        toast.alpha = 0f
        toast.translationY = 36f
        toast.scaleX = 0.94f
        toast.scaleY = 0.94f
        decor.addView(toast)
        current = toast
        toast.animate().alpha(1f).translationY(0f).scaleX(1f).scaleY(1f)
            .setDuration(300).setInterpolator(android.view.animation.DecelerateInterpolator())
            .withEndAction {
                toast.postDelayed({
                    if (current !== toast) return@postDelayed
                    toast.animate().alpha(0f).translationY(24f).setDuration(260)
                        .withEndAction {
                            (toast.parent as? ViewGroup)?.removeView(toast)
                            if (current === toast) current = null
                        }.start()
                }, 2400)
            }.start()
    }

    private fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
}
