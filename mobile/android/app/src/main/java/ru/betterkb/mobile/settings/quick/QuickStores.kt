package ru.betterkb.mobile.settings.quick

import ru.betterkb.mobile.settings.QuickActionsPrefs
import ru.betterkb.mobile.settings.core.EngineSession
import ru.betterkb.mobile.settings.core.PrefsStore

interface QuickActionsStore {
    fun raw(): String?
    fun setRaw(value: String)
}

class PrefsQuickActionsStore(private val store: PrefsStore) : QuickActionsStore {
    override fun raw(): String? =
        if (store.contains(KEY)) store.getString(KEY, "") else null

    override fun setRaw(value: String) = store.putString(KEY, value)

    companion object {
        const val KEY = "quick_actions"
    }
}

interface QuickPreviewGateway {
    fun clipboardTexts(): List<String>?
}

class EngineQuickPreviewGateway(private val session: EngineSession) : QuickPreviewGateway {
    override fun clipboardTexts(): List<String>? {
        val entries = session.engine()?.clipboardEntries() ?: return null
        return entries.map { it.text }
    }
}

/** Raw order persistence stays compatible with the keyboard service. */
class QuickActionsPersistence(private val store: QuickActionsStore) {
    fun loadActive(): List<String> {
        val raw = store.raw()
        return QuickActionsModel.active(QuickActionsPrefs.parse(raw))
    }

    fun save(active: List<String>) {
        store.setRaw(QuickActionsPrefs.serialize(active))
    }
}
