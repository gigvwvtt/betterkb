package ru.betterkb.mobile.settings.ui;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.ViewTreeObserver;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.widget.NestedScrollView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.progressindicator.CircularProgressIndicator;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import ru.betterkb.mobile.BuildConfig;
import ru.betterkb.mobile.R;
import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.settings.core.EngineGateway;
import ru.betterkb.mobile.settings.core.Screen;
import ru.betterkb.mobile.settings.core.SettingsHost;
import ru.betterkb.mobile.settings.core.SettingsNavigator;
import ru.betterkb.mobile.settings.core.SettingsTelemetry;
import ru.betterkb.mobile.settings.theme.SettingsPalette;
import ru.betterkb.mobile.settings.theme.ThemeController;

/** Owns page chrome, palette cache application, render animation and scroll anchors. */
public final class SettingsRenderer {
    private static final long ANIM_FAST_MS = 160L;
    private static final long ANIM_PAGE_MS = 180L;

    private final SettingsHost host;
    private final SettingsNavigator navigator;
    private final EngineGateway engineGateway;
    private final ThemeController theme;
    private final SettingsTelemetry telemetry;
    private final List<SettingsFeature> features;
    private final Map<Screen, SettingsFeature> providers;
    private final FrameLayout root;
    private final Map<String, View> anchors = new HashMap<>();
    private final SettingsOverlays overlays;
    private SettingsPalette palette;
    private SettingsUiKit ui;
    private MaterialToolbar toolbar;
    private NestedScrollView scrollView;
    private LinearLayout content;
    private String renderedScreen;
    private boolean hasRendered;

    public SettingsRenderer(SettingsHost host, SettingsNavigator navigator,
            EngineGateway engineGateway, ThemeController theme, SettingsTelemetry telemetry,
            List<SettingsFeature> features, Map<Screen, SettingsFeature> providers,
            FrameLayout root, SettingsPalette palette, SettingsUiKit ui) {
        this.host = host;
        this.navigator = navigator;
        this.engineGateway = engineGateway;
        this.theme = theme;
        this.telemetry = telemetry;
        this.features = features;
        this.providers = providers;
        this.root = root;
        this.palette = palette;
        this.ui = ui;
        this.overlays = new SettingsOverlays(host.context(), root);
    }

    private Context ctx() {
        return host.context();
    }

    public boolean isRendered() {
        return hasRendered;
    }

    public void showProfileSwitchOverlay(String requested, SettingsTelemetry telemetry) {
        overlays.show(requested, ui, palette);
        telemetry.event("profile.overlay", "requested=" + requested);
    }

    public void dismissBlockingOverlay(boolean animate) {
        overlays.dismiss(animate);
    }

    public void destroy() {
        overlays.destroy();
    }

    private int dp(float value) {
        return ui.dp(value);
    }

    private void refreshPalette() {
        SettingsPalette next = theme.resolvePalette();
        boolean changed = palette == null || next != palette;
        palette = next;
        if (changed || ui == null) ui = new SettingsUiKit(ctx(), palette);
        root.setBackgroundColor(palette.bg);
        theme.applySystemBars(palette);
        for (SettingsFeature feature : features) feature.attach(palette, ui);
        telemetry.count(changed ? "palette.ui.rebuild" : "palette.ui.reuse");
    }

    private LinearLayout newPageFallback() {
        LinearLayout page = ui.column();
        page.setBackgroundColor(palette.bg);
        return page;
    }

