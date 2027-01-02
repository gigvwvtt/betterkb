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
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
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
import ru.betterkb.mobile.settings.ui.SettingsRenderer;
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
    private FrameLayout root;
    private ImeGateway imeGateway;
    private AudioGateway audioGateway;
    private LogShareGateway shareGateway;
    private SettingsDependencies deps;
    private SettingsRenderer renderer;

    private final SettingsNavigator navigator = new SettingsNavigator();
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

    private boolean engineFailed;
    private boolean firstResume = true;
    private boolean profileSwitching;
    private boolean externalAppearanceEntry;
    private ActivityResultLauncher<String[]> privatePackPicker;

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
        SettingsPalette palette = themeController.paletteFromPrefs();
        SettingsUiKit ui = new SettingsUiKit(this, palette);
        root = new FrameLayout(this);
        root.setBackgroundColor(palette.bg);
        setContentView(root);
        EdgeToEdge.applyWithIme(this, root);
        deps = new SettingsDependencies(prefs, engineGateway, imeGateway, audioGateway,
                shareGateway, telemetry, themeController);
        privatePackPicker = registerForActivityResult(
                new ActivityResultContracts.OpenDocument(), uri -> {
                    if (dictionary == null) return;
                    if (uri == null) dictionary.onPrivatePackCancelled();
                    else dictionary.onPrivatePackPicked(uri);
                });
        createFeatures(palette, ui);
        renderer = new SettingsRenderer(this, navigator, engineGateway, themeController,
                telemetry, features, providers, root, palette, ui);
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

    private void createFeatures(SettingsPalette palette, SettingsUiKit ui) {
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
        if (renderer.isRendered() && currentScreen() == Screen.HOME) {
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
        } else if (renderer.isRendered() && engineFailed) {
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
        if (renderer != null) renderer.destroy();
        engineGateway.bind(null);
        super.onDestroy();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (!hasFocus || !renderer.isRendered()) return;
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
        return renderer != null && renderer.isRendered();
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
    public void saveScroll() {
        renderer.saveScroll();
    }

    @Override
    public void anchor(String key, View view) {
        renderer.anchor(key, view);
    }

    @Override
    public int offsetInContent(View view) {
        return renderer.offsetInContent(view);
    }

    @Override
    public void render(String reason) {
        renderer.render(reason);
    }

    @Override
    public void showProfileSwitchOverlay(String requested) {
        if (home != null) home.resetOnboardingTest();
        profileSwitching = true;
        renderer.showProfileSwitchOverlay(requested, telemetry);
    }

    @Override
    public void dismissBlockingOverlay(boolean animate) {
        renderer.dismissBlockingOverlay(animate);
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
        renderer.showLoading();
        awaitEngine();
    }

    @Override
    public void syncStoredTheme() {
        themeController.syncStoredTheme();
    }

    @Override
    public boolean pickPrivatePackFile() {
        if (privatePackPicker == null) return false;
        try {
            privatePackPicker.launch(new String[]{
                    "text/*", "application/zip", "application/x-zip-compressed",
                    "application/octet-stream"});
            return true;
        } catch (RuntimeException ex) {
            return false;
        }
    }
}
