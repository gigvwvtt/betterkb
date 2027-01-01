package ru.betterkb.mobile.settings.core;

import ru.betterkb.mobile.settings.theme.ThemeController;

/** Constructor-injected dependencies shared by settings feature controllers. */
public final class SettingsDependencies {
    public final PrefsGateway prefs;
    public final EngineGateway engine;
    public final ImeGateway ime;
    public final AudioGateway audio;
    public final LogShareGateway share;
    public final SettingsTelemetry telemetry;
    public final ThemeController theme;

    public SettingsDependencies(PrefsGateway prefs, EngineGateway engine, ImeGateway ime,
            AudioGateway audio, LogShareGateway share, SettingsTelemetry telemetry,
            ThemeController theme) {
        this.prefs = prefs;
        this.engine = engine;
        this.ime = ime;
        this.audio = audio;
        this.share = share;
        this.telemetry = telemetry;
        this.theme = theme;
    }
}
