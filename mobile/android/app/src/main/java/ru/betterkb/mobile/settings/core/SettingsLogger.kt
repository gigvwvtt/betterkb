package ru.betterkb.mobile.settings.core

import ru.betterkb.mobile.logging.DebugLog
import ru.betterkb.mobile.logging.DebugMetrics

/** Structured, bounded observability seam. Release builds stay silent. */
interface SettingsLogger {
    fun event(event: String, fields: String = "")
    fun metric(name: String, value: Long = 1L)
}

class DebugSettingsLogger(private val enabled: Boolean) : SettingsLogger {
    override fun event(event: String, fields: String) {
        if (!enabled || !DebugLog.isEnabled()) return
        DebugMetrics.increment("settings.$event")
        val line = if (fields.isEmpty()) "ev=settings.$event"
        else "ev=settings.$event $fields"
        DebugLog.i(TAG, line)
    }

    override fun metric(name: String, value: Long) {
        if (!enabled || !DebugMetrics.isEnabled()) return
        DebugMetrics.observe("settings.$name", value)
    }

    companion object {
        const val TAG = "betterkb.settings"
    }
}

class NoopSettingsLogger : SettingsLogger {
    override fun event(event: String, fields: String) = Unit
    override fun metric(name: String, value: Long) = Unit
}
