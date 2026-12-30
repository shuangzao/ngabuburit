package com.nezha.ngabuburit.ui.room.component

import android.graphics.Color
import android.graphics.drawable.GradientDrawable

/** Avatar netral Threads: gradasi abu deterministik per pengguna. */
object AvatarColors {
    private val palette = listOf(
        intArrayOf(Color.parseColor("#3A3A3A"), Color.parseColor("#5A5A5A")),
        intArrayOf(Color.parseColor("#2E2E2E"), Color.parseColor("#4D4D4D")),
        intArrayOf(Color.parseColor("#444444"), Color.parseColor("#666666")),
        intArrayOf(Color.parseColor("#333333"), Color.parseColor("#555555")),
        intArrayOf(Color.parseColor("#262626"), Color.parseColor("#454545")),
        intArrayOf(Color.parseColor("#3D3D3D"), Color.parseColor("#606060")),
        intArrayOf(Color.parseColor("#2A2A2A"), Color.parseColor("#4A4A4A")),
        intArrayOf(Color.parseColor("#383838"), Color.parseColor("#585858")),
    )

    fun background(id: Long): GradientDrawable {
        val colors = palette[((id % palette.size) + palette.size).toInt() % palette.size]
        return GradientDrawable(GradientDrawable.Orientation.TL_BR, colors).apply {
            shape = GradientDrawable.OVAL
        }
    }
}
