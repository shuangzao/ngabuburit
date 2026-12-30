package com.nezha.ngabuburit.ui.room
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.nezha.ngabuburit.core.animation.Anim
import com.nezha.ngabuburit.data.Repository
import com.nezha.ngabuburit.data.model.Gift
import com.nezha.ngabuburit.databinding.BottomSheetGiftBinding
import com.nezha.ngabuburit.databinding.ItemGiftBinding
import com.nezha.ngabuburit.ui.common.userMessage
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject
@AndroidEntryPoint class GiftSheet : BottomSheetDialogFragment() {
    var onSent: ((String) -> Unit)? = null
    @Inject lateinit var repo: Repository
    private var _binding: BottomSheetGiftBinding? = null
    private val binding get() = _binding!!
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View {
        _binding = BottomSheetGiftBinding.inflate(inflater, container, false); return binding.root
    }
    override fun onViewCreated(view: View, state: Bundle?) {
        val roomId = requireArguments().getLong("roomId")
        binding.giftGrid.layoutManager = GridLayoutManager(requireContext(), 4)
        viewLifecycleOwner.lifecycleScope.launch {
            runCatching { repo.me() }.onSuccess { binding.coins.text = "Saldo ${it.coins} koin" }
            runCatching { repo.gifts() }.onSuccess { gifts ->
                binding.giftGrid.adapter = GiftAdapter(gifts) { gift ->
                    viewLifecycleOwner.lifecycleScope.launch {
                        runCatching { repo.sendGift(roomId, gift.id) }
                            .onSuccess {
                                binding.coins.text = "Saldo ${it.coins} koin"
                                onSent?.invoke(gift.name)
                                dismiss()
                            }.onFailure {
                                Toast.makeText(requireContext(), it.userMessage(), Toast.LENGTH_SHORT).show()
                            }
                    }
                }
            }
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
            ItemGiftBinding.inflate(LayoutInflater.from(parent.context), parent, false))
        override fun getItemCount() = items.size
        override fun onBindViewHolder(holder: Holder, position: Int) {
            val gift = items[position]
            with(holder.binding) {
                
                name.text = gift.name
                price.text = "${gift.price} koin"
                root.setOnClickListener { Anim.press(root); onClick(gift) }
                Anim.enter(root, position * 50L)
            }
        }
        class Holder(val binding: ItemGiftBinding) : RecyclerView.ViewHolder(binding.root)
    }
}
