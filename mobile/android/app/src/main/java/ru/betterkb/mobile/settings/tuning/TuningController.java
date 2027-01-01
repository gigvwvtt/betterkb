package ru.betterkb.mobile.settings.tuning;

import android.widget.LinearLayout;

import ru.betterkb.mobile.settings.core.Screen;
import ru.betterkb.mobile.settings.core.SettingsDependencies;
import ru.betterkb.mobile.settings.core.SettingsHost;
import ru.betterkb.mobile.settings.theme.SettingsPalette;
import ru.betterkb.mobile.settings.ui.SettingsFeature;
import ru.betterkb.mobile.settings.ui.SettingsUiKit;

/** Settings feature controller for typing and precision tuning. */
public final class TuningController extends SettingsFeature {
    private final TuningTextSection text;
    private final TuningParamsSection params;
    private final TuningTunerSection tuner;

    public TuningController(SettingsHost host, SettingsDependencies deps, SettingsPalette palette,
            SettingsUiKit ui) {
        super(host, deps, palette, ui);
        text = new TuningTextSection(this);
        tuner = new TuningTunerSection(this);
        params = new TuningParamsSection(this, text, tuner);
    }

    @Override
    public void attach(SettingsPalette palette, SettingsUiKit ui) {
        super.attach(palette, ui);
        text.attach(palette, ui);
        params.attach(palette, ui);
        tuner.attach(palette, ui);
    }

    @Override
    protected void onEngineSwitchChanged(String key, boolean on, boolean refreshTuner) {
        if (refreshTuner) tuner.rebuildTunerCard();
        text.updatePresetSelectionInPlace();
    }

    @Override
    public void onRenderCleanup() {
        super.onRenderCleanup();
        text.cleanup();
        params.cleanup();
        tuner.cleanup();
    }

    @Override
    public void onDestroy() {
        dismissActiveSheet();
        super.onDestroy();
    }

    @Override
    public Screen[] screens() {
        return new Screen[]{Screen.TEXT, Screen.PRECISION};
    }

    @Override
    public LinearLayout build(Screen screen) {
        return screen == Screen.PRECISION ? params.buildPrecision() : text.buildText();
    }
}
