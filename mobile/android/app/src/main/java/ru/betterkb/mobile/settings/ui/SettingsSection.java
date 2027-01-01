package ru.betterkb.mobile.settings.ui;

import android.app.Activity;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.res.AssetManager;
import android.content.res.Resources;
import android.os.Handler;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Toast;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.bottomsheet.BottomSheetDialog;

import java.util.List;

import ru.betterkb.mobile.BetterKbService;
import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.settings.TuningSettings;
import ru.betterkb.mobile.settings.core.AudioGateway;
import ru.betterkb.mobile.settings.core.EngineGateway;
import ru.betterkb.mobile.settings.core.ImeGateway;
import ru.betterkb.mobile.settings.core.LogShareGateway;
import ru.betterkb.mobile.settings.core.PrefsGateway;
import ru.betterkb.mobile.settings.core.Screen;
import ru.betterkb.mobile.settings.core.SettingsHost;
import ru.betterkb.mobile.settings.core.SettingsTelemetry;
import ru.betterkb.mobile.settings.theme.SettingsPalette;
import ru.betterkb.mobile.settings.theme.ThemeController;

/** Base for constructor-injected feature sections that build part of a settings page. */
public abstract class SettingsSection {
    protected static final long ANIM_FAST_MS = 160L;
    protected static final long ANIM_PAGE_MS = 180L;
    protected static final long ANIM_CARD_MS = 220L;
    protected static final long ANIM_EXPAND_MS = 200L;
    protected static final long HOME_COLLAPSE_DELAY_MS = 1300L;
    protected static final int SWIPE_TAB_DP = 56;
    protected static final String STATE_HOME_TEXT = "variant_final_home_text";
    protected static final String STATE_HOME_TESTED = "variant_final_home_tested";
    protected static final String STATE_DICT_TAB = "variant_final_dict_tab";
    protected static final String STATE_DICT_QUERY = "variant_final_dict_query";

    protected final SettingsFeature owner;
    protected SettingsUiKit ui;
    protected SettingsPalette palette;
    protected final Activity activity;
    protected final Context ctx;
    protected final SettingsHost host;
    protected final PrefsGateway prefs;
    protected final EngineGateway engine;
    protected final ImeGateway ime;
    protected final AudioGateway audio;
    protected final LogShareGateway share;
    protected final SettingsTelemetry telemetry;
    protected final ThemeController theme;
    protected final FrameLayout root;
    protected final Handler mainHandler;
    protected MaterialToolbar toolbar;
    protected androidx.core.widget.NestedScrollView scrollView;
    protected LinearLayout content;

    protected SettingsSection(SettingsFeature owner) {
        this.owner = owner;
        this.ui = owner.ui;
        this.palette = owner.palette;
        this.activity = owner.activity;
        this.ctx = owner.ctx;
        this.host = owner.host;
        this.prefs = owner.prefs;
        this.engine = owner.engine;
        this.ime = owner.ime;
        this.audio = owner.audio;
        this.share = owner.share;
        this.telemetry = owner.telemetry;
        this.theme = owner.theme;
        this.root = owner.root;
        this.mainHandler = owner.mainHandler;
        this.toolbar = owner.currentToolbar();
        this.scrollView = owner.currentScrollView();
        this.content = owner.currentContent();
    }

    public void attach(SettingsPalette palette, SettingsUiKit ui) {
        this.palette = palette;
        this.ui = ui;
    }

    protected int dp(float value) {
        return ui.dp(value);
    }

    protected String getString(int res) {
        return ctx.getString(res);
    }

    protected String getString(int res, Object... args) {
        return ctx.getString(res, args);
    }

    protected Resources getResources() {
        return ctx.getResources();
    }

    protected AssetManager getAssets() {
        return ctx.getAssets();
    }

    protected ContentResolver getContentResolver() {
        return ctx.getContentResolver();
    }

    protected String getPackageName() {
        return ctx.getPackageName();
    }

    protected void startActivity(Intent intent) {
        ctx.startActivity(intent);
    }

    protected Context getApplicationContext() {
        return ctx.getApplicationContext();
    }

    protected boolean isFinishing() {
        return activity.isFinishing();
    }

    protected boolean isDestroyed() {
        return activity.isDestroyed();
    }

    protected void trace(String event, String fields) {
        telemetry.event(event, fields);
    }

    protected void toast(String message) {
        Toast.makeText(ctx, message, Toast.LENGTH_SHORT).show();
    }

    protected void logSetting(String key, String value) {
        trace("setting.change", "key=" + key + " value=" + value);
    }

    protected void notifyService() {
        BetterKbService.notifySettingsChanged();
    }

    protected boolean flag(String key) {
        java.util.Map<String, Boolean> settings = engine.settings();
        return settings != null && Boolean.TRUE.equals(settings.get(key));
    }

    protected List<Engine.Theme> themeChoices() {
        return theme.themeChoices();
    }

    protected boolean selectTheme(String themeKey, boolean system) {
        return theme.selectTheme(themeKey, system);
    }

    protected String displayThemeName(Engine.Theme themeValue) {
        return theme.displayThemeName(themeValue);
    }

    protected String themeCaption(Engine.Theme themeValue) {
        return theme.themeCaption(themeValue);
    }

    protected int themeSurfaceColor(Engine.Theme themeValue) {
        return theme.themeSurfaceColor(themeValue);
    }

