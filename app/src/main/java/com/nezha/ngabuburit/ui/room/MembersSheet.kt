package com.nezha.ngabuburit.ui.room

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.nezha.ngabuburit.core.animation.Anim
import com.nezha.ngabuburit.data.model.Member
import com.nezha.ngabuburit.databinding.BottomSheetMembersBinding
import com.nezha.ngabuburit.databinding.ItemMemberBinding
import com.nezha.ngabuburit.ui.common.AppSheet
import com.nezha.ngabuburit.ui.room.component.AvatarColors

/** Sheet peringkat/anggota room, pengganti AlertDialog peringkat. */
class MembersSheet : AppSheet() {
    private var members: List<Member> = emptyList()
    private var hostId: Long = -1
    var onMemberClick: ((Member) -> Unit)? = null
    private var _binding: BottomSheetMembersBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View {
        _binding = BottomSheetMembersBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, state: Bundle?) {
        super.onViewCreated(view, state)
        binding.subtitle.text = "${members.size} anggota · skor dari gift + chat"
        binding.empty.isVisible = members.isEmpty()
        binding.memberList.layoutManager = LinearLayoutManager(requireContext())
        binding.memberList.adapter = MemberAdapter(members.sortedByDescending { it.score }, hostId, onMemberClick)
        binding.close.setOnClickListener { Anim.press(it); dismiss() }
    }

    override fun onDestroyView() { super.onDestroyView(); _binding = null }

    companion object {
        fun newInstance(
            members: List<Member>, hostId: Long,
            onMemberClick: ((Member) -> Unit)? = null
        ) = MembersSheet().apply {
            this.members = members
            this.hostId = hostId
            this.onMemberClick = onMemberClick
        }
    }

    class MemberAdapter(private val items: List<Member>, private val hostId: Long,
        private val onClick: ((Member) -> Unit)? = null) :
        RecyclerView.Adapter<MemberAdapter.Holder>() {
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = Holder(
            ItemMemberBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        )
        override fun getItemCount() = items.size
        override fun onBindViewHolder(holder: Holder, position: Int) {
            val member = items[position]
            with(holder.binding) {
                rank.text = "${position + 1}"
                avatar.text = member.name.take(1).uppercase()
                avatar.background = AvatarColors.background(member.id)
                name.text = member.name
                username.text = "@${member.username}"
                role.text = when {
                    member.id == hostId -> "Host · ${member.score}"
                    member.seat != null -> "Kursi ${member.seat} · ${member.score}"
                    member.hand_raised -> "Angkat tangan · ${member.score}"
                    else -> "Pendengar · ${member.score}"
                }
                root.setOnClickListener { Anim.press(root); onClick?.invoke(member) }
                Anim.enter(root, position * 45L)
            }
        }
        class Holder(val binding: ItemMemberBinding) : RecyclerView.ViewHolder(binding.root)
    }
}