    public void render(String reason) {
        boolean engineReady = engineGateway.isOpen();
        if (!engineReady && !host.isEngineFailed()) {
            telemetry.event("render.waiting", "screen=" + navigator.current().name()
                    + " reason=" + reason);
            showLoading();
            return;
        }
        long renderStart = telemetry.startNanos();
        Screen screen = host.isEngineFailed() ? Screen.HOME : navigator.current();
        int restore = 0;
        if (!host.isEngineFailed()) {
            if (scrollView != null && screen.name().equals(renderedScreen)) {
                restore = scrollView.getScrollY();
            } else {
                Integer saved = navigator.scrollFor(screen);
                if (saved != null) restore = saved;
            }
        }
        for (SettingsFeature feature : features) feature.onRenderCleanup();
        root.removeAllViews();
        anchors.clear();
        toolbar = null;
        scrollView = null;
        content = null;
        if (!host.isEngineFailed() && screen == Screen.QUICK) {
            SettingsFeature quickFeature = providers.get(Screen.QUICK);
            if (quickFeature != null) quickFeature.onScreenReset();
        }
        refreshPalette();
        SettingsFeature provider;
        LinearLayout page;
        if (host.isEngineFailed()) {
            provider = providers.get(Screen.HOME);
            page = provider == null ? null : provider.buildFailurePage();
            if (page == null) page = newPageFallback();
        } else {
            Screen buildScreen = screen;
            if (buildScreen == Screen.DEVELOPER && !BuildConfig.DEBUG) buildScreen = Screen.HOME;
            provider = providers.get(buildScreen);
            if (provider == null) {
                provider = providers.get(Screen.HOME);
                buildScreen = Screen.HOME;
            }
            page = provider.build(buildScreen);
        }
        toolbar = provider.currentToolbar();
        scrollView = provider.currentScrollView();
        content = provider.currentContent();
        boolean pendingFade = theme.isPendingPaletteFade();
        boolean animateIn = navigator.direction() != 0 || pendingFade;
        boolean paletteFade = pendingFade && navigator.direction() == 0;
        if (animateIn) {
            if (paletteFade) {
                page.setAlpha(0.86f);
            } else {
                page.setAlpha(0f);
                page.setTranslationX((navigator.direction() < 0 ? -1f : 1f) * dp(18f));
            }
        }
        root.addView(page, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        if (animateIn) {
            page.animate().alpha(1f).translationX(0f)
                    .setDuration(paletteFade ? ANIM_FAST_MS : ANIM_PAGE_MS)
                    .setInterpolator(new DecelerateInterpolator())
                    .start();
        }
        renderedScreen = host.isEngineFailed() ? Screen.HOME.name() : screen.name();
        hasRendered = true;
        theme.clearPendingPaletteFade();
        navigator.clearDirection();
        root.requestApplyInsets();
        String anchorKey = navigator.takePendingAnchor();
        if (scrollView != null && !host.isEngineFailed()) restoreScrollBeforeDraw(scrollView, restore, anchorKey);
        telemetry.timed("render", "screen=" + renderedScreen + " reason=" + reason
                + " engine_failed=" + host.isEngineFailed(), renderStart);
    }

    private void restoreScrollBeforeDraw(final NestedScrollView sv, final int restore,
            final String anchorKey) {
        final ViewTreeObserver.OnPreDrawListener listener =
                new ViewTreeObserver.OnPreDrawListener() {
                    @Override
                    public boolean onPreDraw() {
                        if (sv != scrollView) return true;
                        int y = targetScrollY(restore, anchorKey);
                        sv.scrollTo(0, Math.max(0, y));
                        if (sv.getViewTreeObserver().isAlive()) {
                            sv.getViewTreeObserver().removeOnPreDrawListener(this);
                        }
                        return true;
                    }
                };
        sv.getViewTreeObserver().addOnPreDrawListener(listener);
        sv.post(() -> {
            if (sv == scrollView) sv.scrollTo(0, Math.max(0, targetScrollY(restore, anchorKey)));
        });
    }

    private int targetScrollY(int restore, String anchorKey) {
        if (anchorKey != null) {
            View view = anchors.get(anchorKey);
            if (view != null && content != null) {
                return offsetInContent(view) - dp(12f);
            }
        }
        return restore;
    }

    public void showLoading() {
        for (SettingsFeature feature : features) feature.onRenderCleanup();
        root.removeAllViews();
        scrollView = null;
        content = null;
        toolbar = null;
        renderedScreen = null;
        refreshPalette();
        FrameLayout loading = new FrameLayout(ctx());
        loading.setBackgroundColor(palette.bg);
        LinearLayout card = ui.column();
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setPadding(dp(24f), dp(20f), dp(24f), dp(20f));
        card.setBackground(ui.roundedStroke(palette.card, palette.line, 1f, 20f));
        CircularProgressIndicator progress = new CircularProgressIndicator(ctx());
        progress.setIndeterminate(true);
        progress.setIndicatorColor(palette.accent);
        progress.setTrackColor(palette.line);
        LinearLayout.LayoutParams progressLp = new LinearLayout.LayoutParams(dp(34f), dp(34f));
        progressLp.bottomMargin = dp(12f);
        card.addView(progress, progressLp);
        TextView text = ui.body(ctx().getString(R.string.variant_final_loading), 14f, palette.ink);
        text.setGravity(Gravity.CENTER);
        card.addView(text);
        loading.addView(card, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER));
        loading.setAlpha(0f);
        root.addView(loading, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        loading.animate().alpha(1f).setDuration(ANIM_FAST_MS).start();
        telemetry.event("loading.show", "screen=" + navigator.current().name());
    }

    public void saveScroll() {
        if (scrollView != null) navigator.saveScroll(navigator.current(), scrollView.getScrollY());
    }

    public void anchor(String key, View view) {
        if (key != null) anchors.put(key, view);
    }

    public int offsetInContent(View view) {
        int y = 0;
        View current = view;
        int guard = 0;
        while (current != null && current != content && guard++ < 64) {
            y += current.getTop();
            ViewParent parent = current.getParent();
            current = parent instanceof View ? (View) parent : null;
        }
        return y;
    }
}
