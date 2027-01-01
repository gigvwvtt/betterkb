package ru.betterkb.mobile.settings.variant;

import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.WindowInsetsController;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import ru.betterkb.mobile.BetterKbService;
import ru.betterkb.mobile.R;
import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.engine.EngineHolder;
import ru.betterkb.mobile.logging.DebugLog;
import ru.betterkb.mobile.logging.DebugMetrics;
import ru.betterkb.mobile.ui.EdgeToEdge;
import ru.betterkb.mobile.ui.KeyboardView;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Debug-only native Settings redesign variant C ("Hybrid external-user
 * compact"). All resources and code live in the debug source set; release
 * builds and the main Settings screen are untouched.
 */
public class SettingsVariantCActivity extends AppCompatActivity {
    static final String TAG = "betterkb.variant.c";
    static final String STATE_STACK = "variant_c_stack";
    static final String STATE_ADVANCED = "variant_c_advanced";
    static final String STATE_LICENSE_TITLE = "variant_c_license_title";
    static final String STATE_LICENSE_ASSET = "variant_c_license_asset";
    static final String STATE_QUERY = "variant_c_query";

    enum Screen {
        HOME,
        APPEARANCE,
        PREVIEW,
        TUNING,
        SOUND,
        LANGUAGE,
        DICTIONARY,
        QUICK_ACTIONS,
        HELP,
        ABOUT,
        LICENSES,
        LICENSE_DOC,
        DEVELOPER
    }

    Engine engine;
    SharedPreferences prefs;
    VariantCWidgets ui;
    FrameLayout root;
    final List<Screen> stack = new ArrayList<>();
    final Map<Screen, Integer> scrollMap = new EnumMap<>(Screen.class);
    Screen currentScreen;
    ScrollView activeScroll;
    KeyboardView activeKeyboard;
    VariantCHomeScreen homeScreen;
    VariantCAppearanceScreen appearanceScreen;
    VariantCTuningScreen tuningScreen;
    boolean tuningAdvanced;
    String licenseDocTitle = "";
    String licenseDocAsset = "";
    String homeQuery = "";
    String pendingAnchor = "";
    boolean pendingTestFocus;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences("betterkb_ui", MODE_PRIVATE);
        ui = new VariantCWidgets(this);
        setContentView(R.layout.variant_c_activity);
        root = findViewById(R.id.variant_c_root);
        EdgeToEdge.applyWithIme(this, root);
        configureSystemBars();
        restoreState(savedInstanceState);

        Engine ready = EngineHolder.peek();
        if (ready != null && ready.isOpen()) {
            bindEngine(ready);
            return;
        }
        showLoading();
        EngineHolder.whenReady(this, e -> {
            if (isFinishing() || isDestroyed()) return;
            if (e != null && e.isOpen()) bindEngine(e);
            else showEngineError();
        });
    }

    private void configureSystemBars() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            WindowInsetsController controller = getWindow().getInsetsController();
            if (controller != null) {
                controller.setSystemBarsAppearance(
                        WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                                | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS,
                        WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                                | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
            }
        }
    }

    private void restoreState(Bundle saved) {
        if (saved != null) {
            String[] names = saved.getStringArray(STATE_STACK);
            if (names != null) {
                for (String name : names) {
                    try {
                        stack.add(Screen.valueOf(name));
                    } catch (RuntimeException ignored) {
                    }
                }
            }
            tuningAdvanced = saved.getBoolean(STATE_ADVANCED, false);
            String t = saved.getString(STATE_LICENSE_TITLE, "");
            licenseDocTitle = t == null ? "" : t;
            String a = saved.getString(STATE_LICENSE_ASSET, "");
            licenseDocAsset = a == null ? "" : a;
            String q = saved.getString(STATE_QUERY, "");
            homeQuery = q == null ? "" : q;
        }
        if (stack.isEmpty()) stack.add(Screen.HOME);
    }

    private void bindEngine(Engine ready) {
        engine = ready;
        DebugLog.init(this);
        showScreen(stack.get(stack.size() - 1));
        if (currentScreen == Screen.HOME && engine != null) {
            track("variant.c.open", "ev=variant.c.open profile="
                    + EngineHolder.activeResolution(this).active);
        }
    }

    private void showLoading() {
        root.removeAllViews();
        TextView loading = ui.text(getString(R.string.variant_c_loading), 15f,
                VariantCPalette.MUTED, 1);
        loading.setGravity(android.view.Gravity.CENTER);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        int pad = ui.dp(24f);
        loading.setPadding(pad, pad, pad, pad);
        root.addView(loading, lp);
    }

    private void showEngineError() {
        root.removeAllViews();
        TextView error = ui.text(getString(R.string.variant_c_engine_error), 15f,
                VariantCPalette.DANGER, 1);
        error.setGravity(android.view.Gravity.CENTER);
        int pad = ui.dp(24f);
        error.setPadding(pad, pad, pad, pad);
        root.addView(error, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        track("variant.c.engine.error", "ev=variant.c.engine.error");
    }

    @Override
    public void onBackPressed() {
        if (currentScreen == Screen.HOME && homeScreen != null
                && homeScreen.hasActiveSearch()) {
            homeScreen.clearSearch();
            return;
        }
        if (stack.size() > 1) {
            goBack();
            return;
        }
        super.onBackPressed();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        String[] names = new String[stack.size()];
        for (int i = 0; i < stack.size(); i++) names[i] = stack.get(i).name();
        outState.putStringArray(STATE_STACK, names);
        outState.putBoolean(STATE_ADVANCED, tuningAdvanced);
        outState.putString(STATE_LICENSE_TITLE, licenseDocTitle);
        outState.putString(STATE_LICENSE_ASSET, licenseDocAsset);
        outState.putString(STATE_QUERY, homeQuery);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (engine != null && currentScreen == Screen.HOME && homeScreen != null) {
            homeScreen.updateStatus();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (engine != null) {
            try {
                engine.flushState();
            } catch (RuntimeException ignored) {
            }
        }
        BetterKbService.notifySettingsChanged();
    }

    @Override
    protected void onDestroy() {
        releaseActiveKeyboard();
        engine = null;
        super.onDestroy();
    }

    void releaseActiveKeyboard() {
        if (activeKeyboard != null) {
            try {
                activeKeyboard.release();
            } catch (RuntimeException ignored) {
            }
            activeKeyboard = null;
        }
    }

    private void captureScroll() {
        if (currentScreen != null && activeScroll != null) {
            scrollMap.put(currentScreen, activeScroll.getScrollY());
        }
    }

    void showScreen(Screen screen) {
        captureScroll();
        releaseActiveKeyboard();
        currentScreen = screen;
        activeScroll = null;
        homeScreen = null;
        appearanceScreen = null;
        tuningScreen = null;
        View view = buildScreen(screen);
        root.removeAllViews();
        root.addView(view, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        Integer savedY = scrollMap.get(screen);
        if (activeScroll != null && savedY != null) {
            activeScroll.post(() -> {
                if (activeScroll != null) activeScroll.scrollTo(0, savedY);
            });
        }
        String anchor = pendingAnchor;
        pendingAnchor = "";
        if (anchor != null && !anchor.isEmpty()) scrollToAnchor(anchor);
        boolean focusTest = pendingTestFocus;
        pendingTestFocus = false;
        if (focusTest && homeScreen != null) homeScreen.focusTestInput();
        String key = screen.name().toLowerCase(Locale.ROOT);
        track("variant.c.nav." + key, "ev=variant.c.nav screen=" + key);
    }

    private View buildScreen(Screen screen) {
        switch (screen) {
            case HOME:
                homeScreen = new VariantCHomeScreen(this);
                return homeScreen.build();
            case APPEARANCE:
            case PREVIEW:
                appearanceScreen = new VariantCAppearanceScreen(this);
                return screen == Screen.APPEARANCE
                        ? appearanceScreen.build() : appearanceScreen.buildFullPreview();
            case TUNING:
                tuningScreen = new VariantCTuningScreen(this);
                return tuningScreen.build();
            case SOUND:
                return VariantCOtherScreens.buildSound(this);
            case LANGUAGE:
                return VariantCOtherScreens.buildLanguage(this);
            case DICTIONARY:
                return VariantCOtherScreens.buildDictionary(this);
            case QUICK_ACTIONS:
                return VariantCOtherScreens.buildQuickActions(this);
            case HELP:
                return VariantCOtherScreens.buildHelp(this);
            case ABOUT:
                return VariantCOtherScreens.buildAbout(this);
            case LICENSES:
                return VariantCOtherScreens.buildLicenses(this);
            case LICENSE_DOC:
                return VariantCOtherScreens.buildLicenseDoc(this);
            case DEVELOPER:
                return VariantCOtherScreens.buildDeveloper(this);
            default:
                homeScreen = new VariantCHomeScreen(this);
                return homeScreen.build();
        }
    }

    void openScreen(Screen screen, boolean push) {
        if (push) {
            if (!stack.isEmpty()) stack.add(screen);
            else stack.add(screen);
        } else if (!stack.isEmpty()) {
            stack.set(stack.size() - 1, screen);
        }
        showScreen(screen);
    }

    void openScreenWithAnchor(Screen screen, boolean push, String anchor, boolean advanced) {
        if (advanced) tuningAdvanced = true;
        pendingAnchor = anchor == null ? "" : anchor;
        openScreen(screen, push);
    }

    void refreshCurrentScreen() {
        if (currentScreen == null) return;
        showScreen(currentScreen);
    }

    void goBack() {
        if (stack.size() > 1) {
            stack.remove(stack.size() - 1);
            showScreen(stack.get(stack.size() - 1));
        } else {
            finish();
        }
    }

    void scrollToAnchor(String anchor) {
        if (activeScroll == null || anchor == null || anchor.isEmpty()) return;
        activeScroll.post(() -> {
            if (activeScroll == null) return;
            View target = activeScroll.findViewWithTag(anchor);
            if (target == null) return;
            int y = 0;
            View v = target;
            while (v != null && v != activeScroll) {
                y += v.getTop();
                ViewParent parent = v.getParent();
                v = parent instanceof View ? (View) parent : null;
            }
            activeScroll.smoothScrollTo(0, Math.max(0, y - ui.dp(12f)));
        });
    }

    View screenHeader(String kicker, String title, String subtitle) {
        LinearLayout header = ui.column();
        header.setBackgroundColor(VariantCPalette.PAPER);
        header.setPadding(ui.dp(10f), ui.dp(8f), ui.dp(16f), ui.dp(6f));
        LinearLayout row = ui.row();
        row.addView(ui.iconButton(R.drawable.variant_c_ic_back, VariantCPalette.INK,
                VariantCPalette.CARD, getString(R.string.variant_c_back_cd), v -> goBack()));
        LinearLayout labels = ui.column();
        labels.setPadding(ui.dp(6f), 0, 0, 0);
        labels.addView(ui.kicker(kicker, VariantCPalette.CORAL_DARK));
        labels.addView(ui.text(title, 24f, VariantCPalette.INK, 2));
        if (subtitle != null && !subtitle.isEmpty()) {
            TextView sub = ui.text(subtitle, 12.5f, VariantCPalette.MUTED, 0);
            sub.setPadding(0, ui.dp(2f), 0, 0);
            labels.addView(sub);
        }
        row.addView(labels, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        header.addView(row);
        return header;
    }

    ScrollView scrollWith(LinearLayout rootBox, LinearLayout content, int padBottomDp) {
        rootBox.setOrientation(LinearLayout.VERTICAL);
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        scroll.setClipToPadding(false);
        content.setPadding(ui.dp(16f), ui.dp(4f), ui.dp(16f), ui.dp(padBottomDp));
        scroll.addView(content, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        rootBox.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        activeScroll = scroll;
        return scroll;
    }

    void track(String metric, String line) {
        if (metric != null && !metric.isEmpty() && DebugMetrics.isEnabled()) {
            DebugMetrics.increment(metric);
        }
        if (line != null && !line.isEmpty() && DebugLog.isEnabled()) {
            DebugLog.i(TAG, line);
        }
    }

    void settingsChanged() {
        BetterKbService.notifySettingsChanged();
    }

    void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    void setWindowBackground() {
        if (root != null) root.setBackgroundColor(VariantCPalette.PAPER);
        getWindow().getDecorView().setBackgroundColor(VariantCPalette.PAPER);
    }
}
