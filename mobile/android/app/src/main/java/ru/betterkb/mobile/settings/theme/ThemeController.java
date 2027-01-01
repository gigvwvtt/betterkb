package ru.betterkb.mobile.settings.theme;

import android.app.Activity;
import android.content.Context;
import android.os.Build;
import android.view.View;
import android.view.Window;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import ru.betterkb.mobile.BetterKbService;
import ru.betterkb.mobile.R;
import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.settings.core.EngineGateway;
import ru.betterkb.mobile.settings.core.PrefsGateway;
import ru.betterkb.mobile.settings.core.SettingsTelemetry;
import ru.betterkb.mobile.theme.ThemeResolver;
import ru.betterkb.mobile.theme.ThemeRoles;

/** Owns stored-theme reconciliation, palette derivation/cache and system bars. */
public final class ThemeController {
    public static final String PREF_PALETTE_PREFIX = "variant_final_palette_";

    private final Activity activity;
    private final PrefsGateway prefs;
    private final EngineGateway engine;
    private final SettingsTelemetry telemetry;
    private final ThemePaletteCache paletteCache = new ThemePaletteCache();
    private String lastCachedPrefSignature = "";
    private boolean pendingPaletteFade;

    public ThemeController(Activity activity, PrefsGateway prefs, EngineGateway engine,
            SettingsTelemetry telemetry) {
        this.activity = activity;
        this.prefs = prefs;
        this.engine = engine;
        this.telemetry = telemetry;
    }

    public int nightMode() {
        return activity.getResources().getConfiguration().uiMode;
    }

    public boolean isNightMode() {
        return ThemeResolver.isNightMode(nightMode());
    }

    public boolean isPendingPaletteFade() {
        return pendingPaletteFade;
    }

    public void clearPendingPaletteFade() {
        pendingPaletteFade = false;
    }

    public void syncStoredTheme() {
        if (!engine.isOpen()) return;
        String stored = ThemeState.normalizeStored(prefs.getString("theme", ""));
        if (stored.isEmpty()) {
            String current = engine.theme() == null ? null : engine.theme().key;
            if (current != null && !current.isEmpty()) {
                prefs.edit().putString("theme", current).commit();
            }
            return;
        }
        String resolved = ThemeState.resolveRequested(stored, isNightMode());
        if (resolved == null || resolved.isEmpty()) return;
        if (!ThemeResolver.isSystem(stored)) {
            List<Engine.Theme> known = engine.themes();
            boolean exists = false;
            boolean knownList = !known.isEmpty();
            for (Engine.Theme theme : known) {
                if (stored.equalsIgnoreCase(theme.key)
                        || stored.equalsIgnoreCase(theme.name)) {
                    resolved = theme.key;
                    exists = true;
                    break;
                }
            }
            if (knownList && !exists) {
                String current = engine.theme() == null ? null : engine.theme().key;
                telemetry.event("theme.stored_unknown",
                        "stored=" + stored + " fallback=" + current);
                if (current != null && !current.isEmpty()) {
                    prefs.edit().putString("theme", current).commit();
                }
                return;
            }
            if (exists && !resolved.equals(stored)) {
                prefs.edit().putString("theme", resolved).commit();
            }
        }
        String current = engine.theme() == null ? "" : engine.theme().key;
        if (resolved.equalsIgnoreCase(current)) return;
        if (!engine.setTheme(resolved)) {
            telemetry.event("theme.sync_failed", "stored=" + stored + " resolved=" + resolved
                    + " current=" + current);
            return;
        }
        String actual = engine.theme() == null ? "" : engine.theme().key;
        if (!resolved.equalsIgnoreCase(actual)) {
            telemetry.event("theme.sync_mismatch", "stored=" + stored + " resolved=" + resolved
                    + " actual=" + actual);
        }
        engine.flushState();
        pendingPaletteFade = true;
    }

    public List<Engine.Theme> themeChoices() {
        List<Engine.Theme> themes = new ArrayList<>(engine.themes());
        boolean hasSystem = false;
        for (Engine.Theme theme : themes) {
            if (ThemeResolver.isSystem(theme.key)) {
                hasSystem = true;
                break;
            }
        }
        if (!hasSystem) {
            Engine.Theme system = new Engine.Theme();
            system.key = ThemeResolver.SYSTEM_KEY;
            system.name = activity.getString(R.string.variant_final_theme_system);
            themes.add(0, system);
        }
        if (themes.isEmpty()) themes.add(engine.theme());
        return themes;
    }

