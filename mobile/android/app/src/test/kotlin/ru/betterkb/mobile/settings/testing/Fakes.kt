package ru.betterkb.mobile.settings.testing

import ru.betterkb.mobile.settings.core.KeyboardNotifier
import ru.betterkb.mobile.settings.core.PrefsStore
import ru.betterkb.mobile.settings.core.SettingsLogger
import ru.betterkb.mobile.settings.core.StringProvider

class InMemoryPrefsStore(initial: Map<String, Any> = emptyMap()) : PrefsStore {
    val values: MutableMap<String, Any> = initial.toMutableMap()

    override fun getBoolean(key: String, defaultValue: Boolean): Boolean =
        values[key] as? Boolean ?: defaultValue

    override fun putBoolean(key: String, value: Boolean) {
        values[key] = value
    }

    override fun getInt(key: String, defaultValue: Int): Int =
        values[key] as? Int ?: defaultValue

    override fun putInt(key: String, value: Int) {
        values[key] = value
    }

    override fun getString(key: String, defaultValue: String?): String? =
        values[key] as? String ?: defaultValue

    override fun putString(key: String, value: String) {
        values[key] = value
    }

    override fun putStringCommit(key: String, value: String) {
        values[key] = value
    }

    override fun contains(key: String): Boolean = values.containsKey(key)
}

class RecordingLogger : SettingsLogger {
    val events = ArrayList<String>()
    val metrics = ArrayList<String>()

    override fun event(event: String, fields: String) {
        events.add(if (fields.isEmpty()) event else "$event $fields")
    }

    override fun metric(name: String, value: Long) {
        metrics.add("$name=$value")
    }
}

class RecordingStrings : StringProvider {
    val calls = ArrayList<String>()

    override fun get(resId: Int, vararg args: Any): String {
        val key = "res:$resId" + if (args.isEmpty()) "" else args.joinToString("|", prefix = "|")
        calls.add(key)
        return key
    }
}

class FakeKeyboardNotifier : KeyboardNotifier {
    var settingsChanges = 0
    var profileChanges = 0

    override fun settingsChanged() {
        settingsChanges++
    }

    override fun profileChanged() {
        profileChanges++
    }
}
