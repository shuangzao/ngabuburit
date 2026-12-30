package com.nezha.ngabuburit.ui.room

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import com.nezha.ngabuburit.core.animation.Anim
import com.nezha.ngabuburit.data.model.Room
import com.nezha.ngabuburit.databinding.BottomSheetRoomDetailBinding
import com.nezha.ngabuburit.ui.common.AppSheet
import com.nezha.ngabuburit.ui.room.component.AvatarColors

/** Sheet detail room dari tombol ... di feed/Explore. */
class RoomDetailSheet : AppSheet() {
    var onJoin: ((Long) -> Unit)? = null
    private var _binding: BottomSheetRoomDetailBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View {
        _binding = BottomSheetRoomDetailBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, state: Bundle?) {
        super.onViewCreated(view, state)
        val args = requireArguments()
        val roomId = args.getLong("roomId")
        val title = args.getString("title").orEmpty()
        binding.avatar.text = args.getString("hostName").orEmpty().take(1).uppercase()
        binding.avatar.background = AvatarColors.background(args.getLong("hostId"))
        binding.title.text = title
        binding.host.text = "${args.getString("hostName")}  @${args.getString("hostUsername")}"
        binding.description.text = args.getString("description")
            ?.ifBlank { "Ngobrol santai sambil menunggu buka." }
        binding.category.text = args.getString("category")
        binding.listeners.text = "${args.getLong("listeners")} orang"
        binding.liveBadge.isVisible = args.getBoolean("isLive")
        binding.join.setOnClickListener {
            Anim.press(it)
            dismiss()
            onJoin?.invoke(roomId)
        }
        binding.share.setOnClickListener {
            Anim.press(it)
            startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, "Ikut voice room \"$title\" di Ngabuburit, yuk ngobrol bareng!")
            }, "Bagikan room"))
        }
    }

    override fun onDestroyView() { super.onDestroyView(); _binding = null }

    companion object {
        fun newInstance(room: Room, onJoin: (Long) -> Unit) = RoomDetailSheet().apply {
            arguments = Bundle().apply {
                putLong("roomId", room.id)
                putString("title", room.title)
                putString("description", room.description)
                putString("category", room.category)
                putLong("listeners", room.listeners)
                putBoolean("isLive", room.is_live)
                putLong("hostId", room.host.id)
                putString("hostName", room.host.name)
                putString("hostUsername", room.host.username)
            }
            this.onJoin = onJoin
        }
    }
}