    public boolean selectTheme(String themeKey, boolean system) {
        if (!engine.isOpen()) return false;
        String requestedStored = system ? ThemeResolver.SYSTEM_KEY : themeKey;
        String resolved = ThemeState.resolveRequested(requestedStored, isNightMode());
        if (resolved == null || resolved.isEmpty()) return false;
        boolean ok = engine.setTheme(resolved);
        if (!ok) {
            for (Engine.Theme theme : themeChoices()) {
                if (theme.key.equalsIgnoreCase(resolved)
                        || theme.name.equalsIgnoreCase(resolved)) {
                    resolved = theme.key;
                    ok = engine.setTheme(resolved);
                    break;
                }
            }
        }
        if (!ok) {
            telemetry.event("theme.change_failed",
                    "requested=" + requestedStored + " resolved=" + resolved);
            activity.runOnUiThread(() -> android.widget.Toast.makeText(activity,
                    activity.getString(R.string.variant_final_theme_change_failed),
                    android.widget.Toast.LENGTH_SHORT).show());
            return false;
        }
        String actual = engine.theme() == null || engine.theme().key == null
                ? "" : engine.theme().key;
        if (actual.isEmpty() || !actual.equalsIgnoreCase(resolved)) {
            telemetry.event("theme.verify_failed", "requested=" + requestedStored
                    + " resolved=" + resolved + " actual=" + actual);
            activity.runOnUiThread(() -> android.widget.Toast.makeText(activity,
                    activity.getString(R.string.variant_final_theme_change_failed),
                    android.widget.Toast.LENGTH_SHORT).show());
            return false;
        }
        String stored = ThemeState.storedAfterSelection(requestedStored, actual);
        prefs.edit().putString("theme", stored).commit();
        engine.flushState();
        pendingPaletteFade = true;
        telemetry.event("theme.change", "stored=" + stored + " resolved=" + actual);
        BetterKbService.notifySettingsChanged();
        return true;
    }

    /** Resolves and caches the palette for the active engine/prefs theme. */
    public SettingsPalette resolvePalette() {
        Engine.Theme theme = engine.isOpen() ? engine.theme() : null;
        if (theme != null) {
            cachePaletteTheme(theme);
        } else {
            theme = themeFromPrefs();
        }
        SettingsPalette next = paletteCache.getOrCompute(theme);
        boolean hit = paletteCache.wasLastHit();
        telemetry.count(hit ? "palette.cache.hit" : "palette.cache.miss");
        telemetry.event("palette.refresh",
                "cached=" + hit + " dark=" + next.dark + " engine_ready=" + engine.isOpen());
        return next;
    }

    public SettingsPalette paletteFromPrefs() {
        return SettingsPalette.from(themeFromPrefs());
    }

    private Engine.Theme themeFromPrefs() {
        if (!prefs.getBoolean(PREF_PALETTE_PREFIX + "cached", false)) {
            return new Engine.Theme();
        }
        Engine.Theme theme = new Engine.Theme();
        theme.dark = prefs.getBoolean(PREF_PALETTE_PREFIX + "dark", false);
        theme.companionIsDark = prefs.getBoolean(PREF_PALETTE_PREFIX + "companion_dark", false);
        theme.bg1 = prefs.getInt(PREF_PALETTE_PREFIX + "bg1", theme.bg1);
        theme.bg2 = prefs.getInt(PREF_PALETTE_PREFIX + "bg2", theme.bg2);
        theme.keyFg = prefs.getInt(PREF_PALETTE_PREFIX + "key_fg", theme.keyFg);
        theme.suggestionFg = prefs.getInt(PREF_PALETTE_PREFIX + "suggestion_fg",
                theme.suggestionFg);
        theme.actionBg = prefs.getInt(PREF_PALETTE_PREFIX + "action_bg", theme.actionBg);
        theme.actionFg = prefs.getInt(PREF_PALETTE_PREFIX + "action_fg", theme.actionFg);
        theme.buttonBg = prefs.getInt(PREF_PALETTE_PREFIX + "button_bg", theme.buttonBg);
        theme.swipe = prefs.getInt(PREF_PALETTE_PREFIX + "swipe", theme.swipe);
        return theme;
    }

