package com.nezha.ngabuburit.ui.room
import android.animation.AnimatorSet
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import com.nezha.ngabuburit.R
import com.nezha.ngabuburit.core.animation.Anim
import com.nezha.ngabuburit.core.animation.ringPulse
import com.nezha.ngabuburit.data.model.Member
import com.nezha.ngabuburit.databinding.ItemSeatBinding
import com.nezha.ngabuburit.ui.room.component.AvatarColors
/** 8 kursi pembicara gaya Hago: terisi avatar besar, kosong ikon plus putus-putus. */
class SeatAdapter : RecyclerView.Adapter<SeatAdapter.Holder>() {
    private var slots: List<Member?> = List(SEATS) { null }
    private var speakingId: Long? = null
    private var firstBind = true
    fun submit(members: List<Member>, hostId: Long) {
        val speakers = members.filter { it.id != hostId && it.seat != null }
            .sortedBy { it.seat }
        slots = List(SEATS) { i -> speakers.getOrNull(i) }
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
        with(holder.binding) {
            if (member == null) {
                avatar.text = ""; avatar.setBackgroundResource(R.drawable.bg_empty_seat)
                emptyIcon.isVisible = true; micBadge.isVisible = false
                name.text = "Kosong"; role.text = "Kursi ${position + 1}"
                ring.alpha = 0f
            } else {
                emptyIcon.isVisible = false; micBadge.isVisible = true
                avatar.text = member.name.take(1).uppercase()
                avatar.background = AvatarColors.background(member.id)
                name.text = member.name
                role.text = if (member.muted) "Mic mati" else "Pembicara"
                micBadge.setBackgroundResource(
                    if (member.muted) R.drawable.bg_badge_off else R.drawable.bg_badge)
                micIcon.setImageResource(if (member.muted) R.drawable.ic_mic_off else R.drawable.ic_mic)
                val speaking = member.id == speakingId && !member.muted
                ring.alpha = if (speaking) 0.95f else 0f
                if (speaking) holder.ringAnim = Anim.ringPulse(ring)
            }
            if (firstBind) Anim.enter(root, position * 55L)
        }
        if (position == slots.lastIndex) firstBind = false
    }
    override fun onViewRecycled(holder: Holder) {
        holder.ringAnim?.cancel(); holder.ringAnim = null
        super.onViewRecycled(holder)
    }
    class Holder(val binding: ItemSeatBinding) : RecyclerView.ViewHolder(binding.root) {
        var ringAnim: AnimatorSet? = null
    }
    companion object { const val SEATS = 8 }
}
