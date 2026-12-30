package com.nezha.ngabuburit.ui.room
import android.animation.AnimatorSet
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import com.nezha.ngabuburit.R
import com.nezha.ngabuburit.core.animation.Anim
import com.nezha.ngabuburit.core.animation.equalizer
import com.nezha.ngabuburit.core.animation.ringPulse
import com.nezha.ngabuburit.core.animation.waveRings
import com.nezha.ngabuburit.data.model.Member
import com.nezha.ngabuburit.databinding.ItemSeatBinding
import com.nezha.ngabuburit.ui.room.component.AvatarColors
/** Kursi 1-10 Threads plain: host kursi 1, kosong ikon armchair bernomor. */
class SeatAdapter(private val onSeatClick: (Member?, Int) -> Unit = { _, _ -> }) : RecyclerView.Adapter<SeatAdapter.Holder>() {
    private var slots: List<Member?> = List(SEATS) { null }
    private var hostId: Long? = null
    private var speakingId: Long? = null
    private var firstBind = true
    fun submit(members: List<Member>, hostId: Long) {
        this.hostId = hostId
        val host = members.firstOrNull { it.id == hostId }
        // Kursi backend 1-9 dipetakan persis ke slot 1-9, host slot 0.
        slots = List(SEATS) { i ->
            if (i == 0) host
            else members.firstOrNull { it.id != hostId && it.seat == i.toLong() }
        }
        notifyDataSetChanged()
    }
    fun setSpeaking(id: Long?) {
        if (speakingId == id) return
        speakingId = id; notifyDataSetChanged()
    }
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = Holder(
        ItemSeatBinding.inflate(LayoutInflater.from(parent.context), parent, false))
    override fun getItemCount() = slots.size
    override fun onBindViewHolder(holder: Holder, position: Int) {
        val member = slots[position]
        holder.ringAnim?.cancel(); holder.ringAnim = null
        holder.waveAnim?.cancel(); holder.waveAnim = null
        holder.eqAnims.forEach { it.cancel() }; holder.eqAnims = emptyList()
        with(holder.binding) {
            root.setOnClickListener { Anim.press(root); onSeatClick(member, position) }
            if (member == null) {
                avatar.text = ""; avatar.setBackgroundResource(R.drawable.bg_seat_empty)
                emptyIcon.isVisible = true; micBadge.isVisible = false
                name.text = "${position + 1}"; ring.alpha = 0f; eq.isVisible = false
                wave1.alpha = 0f; wave2.alpha = 0f; wave3.alpha = 0f
            } else {
                emptyIcon.isVisible = false; micBadge.isVisible = true
                avatar.text = member.name.take(1).uppercase()
                avatar.background = AvatarColors.background(member.id)
                name.text = when { member.id == hostId -> "${member.name} · Host"; member.hand_raised -> "${member.name} · tangan"; else -> member.name }
                micBadge.setBackgroundResource(
                    if (member.muted) R.drawable.bg_badge_off else R.drawable.bg_control_active)
                micIcon.setImageResource(
                    if (member.muted) R.drawable.ic_mic_off else R.drawable.ic_mic)
                micIcon.setColorFilter(
                    if (member.muted) 0xFF000000.toInt() else 0xFFFFFFFF.toInt())
                val speaking = member.id == speakingId && !member.muted
                ring.alpha = if (speaking) 0.95f else 0f
                eq.isVisible = speaking
                if (speaking) {
                    holder.ringAnim = Anim.ringPulse(ring)
                    holder.waveAnim = Anim.waveRings(listOf(wave1, wave2, wave3))
                    holder.eqAnims = Anim.equalizer(listOf(eq1, eq2, eq3, eq4))
                } else {
                    wave1.alpha = 0f; wave2.alpha = 0f; wave3.alpha = 0f
                }
            }
            if (firstBind) Anim.enter(root, position * 45L)
        }
        if (position == slots.lastIndex) firstBind = false
    }
    override fun onViewRecycled(holder: Holder) {
        holder.ringAnim?.cancel(); holder.ringAnim = null
        holder.waveAnim?.cancel(); holder.waveAnim = null
        holder.eqAnims.forEach { it.cancel() }; holder.eqAnims = emptyList()
        super.onViewRecycled(holder)
    }
    class Holder(val binding: ItemSeatBinding) : RecyclerView.ViewHolder(binding.root) {
        var ringAnim: AnimatorSet? = null
        var waveAnim: AnimatorSet? = null
        var eqAnims: List<android.animation.ObjectAnimator> = emptyList()
    }
    companion object { const val SEATS = 10 }
}
