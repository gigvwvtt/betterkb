package ru.betterkb.mobile.settings.ui;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.res.AssetManager;
import android.content.res.Resources;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.widget.NestedScrollView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.card.MaterialCardView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import ru.betterkb.mobile.BetterKbService;
import ru.betterkb.mobile.R;
import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.settings.core.AudioGateway;
import ru.betterkb.mobile.settings.core.EngineGateway;
import ru.betterkb.mobile.settings.core.ImeGateway;
import ru.betterkb.mobile.settings.core.LogShareGateway;
import ru.betterkb.mobile.settings.core.PrefsGateway;
import ru.betterkb.mobile.settings.core.Screen;
import ru.betterkb.mobile.settings.core.SettingsDependencies;
import ru.betterkb.mobile.settings.core.SettingsHost;
import ru.betterkb.mobile.settings.TuningSettings;
import ru.betterkb.mobile.settings.core.SettingsTelemetry;
import ru.betterkb.mobile.settings.theme.SettingsPalette;
import ru.betterkb.mobile.settings.theme.ThemeController;
import ru.betterkb.mobile.settings.home.SearchMatcher;

/** Base contract and shared UI helpers for a focused settings page controller. */
public abstract class SettingsFeature {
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
    protected static final String STATE_LICENSE_ASSET = "variant_final_license_asset";
    protected static final String STATE_LICENSE_TITLE = "variant_final_license_title";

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
    protected final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final VisibilityAnimator visibilityAnimator;
    private final SettingsComponents components;
    protected SettingsPalette palette;
    protected SettingsUiKit ui;
    protected MaterialToolbar toolbar;
    protected NestedScrollView scrollView;
    protected LinearLayout content;
    protected BottomSheetDialog activeSheet;

    protected SettingsFeature(SettingsHost host, SettingsDependencies deps,
            SettingsPalette palette, SettingsUiKit ui) {
        this.activity = host.activity();
        this.ctx = host.context();
        this.host = host;
        this.prefs = deps.prefs;
        this.engine = deps.engine;
        this.ime = deps.ime;
        this.audio = deps.audio;
        this.share = deps.share;
        this.telemetry = deps.telemetry;
        this.theme = deps.theme;
        this.root = host.root();
        this.palette = palette;
        this.ui = ui;
        this.visibilityAnimator = new VisibilityAnimator(this);
        this.components = new SettingsComponents(this);
    }

    public abstract Screen[] screens();

    public abstract LinearLayout build(Screen screen);

    public LinearLayout buildFailurePage() {
        return build(Screen.HOME);
    }

    public void onScreenReset() {
    }

    public void attach(SettingsPalette palette, SettingsUiKit ui) {
        this.palette = palette;
        this.ui = ui;
    }

    public MaterialToolbar currentToolbar() {
        return toolbar;
    }

    public NestedScrollView currentScrollView() {
        return scrollView;
    }

    public LinearLayout currentContent() {
        return content;
    }

    /** Cancels transient view work and drops page view references before a rebuild. */
    public void onRenderCleanup() {
        cancelViewAnimators();
        toolbar = null;
        scrollView = null;
        content = null;
    }

    public void onStart() {
    }

    public void onStop() {
    }

    public void onResume() {
    }

    public void onWindowFocus() {
    }

    public void onDestroy() {
        dismissActiveSheet();
        cancelViewAnimators();
        mainHandler.removeCallbacksAndMessages(null);
    }

    protected void dismissActiveSheet() {
        if (activeSheet == null) return;
        try {
            activeSheet.dismiss();
        } catch (Throwable ignored) {
        }
        activeSheet = null;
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

    protected Object getSystemService(String name) {
        return ctx.getSystemService(name);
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

    protected int dp(float value) {
        return ui.dp(value);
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
        Map<String, Boolean> settings = engine.settings();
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

    protected void anchor(String key, View view) {
        host.anchor(key, view);
    }

    protected int offsetInContent(View view) {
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

    protected void showKeyboard(View view) {
        ime.showKeyboard(view);
    }

    protected void hideKeyboard(View view) {
        ime.hideKeyboard(view);
    }

    protected void onEngineSwitchChanged(String key, boolean on, boolean refreshTuner) {
    }


    protected LinearLayout newPage() {
        return components.newPage();
    }

    protected LinearLayout standardPage(int titleRes, int subtitleRes) {
        return components.standardPage(titleRes, subtitleRes);
    }

    protected void addSection(LinearLayout parent, String title) {
        components.addSection(parent, title);
    }

    protected void addCard(LinearLayout parent, View card, float topMarginDp) {
        components.addCard(parent, card, topMarginDp);
    }

    protected ImageView iconView(int res, int sizeDp, int tint) {
        return components.iconView(res, sizeDp, tint);
    }

    protected FrameLayout circleIcon(int iconRes, int sizeDp, int bg, int tint) {
        return components.circleIcon(iconRes, sizeDp, bg, tint);
    }

    protected void addHomeRow(LinearLayout parent, int titleRes, int subRes, String summary,
            boolean chevron, View.OnClickListener listener) {
        components.addHomeRow(parent, titleRes, subRes, summary, chevron, listener);
    }

    protected String combinedPresetId() {
        return components.combinedPresetId();
    }

    protected String presetName(String id) {
        return components.presetName(id);
    }

    protected CharSequence highlight(String text, String query, int baseColor, int accentColor) {
        return components.highlight(text, query, baseColor, accentColor);
    }

    protected void addEngineSwitch(LinearLayout parent, String key, int titleRes, int subRes,
            boolean refreshExample, boolean refreshTuner, boolean anchorIt) {
        components.addEngineSwitch(parent, key, titleRes, subRes, refreshExample, refreshTuner,
                anchorIt);
    }

    protected void animateViewVisibility(final View view, final boolean show,
            boolean animate, long duration) {
        visibilityAnimator.animate(view, show, animate, duration);
    }

    protected void cancelViewAnimators() {
        visibilityAnimator.cancelAll();
    }
}
