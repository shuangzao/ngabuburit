package com.nezha.ngabuburit.ui.room

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.nezha.ngabuburit.core.animation.Anim
import com.nezha.ngabuburit.data.model.Member
import com.nezha.ngabuburit.databinding.BottomSheetMemberActionBinding
import com.nezha.ngabuburit.ui.common.AppSheet

/** Aksi host ke anggota: kursi naik/turun, mic, bisukan chat, keluarkan. */
class MemberActionSheet : AppSheet() {
    var onSeat: ((Member) -> Unit)? = null
    var onMic: ((Member) -> Unit)? = null
    var onChatMute: ((Member) -> Unit)? = null
    var onKick: ((Member, Boolean) -> Unit)? = null
    private var member: Member? = null
    private var _binding: BottomSheetMemberActionBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View {
        _binding = BottomSheetMemberActionBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, state: Bundle?) {
        super.onViewCreated(view, state)
        val member = member ?: return dismiss()
        binding.memberName.text = member.name
        binding.memberMeta.text = buildString {
            append("@${member.username} · skor ${member.score}")
            if (member.hand_raised) append(" · tangan diangkat")
            if (member.chat_muted) append(" · chat dibisukan")
        }
        binding.seatAction.text =
            if (member.seat != null) "Turunkan dari kursi ${member.seat}"
            else "Naikkan ke kursi pembicara"
        binding.micAction.text = if (member.muted) "Hidupkan mic anggota" else "Bisukan mic anggota"
        binding.chatMuteAction.text =
            if (member.chat_muted) "Buka bisu chat" else "Bisukan chat (moderasi)"
        binding.seatAction.setOnClickListener { Anim.press(it); dismiss(); onSeat?.invoke(member) }
        binding.micAction.setOnClickListener { Anim.press(it); dismiss(); onMic?.invoke(member) }
        binding.chatMuteAction.setOnClickListener { Anim.press(it); dismiss(); onChatMute?.invoke(member) }
        binding.kickAction.setOnClickListener { Anim.press(it); dismiss(); onKick?.invoke(member, false) }
        binding.banAction.setOnClickListener { Anim.press(it); dismiss(); onKick?.invoke(member, true) }
    }

    override fun onDestroyView() { super.onDestroyView(); _binding = null }

    companion object {
        fun newInstance(
            member: Member,
            onSeat: (Member) -> Unit, onMic: (Member) -> Unit,
            onChatMute: (Member) -> Unit, onKick: (Member, Boolean) -> Unit
        ) = MemberActionSheet().apply {
            this.member = member; this.onSeat = onSeat; this.onMic = onMic
            this.onChatMute = onChatMute; this.onKick = onKick
        }
    }
}
