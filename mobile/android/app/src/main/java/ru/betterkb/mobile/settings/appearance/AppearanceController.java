package ru.betterkb.mobile.settings.appearance;

import android.view.ViewGroup;
import android.widget.LinearLayout;

import androidx.core.widget.NestedScrollView;

import com.google.android.material.appbar.MaterialToolbar;

import ru.betterkb.mobile.R;
import ru.betterkb.mobile.settings.core.Screen;
import ru.betterkb.mobile.settings.core.SettingsDependencies;
import ru.betterkb.mobile.settings.core.SettingsHost;
import ru.betterkb.mobile.settings.theme.SettingsPalette;
import ru.betterkb.mobile.settings.ui.SettingsFeature;
import ru.betterkb.mobile.settings.ui.SettingsUiKit;

/** Settings feature controller for the appearance screen and live preview. */
public final class AppearanceController extends SettingsFeature {
    private final AppearancePreviewSection preview;
    private final AppearanceSettingsSection settings;

    public AppearanceController(SettingsHost host, SettingsDependencies deps,
            SettingsPalette palette, SettingsUiKit ui) {
        super(host, deps, palette, ui);
        preview = new AppearancePreviewSection(this);
        settings = new AppearanceSettingsSection(this, preview);
    }

    @Override
    public void attach(SettingsPalette palette, SettingsUiKit ui) {
        super.attach(palette, ui);
        preview.attach(palette, ui);
        settings.attach(palette, ui);
    }

    private LinearLayout buildAppearance() {
        LinearLayout page = newPage();
        MaterialToolbar bar = ui.toolbar(getString(isExternalAppearanceEntry()
                        ? R.string.customization_title : R.string.variant_final_appearance_title),
                null, true, v -> goBack());
        toolbar = bar;
        page.addView(bar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(64f)));

        LinearLayout previewHost = ui.column();
        previewHost.setPadding(dp(16f), dp(2f), dp(16f), dp(8f));
        preview.buildAppearancePreview(previewHost);
        page.addView(previewHost, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        NestedScrollView scroll = new NestedScrollView(ctx);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(palette.bg);
        scroll.setClipToPadding(false);
        LinearLayout inner = ui.column();
        inner.setPadding(dp(16f), dp(2f), dp(16f), dp(28f));
        scroll.addView(inner, new NestedScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        page.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        scrollView = scroll;
        content = inner;
        settings.buildAppearanceSettings(inner);
        return page;
    }

    public void releasePreviewKeyboard() {
        preview.releasePreviewKeyboard();
    }

    public void saveThemeScroll() {
        settings.saveThemeScroll();
    }

    @Override
    public void onRenderCleanup() {
        preview.cleanup();
        settings.cleanup();
        super.onRenderCleanup();
    }

    @Override
    public void onDestroy() {
        preview.releasePreviewKeyboard();
        preview.cancelAppearanceHeightAnimator();
        super.onDestroy();
    }

    @Override
    public Screen[] screens() {
        return new Screen[]{Screen.APPEARANCE};
    }

    @Override
    public LinearLayout build(Screen screen) {
        return buildAppearance();
    }
}
