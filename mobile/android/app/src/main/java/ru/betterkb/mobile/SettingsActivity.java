package ru.betterkb.mobile;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.ViewTreeObserver;
import android.view.Window;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.widget.NestedScrollView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.progressindicator.CircularProgressIndicator;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.engine.EngineHolder;
import ru.betterkb.mobile.settings.appearance.AppearanceController;
import ru.betterkb.mobile.settings.appearance.PreviewController;
import ru.betterkb.mobile.settings.core.AndroidAudioGateway;
import ru.betterkb.mobile.settings.core.AndroidImeGateway;
import ru.betterkb.mobile.settings.core.AndroidLogShareGateway;
import ru.betterkb.mobile.settings.core.AudioGateway;
import ru.betterkb.mobile.settings.core.EngineGatewayAdapter;
import ru.betterkb.mobile.settings.core.ImeGateway;
import ru.betterkb.mobile.settings.core.LogShareGateway;
import ru.betterkb.mobile.settings.core.PrefsGateway;
import ru.betterkb.mobile.settings.core.Screen;
import ru.betterkb.mobile.settings.core.SettingsDependencies;
import ru.betterkb.mobile.settings.core.SettingsHost;
import ru.betterkb.mobile.settings.core.SettingsNavigator;
import ru.betterkb.mobile.settings.core.SettingsTelemetry;
import ru.betterkb.mobile.settings.core.SharedPrefsGateway;
import ru.betterkb.mobile.settings.developer.DeveloperController;
import ru.betterkb.mobile.settings.dictionary.DictionaryController;
import ru.betterkb.mobile.settings.gestures.GesturesController;
import ru.betterkb.mobile.settings.home.HomeController;
import ru.betterkb.mobile.settings.info.AboutController;
import ru.betterkb.mobile.settings.info.HelpController;
import ru.betterkb.mobile.settings.info.LicensesController;
import ru.betterkb.mobile.settings.language.LanguageController;
import ru.betterkb.mobile.settings.quick.QuickActionsController;
import ru.betterkb.mobile.settings.sound.SoundController;
import ru.betterkb.mobile.settings.theme.SettingsPalette;
import ru.betterkb.mobile.settings.theme.ThemeController;
import ru.betterkb.mobile.settings.tuning.TuningController;
import ru.betterkb.mobile.ui.EdgeToEdge;
import ru.betterkb.mobile.settings.ui.SettingsFeature;
import ru.betterkb.mobile.settings.ui.SettingsUiKit;

/** Thin native Material3 settings host: lifecycle, routing and shared chrome. */
public class SettingsActivity extends AppCompatActivity implements SettingsHost {
    public static final String UI_PREFS = "betterkb_ui";
    public static final String EXTRA_SCREEN = "ru.betterkb.mobile.extra.SCREEN";
    private static final String TAG = SettingsTelemetry.TAG;
    private static final String STATE_STACK = "variant_final_stack";
    private static final long ANIM_FAST_MS = 160L;
    private static final long ANIM_PAGE_MS = 180L;

    private PrefsGateway prefs;
    private EngineGatewayAdapter engineGateway;
    private SettingsTelemetry telemetry;
    private ThemeController themeController;
    private SettingsPalette palette;
    private SettingsUiKit ui;
    private FrameLayout root;
    private MaterialToolbar toolbar;
    private NestedScrollView scrollView;
    private LinearLayout content;
    private ImeGateway imeGateway;
    private AudioGateway audioGateway;
    private LogShareGateway shareGateway;
    private SettingsDependencies deps;

    private final SettingsNavigator navigator = new SettingsNavigator();
    private final Map<String, View> anchors = new HashMap<>();
    private final java.util.List<SettingsFeature> features = new ArrayList<>();
    private final Map<Screen, SettingsFeature> providers = new HashMap<>();
    private HomeController home;
    private TuningController tuning;
    private AppearanceController appearance;
    private PreviewController preview;
    private SoundController sound;
    private LanguageController language;
    private GesturesController gestures;
    private DictionaryController dictionary;
    private QuickActionsController quick;
    private HelpController help;
    private AboutController about;
    private LicensesController licenses;
    private DeveloperController developer;

