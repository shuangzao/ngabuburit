package com.nezha.ngabuburit.core.animation
import android.animation.ObjectAnimator
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
object Anim {
    fun press(view: View) {
        view.animate().scaleX(0.94f).scaleY(0.94f).setDuration(90).withEndAction {
            view.animate().scaleX(1f).scaleY(1f).setDuration(220)
                .setInterpolator(OvershootInterpolator(2f)).start()
        }.start()
    }
    fun enter(view: View, delay: Long = 0) {
        view.alpha = 0f; view.translationY = 36f
        view.animate().alpha(1f).translationY(0f).setStartDelay(delay)
            .setDuration(380).setInterpolator(DecelerateInterpolator()).start()
    }
    fun pulse(view: View): ObjectAnimator =
        ObjectAnimator.ofFloat(view, View.SCALE_X, 1f, 1.08f, 1f).apply {
            duration = 900; repeatCount = ObjectAnimator.INFINITE
            addUpdateListener { view.scaleY = view.scaleX }
        }
    fun floatUp(view: View) {
        view.alpha = 1f; view.translationY = 0f
        view.animate().alpha(0f).translationY(-220f).setDuration(1200)
            .setInterpolator(DecelerateInterpolator()).start()
    }
}
