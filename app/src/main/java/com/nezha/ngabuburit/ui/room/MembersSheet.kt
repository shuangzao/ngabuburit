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
    private var _binding: BottomSheetMembersBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View {
        _binding = BottomSheetMembersBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, state: Bundle?) {
        super.onViewCreated(view, state)
        binding.subtitle.text = "${members.size} anggota di room ini"
        binding.empty.isVisible = members.isEmpty()
        binding.memberList.layoutManager = LinearLayoutManager(requireContext())
        binding.memberList.adapter = MemberAdapter(members, hostId)
        binding.close.setOnClickListener { Anim.press(it); dismiss() }
    }

    override fun onDestroyView() { super.onDestroyView(); _binding = null }

    companion object {
        fun newInstance(members: List<Member>, hostId: Long) = MembersSheet().apply {
            this.members = members
            this.hostId = hostId
        }
    }

    class MemberAdapter(private val items: List<Member>, private val hostId: Long) :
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
                    member.id == hostId -> "Host"
                    member.seat != null -> "Kursi ${member.seat}"
                    else -> "Pendengar"
                }
                Anim.enter(root, position * 45L)
            }
        }
        class Holder(val binding: ItemMemberBinding) : RecyclerView.ViewHolder(binding.root)
    }
}
