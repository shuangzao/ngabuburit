package com.nezha.ngabuburit.ui.room
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.nezha.ngabuburit.core.animation.Anim
import com.nezha.ngabuburit.data.model.ChatMessage
import com.nezha.ngabuburit.databinding.ItemChatBinding
class ChatAdapter : RecyclerView.Adapter<ChatAdapter.Holder>() {
    private var items: List<ChatMessage> = emptyList()
    fun submit(list: List<ChatMessage>) { items = list; notifyDataSetChanged() }
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = Holder(
        ItemChatBinding.inflate(LayoutInflater.from(parent.context), parent, false))
    override fun getItemCount() = items.size
    override fun onBindViewHolder(holder: Holder, position: Int) {
        val msg = items[position]
        holder.binding.who.text = "${msg.user.name}  @${msg.user.username}"
        holder.binding.body.text = msg.body
        Anim.enter(holder.binding.root)
    }
    class Holder(val binding: ItemChatBinding) : RecyclerView.ViewHolder(binding.root)
}