    private String renderedScreen;
    private boolean engineFailed;
    private boolean hasRendered;
    private boolean firstResume = true;
    private boolean profileSwitching;
    private boolean externalAppearanceEntry;
    private FrameLayout blockingOverlay;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = new SharedPrefsGateway(getSharedPreferences(UI_PREFS, Context.MODE_PRIVATE));
        telemetry = new SettingsTelemetry();
        engineGateway = new EngineGatewayAdapter();
        imeGateway = new AndroidImeGateway(this, telemetry);
        audioGateway = new AndroidAudioGateway(this, telemetry);
        shareGateway = new AndroidLogShareGateway(telemetry);
        themeController = new ThemeController(this, prefs, engineGateway, telemetry);
        palette = themeController.paletteFromPrefs();
        ui = new SettingsUiKit(this, palette);
        root = new FrameLayout(this);
        root.setBackgroundColor(palette.bg);
        setContentView(root);
        EdgeToEdge.applyWithIme(this, root);
        deps = new SettingsDependencies(prefs, engineGateway, imeGateway, audioGateway,
                shareGateway, telemetry, themeController);
        createFeatures();
        externalAppearanceEntry = savedInstanceState == null && isExternalAppearanceIntent();
        if (savedInstanceState != null) {
            ArrayList<String> names = savedInstanceState.getStringArrayList(STATE_STACK);
            navigator.restore(names, BuildConfig.DEBUG);
            home.restoreState(savedInstanceState);
            dictionary.restoreState(savedInstanceState);
            licenses.restoreState(savedInstanceState);
        } else {
            if (externalAppearanceEntry) {
                ArrayList<Screen> screens = new ArrayList<>();
                screens.add(Screen.APPEARANCE);
                navigator.setInitialStack(screens);
            } else {
                navigator.resetToHome();
            }
        }
        if (navigator.isEmpty()) navigator.resetToHome();
        telemetry.event("lifecycle.create",
                "screen=" + navigator.current().name()
                        + " restored=" + (savedInstanceState != null)
                        + " external_appearance=" + externalAppearanceEntry);
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (profileSwitching) return;
                if (navigator.canGoBack()) goBack();
                else finish();
            }
        });
        bindEngine();
    }

    private boolean isExternalAppearanceIntent() {
        Intent intent = getIntent();
        if (intent == null) return false;
        return Screen.APPEARANCE.name().equals(intent.getStringExtra(EXTRA_SCREEN));
    }

    private void createFeatures() {
        home = new HomeController(this, deps, palette, ui);
        tuning = new TuningController(this, deps, palette, ui);
        appearance = new AppearanceController(this, deps, palette, ui);
        preview = new PreviewController(this, deps, palette, ui);
        sound = new SoundController(this, deps, palette, ui);
        language = new LanguageController(this, deps, palette, ui);
        gestures = new GesturesController(this, deps, palette, ui);
        dictionary = new DictionaryController(this, deps, palette, ui);
        quick = new QuickActionsController(this, deps, palette, ui);
        help = new HelpController(this, deps, palette, ui);
        about = new AboutController(this, deps, palette, ui);
        licenses = new LicensesController(this, deps, palette, ui);
        developer = new DeveloperController(this, deps, palette, ui);
        features.add(home);
        features.add(tuning);
        features.add(appearance);
        features.add(preview);
        features.add(sound);
        features.add(language);
        features.add(gestures);
        features.add(dictionary);
        features.add(quick);
        features.add(help);
        features.add(about);
        features.add(licenses);
        features.add(developer);
        for (SettingsFeature feature : features) {
            for (Screen screen : feature.screens()) providers.put(screen, feature);
        }
    }

    private void bindEngine() {
        Engine ready = EngineHolder.peek();
        if (ready != null && ready.isOpen()) {
            engineGateway.bind(ready);
            engineFailed = false;
            themeController.syncStoredTheme();
            render("engine.ready");
            return;
        }
        engineGateway.bind(null);
        engineFailed = false;
        render("engine.loading");
        awaitEngine();
    }

    private void awaitEngine() {
        EngineHolder.prewarm(this);
        EngineHolder.whenReady(this, e -> {
            if (isFinishing() || isDestroyed()) return;
            if (e != null && e.isOpen()) {
                engineGateway.bind(e);
                engineFailed = false;
                themeController.syncStoredTheme();
                telemetry.event("engine.ready", "");
                render("engine.ready");
            } else {
                engineGateway.bind(null);
                engineFailed = true;
                navigator.resetToHome();
                navigator.clearScroll();
                telemetry.event("engine.failed", "reason=init");
                render("engine.failed");
            }
        });
    }

    @Override
    protected void onStart() {
        super.onStart();
        for (SettingsFeature feature : features) feature.onStart();
    }

    @Override
    protected void onStop() {
        for (SettingsFeature feature : features) feature.onStop();
        audioGateway.release();
        super.onStop();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (firstResume) {
            firstResume = false;
            return;
        }
        if (hasRendered && currentScreen() == Screen.HOME) {
            if (!engineGateway.isOpen() && !engineFailed) {
                Engine ready = EngineHolder.peek();
                if (ready != null && ready.isOpen()) {
                    engineGateway.bind(ready);
                    themeController.syncStoredTheme();
                    render("engine.resume");
                } else {
                    home.refreshFromSystem(true);
                }
            } else {
                home.refreshFromSystem(true);
            }
        } else if (hasRendered && engineFailed) {
            render("engine.failed");
        }
        for (SettingsFeature feature : features) feature.onResume();
    }

    @Override
    protected void onPause() {
        if (engineGateway.isOpen()) engineGateway.flushState();
        BetterKbService.notifySettingsChanged();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        for (SettingsFeature feature : features) feature.onDestroy();
        for (SettingsFeature feature : features) feature.onRenderCleanup();
        audioGateway.release();
        dismissBlockingOverlay(false);
        blockingOverlay = null;
        engineGateway.bind(null);
        super.onDestroy();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (!hasFocus || !hasRendered) return;
        home.refreshFromSystem(true);
        for (SettingsFeature feature : features) feature.onWindowFocus();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putStringArrayList(STATE_STACK, new ArrayList<>(navigator.stackNames()));
        home.saveState(outState);
        dictionary.saveState(outState);
        licenses.saveState(outState);
    }

    @Override
    public android.app.Activity activity() {
        return this;
    }

    @Override
    public Context context() {
        return this;
    }

    @Override
    public FrameLayout root() {
        return root;
    }

    @Override
    public Screen currentScreen() {
        return navigator.current();
    }

    @Override
    public boolean isRendered() {
        return hasRendered;
    }

    @Override
    public boolean isEngineFailed() {
        return engineFailed;
    }

    @Override
    public boolean isProfileSwitching() {
        return profileSwitching;
    }

    @Override
    public boolean isExternalAppearanceEntry() {
        return externalAppearanceEntry;
    }

    @Override
    public void navigate(Screen screen, String anchor) {
        if (screen == null) return;
        if (screen == Screen.DEVELOPER && !BuildConfig.DEBUG) {
            telemetry.event("route.blocked", "screen=DEVELOPER reason=release_gate");
            return;
        }
        saveScroll();
        dictionary.saveScrollPosition();
        navigator.setPendingAnchor(anchor);
        if (screen == Screen.PREVIEW) appearance.saveThemeScroll();
        if (screen == Screen.QUICK) quick.resetQuickState();
        if (navigator.isCurrent(screen)) {
            telemetry.event("nav.same", "screen=" + screen.name());
            render("navigation.same");
            return;
        }
        navigator.push(screen);
        telemetry.event("nav.push", "screen=" + screen.name()
                + " anchor=" + (anchor == null ? "-" : anchor)
                + " depth=" + navigator.size());
        render("navigation");
    }

    @Override
    public void goBack() {
        if (!navigator.canGoBack()) {
            finish();
            return;
        }
        appearance.saveThemeScroll();
        saveScroll();
        dictionary.saveScrollPosition();
        navigator.pop();
        telemetry.event("nav.back", "screen=" + navigator.current().name()
                + " depth=" + navigator.size());
        render("navigation.back");
    }

    @Override
    public void saveScroll() {
        if (scrollView != null) navigator.saveScroll(navigator.current(), scrollView.getScrollY());
    }

    @Override
    public void anchor(String key, View view) {
        if (key != null) anchors.put(key, view);
    }

    @Override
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

    private void refreshPalette() {
        SettingsPalette next = themeController.resolvePalette();
        boolean changed = palette == null || next != palette;
        palette = next;
        if (changed || ui == null) ui = new SettingsUiKit(this, palette);
        root.setBackgroundColor(palette.bg);
        themeController.applySystemBars(palette);
        for (SettingsFeature feature : features) feature.attach(palette, ui);
        telemetry.count(changed ? "palette.ui.rebuild" : "palette.ui.reuse");
    }

    private int dp(float value) {
        return ui.dp(value);
    }

    @Override
    public void render(String reason) {
        boolean engineReady = engineGateway.isOpen();
        if (!engineReady && !engineFailed) {
            telemetry.event("render.waiting", "screen=" + navigator.current().name()
                    + " reason=" + reason);
            showLoading();
            return;
        }
        long renderStart = telemetry.startNanos();
        Screen screen = engineFailed ? Screen.HOME : navigator.current();
        int restore = 0;
        if (!engineFailed) {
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
        if (!engineFailed && screen == Screen.QUICK) quick.resetQuickState();
        refreshPalette();
        SettingsFeature provider;
        LinearLayout page;
        if (engineFailed) {
            provider = home;
            page = home.buildFailurePage();
        } else {
            Screen buildScreen = screen;
            if (buildScreen == Screen.DEVELOPER && !BuildConfig.DEBUG) buildScreen = Screen.HOME;
            provider = providers.get(buildScreen);
            if (provider == null) {
                provider = home;
                buildScreen = Screen.HOME;
            }
            page = provider.build(buildScreen);
        }
        toolbar = provider.currentToolbar();
        scrollView = provider.currentScrollView();
        content = provider.currentContent();
        boolean pendingFade = themeController.isPendingPaletteFade();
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
        renderedScreen = engineFailed ? Screen.HOME.name() : screen.name();
        hasRendered = true;
        themeController.clearPendingPaletteFade();
        navigator.clearDirection();
        root.requestApplyInsets();
        String anchorKey = navigator.takePendingAnchor();
        if (scrollView != null && !engineFailed) restoreScrollBeforeDraw(scrollView, restore, anchorKey);
        telemetry.timed("render", "screen=" + renderedScreen + " reason=" + reason
                + " engine_failed=" + engineFailed, renderStart);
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

    private void showLoading() {
        for (SettingsFeature feature : features) feature.onRenderCleanup();
        root.removeAllViews();
        scrollView = null;
        content = null;
        toolbar = null;
        renderedScreen = null;
        refreshPalette();
        FrameLayout loading = new FrameLayout(this);
        loading.setBackgroundColor(palette.bg);
        LinearLayout card = ui.column();
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setPadding(dp(24f), dp(20f), dp(24f), dp(20f));
        card.setBackground(ui.roundedStroke(palette.card, palette.line, 1f, 20f));
        CircularProgressIndicator progress = new CircularProgressIndicator(this);
        progress.setIndeterminate(true);
        progress.setIndicatorColor(palette.accent);
        progress.setTrackColor(palette.line);
        LinearLayout.LayoutParams progressLp = new LinearLayout.LayoutParams(dp(34f), dp(34f));
        progressLp.bottomMargin = dp(12f);
        card.addView(progress, progressLp);
        TextView text = ui.body(getString(R.string.variant_final_loading), 14f, palette.ink);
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

    @Override
    public void showProfileSwitchOverlay(String requested) {
        if (root == null) return;
        dismissBlockingOverlay(false);
        profileSwitching = true;
        FrameLayout overlay = new FrameLayout(this);
        overlay.setBackgroundColor(palette.withAlpha(palette.bg, 0xE8));
        overlay.setClickable(true);
        overlay.setFocusable(true);
        overlay.setOnClickListener(v -> { });
        MaterialCardView card = ui.card(palette.card, palette.line, 20f);
        LinearLayout col = ui.column();
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setPadding(dp(22f), dp(18f), dp(22f), dp(18f));
        CircularProgressIndicator progress = new CircularProgressIndicator(this);
        progress.setIndeterminate(true);
        progress.setIndicatorColor(palette.accent);
        progress.setTrackColor(palette.line);
        LinearLayout.LayoutParams progressLp = new LinearLayout.LayoutParams(dp(34f), dp(34f));
        progressLp.bottomMargin = dp(10f);
        col.addView(progress, progressLp);
        TextView text = ui.body(getString(R.string.variant_final_profile_switching),
                14f, palette.ink);
        text.setGravity(Gravity.CENTER);
        col.addView(text);
        card.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        FrameLayout.LayoutParams cardLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER);
        cardLp.leftMargin = dp(28f);
        cardLp.rightMargin = dp(28f);
        overlay.addView(card, cardLp);
        overlay.setAlpha(0f);
        root.addView(overlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        overlay.animate().alpha(1f).setDuration(ANIM_FAST_MS).start();
        blockingOverlay = overlay;
        telemetry.event("profile.overlay", "requested=" + requested);
    }

    @Override
    public void dismissBlockingOverlay(boolean animate) {
        final FrameLayout overlay = blockingOverlay;
        blockingOverlay = null;
        if (overlay == null) return;
        if (overlay.getParent() == null) return;
        if (!animate) {
            try {
                ((ViewGroup) overlay.getParent()).removeView(overlay);
            } catch (Throwable ignored) {
            }
            return;
        }
        overlay.animate().cancel();
        overlay.animate().alpha(0f).setDuration(ANIM_FAST_MS)
                .withEndAction(() -> {
                    try {
                        if (overlay.getParent() instanceof ViewGroup) {
                            ((ViewGroup) overlay.getParent()).removeView(overlay);
                        }
                    } catch (Throwable ignored) {
                    }
                }).start();
    }

    @Override
    public void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    @Override
    public void bindEngine(Engine engine) {
        engineGateway.bind(engine);
    }

    @Override
    public void clearEngine() {
        engineGateway.bind(null);
    }

    @Override
    public void setEngineFailed(boolean failed) {
        engineFailed = failed;
    }

    @Override
    public void setProfileSwitching(boolean switching) {
        profileSwitching = switching;
    }

    @Override
    public void resetNavigationToHome() {
        navigator.resetToHome();
    }

    @Override
    public void releaseKeyboard() {
        appearance.releasePreviewKeyboard();
        preview.releasePreviewKeyboard();
    }

    @Override
    public void retryEngine() {
        if (engineGateway.isOpen()) {
            engineFailed = false;
            render("engine.retry");
            return;
        }
        engineGateway.bind(null);
        engineFailed = false;
        telemetry.event("engine.retry", "");
        showLoading();
        awaitEngine();
    }

    @Override
    public void syncStoredTheme() {
        themeController.syncStoredTheme();
    }
}
