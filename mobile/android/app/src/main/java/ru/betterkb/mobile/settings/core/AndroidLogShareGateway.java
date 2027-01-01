package ru.betterkb.mobile.settings.core;

import android.app.Activity;

import com.google.android.material.bottomsheet.BottomSheetDialog;

import ru.betterkb.mobile.settings.developer.LogShareSheet;
import ru.betterkb.mobile.settings.theme.SettingsPalette;

/** Default adapter for the debug-only log share sheet. */
public final class AndroidLogShareGateway implements LogShareGateway {
    private final SettingsTelemetry telemetry;

    public AndroidLogShareGateway(SettingsTelemetry telemetry) {
        this.telemetry = telemetry;
    }

    @Override
    public BottomSheetDialog open(Activity activity, EngineGateway engine, SettingsPalette palette) {
        return LogShareSheet.show(activity, engine, palette, telemetry);
    }
}
