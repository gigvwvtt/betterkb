package ru.betterkb.mobile.settings.core;

import android.app.Activity;

import com.google.android.material.bottomsheet.BottomSheetDialog;

import ru.betterkb.mobile.settings.theme.SettingsPalette;

/** Debug-only log share sheet boundary. */
public interface LogShareGateway {
    BottomSheetDialog open(Activity activity, EngineGateway engine, SettingsPalette palette);
}
