package ru.betterkb.mobile.settings.core

import android.content.Context

/** Small bridge for feature code that still needs localized text outside Compose. */
class PlatformStrings(private val context: Context) {
    fun text(resId: Int, vararg args: Any): String =
        if (args.isEmpty()) context.getString(resId) else context.getString(resId, *args)
}
