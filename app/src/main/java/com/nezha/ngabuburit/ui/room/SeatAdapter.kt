package com.nezha.ngabuburit.ui.room
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.nezha.ngabuburit.R
import com.nezha.ngabuburit.core.animation.Anim
import com.nezha.ngabuburit.data.model.Member
import com.nezha.ngabuburit.databinding.ItemSeatBinding
class SeatAdapter : RecyclerView.Adapter<SeatAdapter.Holder>() {
    private var items: List<Member> = emptyList()
    private var speakingId: Long? = null
    fun submit(list: List<Member>) { items = list; notifyDataSetChanged() }
    fun setSpeaking(id: Long?) { speakingId = id; notifyDataSetChanged() }
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = Holder(
        ItemSeatBinding.inflate(LayoutInflater.from(parent.context), parent, false))
    override fun getItemCount() = items.size
    override fun onBindViewHolder(holder: Holder, position: Int) {
        val member = items[position]
        with(holder.binding) {
            avatar.text = member.name.take(1).uppercase()
            avatar.setBackgroundResource(
                if (member.id == speakingId) R.drawable.bg_seat_speaking else R.drawable.bg_circle)
            name.text = member.name
            role.text = when {
                member.muted -> "Mic mati"
                member.role == "host" -> "Host"
                member.seat != null -> "Pembicara"
                else -> "Pendengar"
            }
            Anim.enter(root, position * 50L)
        }
    }
    class Holder(val binding: ItemSeatBinding) : RecyclerView.ViewHolder(binding.root)
}
