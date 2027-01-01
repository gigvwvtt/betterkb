package ru.betterkb.mobile.settings.appearance

import ru.betterkb.mobile.engine.Engine
import ru.betterkb.mobile.settings.core.EngineSession

data class ThemeSnapshot(
    val active: ThemeSpec,
    val choices: List<ThemeChoiceUi>,
    val rawCount: Int,
    val previewText: String
)

data class ThemeIdentity(val key: String, val name: String)

fun interface NightModeProvider {
    fun isNightMode(): Boolean
}

/** Engine boundary for themes, palette snapshot and theme selection. */
interface ThemeGateway {
    fun snapshot(): ThemeSnapshot?
    fun knownThemes(): List<ThemeIdentity>
    fun isNightMode(): Boolean
    fun setTheme(key: String): Boolean
    fun activeThemeKey(): String
    fun flushState()
}

class EngineThemeGateway(
    private val session: EngineSession,
    private val nightMode: NightModeProvider
) : ThemeGateway {
    override fun snapshot(): ThemeSnapshot? {
        val engine = session.engine() ?: return null
        val active = themeSpec(engine.theme())
        val choices = ArrayList<ThemeChoiceUi>()
        val raw = engine.themes()
        val hasSystem = raw.any { ru.betterkb.mobile.theme.ThemeResolver.isSystem(it.key) }
        if (!hasSystem) {
            choices.add(ThemeChoiceUi(ru.betterkb.mobile.theme.ThemeResolver.SYSTEM_KEY, true, active))
        }
        for (theme in raw) {
            val spec = themeSpec(theme)
            val system = ru.betterkb.mobile.theme.ThemeResolver.isSystem(theme.key)
            choices.add(ThemeChoiceUi(theme.key, system, if (system) active else spec))
        }
        if (choices.isEmpty()) {
            choices.add(ThemeChoiceUi(active.key, false, active))
        }
        return ThemeSnapshot(
            active = active,
            choices = choices,
            rawCount = raw.size,
            previewText = engine.text() ?: ""
        )
    }

    override fun knownThemes(): List<ThemeIdentity> {
        val engine = session.engine() ?: return emptyList()
        return engine.themes().map { ThemeIdentity(it.key ?: "", it.name ?: "") }
    }

    override fun isNightMode(): Boolean = nightMode.isNightMode()

    override fun setTheme(key: String): Boolean =
        session.engine()?.setTheme(key) ?: false

    override fun activeThemeKey(): String =
        session.engine()?.theme()?.key ?: ""

    override fun flushState() {
        session.engine()?.flushState()
    }

    private fun themeSpec(theme: Engine.Theme?): ThemeSpec {
        val t = theme ?: Engine.Theme()
        return ThemeSpec(
            key = t.key ?: "",
            name = t.name ?: "Fresh",
            dark = t.dark,
            bg1 = t.bg1,
            bg2 = t.bg2,
            keyBg = t.keyBg,
            keyFg = t.keyFg,
            buttonBg = t.buttonBg,
            actionBg = t.actionBg,
            actionFg = t.actionFg,
            spaceBg = t.spaceBg,
            suggestionFg = t.suggestionFg,
            swipe = t.swipe,
            companionIsDark = t.companionIsDark
        )
    }
}
