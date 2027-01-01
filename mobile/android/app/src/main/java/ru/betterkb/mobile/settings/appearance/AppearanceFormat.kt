package ru.betterkb.mobile.settings.appearance

import android.content.Context
import ru.betterkb.mobile.R
import ru.betterkb.mobile.settings.core.ui.SettingsLabels
import ru.betterkb.mobile.theme.ThemeResolver
import ru.betterkb.mobile.ui.KeyboardSize

object AppearanceFormat {
    fun themeDisplayName(context: Context, theme: ThemeSpec): String {
        val res = SettingsLabels.themeNameRes(theme.key)
        return if (res != null) context.getString(res) else theme.name
    }

    fun selectedThemeTitle(context: Context, stored: String, theme: ThemeSpec): String =
        if (ThemeResolver.isSystem(stored)) {
            context.getString(R.string.variant_final_theme_system) + " → " +
                themeDisplayName(context, theme)
        } else {
            themeDisplayName(context, theme)
        }

    fun sizeBucket(key: String): Int = when (KeyboardSize.normalize(key)) {
        "XXS", "XS", "S" -> 0
        "M", "M+" -> 1
        "L" -> 2
        else -> 3
    }

    fun sizeShortRes(key: String): Int = when (sizeBucket(key)) {
        0 -> R.string.variant_final_size_short_compact
        1 -> R.string.variant_final_size_short_normal
        2 -> R.string.variant_final_size_short_tall
        else -> R.string.variant_final_size_short_xl
    }

    fun sizeCaptionRes(index: Int): Int = when {
        index <= 2 -> R.string.variant_final_size_small
        index <= 5 -> R.string.variant_final_size_normal
        else -> R.string.variant_final_size_xlarge
    }
}
