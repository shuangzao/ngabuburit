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
// Animasi room: ring bicara, equalizer, skeleton shimmer, gift melayang.
fun Anim.ringPulse(view: View): android.animation.AnimatorSet {
    val sx = ObjectAnimator.ofFloat(view, View.SCALE_X, 1f, 1.18f, 1f)
    val sy = ObjectAnimator.ofFloat(view, View.SCALE_Y, 1f, 1.18f, 1f)
    val alpha = ObjectAnimator.ofFloat(view, View.ALPHA, 0.95f, 0.25f, 0.95f)
    return android.animation.AnimatorSet().apply {
        playTogether(sx, sy, alpha); duration = 1100
        listOf(sx, sy, alpha).forEach { it.repeatCount = ObjectAnimator.INFINITE }
        start()
    }
}
fun Anim.equalizer(bars: List<View>): List<ObjectAnimator> = bars.mapIndexed { i, bar ->
    ObjectAnimator.ofFloat(bar, View.SCALE_Y, 0.35f, 1f, 0.55f, 0.9f, 0.35f).apply {
        duration = 520L + i * 90L; repeatCount = ObjectAnimator.INFINITE; start()
    }
}
fun Anim.shimmer(view: View): ObjectAnimator =
    ObjectAnimator.ofFloat(view, View.ALPHA, 0.45f, 1f, 0.45f).apply {
        duration = 1200; repeatCount = ObjectAnimator.INFINITE; start()
    }
fun Anim.giftFloat(view: View, driftX: Float) {
    view.alpha = 0f; view.translationY = 0f; view.translationX = 0f
    view.scaleX = 0.6f; view.scaleY = 0.6f
    view.animate().alpha(1f).scaleX(1.15f).scaleY(1.15f).setDuration(260)
        .withEndAction {
            view.animate().alpha(0f).translationY(-460f).translationX(driftX)
                .rotation(if (driftX >= 0) 18f else -18f).setDuration(1500)
                .setInterpolator(DecelerateInterpolator()).start()
        }.start()
}

/** Wave bicara: ring konsentris mengembang bergelombang dari avatar. */
fun Anim.waveRings(rings: List<View>): android.animation.AnimatorSet {
    val animators = rings.flatMapIndexed { i, ring ->
        ring.alpha = 0f
        val sx = ObjectAnimator.ofFloat(ring, View.SCALE_X, 0.82f, 1.28f)
        val sy = ObjectAnimator.ofFloat(ring, View.SCALE_Y, 0.82f, 1.28f)
        val alpha = ObjectAnimator.ofFloat(ring, View.ALPHA, 0.75f, 0f)
        listOf(sx, sy, alpha).onEach {
            it.duration = 1500
            it.startDelay = i * 380L
            it.repeatCount = ObjectAnimator.INFINITE
            it.interpolator = DecelerateInterpolator()
        }
    }
    return android.animation.AnimatorSet().apply {
        playTogether(animators); start()
    }
}

/** Putar chevron collapse/expand dengan overshoot halus. */
fun Anim.rotateTo(view: View, degrees: Float) {
    view.animate().rotation(degrees).setDuration(320)
        .setInterpolator(OvershootInterpolator(1.4f)).start()
}
