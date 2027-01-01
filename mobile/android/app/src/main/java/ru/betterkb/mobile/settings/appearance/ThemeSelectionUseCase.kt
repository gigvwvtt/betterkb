package ru.betterkb.mobile.settings.appearance

import ru.betterkb.mobile.settings.core.SettingsLogger
import ru.betterkb.mobile.settings.core.SettingsResult
import ru.betterkb.mobile.theme.ThemeResolver

data class ThemeSelection(val stored: String, val actualKey: String)

/** Keeps stored theme preference and engine theme consistent. */
class ThemeSelectionUseCase(
    private val store: AppearanceStore,
    private val gateway: ThemeGateway,
    private val logger: SettingsLogger
) {
    fun syncStoredTheme() {
        val stored = store.storedTheme()
        if (stored.isEmpty()) {
            val current = gateway.activeThemeKey()
            if (current.isNotEmpty()) store.setStoredTheme(current, commit = true)
            return
        }
        var resolved = ThemeStateModel.resolveRequested(stored, gateway.isNightMode())
        if (resolved.isEmpty()) return
        if (!ThemeResolver.isSystem(stored)) {
            val known = gateway.knownThemes()
            var exists = false
            for (theme in known) {
                if (theme.key.equals(stored, ignoreCase = true) ||
                    theme.name.equals(stored, ignoreCase = true)) {
                    resolved = theme.key
                    exists = true
                    break
                }
            }
            if (known.isNotEmpty() && !exists) {
                val current = gateway.activeThemeKey()
                logger.event("theme.stored_unknown", "stored=$stored fallback=$current")
                if (current.isNotEmpty()) store.setStoredTheme(current, commit = true)
                return
            }
            if (exists && resolved != stored) store.setStoredTheme(resolved, commit = true)
        }
        val current = gateway.activeThemeKey()
        if (resolved.equals(current, ignoreCase = true)) return
        if (!gateway.setTheme(resolved)) {
            logger.event("theme.sync_failed", "stored=$stored resolved=$resolved current=$current")
            return
        }
        val actual = gateway.activeThemeKey()
        if (!resolved.equals(actual, ignoreCase = true)) {
            logger.event("theme.sync_mismatch",
                "stored=$stored resolved=$resolved actual=$actual")
        }
        gateway.flushState()
    }

    fun select(themeKey: String, system: Boolean): SettingsResult<ThemeSelection> {
        val requestedStored = if (system) ThemeResolver.SYSTEM_KEY else themeKey
        var resolved = ThemeStateModel.resolveRequested(requestedStored, gateway.isNightMode())
        if (resolved.isEmpty()) {
            return SettingsResult.Err("empty_theme")
        }
        var ok = gateway.setTheme(resolved)
        if (!ok) {
            val match = gateway.knownThemes().firstOrNull {
                it.key.equals(resolved, ignoreCase = true) ||
                    it.name.equals(resolved, ignoreCase = true)
            }
            if (match != null) {
                resolved = match.key
                ok = gateway.setTheme(resolved)
            }
        }
        if (!ok) {
            logger.event("theme.change_failed", "requested=$requestedStored resolved=$resolved")
            return SettingsResult.Err("set_failed")
        }
        val actual = gateway.activeThemeKey()
        if (actual.isEmpty() || !actual.equals(resolved, ignoreCase = true)) {
            logger.event("theme.verify_failed",
                "requested=$requestedStored resolved=$resolved actual=$actual")
            return SettingsResult.Err("verify_failed")
        }
        val stored = ThemeStateModel.storedAfterSelection(requestedStored, actual)
        store.setStoredTheme(stored, commit = true)
        gateway.flushState()
        logger.event("theme.change", "stored=$stored resolved=$actual")
        return SettingsResult.Ok(ThemeSelection(stored, actual))
    }
}
