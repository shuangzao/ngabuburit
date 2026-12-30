package com.nezha.ngabuburit.ui.room.component
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
/** Warna avatar deterministik per pengguna, dipakai kursi, host, dan chat. */
object AvatarColors {
    private val palette = listOf(
        intArrayOf(Color.parseColor("#0F766E"), Color.parseColor("#10B981")),
        intArrayOf(Color.parseColor("#92400E"), Color.parseColor("#E8C476")),
        intArrayOf(Color.parseColor("#1E40AF"), Color.parseColor("#38BDF8")),
        intArrayOf(Color.parseColor("#6D28D9"), Color.parseColor("#C084FC")),
        intArrayOf(Color.parseColor("#9D174D"), Color.parseColor("#FB7185")),
        intArrayOf(Color.parseColor("#365314"), Color.parseColor("#A3E635")),
        intArrayOf(Color.parseColor("#7C2D12"), Color.parseColor("#FB923C")),
        intArrayOf(Color.parseColor("#134E4A"), Color.parseColor("#2DD4BF")),
    )
    fun background(id: Long): GradientDrawable {
        val colors = palette[((id % palette.size) + palette.size).toInt() % palette.size]
        return GradientDrawable(GradientDrawable.Orientation.TL_BR, colors).apply {
            shape = GradientDrawable.OVAL
        }
    }
}
