package com.nezha.ngabuburit.ui.room.component

import android.graphics.Color
import android.graphics.drawable.GradientDrawable

/** Avatar netral Threads: gradasi abu deterministik per pengguna. */
object AvatarColors {
    private val palette = listOf(
        intArrayOf(Color.parseColor("#E8E8E8"), Color.parseColor("#D6D6D6")),
        intArrayOf(Color.parseColor("#E2E2E2"), Color.parseColor("#CFCFCF")),
        intArrayOf(Color.parseColor("#ECECEC"), Color.parseColor("#DADADA")),
        intArrayOf(Color.parseColor("#E5E5E5"), Color.parseColor("#D2D2D2")),
        intArrayOf(Color.parseColor("#DFDFDF"), Color.parseColor("#CCCCCC")),
        intArrayOf(Color.parseColor("#E9E9E9"), Color.parseColor("#D8D8D8")),
        intArrayOf(Color.parseColor("#E1E1E1"), Color.parseColor("#CECECE")),
        intArrayOf(Color.parseColor("#E6E6E6"), Color.parseColor("#D4D4D4")),
    )

    fun background(id: Long): GradientDrawable {
        val colors = palette[((id % palette.size) + palette.size).toInt() % palette.size]
        return GradientDrawable(GradientDrawable.Orientation.TL_BR, colors).apply {
            shape = GradientDrawable.OVAL
        }
    }
}
