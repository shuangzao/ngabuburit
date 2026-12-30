package com.nezha.ngabuburit.ui.home
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.nezha.ngabuburit.core.animation.Anim
import com.nezha.ngabuburit.data.model.Room
import com.nezha.ngabuburit.databinding.ItemRoomBinding
class RoomAdapter(private val onClick: (Room, android.view.View) -> Unit) :
    RecyclerView.Adapter<RoomAdapter.Holder>() {
    private var items: List<Room> = emptyList()
    fun submit(list: List<Room>) { items = list; notifyDataSetChanged() }
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = Holder(
        ItemRoomBinding.inflate(LayoutInflater.from(parent.context), parent, false))
    override fun getItemCount() = items.size
    override fun onBindViewHolder(holder: Holder, position: Int) {
        val room = items[position]
        with(holder.binding) {
            title.text = room.title
            description.text = room.description.ifBlank { "Ngobrol santai sambil menunggu buka." }
            avatar.text = room.host.name.take(1).uppercase()
            meta.text = "${room.category}  ·  ${room.listeners} pendengar"
            host.text = "${room.host.name}  @${room.host.username}"
            root.setOnClickListener { Anim.press(root); onClick(room, avatar) }
            Anim.enter(root, position * 60L)
        }
    }
    class Holder(val binding: ItemRoomBinding) : RecyclerView.ViewHolder(binding.root)
}
