package com.nezha.ngabuburit.ui.room

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.nezha.ngabuburit.R
import com.nezha.ngabuburit.core.animation.Anim
import com.nezha.ngabuburit.data.Repository
import com.nezha.ngabuburit.data.model.Gift
import com.nezha.ngabuburit.databinding.BottomSheetGiftBinding
import com.nezha.ngabuburit.databinding.ItemGiftBinding
import com.nezha.ngabuburit.ui.common.AppSheet
import com.nezha.ngabuburit.ui.common.AppToast
import com.nezha.ngabuburit.ui.common.userMessage
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint class GiftSheet : AppSheet() {
    var onSent: ((String) -> Unit)? = null
    @Inject lateinit var repo: Repository
    private var _binding: BottomSheetGiftBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View {
        _binding = BottomSheetGiftBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, state: Bundle?) {
        super.onViewCreated(view, state)
        val roomId = requireArguments().getLong("roomId")
        binding.close.setOnClickListener { Anim.press(it); dismiss() }
        binding.giftGrid.layoutManager = GridLayoutManager(requireContext(), 4)
        viewLifecycleOwner.lifecycleScope.launch {
            runCatching { repo.me() }
                .onSuccess { if (_binding != null) binding.coins.text = "Saldo ${it.coins} koin" }
            runCatching { repo.gifts() }
                .onSuccess { gifts ->
                    if (_binding == null) return@onSuccess
                    binding.giftEmpty.isVisible = gifts.isEmpty()
                    binding.giftGrid.adapter = GiftAdapter(gifts) { gift -> send(roomId, gift) }
                }
                .onFailure {
                    if (_binding != null) {
                        binding.giftEmpty.isVisible = true
                        binding.giftEmpty.text = it.userMessage()
                    }
                }
        }
    }

    private fun send(roomId: Long, gift: Gift) {
        viewLifecycleOwner.lifecycleScope.launch {
            runCatching { repo.sendGift(roomId, gift.id) }
                .onSuccess {
                    if (_binding != null) binding.coins.text = "Saldo ${it.coins} koin"
                    onSent?.invoke(gift.name)
                    dismiss()
                }
                .onFailure { AppToast.show(binding.root, it.userMessage(), success = false) }
        }
    }

    override fun onDestroyView() { super.onDestroyView(); _binding = null }

    companion object {
        fun newInstance(roomId: Long, onSent: ((String) -> Unit)? = null) = GiftSheet().apply {
            arguments = Bundle().apply { putLong("roomId", roomId) }
            this.onSent = onSent
        }
    }

    class GiftAdapter(private val items: List<Gift>, private val onClick: (Gift) -> Unit) :
        RecyclerView.Adapter<GiftAdapter.Holder>() {
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = Holder(
            ItemGiftBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        )
        override fun getItemCount() = items.size
        override fun onBindViewHolder(holder: Holder, position: Int) {
            val gift = items[position]
            with(holder.binding) {
                icon.setImageResource(when (gift.icon.lowercase()) {
                    "heart" -> R.drawable.ic_heart
                    "sparkles", "star" -> R.drawable.ic_sparkles
                    "crown" -> R.drawable.ic_crown
                    "trophy" -> R.drawable.ic_trophy
                    else -> R.drawable.ic_gift
                })
                name.text = gift.name
                price.text = "${gift.price} koin"
                root.setOnClickListener { Anim.press(root); onClick(gift) }
                Anim.enter(root, position * 50L)
            }
        }
        class Holder(val binding: ItemGiftBinding) : RecyclerView.ViewHolder(binding.root)
    }
}
