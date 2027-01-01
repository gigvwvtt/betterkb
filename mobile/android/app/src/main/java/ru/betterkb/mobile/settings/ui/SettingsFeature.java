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
    protected final Map<View, ValueAnimator> viewAnimators = new HashMap<>();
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
    }

    public abstract Screen[] screens();

    public abstract LinearLayout build(Screen screen);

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

    protected LinearLayout newPage() {
        LinearLayout page = ui.column();
        page.setBackgroundColor(palette.bg);
        page.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return page;
    }

    protected LinearLayout standardPage(int titleRes, int subtitleRes) {
        LinearLayout page = newPage();
        MaterialToolbar bar = ui.toolbar(getString(titleRes),
                subtitleRes == 0 ? null : getString(subtitleRes), true, v -> goBack());
        this.toolbar = bar;
        page.addView(bar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(64f)));
        NestedScrollView scroll = new NestedScrollView(ctx);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(palette.bg);
        scroll.setClipToPadding(false);
        LinearLayout inner = ui.column();
        inner.setPadding(dp(16f), dp(4f), dp(16f), dp(28f));
        scroll.addView(inner, new NestedScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        page.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        this.scrollView = scroll;
        this.content = inner;
        return page;
    }

    protected String combinedPresetId() {
        String boolPreset = TuningSettings.detectPreset(engine.settings());
        String calibrationPreset = engine.tuningPreset();
        if (boolPreset != null && boolPreset.equals(calibrationPreset)) return boolPreset;
        return null;
    }

    protected String presetName(String id) {
        if (TuningSettings.PRESET_STRICT.equals(id)) return getString(R.string.variant_final_preset_strict);
        if (TuningSettings.PRESET_RELAXED.equals(id)) return getString(R.string.variant_final_preset_relaxed);
        return getString(R.string.variant_final_preset_balanced);
    }

    protected CharSequence highlight(String text, String query, int baseColor, int accentColor) {
        if (text == null) return "";
        int[] range = SearchMatcher.range(text, query);
        if (range == null) return text;
        android.text.SpannableString span = new android.text.SpannableString(text);
        span.setSpan(new android.text.style.ForegroundColorSpan(accentColor), range[0], range[1],
                android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        span.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD),
                range[0], range[1], android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return span;
    }

    protected void addSection(LinearLayout parent, String title) {
        TextView label = ui.label(title, 12.5f, palette.muted);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(20f);
        lp.bottomMargin = dp(8f);
        parent.addView(label, lp);
    }

    protected void addCard(LinearLayout parent, View card, float topMarginDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(topMarginDp);
        parent.addView(card, lp);
    }

    protected ImageView iconView(int res, int sizeDp, int tint) {
        ImageView image = new ImageView(ctx);
        image.setImageResource(res);
        image.setImageTintList(android.content.res.ColorStateList.valueOf(tint));
        image.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        image.setLayoutParams(new LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp)));
        image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return image;
    }

    protected FrameLayout circleIcon(int iconRes, int sizeDp, int bg, int tint) {
        FrameLayout frame = new FrameLayout(ctx);
        frame.setBackground(ui.rounded(bg, sizeDp / 2f));
        ImageView icon = new ImageView(ctx);
        icon.setImageResource(iconRes);
        icon.setImageTintList(android.content.res.ColorStateList.valueOf(tint));
        icon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        int iconSize = Math.round(sizeDp * 0.52f);
        FrameLayout.LayoutParams iconLp = new FrameLayout.LayoutParams(
                dp(iconSize), dp(iconSize), android.view.Gravity.CENTER);
        frame.addView(icon, iconLp);
        return frame;
    }

    protected void addHomeRow(LinearLayout parent, int titleRes, int subRes, String summary,
            boolean chevron, View.OnClickListener listener) {
        LinearLayout row = ui.row();
        row.setMinimumHeight(dp(64f));
        row.setPadding(dp(16f), dp(10f), dp(12f), dp(10f));
        row.setBackground(ui.rowRipple());
        row.setClickable(true);
        row.setFocusable(true);
        LinearLayout texts = ui.column();
        texts.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        texts.addView(ui.heading(getString(titleRes), 15f, palette.ink));
        texts.addView(ui.body(getString(subRes), 12.5f, palette.muted));
        row.addView(texts);
        if (summary != null && !summary.isEmpty()) {
            TextView value = ui.body(summary, 12.5f, palette.muted);
            value.setSingleLine(true);
            value.setEllipsize(android.text.TextUtils.TruncateAt.END);
            value.setMaxWidth(dp(120f));
            LinearLayout.LayoutParams valueLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            valueLp.leftMargin = dp(8f);
            row.addView(value, valueLp);
        }
        if (chevron) {
            ImageView chev = iconView(R.drawable.variant_final_ic_chevron, 20, palette.muted);
            LinearLayout.LayoutParams chevLp = new LinearLayout.LayoutParams(dp(20f), dp(20f));
            chevLp.leftMargin = dp(4f);
            row.addView(chev, chevLp);
        }
        row.setContentDescription(getString(titleRes) + ", " + getString(subRes));
        row.setOnClickListener(listener);
        parent.addView(row);
    }

    protected void onEngineSwitchChanged(String key, boolean on, boolean refreshTuner) {
    }

    protected void addEngineSwitch(LinearLayout parent, String key, int titleRes, int subRes,
            boolean refreshExample, boolean refreshTuner, boolean anchorIt) {
        boolean checked = "incognito".equals(key) ? engine.incognito() : flag(key);
        LinearLayout row = ui.switchRow(getString(titleRes), getString(subRes), checked, on -> {
            boolean ok = "incognito".equals(key) ? engine.setIncognito(on)
                    : engine.setSetting(key, on);
            if (!ok) {
                trace("toggle.failed", "key=" + key);
                toast(getString(R.string.variant_final_toggle_failed, getString(titleRes)));
                return false;
            }
            engine.flushState();
            logSetting(key, String.valueOf(on));
            notifyService();
            if ("incognito".equals(key)) {
                toast(getString(on ? R.string.variant_final_incognito_on
                        : R.string.variant_final_incognito_off));
            }
            onEngineSwitchChanged(key, on, refreshTuner);
            return true;
        });
        if (anchorIt) anchor("toggle:" + key, row);
        parent.addView(row);
    }

    protected void animateViewVisibility(final View view, final boolean show,
            boolean animate, long duration) {
        if (view == null) return;
        ValueAnimator previous = viewAnimators.remove(view);
        if (previous != null) previous.cancel();
        if (!animate) {
            ViewGroup.LayoutParams lp = view.getLayoutParams();
            if (lp != null) {
                lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
                view.setLayoutParams(lp);
            }
            view.setAlpha(show ? 1f : 0f);
            view.setTranslationY(0f);
            view.setVisibility(show ? View.VISIBLE : View.GONE);
            return;
        }
        View parentView = view.getParent() instanceof View
                ? (View) view.getParent() : null;
        int width = parentView != null && parentView.getWidth() > 0
                ? parentView.getWidth() : root.getWidth();
        if (width <= 0) width = getResources().getDisplayMetrics().widthPixels - dp(32f);
        view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        final int targetHeight = Math.max(view.getMeasuredHeight(), dp(1f));
        final int startHeight;
        if (show) {
            startHeight = 0;
            ViewGroup.LayoutParams lp = view.getLayoutParams();
            lp.height = 0;
            view.setLayoutParams(lp);
            view.setVisibility(View.VISIBLE);
            view.setAlpha(0f);
        } else {
            startHeight = view.getHeight() > 0 ? view.getHeight() : targetHeight;
        }
        final ValueAnimator animator = ValueAnimator.ofInt(startHeight,
                show ? targetHeight : 0);
        viewAnimators.put(view, animator);
        animator.setDuration(duration);
        animator.setInterpolator(new DecelerateInterpolator());
        animator.addUpdateListener(a -> {
            if (viewAnimators.get(view) != animator) return;
            int h = (Integer) a.getAnimatedValue();
            ViewGroup.LayoutParams lp = view.getLayoutParams();
            lp.height = h;
            view.setLayoutParams(lp);
            float fraction = targetHeight <= 0 ? 1f : h / (float) targetHeight;
            view.setAlpha(show ? Math.max(0.15f, fraction) : Math.max(0f, fraction));
            float shift = (1f - fraction) * dp(8f);
            view.setTranslationY(show ? shift : -shift);
        });
        animator.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                if (viewAnimators.get(view) != animator) return;
                viewAnimators.remove(view);
                ViewGroup.LayoutParams lp = view.getLayoutParams();
                lp.height = show ? ViewGroup.LayoutParams.WRAP_CONTENT : 0;
                view.setLayoutParams(lp);
                view.setVisibility(show ? View.VISIBLE : View.GONE);
                view.setAlpha(show ? 1f : 0f);
                if (show) view.setTranslationY(0f);
            }
        });
        animator.start();
    }

    protected void cancelViewAnimators() {
        if (viewAnimators.isEmpty()) return;
        for (ValueAnimator animator : new ArrayList<>(viewAnimators.values())) {
            if (animator != null) animator.cancel();
        }
        viewAnimators.clear();
    }
}
