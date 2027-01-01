package ru.betterkb.mobile.settings.core

import android.content.Context

class AndroidStringProvider(context: Context) : StringProvider {
    private val app = context.applicationContext ?: context

    override fun get(resId: Int, vararg args: Any): String =
        if (args.isEmpty()) app.getString(resId) else app.getString(resId, *args)
}
