package ru.betterkb.mobile.settings.core

import android.content.Context
import android.content.SharedPreferences

/** Minimal SharedPreferences seam so preference mapping is testable without Android. */
interface PrefsStore {
    fun getBoolean(key: String, defaultValue: Boolean): Boolean
    fun putBoolean(key: String, value: Boolean)
    fun getInt(key: String, defaultValue: Int): Int
    fun putInt(key: String, value: Int)
    fun getString(key: String, defaultValue: String?): String?
    fun putString(key: String, value: String)
    fun putStringCommit(key: String, value: String)
    fun contains(key: String): Boolean
}

class AndroidPrefsStore(private val prefs: SharedPreferences) : PrefsStore {
    override fun getBoolean(key: String, defaultValue: Boolean): Boolean =
        prefs.getBoolean(key, defaultValue)

    override fun putBoolean(key: String, value: Boolean) {
        prefs.edit().putBoolean(key, value).apply()
    }

    override fun getInt(key: String, defaultValue: Int): Int = prefs.getInt(key, defaultValue)

    override fun putInt(key: String, value: Int) {
        prefs.edit().putInt(key, value).apply()
    }

    override fun getString(key: String, defaultValue: String?): String? =
        prefs.getString(key, defaultValue)

    override fun putString(key: String, value: String) {
        prefs.edit().putString(key, value).apply()
    }

    override fun putStringCommit(key: String, value: String) {
        prefs.edit().putString(key, value).commit()
    }

    override fun contains(key: String): Boolean = prefs.contains(key)

    companion object {
        const val PREFS_NAME = "betterkb_ui"

        fun open(context: Context): PrefsStore = AndroidPrefsStore(
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        )
    }
}
