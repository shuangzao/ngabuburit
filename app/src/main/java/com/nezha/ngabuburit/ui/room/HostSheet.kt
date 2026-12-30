package com.nezha.ngabuburit.ui.room

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.nezha.ngabuburit.core.animation.Anim
import com.nezha.ngabuburit.data.model.Room
import com.nezha.ngabuburit.data.model.UpdateRoomBody
import com.nezha.ngabuburit.databinding.BottomSheetHostBinding
import com.nezha.ngabuburit.ui.common.AppSheet
import com.nezha.ngabuburit.ui.common.ConfirmSheet

/** Sheet host: judul/kategori/deskripsi, kunci, slow mode, rekam, undang, tutup. */
class HostSheet : AppSheet() {
    var onSave: ((UpdateRoomBody) -> Unit)? = null
    var onCloseRoom: (() -> Unit)? = null
    private var room: Room? = null
    private var slowSeconds: Long = 0
    private var _binding: BottomSheetHostBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View {
        _binding = BottomSheetHostBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, state: Bundle?) {
        super.onViewCreated(view, state)
        val room = room ?: return dismiss()
        binding.titleInput.setText(room.title)
        binding.categoryInput.setText(room.category)
        binding.descInput.setText(room.description)
        binding.lockedSwitch.isChecked = room.locked
        binding.recordingSwitch.isChecked = room.recording
        binding.recordingLabel.text =
            if (room.recording) "Sedang merekam sesi room" else "Sesi rekaman tercatat di server"
        slowSeconds = room.slow_mode_seconds
        updateSlowLabel()
        binding.inviteCode.text = room.invite_code ?: "-"
        binding.slowRow.setOnClickListener {
            Anim.press(it)
            slowSeconds = when (slowSeconds) {
                0L -> 5L; 5L -> 10L; 10L -> 30L; 30L -> 60L; else -> 0L
            }
            updateSlowLabel()
        }
        binding.inviteShare.setOnClickListener {
            Anim.press(it)
            val code = room.invite_code.orEmpty()
            startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT,
                    "Ikut voice room \"${room.title}\" di Ngabuburit! Kode undangan: $code")
            }, "Undang ke room"))
        }
        binding.save.setOnClickListener {
            Anim.press(it)
            onSave?.invoke(UpdateRoomBody(
                title = binding.titleInput.text.toString().trim(),
                category = binding.categoryInput.text.toString().trim(),
                description = binding.descInput.text.toString().trim(),
                locked = binding.lockedSwitch.isChecked,
                slow_mode_seconds = slowSeconds,
                recording = binding.recordingSwitch.isChecked))
            dismiss()
        }
        binding.closeRoom.setOnClickListener {
            Anim.press(it)
            ConfirmSheet.newInstance(
                title = "Tutup room?",
                message = "Semua peserta keluar dan room hilang dari Beranda.",
                confirm = "Tutup room"
            ) {
                dismiss()
                onCloseRoom?.invoke()
            }.show(parentFragmentManager, "confirm-close-room")
        }
    }

    private fun updateSlowLabel() {
        binding.slowLabel.text =
            if (slowSeconds == 0L) "Mati — ketuk untuk ubah" else "1 pesan tiap $slowSeconds detik — ketuk untuk ubah"
    }

    override fun onDestroyView() { super.onDestroyView(); _binding = null }

    companion object {
        fun newInstance(room: Room, onSave: (UpdateRoomBody) -> Unit, onCloseRoom: () -> Unit) =
            HostSheet().apply {
                this.room = room; this.onSave = onSave; this.onCloseRoom = onCloseRoom
            }
    }
}
