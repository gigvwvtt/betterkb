package ru.betterkb.mobile.settings.developer;

import android.widget.LinearLayout;

import ru.betterkb.mobile.R;
import ru.betterkb.mobile.settings.core.Screen;
import ru.betterkb.mobile.settings.core.SettingsDependencies;
import ru.betterkb.mobile.settings.core.SettingsHost;
import ru.betterkb.mobile.settings.theme.SettingsPalette;
import ru.betterkb.mobile.settings.ui.SettingsFeature;
import ru.betterkb.mobile.settings.ui.SettingsUiKit;

/** Debug-only settings feature controller for data profile, autocorrect and log share. */
public final class DeveloperController extends SettingsFeature {
    private final DeveloperProfileSection profile;
    private final DeveloperAutocorrectSection autocorrect;
    private final DeveloperShareSection shareSection;

    public DeveloperController(SettingsHost host, SettingsDependencies deps,
            SettingsPalette palette, SettingsUiKit ui) {
        super(host, deps, palette, ui);
        profile = new DeveloperProfileSection(this);
        autocorrect = new DeveloperAutocorrectSection(this);
        shareSection = new DeveloperShareSection(this);
    }

    @Override
    public void attach(SettingsPalette palette, SettingsUiKit ui) {
        super.attach(palette, ui);
        profile.attach(palette, ui);
        autocorrect.attach(palette, ui);
        shareSection.attach(palette, ui);
    }

    private LinearLayout buildDeveloper() {
        LinearLayout page = standardPage(R.string.variant_final_dev_title_long, 0);
        profile.build(content);
        autocorrect.build(content);
        shareSection.buildCard(content);
        return page;
    }

    @Override
    public void onDestroy() {
        dismissActiveSheet();
        super.onDestroy();
    }

    @Override
    public Screen[] screens() {
        return new Screen[]{Screen.DEVELOPER};
    }

    @Override
    public LinearLayout build(Screen screen) {
        return buildDeveloper();
    }
}