    protected String selectedStoredTheme() {
        return theme.selectedStoredTheme();
    }

    protected String shortThemeName(String key, Engine.Theme themeValue) {
        return theme.shortThemeName(key, themeValue);
    }

    protected void syncStoredTheme() {
        host.syncStoredTheme();
    }

    protected void navigate(Screen screen, String anchor) {
        host.navigate(screen, anchor);
    }

    protected void navigate(Screen screen, String anchor, boolean keepTuningMode) {
        host.navigate(screen, anchor);
    }

    protected void goBack() {
        host.goBack();
    }

    protected void render() {
        host.render("state");
    }

    protected void render(String reason) {
        host.render(reason);
    }

    protected void saveScroll() {
        host.saveScroll();
    }

    protected Screen currentScreen() {
        return host.currentScreen();
    }

    protected void anchor(String key, android.view.View view) {
        host.anchor(key, view);
    }

    protected int offsetInContent(android.view.View view) {
        return host.offsetInContent(view);
    }

    protected boolean isRendered() {
        return host.isRendered();
    }

    protected boolean isEngineFailed() {
        return host.isEngineFailed();
    }

    protected boolean isProfileSwitching() {
        return host.isProfileSwitching();
    }

    protected boolean isExternalAppearanceEntry() {
        return host.isExternalAppearanceEntry();
    }

    protected void bindEngine(Engine engineValue) {
        host.bindEngine(engineValue);
    }

    protected void clearEngine() {
        host.clearEngine();
    }

    protected void setEngineFailed(boolean failed) {
        host.setEngineFailed(failed);
    }

    protected void setProfileSwitching(boolean switching) {
        host.setProfileSwitching(switching);
    }

    protected void resetNavigationToHome() {
        host.resetNavigationToHome();
    }

    protected void showProfileSwitchOverlay(String requested) {
        host.showProfileSwitchOverlay(requested);
    }

    protected void dismissBlockingOverlay(boolean animate) {
        host.dismissBlockingOverlay(animate);
    }

    protected void releaseKeyboard() {
        host.releaseKeyboard();
    }

    protected void retryEngine() {
        host.retryEngine();
    }

    protected void showConfirmDialog(String title, String message, String positive,
            boolean danger, Runnable onConfirm) {
        SettingsDialogs.showConfirm(ctx, ui, palette, title, message, positive, danger, onConfirm);
    }

    protected void showKeyboard(android.view.View view) {
        ime.showKeyboard(view);
    }

    protected void hideKeyboard(android.view.View view) {
        ime.hideKeyboard(view);
    }

    protected LinearLayout newPage() {
        return owner.newPage();
    }

    protected LinearLayout standardPage(int titleRes, int subtitleRes) {
        LinearLayout page = owner.standardPage(titleRes, subtitleRes);
        this.toolbar = owner.currentToolbar();
        this.scrollView = owner.currentScrollView();
        this.content = owner.currentContent();
        return page;
    }

    protected void addSection(LinearLayout parent, String title) {
        owner.addSection(parent, title);
    }

    protected void addCard(LinearLayout parent, android.view.View card, float topMarginDp) {
        owner.addCard(parent, card, topMarginDp);
    }

    protected ImageView iconView(int res, int sizeDp, int tint) {
        return owner.iconView(res, sizeDp, tint);
    }

    protected FrameLayout circleIcon(int iconRes, int sizeDp, int bg, int tint) {
        return owner.circleIcon(iconRes, sizeDp, bg, tint);
    }

    protected void addHomeRow(LinearLayout parent, int titleRes, int subRes, String summary,
            boolean chevron, android.view.View.OnClickListener listener) {
        owner.addHomeRow(parent, titleRes, subRes, summary, chevron, listener);
    }

    protected String combinedPresetId() {
        return owner.combinedPresetId();
    }

    protected String presetName(String id) {
        return owner.presetName(id);
    }

    protected CharSequence highlight(String text, String query, int baseColor, int accentColor) {
        return owner.highlight(text, query, baseColor, accentColor);
    }

    protected void addEngineSwitch(LinearLayout parent, String key, int titleRes, int subRes,
            boolean refreshExample, boolean refreshTuner, boolean anchorIt) {
        owner.addEngineSwitch(parent, key, titleRes, subRes, refreshExample, refreshTuner, anchorIt);
    }

    protected void animateViewVisibility(final android.view.View view, final boolean show,
            boolean animate, long duration) {
        owner.animateViewVisibility(view, show, animate, duration);
    }

    protected void cancelViewAnimators() {
        owner.cancelViewAnimators();
    }

    protected void setToolbar(MaterialToolbar bar) {
        owner.toolbar = bar;
        this.toolbar = bar;
    }

    protected void setScrollView(androidx.core.widget.NestedScrollView scroll) {
        owner.scrollView = scroll;
        this.scrollView = scroll;
    }

    protected void setContent(LinearLayout content) {
        owner.content = content;
        this.content = content;
    }

    protected BottomSheetDialog activeSheet() {
        return owner.activeSheet;
    }

    protected void setActiveSheet(BottomSheetDialog sheet) {
        owner.activeSheet = sheet;
    }

    protected void dismissActiveSheet() {
        owner.dismissActiveSheet();
    }

    protected void onOwnerEngineSwitchChanged(String key, boolean on, boolean refreshTuner) {
        owner.onEngineSwitchChanged(key, on, refreshTuner);
    }
}
