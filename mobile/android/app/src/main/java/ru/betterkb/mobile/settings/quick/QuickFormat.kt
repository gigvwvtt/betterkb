package ru.betterkb.mobile.settings.quick

import android.content.Context
import ru.betterkb.mobile.R

object QuickFormat {
    fun quickSummary(context: Context, count: Int): String {
        if (count <= 0) return context.getString(R.string.variant_final_home_quick_zero)
        val mod100 = count % 100
        val mod10 = mod100 % 10
        val res = when {
            mod100 > 10 && mod100 < 20 -> R.string.variant_final_home_quick_many
            mod10 == 1 -> R.string.variant_final_home_quick_one
            mod10 in 2..4 -> R.string.variant_final_home_quick_few
            else -> R.string.variant_final_home_quick_many
        }
        return context.getString(res, count)
    }
}