    private void cachePaletteTheme(Engine.Theme theme) {
        if (theme == null) return;
        String signature = ThemePaletteCache.signature(theme);
        if (signature.equals(lastCachedPrefSignature)
                && prefs.getBoolean(PREF_PALETTE_PREFIX + "cached", false)) {
            return;
        }
        lastCachedPrefSignature = signature;
        prefs.edit()
                .putBoolean(PREF_PALETTE_PREFIX + "cached", true)
                .putBoolean(PREF_PALETTE_PREFIX + "dark", theme.dark)
                .putBoolean(PREF_PALETTE_PREFIX + "companion_dark", theme.companionIsDark)
                .putInt(PREF_PALETTE_PREFIX + "bg1", theme.bg1)
                .putInt(PREF_PALETTE_PREFIX + "bg2", theme.bg2)
                .putInt(PREF_PALETTE_PREFIX + "key_fg", theme.keyFg)
                .putInt(PREF_PALETTE_PREFIX + "suggestion_fg", theme.suggestionFg)
                .putInt(PREF_PALETTE_PREFIX + "action_bg", theme.actionBg)
                .putInt(PREF_PALETTE_PREFIX + "action_fg", theme.actionFg)
                .putInt(PREF_PALETTE_PREFIX + "button_bg", theme.buttonBg)
                .putInt(PREF_PALETTE_PREFIX + "swipe", theme.swipe)
                .apply();
    }

    public void applySystemBars(SettingsPalette palette) {
        if (palette == null) return;
        Window window = activity.getWindow();
        if (window == null) return;
        int bg = palette.bg;
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            window.setStatusBarColor(bg);
            window.setNavigationBarColor(bg);
        }
        int flags = window.getDecorView().getSystemUiVisibility();
        int light = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            light |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        }
        if (palette.dark) flags &= ~light;
        else flags |= light;
        window.getDecorView().setSystemUiVisibility(flags);
    }

    public String shortThemeName(String key, Engine.Theme theme) {
        if (ThemeResolver.isSystem(key)) {
            return activity.getString(R.string.variant_final_pill_system);
        }
        if ("fresh".equals(key)) return activity.getString(R.string.variant_final_theme_fresh);
        if ("graphite".equals(key)) {
            return activity.getString(R.string.variant_final_theme_graphite);
        }
        if ("amoled".equals(key)) {
            return activity.getString(R.string.variant_final_theme_amoled);
        }
        return theme == null ? key : theme.name;
    }

    public String displayThemeName(Engine.Theme theme) {
        if (theme == null) return "";
        String key = theme.key == null ? "" : theme.key;
        if (ThemeResolver.isSystem(key)) {
            return activity.getString(R.string.variant_final_theme_system);
        }
        if ("fresh".equals(key)) return activity.getString(R.string.variant_final_theme_fresh);
        if ("graphite".equals(key)) {
            return activity.getString(R.string.variant_final_theme_graphite);
        }
        if ("amoled".equals(key)) return activity.getString(R.string.variant_final_theme_amoled);
        return theme.name;
    }

    public String themeCaption(Engine.Theme theme) {
        if (theme == null) return "";
        String key = theme.key == null ? "" : theme.key;
        if (ThemeResolver.isSystem(key)) {
            return activity.getString(R.string.variant_final_theme_cap_system);
        }
        if ("amoled".equals(key)) {
            return activity.getString(R.string.variant_final_theme_cap_amoled);
        }
        if ("graphite".equals(key)) {
            return activity.getString(R.string.variant_final_theme_cap_graphite);
        }
        if ("fresh".equals(key)) {
            return activity.getString(R.string.variant_final_theme_cap_fresh);
        }
        String lower = key.toLowerCase(Locale.ROOT);
        if (lower.startsWith("catppuccin")) {
            return activity.getString(R.string.variant_final_theme_cap_catppuccin);
        }
        if (lower.startsWith("nord")) {
            return activity.getString(R.string.variant_final_theme_cap_nord);
        }
        if (lower.startsWith("dracula")) {
            return activity.getString(R.string.variant_final_theme_cap_dracula);
        }
        if (lower.startsWith("gruvbox")) {
            return activity.getString(R.string.variant_final_theme_cap_gruvbox);
        }
        if (lower.startsWith("solarized")) {
            return activity.getString(R.string.variant_final_theme_cap_solarized);
        }
        if (lower.startsWith("rose_pine")) {
            return activity.getString(R.string.variant_final_theme_cap_rose_pine);
        }
        boolean dark = ThemeRoles.isDarkSurface(theme.bg1, theme.dark, theme.companionIsDark);
        return activity.getString(dark ? R.string.variant_final_theme_cap_dark
                : R.string.variant_final_theme_cap_light);
    }

    public int themeSurfaceColor(Engine.Theme theme) {
        if (theme == null) theme = new Engine.Theme();
        boolean dark = ThemeRoles.isDarkSurface(theme.bg1, theme.dark, theme.companionIsDark);
        return ThemeRoles.surfaceColor(theme.bg1, theme.bg2, dark);
    }

    public String selectedStoredTheme() {
        String engineKey = engine.theme() != null ? engine.theme().key : "";
        return ThemeState.selectedKey(prefs.getString("theme", ""), engineKey);
    }
}
