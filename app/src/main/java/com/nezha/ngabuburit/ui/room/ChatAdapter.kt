package com.nezha.ngabuburit.ui.room
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.nezha.ngabuburit.core.animation.Anim
import com.nezha.ngabuburit.data.model.ChatMessage
import com.nezha.ngabuburit.databinding.ItemChatBinding
import com.nezha.ngabuburit.ui.room.component.AvatarColors
class ChatAdapter : RecyclerView.Adapter<ChatAdapter.Holder>() {
    private var items: List<ChatMessage> = emptyList()
    private var animateFrom = 0
    fun submit(list: List<ChatMessage>) {
        if (list == items) return
        animateFrom = if (list.size > items.size) items.size else list.size
        items = list; notifyDataSetChanged()
    }
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = Holder(
        ItemChatBinding.inflate(LayoutInflater.from(parent.context), parent, false))
    override fun getItemCount() = items.size
    override fun onBindViewHolder(holder: Holder, position: Int) {
        val msg = items[position]
        with(holder.binding) {
            chatAvatar.text = msg.user.name.take(1).uppercase()
            chatAvatar.background = AvatarColors.background(msg.user.id)
            who.text = "${msg.user.name}  @${msg.user.username}"
            body.text = msg.body
            if (position >= animateFrom) Anim.enter(root)
            else { root.alpha = 1f; root.translationY = 0f }
        }
    }
    class Holder(val binding: ItemChatBinding) : RecyclerView.ViewHolder(binding.root)
}
