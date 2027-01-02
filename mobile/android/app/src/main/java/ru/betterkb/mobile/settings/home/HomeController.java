package ru.betterkb.mobile.settings.home;

import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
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

/** Settings feature controller for the home screen, composed from focused sections. */
public final class HomeController extends SettingsFeature {
    private final HomeSearchSection search;
    private final HomeChecklistSection checklist;
    private final HomeTilesSection tiles;
    private final HomeMenuSection menu;

    public HomeController(SettingsHost host, SettingsDependencies deps, SettingsPalette palette,
            SettingsUiKit ui) {
        super(host, deps, palette, ui);
        search = new HomeSearchSection(this);
        checklist = new HomeChecklistSection(this);
        tiles = new HomeTilesSection(this);
        menu = new HomeMenuSection(this);
    }

    @Override
    public void attach(SettingsPalette palette, SettingsUiKit ui) {
        super.attach(palette, ui);
        search.attach(palette, ui);
        checklist.attach(palette, ui);
        tiles.attach(palette, ui);
        menu.attach(palette, ui);
    }

    private LinearLayout buildHome() {
        LinearLayout page = newPage();
        MaterialToolbar bar = ui.toolbar(getString(R.string.variant_final_home_title), null,
                false, null);
        toolbar = bar;
        page.addView(bar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(64f)));

        EditText searchField = search.buildSearchField(page);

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

        LinearLayout normalContainer = ui.column();
        inner.addView(normalContainer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout resultsContainer = ui.column();
        resultsContainer.setVisibility(View.GONE);
        inner.addView(resultsContainer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        checklist.buildHomeNormal(normalContainer, scroll);
        tiles.addPrimaryTiles(normalContainer);
        menu.addSecondaryMenu(normalContainer);
        search.bindSearch(searchField, scroll, normalContainer, resultsContainer);
        return page;
    }

    @Override
    public void onStart() {
        checklist.onStart();
    }

    @Override
    public void onStop() {
        checklist.onStop();
    }

    @Override
    public void onRenderCleanup() {
        checklist.cleanup();
        super.onRenderCleanup();
    }

    @Override
    public void onDestroy() {
        checklist.onDestroy();
        super.onDestroy();
    }

    public void restoreState(Bundle state) {
        checklist.restoreState(state);
    }

    public void saveState(Bundle out) {
        checklist.saveState(out);
    }

    public void refreshFromSystem(boolean animate) {
        checklist.refreshFromSystem(animate);
    }

    public void resetOnboardingTest() {
        checklist.resetOnboardingTest();
    }

    @Override
    public LinearLayout buildFailurePage() {
        return checklist.buildEngineFailurePage();
    }

    @Override
    public Screen[] screens() {
        return new Screen[]{Screen.HOME};
    }

    @Override
    public LinearLayout build(Screen screen) {
        return buildHome();
    }
}
