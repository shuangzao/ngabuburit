package com.nezha.ngabuburit.ui.home

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import com.nezha.ngabuburit.core.animation.Anim
import com.nezha.ngabuburit.data.model.Room
import com.nezha.ngabuburit.databinding.ItemRoomBinding
import com.nezha.ngabuburit.ui.room.component.AvatarColors

/** Baris room gaya post Threads, dipakai Beranda dan Explore. */
class RoomAdapter(
    private val onClick: (Room, View, View) -> Unit,
    private val onMore: (Room) -> Unit = {}
) : RecyclerView.Adapter<RoomAdapter.Holder>() {
    private var items: List<Room> = emptyList()
    private var animateFrom = 0

    fun submit(list: List<Room>) {
        if (list == items) return
        animateFrom = if (list.size > items.size) items.size else list.size
        items = list
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = Holder(
        ItemRoomBinding.inflate(LayoutInflater.from(parent.context), parent, false)
    )
    override fun getItemCount() = items.size

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val room = items[position]
        with(holder.binding) {
            title.text = room.title
            description.text = room.description.ifBlank { "Ngobrol santai sambil menunggu buka." }
            avatar.text = room.host.name.take(1).uppercase()
            avatar.background = AvatarColors.background(room.host.id)
            liveDot.isVisible = room.is_live
            liveBadge.isVisible = room.is_live
            meta.text = "${room.category}  ·  ${room.listeners} pendengar"
            host.text = "${room.host.name}  @${room.host.username}"
            root.setOnClickListener { Anim.press(root); onClick(room, avatar, title) }
            joinLabel.setOnClickListener { Anim.press(it); onClick(room, avatar, title) }
            more.setOnClickListener { Anim.press(it); onMore(room) }
            if (position >= animateFrom) Anim.enter(root, (position - animateFrom) * 50L)
            else { root.alpha = 1f; root.translationY = 0f }
        }
    }

    class Holder(val binding: ItemRoomBinding) : RecyclerView.ViewHolder(binding.root)
}
