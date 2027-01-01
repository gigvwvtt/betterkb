package ru.betterkb.mobile.settings.language

import ru.betterkb.mobile.settings.core.EngineSession
import ru.betterkb.mobile.settings.core.PrefsStore
import java.util.Locale

interface LanguageStore {
    fun language(): String
    fun setLanguage(value: String)
    fun oneHandedSide(): String
    fun setOneHandedSide(value: String)
}

class PrefsLanguageStore(private val store: PrefsStore) : LanguageStore {
    override fun language(): String {
        val raw = store.getString(KEY_LANGUAGE, "ru")?.trim()?.lowercase(Locale.ROOT)
        return if (raw.isNullOrEmpty()) "ru" else raw
    }

    override fun setLanguage(value: String) = store.putString(KEY_LANGUAGE, value)

    override fun oneHandedSide(): String =
        normalizeOneHanded(store.getString(KEY_ONE_HANDED, "off"))

    override fun setOneHandedSide(value: String) =
        store.putString(KEY_ONE_HANDED, normalizeOneHanded(value))

    companion object {
        const val KEY_LANGUAGE = "language"
        const val KEY_ONE_HANDED = "one_handed_side"

        fun normalizeOneHanded(value: String?): String = when (value) {
            "left", "right" -> value
            else -> "off"
        }
    }
}

interface LanguageGateway {
    fun language(): String?
    fun setLanguage(code: String): Boolean
    fun layoutKey(): String?
    fun phonetic(): Boolean
    fun setPhonetic(value: Boolean): Boolean
    fun flushState()
}

class EngineLanguageGateway(private val session: EngineSession) : LanguageGateway {
    override fun language(): String? = session.engine()?.lang()

    override fun setLanguage(code: String): Boolean =
        session.engine()?.setLanguage(code) ?: false

    override fun layoutKey(): String? = session.engine()?.layoutKey()

    override fun phonetic(): Boolean = session.engine()?.phonetic() ?: false

    override fun setPhonetic(value: Boolean): Boolean =
        session.engine()?.setPhonetic(value) ?: false

    override fun flushState() {
        session.engine()?.flushState()
    }
}
