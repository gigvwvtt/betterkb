package ru.betterkb.mobile.settings.quick;

import android.widget.LinearLayout;

import ru.betterkb.mobile.settings.core.Screen;
import ru.betterkb.mobile.settings.core.SettingsDependencies;
import ru.betterkb.mobile.settings.core.SettingsHost;
import ru.betterkb.mobile.settings.theme.SettingsPalette;
import ru.betterkb.mobile.settings.ui.SettingsFeature;
import ru.betterkb.mobile.settings.ui.SettingsUiKit;

/** Settings feature controller for quick action placement, ordering and preview. */
public final class QuickActionsController extends SettingsFeature {
    private final QuickListsSection lists;
    private final QuickDragSection drag;

    public QuickActionsController(SettingsHost host, SettingsDependencies deps,
            SettingsPalette palette, SettingsUiKit ui) {
        super(host, deps, palette, ui);
        lists = new QuickListsSection(this);
        drag = new QuickDragSection(this, lists);
        lists.setDrag(drag);
    }

    @Override
    public void attach(SettingsPalette palette, SettingsUiKit ui) {
        super.attach(palette, ui);
        lists.attach(palette, ui);
        drag.attach(palette, ui);
    }

    public void resetQuickState() {
        lists.resetQuickState();
    }

    @Override
    public void onRenderCleanup() {
        drag.destroy();
        lists.cleanupViews();
        super.onRenderCleanup();
    }

    @Override
    public void onDestroy() {
        drag.destroy();
        dismissActiveSheet();
        super.onDestroy();
    }

    @Override
    public Screen[] screens() {
        return new Screen[]{Screen.QUICK};
    }

    @Override
    public LinearLayout build(Screen screen) {
        return lists.buildQuick();
    }

    @Override
    public void onScreenReset() {
        resetQuickState();
    }
}
