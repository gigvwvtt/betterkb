package ru.betterkb.mobile.settings.variant;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextWatcher;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.text.style.StrikethroughSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.Window;
import android.view.ViewTreeObserver;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.widget.NestedScrollView;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.radiobutton.MaterialRadioButton;
import com.google.android.material.slider.Slider;
import com.google.android.material.tabs.TabLayout;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import ru.betterkb.mobile.BetterKbService;
import ru.betterkb.mobile.BuildConfig;
import ru.betterkb.mobile.LicenseActivity;
import ru.betterkb.mobile.R;
import ru.betterkb.mobile.engine.DataProfile;
import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.engine.EngineHolder;
import ru.betterkb.mobile.logging.DebugLog;
import ru.betterkb.mobile.logging.DebugMetrics;
import ru.betterkb.mobile.settings.HapticSettings;
import ru.betterkb.mobile.settings.LicenseCatalog;
import ru.betterkb.mobile.settings.QuickActionsPrefs;
import ru.betterkb.mobile.settings.TunerStatus;
import ru.betterkb.mobile.settings.TuningParam;
import ru.betterkb.mobile.settings.TuningSettings;
import ru.betterkb.mobile.theme.ThemeResolver;
import ru.betterkb.mobile.theme.ThemeRoles;
import ru.betterkb.mobile.ui.EdgeToEdge;
import ru.betterkb.mobile.ui.IconStyle;
import ru.betterkb.mobile.ui.KeyHints;
import ru.betterkb.mobile.ui.KeySurfaceStyle;
import ru.betterkb.mobile.ui.KeyboardFonts;
import ru.betterkb.mobile.ui.KeyboardSize;
import ru.betterkb.mobile.ui.KeyboardTextSize;
import ru.betterkb.mobile.ui.KeyboardView;
import ru.betterkb.mobile.ui.UiDialogs;

/** Debug-only native Material3 settings redesign (variant B v2). */
public class SettingsVariantBActivity extends AppCompatActivity {
    private enum Screen {
        HOME, TUNING, APPEARANCE, PREVIEW, SOUND, LANGUAGE, GESTURES,
        DICTIONARY, QUICK, HELP, ABOUT, DEVELOPER
    }

    private static final String UI_PREFS = "betterkb_ui";
    private static final String TAG = "betterkb.variantb";
    private static final String STATE_STACK = "variant_b_stack";
    private static final String STATE_ADVANCED = "variant_b_advanced";
    private static final String STATE_HOME_TEXT = "variant_b_home_text";
    private static final String STATE_DICT_TAB = "variant_b_dict_tab";
    private static final String STATE_DICT_QUERY = "variant_b_dict_query";

    private SharedPreferences prefs;
    private Engine engine;
    private FrameLayout root;
    private MaterialToolbar toolbar;
    private NestedScrollView scrollView;
    private LinearLayout content;
    private VariantBPalette palette;
    private VariantBUIKit ui;
    private KeyboardView keyboardView;
    private BottomSheetDialog activeSheet;

    private final List<Screen> backStack = new ArrayList<>();
    private final Map<String, Integer> savedScroll = new HashMap<>();
    private final Map<String, View> anchors = new HashMap<>();
    private final Map<String, Boolean> paramGroupOpen = new HashMap<>();
    private final Map<String, Boolean> helpOpen = new HashMap<>();
    private String renderedScreen;
    private String pendingAnchor;
    private boolean tuningAdvanced;
    private boolean hasRendered;
    private boolean firstResume = true;

    private String homeTestText = "";
    private String homeSearchQuery = "";
    private LinearLayout homeNormalContainer;
    private LinearLayout homeResultsContainer;

    private FrameLayout tuningExampleHost;
    private TextView tuningExampleContent;
    private final List<PresetRef> presetRefs = new ArrayList<>();
    private TextView presetCustomNote;
    private FrameLayout tunerHost;

    private TextView appearanceText;
    private TextView appearanceBubbleView;
    private HorizontalScrollView appearanceThemeScroll;
    private int appearanceThemeScrollX = 0;

    private String dictQuery = "";
    private int dictTab = 0;
    private TabLayout dictTabs;
    private LinearLayout dictListContainer;
    private TextInputEditText dictSearchEdit;
    private int dictTabsGuard = 0;

    private TextView languageInfoView;
    private final List<LanguageOption> languageOptions = new ArrayList<>();
    private RecyclerView languageRecycler;
    private LanguageAdapter languageAdapter;

    private final List<String> quickActive = new ArrayList<>();
    private final List<String> quickHidden = new ArrayList<>();
    private QuickActiveAdapter quickAdapter;
    private RecyclerView quickRecycler;
    private ItemTouchHelper quickTouchHelper;
    private LinearLayout quickHiddenContainer;
    private TextView quickCountView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences(UI_PREFS, Context.MODE_PRIVATE);
        if (savedInstanceState != null) {
            ArrayList<String> names = savedInstanceState.getStringArrayList(STATE_STACK);
            if (names != null) {
                for (String name : names) {
                    try {
                        backStack.add(Screen.valueOf(name));
                    } catch (IllegalArgumentException ignored) {
                    }
                }
            }
            tuningAdvanced = savedInstanceState.getBoolean(STATE_ADVANCED, false);
            homeTestText = savedInstanceState.getString(STATE_HOME_TEXT, "");
            dictTab = savedInstanceState.getInt(STATE_DICT_TAB, 0);
            dictQuery = savedInstanceState.getString(STATE_DICT_QUERY, "");
        }
        if (backStack.isEmpty()) backStack.add(Screen.HOME);

        palette = VariantBPalette.from(new Engine.Theme());
        ui = new VariantBUIKit(this, palette);
        root = new FrameLayout(this);
        root.setBackgroundColor(palette.bg);
        setContentView(root);
        EdgeToEdge.applyWithIme(this, root);

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (backStack.size() > 1) goBack();
                else finish();
            }
        });
        bindEngine();
    }

    private void bindEngine() {
        Engine ready = EngineHolder.peek();
        if (ready != null && ready.isOpen()) {
            engine = ready;
            syncStoredTheme();
            render();
            return;
        }
        render();
        EngineHolder.prewarm(this);
        EngineHolder.whenReady(this, e -> {
            if (isFinishing() || isDestroyed()) return;
            if (e != null && e.isOpen()) {
                engine = e;
                syncStoredTheme();
                render();
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (firstResume) {
            firstResume = false;
            return;
        }
        if (hasRendered && engine != null && engine.isOpen()
                && currentScreen() == Screen.HOME) {
            render();
        }
    }

    @Override
    protected void onPause() {
        if (engine != null && engine.isOpen()) engine.flushState();
        BetterKbService.notifySettingsChanged();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        releaseKeyboard();
        if (activeSheet != null) {
            try {
                activeSheet.dismiss();
            } catch (RuntimeException ignored) {
            }
            activeSheet = null;
        }
        engine = null;
        super.onDestroy();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        ArrayList<String> names = new ArrayList<>();
        for (Screen screen : backStack) names.add(screen.name());
        outState.putStringArrayList(STATE_STACK, names);
        outState.putBoolean(STATE_ADVANCED, tuningAdvanced);
        outState.putString(STATE_HOME_TEXT, homeTestText);
        outState.putInt(STATE_DICT_TAB, dictTab);
        outState.putString(STATE_DICT_QUERY, dictQuery);
    }

    private Screen currentScreen() {
        return backStack.get(backStack.size() - 1);
    }

    private int dp(float value) {
        return ui.dp(value);
    }

    private void trace(String event, String fields) {
        if (!DebugLog.isEnabled()) return;
        DebugMetrics.increment("variant.b." + event);
        String line = "ev=variant.b." + event;
        if (fields != null && !fields.isEmpty()) line += " " + fields;
        DebugLog.i(TAG, line);
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    private void logSetting(String key, String value) {
        trace("setting.change", "key=" + key + " value=" + value);
    }

    private void notifyService() {
        BetterKbService.notifySettingsChanged();
    }

    private boolean flag(String key) {
        return engine != null && Boolean.TRUE.equals(engine.settings().get(key));
    }

    private int nightMode() {
        return getResources().getConfiguration().uiMode;
    }

    private boolean isNightMode() {
        return ThemeResolver.isNightMode(nightMode());
    }

    // ---------------------------------------------------------------------
    // Theme controller and palette
    // ---------------------------------------------------------------------

    private void syncStoredTheme() {
        if (engine == null || !engine.isOpen()) return;
        String stored = VariantBThemeState.normalizeStored(prefs.getString("theme", ""));
        if (stored.isEmpty()) {
            String current = engine.theme() == null ? null : engine.theme().key;
            if (current != null && !current.isEmpty()) {
                prefs.edit().putString("theme", current).commit();
            }
            return;
        }
        String resolved = VariantBThemeState.resolveRequested(stored, isNightMode());
        if (resolved == null || resolved.isEmpty()) return;
        if (!ThemeResolver.isSystem(stored)) {
            List<Engine.Theme> known = engine.themes();
            boolean exists = false;
            boolean knownList = !known.isEmpty();
            for (Engine.Theme theme : known) {
                if (stored.equalsIgnoreCase(theme.key)
                        || stored.equalsIgnoreCase(theme.name)) {
                    resolved = theme.key;
                    exists = true;
                    break;
                }
            }
            if (knownList && !exists) {
                String current = engine.theme() == null ? null : engine.theme().key;
                trace("theme.stored_unknown", "stored=" + stored + " fallback=" + current);
                if (current != null && !current.isEmpty()) {
                    prefs.edit().putString("theme", current).commit();
                }
                return;
            }
            if (exists && !resolved.equals(stored)) {
                prefs.edit().putString("theme", resolved).commit();
            }
        }
        String current = engine.theme() == null ? "" : engine.theme().key;
        if (resolved.equalsIgnoreCase(current)) return;
        if (!engine.setTheme(resolved)) {
            trace("theme.sync_failed", "stored=" + stored + " resolved=" + resolved
                    + " current=" + current);
            return;
        }
        String actual = engine.theme() == null ? "" : engine.theme().key;
        if (!resolved.equalsIgnoreCase(actual)) {
            trace("theme.sync_mismatch", "stored=" + stored + " resolved=" + resolved
                    + " actual=" + actual);
        }
        engine.flushState();
    }

    private List<Engine.Theme> themeChoices() {
        List<Engine.Theme> themes = new ArrayList<>(engine.themes());
        boolean hasSystem = false;
        for (Engine.Theme theme : themes) {
            if (ThemeResolver.isSystem(theme.key)) {
                hasSystem = true;
                break;
            }
        }
        if (!hasSystem) {
            Engine.Theme system = new Engine.Theme();
            system.key = ThemeResolver.SYSTEM_KEY;
            system.name = getString(R.string.variant_b_theme_system);
            themes.add(0, system);
        }
        if (themes.isEmpty()) themes.add(engine.theme());
        return themes;
    }

    private boolean selectTheme(String themeKey, boolean system) {
        if (engine == null || !engine.isOpen()) return false;
        String requestedStored = system ? ThemeResolver.SYSTEM_KEY : themeKey;
        String resolved = VariantBThemeState.resolveRequested(requestedStored, isNightMode());
        if (resolved == null || resolved.isEmpty()) return false;
        boolean ok = engine.setTheme(resolved);
        if (!ok) {
            for (Engine.Theme theme : themeChoices()) {
                if (theme.key.equalsIgnoreCase(resolved)
                        || theme.name.equalsIgnoreCase(resolved)) {
                    resolved = theme.key;
                    ok = engine.setTheme(resolved);
                    break;
                }
            }
        }
        if (!ok) {
            trace("theme.change_failed", "requested=" + requestedStored
                    + " resolved=" + resolved);
            toast(getString(R.string.variant_b_theme_change_failed));
            return false;
        }
        String actual = engine.theme() == null || engine.theme().key == null
                ? "" : engine.theme().key;
        if (actual.isEmpty() || !actual.equalsIgnoreCase(resolved)) {
            trace("theme.verify_failed", "requested=" + requestedStored
                    + " resolved=" + resolved + " actual=" + actual);
            toast(getString(R.string.variant_b_theme_change_failed));
            return false;
        }
        String stored = VariantBThemeState.storedAfterSelection(requestedStored, actual);
        prefs.edit().putString("theme", stored).commit();
        engine.flushState();
        trace("theme.change", "stored=" + stored + " resolved=" + actual);
        notifyService();
        return true;
    }

    private void refreshPalette() {
        palette = VariantBPalette.from(engine.theme());
        ui = new VariantBUIKit(this, palette);
        root.setBackgroundColor(palette.bg);
        applySystemBars();
    }

    private void applySystemBars() {
        Window window = getWindow();
        if (window == null) return;
        int bg = palette.bg;
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            window.setStatusBarColor(bg);
            window.setNavigationBarColor(bg);
        }
        int flags = window.getDecorView().getSystemUiVisibility();
        int light = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            light |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        }
        if (palette.dark) flags &= ~light;
        else flags |= light;
        window.getDecorView().setSystemUiVisibility(flags);
    }

    private String shortThemeName(String key, Engine.Theme theme) {
        if (ThemeResolver.isSystem(key)) return getString(R.string.variant_b_pill_system);
        if ("fresh".equals(key)) return getString(R.string.variant_b_theme_fresh);
        if ("graphite".equals(key)) return getString(R.string.variant_b_theme_graphite);
        if ("amoled".equals(key)) return getString(R.string.variant_b_theme_amoled);
        return theme == null ? key : theme.name;
    }

    private String displayThemeName(Engine.Theme theme) {
        if (theme == null) return "";
        String key = theme.key == null ? "" : theme.key;
        if (ThemeResolver.isSystem(key)) return getString(R.string.variant_b_theme_system);
        if ("fresh".equals(key)) return getString(R.string.variant_b_theme_fresh);
        if ("graphite".equals(key)) return getString(R.string.variant_b_theme_graphite);
        if ("amoled".equals(key)) return getString(R.string.variant_b_theme_amoled);
        return theme.name;
    }

    private String themeCaption(Engine.Theme theme) {
        if (theme == null) return "";
        String key = theme.key == null ? "" : theme.key;
        if (ThemeResolver.isSystem(key)) return getString(R.string.variant_b_theme_cap_system);
        if ("amoled".equals(key)) return getString(R.string.variant_b_theme_cap_amoled);
        if ("graphite".equals(key)) return getString(R.string.variant_b_theme_cap_graphite);
        if ("fresh".equals(key)) return getString(R.string.variant_b_theme_cap_fresh);
        boolean dark = ThemeRoles.isDarkSurface(theme.bg1, theme.dark, theme.companionIsDark);
        return getString(dark ? R.string.variant_b_theme_cap_dark
                : R.string.variant_b_theme_cap_light);
    }

    private int themeSurfaceColor(Engine.Theme theme) {
        boolean dark = ThemeRoles.isDarkSurface(theme.bg1, theme.dark, theme.companionIsDark);
        return ThemeRoles.surfaceColor(theme.bg1, theme.bg2, dark);
    }

    private String selectedStoredTheme() {
        return VariantBThemeState.selectedKey(prefs.getString("theme", ""), engine.theme().key);
    }

    // ---------------------------------------------------------------------
    // Navigation / render
    // ---------------------------------------------------------------------

    private void releaseKeyboard() {
        if (keyboardView != null) {
            keyboardView.release();
            keyboardView = null;
        }
    }

    private void saveScroll() {
        if (scrollView != null) savedScroll.put(currentScreen().name(), scrollView.getScrollY());
    }

    private void navigate(Screen screen, String anchor, boolean keepTuningMode) {
        saveScroll();
        pendingAnchor = anchor;
        if (screen == Screen.PREVIEW) saveAppearanceThemeScroll();
        if (screen == Screen.QUICK) resetQuickState();
        if (currentScreen() == screen) {
            render();
            return;
        }
        backStack.add(screen);
        render();
    }

    private void navigate(Screen screen, String anchor) {
        navigate(screen, anchor, false);
    }

    private void goBack() {
        if (backStack.size() <= 1) {
            finish();
            return;
        }
        saveAppearanceThemeScroll();
        saveScroll();
        backStack.remove(backStack.size() - 1);
        pendingAnchor = null;
        render();
    }

    private void saveAppearanceThemeScroll() {
        if (currentScreen() == Screen.APPEARANCE && appearanceThemeScroll != null) {
            appearanceThemeScrollX = appearanceThemeScroll.getScrollX();
        }
    }

    private void render() {
        if (engine == null || !engine.isOpen()) {
            showLoading();
            return;
        }
        Screen screen = currentScreen();
        int restore = 0;
        if (scrollView != null && screen.name().equals(renderedScreen)) {
            restore = scrollView.getScrollY();
        } else {
            Integer saved = savedScroll.get(screen.name());
            if (saved != null) restore = saved;
        }
        releaseKeyboard();
        root.removeAllViews();
        anchors.clear();
        toolbar = null;
        scrollView = null;
        content = null;
        appearanceText = null;
        appearanceBubbleView = null;
        appearanceThemeScroll = null;
        tuningExampleHost = null;
        tunerHost = null;
        presetRefs.clear();
        presetCustomNote = null;
        homeNormalContainer = null;
        homeResultsContainer = null;
        dictTabs = null;
        dictListContainer = null;
        dictSearchEdit = null;
        languageRecycler = null;
        languageAdapter = null;
        languageInfoView = null;
        quickAdapter = null;
        quickRecycler = null;
        quickTouchHelper = null;
        quickHiddenContainer = null;
        quickCountView = null;
        refreshPalette();
        LinearLayout page = buildScreen(screen);
        root.addView(page, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        renderedScreen = screen.name();
        hasRendered = true;
        final String anchorKey = pendingAnchor;
        pendingAnchor = null;
        if (scrollView != null) restoreScrollBeforeDraw(scrollView, restore, anchorKey);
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
        releaseKeyboard();
        root.removeAllViews();
        scrollView = null;
        content = null;
        renderedScreen = null;
        palette = VariantBPalette.from(new Engine.Theme());
        ui = new VariantBUIKit(this, palette);
        root.setBackgroundColor(palette.bg);
        applySystemBars();
        FrameLayout loading = new FrameLayout(this);
        loading.setBackgroundColor(palette.bg);
        TextView text = ui.body(getString(R.string.variant_b_loading), 15f, palette.muted);
        loading.addView(text, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER));
        root.addView(loading, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private int offsetInContent(View view) {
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

    private void anchor(String key, View view) {
        if (key != null) anchors.put(key, view);
    }

    private LinearLayout buildScreen(Screen screen) {
        switch (screen) {
            case TUNING: return buildTuning();
            case APPEARANCE: return buildAppearance();
            case PREVIEW: return buildPreview();
            case SOUND: return buildSound();
            case LANGUAGE: return buildLanguage();
            case GESTURES: return buildGestures();
            case DICTIONARY: return buildDictionary();
            case QUICK: return buildQuick();
            case HELP: return buildHelp();
            case ABOUT: return buildAbout();
            case DEVELOPER: return buildDeveloper();
            case HOME:
            default:
                return buildHome();
        }
    }

    private LinearLayout newPage() {
        LinearLayout page = ui.column();
        page.setBackgroundColor(palette.bg);
        page.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return page;
    }

    private LinearLayout standardPage(int titleRes, int subtitleRes) {
        LinearLayout page = newPage();
        MaterialToolbar bar = ui.toolbar(getString(titleRes),
                subtitleRes == 0 ? null : getString(subtitleRes), true, v -> goBack());
        this.toolbar = bar;
        page.addView(bar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        NestedScrollView scroll = new NestedScrollView(this);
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

    private void addSection(LinearLayout parent, String title) {
        TextView label = ui.label(title, 12.5f, palette.muted);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(20f);
        lp.bottomMargin = dp(8f);
        parent.addView(label, lp);
    }

    private void addCard(LinearLayout parent, View card, float topMarginDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(topMarginDp);
        parent.addView(card, lp);
    }

    private ImageView iconView(int res, int sizeDp, int tint) {
        ImageView image = new ImageView(this);
        image.setImageResource(res);
        image.setImageTintList(ColorStateList.valueOf(tint));
        image.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        image.setLayoutParams(new LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp)));
        image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return image;
    }

    private FrameLayout circleIcon(int iconRes, int sizeDp, int bg, int tint) {
        FrameLayout frame = new FrameLayout(this);
        frame.setBackground(ui.rounded(bg, sizeDp / 2f));
        ImageView icon = new ImageView(this);
        icon.setImageResource(iconRes);
        icon.setImageTintList(ColorStateList.valueOf(tint));
        icon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        int iconSize = Math.round(sizeDp * 0.52f);
        FrameLayout.LayoutParams iconLp = new FrameLayout.LayoutParams(
                dp(iconSize), dp(iconSize), Gravity.CENTER);
        frame.addView(icon, iconLp);
        return frame;
    }

    private String pluralWords(int count) {
        int mod10 = count % 10;
        int mod100 = count % 100;
        if (mod10 == 1 && mod100 != 11) return getString(R.string.variant_b_word_one);
        if (mod10 >= 2 && mod10 <= 4 && (mod100 < 12 || mod100 > 14)) {
            return getString(R.string.variant_b_word_few);
        }
        return getString(R.string.variant_b_word_many);
    }

    private String wordsCount(int count) {
        return getString(R.string.variant_b_words_count, count, pluralWords(count));
    }

    // ---------------------------------------------------------------------
    // HOME
    // ---------------------------------------------------------------------

    private LinearLayout buildHome() {
        LinearLayout page = newPage();
        MaterialToolbar bar = ui.toolbar(getString(R.string.variant_b_home_title),
                getString(R.string.variant_b_home_sub), false, null);
        this.toolbar = bar;
        ui.addToolbarAction(bar, R.drawable.variant_b_ic_help,
                getString(R.string.variant_b_help_short),
                () -> navigate(Screen.HELP, null));
        page.addView(bar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        final TextInputLayout searchLayout = ui.input(
                getString(R.string.variant_b_search_hint), InputType.TYPE_CLASS_TEXT,
                EditorInfo.IME_ACTION_SEARCH, true);
        searchLayout.setStartIconDrawable(R.drawable.variant_b_ic_search);
        searchLayout.setStartIconTintList(ColorStateList.valueOf(palette.muted));
        LinearLayout.LayoutParams searchLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        searchLp.leftMargin = dp(16f);
        searchLp.rightMargin = dp(16f);
        searchLp.topMargin = dp(4f);
        searchLp.bottomMargin = dp(8f);
        page.addView(searchLayout, searchLp);
        final EditText search = searchLayout.getEditText();
        if (search != null) {
            search.setText(homeSearchQuery);
            if (!homeSearchQuery.isEmpty()) search.setSelection(search.getText().length());
            search.setOnEditorActionListener((v, actionId, event) -> {
                if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                    List<SearchEntry> results = findSearchResults(homeSearchQuery);
                    if (!results.isEmpty()) openSearchEntry(results.get(0));
                    hideKeyboard(search);
                    return true;
                }
                return false;
            });
        }

        NestedScrollView scroll = new NestedScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(palette.bg);
        scroll.setClipToPadding(false);
        LinearLayout inner = ui.column();
        inner.setPadding(dp(16f), dp(2f), dp(16f), dp(28f));
        scroll.addView(inner, new NestedScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        page.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        this.scrollView = scroll;
        this.content = inner;

        homeNormalContainer = ui.column();
        inner.addView(homeNormalContainer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        homeResultsContainer = ui.column();
        homeResultsContainer.setVisibility(View.GONE);
        inner.addView(homeResultsContainer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        buildHomeNormal(homeNormalContainer, scroll);

        final Runnable updateSearch = () -> {
            String q = homeSearchQuery == null ? "" : homeSearchQuery.trim();
            if (q.isEmpty()) {
                homeNormalContainer.setVisibility(View.VISIBLE);
                homeResultsContainer.setVisibility(View.GONE);
                homeResultsContainer.removeAllViews();
            } else {
                homeNormalContainer.setVisibility(View.GONE);
                homeResultsContainer.setVisibility(View.VISIBLE);
                populateHomeResults(homeResultsContainer, q);
                scroll.scrollTo(0, 0);
            }
        };
        if (search != null) {
            search.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
                @Override public void afterTextChanged(Editable s) {
                    homeSearchQuery = s == null ? "" : s.toString();
                    updateSearch.run();
                }
            });
        }
        updateSearch.run();
        return page;
    }

    private void buildHomeNormal(LinearLayout parent, NestedScrollView scroll) {
        boolean enabled = isBetterKbEnabled();
        boolean current = isBetterKbCurrent();
        MaterialCardView checkCard = ui.card();
        LinearLayout col = ui.column();
        col.setPadding(dp(16f), dp(14f), dp(16f), dp(14f));
        LinearLayout head = ui.row();
        head.addView(ui.heading(getString(R.string.variant_b_home_checklist_title), 17f,
                palette.ink), new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        String statusText;
        int statusBg;
        int statusFg;
        if (enabled && current) {
            statusText = getString(R.string.variant_b_home_status_on);
            statusBg = palette.tealSoft;
            statusFg = palette.teal;
        } else {
            statusText = getString(R.string.variant_b_home_status_off);
            statusBg = palette.cardSoft;
            statusFg = palette.muted;
        }
        head.addView(ui.pill(statusText, statusBg, statusFg));
        col.addView(head);
        ui.addDivider(col, 0f);

        final TextView[] step3Badge = new TextView[1];
        final EditText[] testFieldRef = new EditText[1];
        addHomeStep(col, 1, getString(R.string.variant_b_step_enable),
                getString(R.string.variant_b_step_enable_sub), enabled, v -> openImeSettings());
        addHomeStep(col, 2, getString(R.string.variant_b_step_pick),
                getString(R.string.variant_b_step_pick_sub), current, v -> showPicker());
        step3Badge[0] = addHomeStep(col, 3, getString(R.string.variant_b_step_check),
                getString(R.string.variant_b_step_check_sub),
                homeTestText != null && !homeTestText.trim().isEmpty(), v -> {
                    if (testFieldRef[0] != null) {
                        testFieldRef[0].requestFocus();
                        showKeyboard(testFieldRef[0]);
                    }
                });

        final TextInputLayout testLayout = ui.input(
                getString(R.string.variant_b_home_test_hint),
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                        | InputType.TYPE_TEXT_FLAG_AUTO_CORRECT,
                EditorInfo.IME_ACTION_NONE, false);
        testLayout.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
        final EditText testField = testLayout.getEditText();
        if (testField != null) {
            testField.setMinLines(2);
            testField.setMaxLines(4);
            testField.setSingleLine(false);
            testField.setGravity(Gravity.TOP | Gravity.START);
            testField.setText(homeTestText);
            testField.setSelection(testField.getText().length());
            testFieldRef[0] = testField;
            testField.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
                @Override public void afterTextChanged(Editable s) {
                    homeTestText = s == null ? "" : s.toString();
                    styleStepBadge(step3Badge[0], 3,
                            homeTestText != null && !homeTestText.trim().isEmpty());
                }
            });
            testField.setOnFocusChangeListener((v, hasFocus) -> {
                if (hasFocus) {
                    scroll.postDelayed(() -> scroll.smoothScrollTo(0, Math.max(0,
                            offsetInContent(checkCard) - dp(8f))), 240L);
                }
            });
        }
        LinearLayout.LayoutParams testLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        testLp.topMargin = dp(4f);
        testLp.bottomMargin = dp(6f);
        col.addView(testLayout, testLp);
        TextView note = ui.body(getString(R.string.variant_b_home_keyboard_note), 12f,
                palette.muted);
        col.addView(note);
        checkCard.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(parent, checkCard, 6f);

        addSection(parent, getString(R.string.variant_b_home_section_settings));
        MaterialCardView settingsCard = ui.card();
        LinearLayout list = ui.column();
        list.setPadding(0, dp(4f), 0, dp(4f));
        addHomeRow(list, R.string.variant_b_task_typing_title,
                R.string.variant_b_task_typing_sub, typingSummary(), true,
                () -> navigate(Screen.TUNING, null));
        ui.addDivider(list, 16f);
        addHomeRow(list, R.string.variant_b_task_appearance_title,
                R.string.variant_b_task_appearance_sub, appearanceSummary(), true,
                () -> navigate(Screen.APPEARANCE, null));
        ui.addDivider(list, 16f);
        addHomeRow(list, R.string.variant_b_task_sound_title,
                R.string.variant_b_task_sound_sub, soundSummary(), true,
                () -> navigate(Screen.SOUND, null));
        ui.addDivider(list, 16f);
        addHomeRow(list, R.string.variant_b_task_language_title,
                R.string.variant_b_task_language_sub, languageSummary(), true,
                () -> navigate(Screen.LANGUAGE, null));
        ui.addDivider(list, 16f);
        addHomeRow(list, R.string.variant_b_task_gestures_title,
                R.string.variant_b_task_gestures_sub,
                getString(flag("swipe_typing") ? R.string.variant_b_pill_on
                        : R.string.variant_b_pill_off), true,
                () -> navigate(Screen.GESTURES, null));
        ui.addDivider(list, 16f);
        addHomeRow(list, R.string.variant_b_task_dictionary_title,
                R.string.variant_b_task_dictionary_sub, wordsCount(engine.userWords().size()),
                true, () -> navigate(Screen.DICTIONARY, null));
        ui.addDivider(list, 16f);
        addHomeRow(list, R.string.variant_b_task_quick_title,
                R.string.variant_b_task_quick_sub,
                getString(R.string.variant_b_pill_actions,
                        QuickActionsPrefs.load(this).size(), QuickActionsPrefs.ACTIONS.length),
                true, () -> navigate(Screen.QUICK, null));
        ui.addDivider(list, 16f);
        addHomeRow(list, R.string.variant_b_task_help_title,
                R.string.variant_b_task_help_sub, null, true,
                () -> navigate(Screen.HELP, null));
        ui.addDivider(list, 16f);
        addHomeRow(list, R.string.variant_b_task_about_title,
                R.string.variant_b_task_about_sub, null, true,
                () -> navigate(Screen.ABOUT, null));
        settingsCard.addView(list, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(parent, settingsCard, 0f);

        LinearLayout devRow = ui.row();
        devRow.setBackground(ui.ripple(ui.dashed(palette.cardSoft, palette.lineStrong, 18f),
                palette.withAlpha(palette.ink, 0x16)));
        devRow.setPadding(dp(14f), dp(12f), dp(12f), dp(12f));
        devRow.setMinimumHeight(dp(64f));
        devRow.setClickable(true);
        devRow.setFocusable(true);
        LinearLayout devTexts = ui.column();
        devTexts.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        devTexts.addView(ui.heading(getString(R.string.variant_b_dev_title), 15f, palette.ink));
        devTexts.addView(ui.body(getString(R.string.variant_b_dev_sub), 12.5f, palette.muted));
        devRow.addView(devTexts);
        LinearLayout.LayoutParams badgeLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        badgeLp.rightMargin = dp(6f);
        devRow.addView(ui.pill(getString(R.string.variant_b_dev_badge), palette.amberSoft,
                palette.amber), badgeLp);
        devRow.addView(iconView(R.drawable.variant_b_ic_chevron, 20, palette.muted));
        devRow.setOnClickListener(v -> navigate(Screen.DEVELOPER, null));
        addCard(parent, devRow, 16f);
    }

    private TextView addHomeStep(LinearLayout parent, int number, String title, String sub,
            boolean done, View.OnClickListener listener) {
        LinearLayout row = ui.row();
        row.setMinimumHeight(dp(60f));
        row.setPadding(0, dp(10f), 0, dp(10f));
        row.setBackground(ui.rowRipple());
        row.setClickable(true);
        row.setFocusable(true);
        TextView badge = ui.text(done ? "✓" : String.valueOf(number), 14f, palette.onAccent,
                ui.bold());
        badge.setGravity(Gravity.CENTER);
        styleStepBadge(badge, number, done);
        row.addView(badge, new LinearLayout.LayoutParams(dp(32f), dp(32f)));
        LinearLayout texts = ui.column();
        LinearLayout.LayoutParams textLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        textLp.leftMargin = dp(12f);
        row.addView(texts, textLp);
        texts.addView(ui.heading(title, 15f, palette.ink));
        texts.addView(ui.body(sub, 12.5f, palette.muted));
        row.addView(iconView(R.drawable.variant_b_ic_chevron, 18, palette.muted));
        row.setOnClickListener(listener);
        parent.addView(row);
        return badge;
    }

    private void styleStepBadge(TextView badge, int number, boolean done) {
        if (badge == null) return;
        badge.setText(done ? "✓" : String.valueOf(number));
        badge.setBackground(ui.circle(
                done ? palette.accent : palette.cardSoft, done ? 0 : palette.line, 1f));
        badge.setTextColor(done ? palette.onAccent : palette.muted);
    }

    private void addHomeRow(LinearLayout parent, int titleRes, int subRes, String summary,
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
            ImageView chev = iconView(R.drawable.variant_b_ic_chevron, 20, palette.muted);
            LinearLayout.LayoutParams chevLp = new LinearLayout.LayoutParams(dp(20f), dp(20f));
            chevLp.leftMargin = dp(4f);
            row.addView(chev, chevLp);
        }
        row.setContentDescription(getString(titleRes) + ", " + getString(subRes));
        row.setOnClickListener(listener);
        parent.addView(row);
    }

    private String typingSummary() {
        String preset = combinedPresetId();
        if (preset == null) return getString(R.string.variant_b_pill_preset_custom);
        return presetName(preset);
    }

    private String appearanceSummary() {
        String stored = selectedStoredTheme();
        if (ThemeResolver.isSystem(stored)) return getString(R.string.variant_b_pill_system);
        return shortThemeName(stored, engine.theme());
    }

    private String soundSummary() {
        boolean sound = prefs.getBoolean("sound", true);
        boolean vibrate = prefs.getBoolean("vibrate", true);
        int volume = Math.max(0, Math.min(100,
                Math.round(prefs.getInt("sound_volume", 60) / 5f) * 5));
        if (!sound && !vibrate) return getString(R.string.variant_b_pill_sound_off);
        if (!sound) return getString(R.string.variant_b_pill_vibrate_only);
        if (vibrate) return getString(R.string.variant_b_pill_sound_on, volume);
        return getString(R.string.variant_b_pill_volume, volume);
    }

    private String languageSummary() {
        String code = engine.lang() == null ? "ru" : engine.lang().toLowerCase(Locale.ROOT);
        return "en".equals(code) ? getString(R.string.variant_b_lang_en)
                : getString(R.string.variant_b_lang_ru);
    }

    private void populateHomeResults(LinearLayout container, String query) {
        container.removeAllViews();
        List<SearchEntry> results = findSearchResults(query);
        TextView header = ui.heading(getString(R.string.variant_b_search_found, results.size()),
                14f, palette.ink);
        LinearLayout.LayoutParams headerLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        headerLp.topMargin = dp(6f);
        headerLp.bottomMargin = dp(8f);
        container.addView(header, headerLp);
        if (results.isEmpty()) {
            MaterialCardView empty = ui.card(palette.cardSoft, palette.line, 18f);
            LinearLayout col = ui.column();
            col.setPadding(dp(16f), dp(18f), dp(16f), dp(18f));
            col.addView(ui.heading(getString(R.string.variant_b_search_empty_title), 16f,
                    palette.ink));
            TextView body = ui.body(getString(R.string.variant_b_search_empty_body), 13f,
                    palette.muted);
            LinearLayout.LayoutParams bodyLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            bodyLp.topMargin = dp(4f);
            col.addView(body, bodyLp);
            empty.addView(col, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            addCard(container, empty, 0f);
            return;
        }
        MaterialCardView card = ui.card();
        LinearLayout list = ui.column();
        list.setPadding(0, dp(4f), 0, dp(4f));
        int count = 0;
        for (SearchEntry entry : results) {
            if (count++ >= 24) break;
            if (count > 1) ui.addDivider(list, 16f);
            LinearLayout row = ui.row();
            row.setMinimumHeight(dp(64f));
            row.setPadding(dp(14f), dp(10f), dp(12f), dp(10f));
            row.setBackground(ui.rowRipple());
            row.setClickable(true);
            row.setFocusable(true);
            LinearLayout texts = ui.column();
            texts.setLayoutParams(new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView title = ui.heading(highlight(entry.title, query, palette.ink,
                    palette.accentText), 14.5f, palette.ink);
            texts.addView(title);
            texts.addView(ui.body(entry.subtitle, 12f, palette.muted));
            row.addView(texts);
            row.addView(iconView(R.drawable.variant_b_ic_chevron, 20, palette.muted));
            row.setOnClickListener(v -> openSearchEntry(entry));
            list.addView(row);
        }
        card.addView(list, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(container, card, 0f);
    }

    private CharSequence highlight(String text, String query, int baseColor, int accentColor) {
        if (text == null) return "";
        if (query == null || query.trim().isEmpty()) return text;
        String lower = text.toLowerCase(Locale.ROOT);
        int index = lower.indexOf(query.trim().toLowerCase(Locale.ROOT));
        if (index < 0) return text;
        int end = Math.min(text.length(), index + query.trim().length());
        SpannableString span = new SpannableString(text);
        span.setSpan(new ForegroundColorSpan(accentColor), index, end,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        span.setSpan(new StyleSpan(Typeface.BOLD), index, end,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return span;
    }

    private void openSearchEntry(SearchEntry entry) {
        hideKeyboard(null);
        if (entry.screen == Screen.TUNING && entry.anchor != null) {
            if (entry.anchor.equals("screen:tuning_advanced")
                    || entry.anchor.equals("toggle:context_model")
                    || entry.anchor.equals("toggle:auto_yo")
                    || entry.anchor.equals("toggle:incognito")
                    || entry.anchor.equals("screen:tuner")) {
                tuningAdvanced = true;
            } else if (entry.anchor.startsWith("toggle:") || entry.anchor.equals("presets")) {
                tuningAdvanced = false;
            }
        }
        navigate(entry.screen, entry.anchor, true);
    }

    private void showKeyboard(View view) {
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (imm != null) imm.showSoftInput(view, InputMethodManager.SHOW_IMPLICIT);
    }

    private void hideKeyboard(View view) {
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        View target = view != null ? view : getCurrentFocus();
        if (imm != null && target != null) {
            imm.hideSoftInputFromWindow(target.getWindowToken(), 0);
        }
    }

    private void openImeSettings() {
        trace("ime.enable", "");
        try {
            startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS));
        } catch (Exception ex) {
            showPicker();
        }
    }

    private void showPicker() {
        trace("ime.picker", "");
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (imm != null) imm.showInputMethodPicker();
    }

    private boolean isBetterKbEnabled() {
        try {
            String enabled = Settings.Secure.getString(getContentResolver(),
                    Settings.Secure.ENABLED_INPUT_METHODS);
            return enabled != null && enabled.contains(getPackageName());
        } catch (Exception ex) {
            return false;
        }
    }

    private boolean isBetterKbCurrent() {
        try {
            String current = Settings.Secure.getString(getContentResolver(),
                    Settings.Secure.DEFAULT_INPUT_METHOD);
            return current != null && current.contains(getPackageName());
        } catch (Exception ex) {
            return false;
        }
    }

    // ---------------------------------------------------------------------
    // TUNING
    // ---------------------------------------------------------------------

    private static final class PresetRef {
        MaterialCardView card;
        TextView badge;
    }

    private String combinedPresetId() {
        String boolPreset = TuningSettings.detectPreset(engine.settings());
        String calibrationPreset = engine.tuningPreset();
        if (boolPreset != null && boolPreset.equals(calibrationPreset)) return boolPreset;
        return null;
    }

    private String presetName(String id) {
        if (TuningSettings.PRESET_STRICT.equals(id)) return getString(R.string.variant_b_preset_strict);
        if (TuningSettings.PRESET_RELAXED.equals(id)) return getString(R.string.variant_b_preset_relaxed);
        return getString(R.string.variant_b_preset_balanced);
    }

    private int presetDescRes(String id) {
        if (TuningSettings.PRESET_STRICT.equals(id)) return R.string.variant_b_preset_strict_desc;
        if (TuningSettings.PRESET_RELAXED.equals(id)) return R.string.variant_b_preset_relaxed_desc;
        return R.string.variant_b_preset_balanced_desc;
    }

    private int[] presetTags(String id) {
        if (TuningSettings.PRESET_STRICT.equals(id)) {
            return new int[]{R.string.variant_b_preset_strict_tag1,
                    R.string.variant_b_preset_strict_tag2, R.string.variant_b_preset_strict_tag3};
        }
        if (TuningSettings.PRESET_RELAXED.equals(id)) {
            return new int[]{R.string.variant_b_preset_relaxed_tag1,
                    R.string.variant_b_preset_relaxed_tag2, R.string.variant_b_preset_relaxed_tag3};
        }
        return new int[]{R.string.variant_b_preset_balanced_tag1};
    }

    private LinearLayout buildTuning() {
        LinearLayout page = standardPage(R.string.variant_b_tuning_title, 0);
        VariantBUIKit.Segment mode = ui.segment(
                new String[]{getString(R.string.variant_b_mode_simple),
                        getString(R.string.variant_b_mode_advanced)},
                tuningAdvanced ? 1 : 0, index -> {
                    tuningAdvanced = index == 1;
                    trace("mode", "advanced=" + tuningAdvanced);
                    saveScroll();
                    render();
                });
        LinearLayout.LayoutParams modeLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        modeLp.topMargin = dp(8f);
        modeLp.bottomMargin = dp(4f);
        content.addView(mode, modeLp);
        if (!tuningAdvanced) buildTuningSimple(); else buildTuningAdvanced();
        return page;
    }

    private void buildTuningSimple() {
        addSection(content, getString(R.string.variant_b_tuning_presets));
        View presetMarker = new View(this);
        presetMarker.setLayoutParams(new LinearLayout.LayoutParams(1, 1));
        anchor("presets", presetMarker);
        content.addView(presetMarker);
        final String currentPreset = combinedPresetId();
        String[] ids = {TuningSettings.PRESET_STRICT, TuningSettings.PRESET_BALANCED,
                TuningSettings.PRESET_RELAXED};
        presetRefs.clear();
        for (String id : ids) {
            boolean selected = id.equals(currentPreset);
            MaterialCardView card = buildPresetCard(id, selected);
            addCard(content, card, 10f);
        }
        presetCustomNote = ui.body(getString(R.string.variant_b_preset_custom_note), 12.5f,
                palette.accentText);
        presetCustomNote.setVisibility(currentPreset == null ? View.VISIBLE : View.GONE);
        presetCustomNote.setPadding(dp(4f), dp(8f), dp(4f), 0);
        content.addView(presetCustomNote);

        addSection(content, getString(R.string.variant_b_tuning_switches));
        MaterialCardView group = ui.card();
        LinearLayout list = ui.column();
        list.setPadding(0, dp(4f), 0, dp(4f));
        String[] keys = {"auto_correct", "autocorrect_after_punctuation", "smart_space",
                "doubleSpaceTapAddsPunctuation", "multipleSpaceTapAddsPunctuation",
                "backspace_undo_autocorrection", "auto_learn", "typo_guard",
                "next_word_predictions", "emoji_suggestions", "autoCapsBox"};
        int[] titles = {R.string.variant_b_toggle_auto_correct,
                R.string.variant_b_toggle_autocorrect_after_punctuation,
                R.string.variant_b_toggle_smart_space,
                R.string.variant_b_toggle_doubleSpaceTapAddsPunctuation,
                R.string.variant_b_toggle_multipleSpaceTapAddsPunctuation,
                R.string.variant_b_toggle_backspace_undo_autocorrection,
                R.string.variant_b_toggle_auto_learn, R.string.variant_b_toggle_typo_guard,
                R.string.variant_b_toggle_next_word_predictions,
                R.string.variant_b_toggle_emoji_suggestions,
                R.string.variant_b_toggle_autoCapsBox};
        int[] subs = {R.string.variant_b_toggle_auto_correct_sub,
                R.string.variant_b_toggle_autocorrect_after_punctuation_sub,
                R.string.variant_b_toggle_smart_space_sub,
                R.string.variant_b_toggle_doubleSpaceTapAddsPunctuation_sub,
                R.string.variant_b_toggle_multipleSpaceTapAddsPunctuation_sub,
                R.string.variant_b_toggle_backspace_undo_autocorrection_sub,
                R.string.variant_b_toggle_auto_learn_sub,
                R.string.variant_b_toggle_typo_guard_sub,
                R.string.variant_b_toggle_next_word_predictions_sub,
                R.string.variant_b_toggle_emoji_suggestions_sub,
                R.string.variant_b_toggle_autoCapsBox_sub};
        for (int i = 0; i < keys.length; i++) {
            if (i > 0) ui.addDivider(list, 16f);
            addEngineSwitch(list, keys[i], titles[i], subs[i], false, false, true);
        }
        group.addView(list, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, group, 0f);
        addResetTuningCard();
    }

    private MaterialCardView buildPresetCard(String id, boolean selected) {
        MaterialCardView card = ui.clickableCard(palette.card,
                selected ? palette.accent : palette.line, 20f, v -> applyPreset(id));
        if (selected) card.setStrokeWidth(dp(2f));
        card.setCardBackgroundColor(selected ? palette.accentSoft : palette.card);
        LinearLayout col = ui.column();
        col.setPadding(dp(16f), dp(14f), dp(16f), dp(14f));
        LinearLayout titleRow = ui.row();
        titleRow.addView(ui.heading(presetName(id), 18f, palette.ink),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView badge = ui.pill(getString(R.string.variant_b_preset_selected),
                palette.accent, palette.onAccent);
        badge.setVisibility(selected ? View.VISIBLE : View.INVISIBLE);
        titleRow.addView(badge);
        col.addView(titleRow);
        TextView desc = ui.body(getString(presetDescRes(id)), 13.5f, palette.muted);
        LinearLayout.LayoutParams descLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        descLp.topMargin = dp(4f);
        col.addView(desc, descLp);
        ChipGroup chips = new ChipGroup(this);
        chips.setChipSpacingHorizontal(dp(6f));
        chips.setChipSpacingVertical(dp(4f));
        LinearLayout.LayoutParams chipLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        chipLp.topMargin = dp(10f);
        for (int tagRes : presetTags(id)) {
            Chip chip = new Chip(this);
            chip.setText(getString(tagRes));
            chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
            chip.setTypeface(ui.semibold());
            chip.setTextColor(palette.muted);
            chip.setChipBackgroundColor(ColorStateList.valueOf(
                    selected ? palette.card : palette.cardSoft));
            chip.setChipStrokeColor(ColorStateList.valueOf(palette.line));
            chip.setChipStrokeWidth(dp(1f));
            chip.setCheckable(false);
            chip.setClickable(false);
            chip.setFocusable(false);
            chip.setEnsureMinTouchTargetSize(false);
            chips.addView(chip);
        }
        col.addView(chips, chipLp);
        card.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        card.setContentDescription(presetName(id) + ", " + getString(presetDescRes(id))
                + (selected ? ", " + getString(R.string.variant_b_preset_selected) : ""));
        PresetRef ref = new PresetRef();
        ref.card = card;
        ref.badge = badge;
        presetRefs.add(ref);
        return card;
    }

    private void updatePresetSelectionInPlace() {
        String current = combinedPresetId();
        String[] ids = {TuningSettings.PRESET_STRICT, TuningSettings.PRESET_BALANCED,
                TuningSettings.PRESET_RELAXED};
        for (int i = 0; i < presetRefs.size() && i < ids.length; i++) {
            PresetRef ref = presetRefs.get(i);
            boolean selected = ids[i].equals(current);
            ref.card.setStrokeColor(selected ? palette.accent : palette.line);
            ref.card.setStrokeWidth(selected ? dp(2f) : dp(1f));
            ref.card.setCardBackgroundColor(selected ? palette.accentSoft : palette.card);
            ref.badge.setVisibility(selected ? View.VISIBLE : View.INVISIBLE);
        }
        if (presetCustomNote != null) {
            presetCustomNote.setVisibility(current == null ? View.VISIBLE : View.GONE);
        }
    }

    private void applyPreset(String id) {
        TuningSettings.ApplyResult result = engine.applyTuningPreset(id);
        engine.flushState();
        logTuningApply(id, result);
        notifyService();
        if (result.unknown) {
            toast(getString(R.string.variant_b_preset_unknown, id));
        } else if (!result.failed.isEmpty()) {
            toast(getString(R.string.variant_b_preset_apply_failed,
                    String.join(", ", result.failed)));
        } else {
            toast(getString(R.string.variant_b_preset_applied, presetName(id)));
        }
        saveScroll();
        render();
    }

    private void buildTuningAdvanced() {
        View marker = new View(this);
        marker.setLayoutParams(new LinearLayout.LayoutParams(1, 1));
        anchor("screen:tuning_advanced", marker);
        content.addView(marker);

        tuningExampleHost = new FrameLayout(this);
        LinearLayout.LayoutParams exampleLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        exampleLp.topMargin = dp(8f);
        content.addView(tuningExampleHost, exampleLp);
        rebuildTuningExample();

        TextView note = ui.body(getString(R.string.variant_b_tuning_advanced_note), 12.5f,
                palette.muted);
        LinearLayout.LayoutParams noteLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        noteLp.topMargin = dp(10f);
        content.addView(note, noteLp);

        addSection(content, getString(R.string.variant_b_tuning_primary_title));
        TextView primarySub = ui.body(getString(R.string.variant_b_tuning_primary_sub,
                "en".equals(tuningLang()) ? "English" : "Русский"), 12f, palette.muted);
        LinearLayout.LayoutParams primarySubLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        primarySubLp.bottomMargin = dp(4f);
        content.addView(primarySub, primarySubLp);
        String lang = tuningLang();
        addPrimaryParamCard("calibration.confidence_known." + lang + ".medium",
                R.string.variant_b_tuning_primary_confidence_known);
        addPrimaryParamCard("calibration.confidence_oov." + lang + ".medium",
                R.string.variant_b_tuning_primary_confidence_oov);
        addPrimaryParamCard("calibration.evidence_known." + lang + ".medium",
                R.string.variant_b_tuning_primary_evidence_known);
        addPrimaryParamCard("calibration.margin_known." + lang + ".medium",
                R.string.variant_b_tuning_primary_margin_known);
        addPrimaryParamCard("calibration.elongation_confidence_relief",
                R.string.variant_b_tuning_primary_relief_elongation);
        addPrimaryParamCard("calibration.user_confidence_relief",
                R.string.variant_b_tuning_primary_relief_user);

        addSection(content, getString(R.string.variant_b_tuning_all_params_title));
        List<TuningParam> catalog = engine.tuningCatalog();
        TextView paramsNote = ui.body(getString(R.string.variant_b_param_group_count,
                catalog.size()) + " · " + getString(R.string.variant_b_param_changed_count,
                countModifiedParams(catalog)), 12f, palette.muted);
        LinearLayout.LayoutParams paramsNoteLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        paramsNoteLp.bottomMargin = dp(4f);
        content.addView(paramsNote, paramsNoteLp);
        addParamGroup(content, "lengths", R.string.variant_b_param_group_lengths, catalog);
        addParamGroup(content, "confidence_oov",
                R.string.variant_b_param_group_confidence_oov, catalog);
        addParamGroup(content, "confidence_known",
                R.string.variant_b_param_group_confidence_known, catalog);
        addParamGroup(content, "evidence_oov",
                R.string.variant_b_param_group_evidence_oov, catalog);
        addParamGroup(content, "evidence_known",
                R.string.variant_b_param_group_evidence_known, catalog);
        addParamGroup(content, "margin_oov", R.string.variant_b_param_group_margin_oov, catalog);
        addParamGroup(content, "margin_known", R.string.variant_b_param_group_margin_known,
                catalog);
        addParamGroup(content, "reliefs", R.string.variant_b_param_group_reliefs, catalog);

        addSection(content, getString(R.string.variant_b_tuning_rare_title));
        MaterialCardView rare = ui.card();
        LinearLayout rareList = ui.column();
        rareList.setPadding(0, dp(4f), 0, dp(4f));
        addEngineSwitch(rareList, "context_model", R.string.variant_b_toggle_context_model,
                R.string.variant_b_toggle_context_model_sub, true, false, true);
        ui.addDivider(rareList, 16f);
        addEngineSwitch(rareList, "auto_yo", R.string.variant_b_toggle_auto_yo,
                R.string.variant_b_toggle_auto_yo_sub, true, false, true);
        ui.addDivider(rareList, 16f);
        addEngineSwitch(rareList, "incognito", R.string.variant_b_toggle_incognito,
                R.string.variant_b_toggle_incognito_sub, true, false, true);
        rare.addView(rareList, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, rare, 0f);

        addSection(content, getString(R.string.variant_b_tuner_title));
        tunerHost = new FrameLayout(this);
        anchor("screen:tuner", tunerHost);
        content.addView(tunerHost);
        rebuildTunerCard();
        addResetTuningCard();
    }

    private void addEngineSwitch(LinearLayout parent, String key, int titleRes, int subRes,
            boolean refreshExample, boolean refreshTuner, boolean anchorIt) {
        boolean checked = "incognito".equals(key) ? engine.incognito() : flag(key);
        LinearLayout row = ui.switchRow(getString(titleRes), getString(subRes), checked, on -> {
            boolean ok = "incognito".equals(key) ? engine.setIncognito(on)
                    : engine.setSetting(key, on);
            if (!ok) {
                trace("toggle.failed", "key=" + key);
                toast(getString(R.string.variant_b_toggle_failed, getString(titleRes)));
                return false;
            }
            engine.flushState();
            logSetting(key, String.valueOf(on));
            notifyService();
            if ("incognito".equals(key)) {
                toast(getString(on ? R.string.variant_b_incognito_on
                        : R.string.variant_b_incognito_off));
            }
            if (refreshExample) rebuildTuningExample();
            if (refreshTuner) rebuildTunerCard();
            updatePresetSelectionInPlace();
            return true;
        });
        if (anchorIt) anchor("toggle:" + key, row);
        parent.addView(row);
    }

    private void addResetTuningCard() {
        MaterialCardView card = ui.clickableCard(palette.card, palette.line, 18f,
                v -> showConfirmDialog(getString(R.string.variant_b_reset_confirm_title),
                        getString(R.string.variant_b_reset_confirm_message),
                        getString(R.string.variant_b_reset_confirm_ok), true,
                        this::resetTuningBackend));
        LinearLayout col = ui.column();
        col.setPadding(dp(16f), dp(12f), dp(16f), dp(12f));
        col.addView(ui.heading(getString(R.string.variant_b_reset_tuning), 14.5f, palette.warn));
        TextView sub = ui.body(getString(R.string.variant_b_reset_tuning_sub), 12f,
                palette.muted);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = dp(2f);
        col.addView(sub, subLp);
        card.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, card, 18f);
    }

    private void resetTuningBackend() {
        TuningSettings.ApplyResult result = engine.resetTuning();
        engine.flushState();
        logTuningApply(null, result);
        notifyService();
        if (!result.failed.isEmpty()) {
            toast(getString(R.string.variant_b_reset_failed,
                    String.join(", ", result.failed)));
        } else {
            toast(getString(R.string.variant_b_reset_done));
        }
        trace("tuning.reset", "ok=" + result.ok());
        saveScroll();
        render();
    }

    private void logTuningApply(String presetId, TuningSettings.ApplyResult result) {
        if (!DebugLog.isEnabled()) return;
        if (presetId != null) {
            DebugMetrics.increment(TuningSettings.METRIC_PRESET);
            if (!result.unknown) {
                DebugMetrics.increment(TuningSettings.METRIC_PRESET_PREFIX + presetId);
            }
            DebugLog.i(TAG, TuningSettings.presetEventLine(presetId, result));
        } else {
            DebugMetrics.increment(TuningSettings.METRIC_RESET);
            DebugLog.i(TAG, TuningSettings.resetEventLine(result));
        }
        if (!result.failed.isEmpty()) DebugMetrics.increment(TuningSettings.METRIC_FAILED);
        trace(presetId != null ? "tuning.preset" : "tuning.reset",
                "ok=" + result.ok() + (presetId != null ? " id=" + presetId : ""));
    }

    private int countModifiedParams(List<TuningParam> catalog) {
        int count = 0;
        for (TuningParam param : catalog) {
            double current = tuningValueOr(param.key, param.defaultValue);
            if (VariantBTuningModel.differs(current, param.defaultValue, param.step)) count++;
        }
        return count;
    }

    private String tuningLang() {
        String lang = engine == null ? "ru" : engine.lang();
        return "en".equalsIgnoreCase(lang) ? "en" : "ru";
    }

    private double tuningValueOr(String key, double fallback) {
        Double value = engine == null ? null : engine.tuningValue(key);
        if (value == null || Double.isNaN(value)) return fallback;
        return value;
    }

    private String bucketForLength(int length) {
        double shortMax = tuningValueOr("calibration.short_max_len", 4);
        double mediumMax = tuningValueOr("calibration.medium_max_len", 7);
        double longMax = tuningValueOr("calibration.long_max_len", 11);
        if (length <= shortMax) return "short";
        if (length <= mediumMax) return "medium";
        if (length <= longMax) return "long";
        return "extra_long";
    }

    private String formatNumber(double value, boolean integer) {
        if (integer) return String.valueOf(Math.round(value));
        return String.format(Locale.ROOT, "%.3f", value);
    }

    private String formatLogValue(double value) {
        if (Math.abs(value - Math.rint(value)) < 1e-9) {
            return String.valueOf((long) Math.rint(value));
        }
        return String.format(Locale.ROOT, "%.3f", value);
    }

    private String formatParamValue(TuningParam param, double value) {
        String number = formatNumber(value, param.isInt());
        if (param.isInt() || "chars".equals(param.unit)) {
            return number + " " + getString(R.string.variant_b_param_unit_chars);
        }
        return number;
    }

    private int groupTitleFor(String subgroup) {
        switch (subgroup == null ? "" : subgroup) {
            case "lengths": return R.string.variant_b_param_group_lengths;
            case "confidence_oov": return R.string.variant_b_param_group_confidence_oov;
            case "confidence_known": return R.string.variant_b_param_group_confidence_known;
            case "evidence_oov": return R.string.variant_b_param_group_evidence_oov;
            case "evidence_known": return R.string.variant_b_param_group_evidence_known;
            case "margin_oov": return R.string.variant_b_param_group_margin_oov;
            case "margin_known": return R.string.variant_b_param_group_margin_known;
            case "reliefs": return R.string.variant_b_param_group_reliefs;
            default: return R.string.variant_b_tuning_advanced_title;
        }
    }

    private int groupDescriptionFor(TuningParam param) {
        if (param == null) return 0;
        switch (param.subgroup == null ? "" : param.subgroup) {
            case "lengths": return R.string.variant_b_param_group_lengths_sub;
            case "confidence_oov": return R.string.variant_b_param_group_confidence_oov_sub;
            case "confidence_known": return R.string.variant_b_param_group_confidence_known_sub;
            case "evidence_oov": return R.string.variant_b_param_group_evidence_oov_sub;
            case "evidence_known": return R.string.variant_b_param_group_evidence_known_sub;
            case "margin_oov": return R.string.variant_b_param_group_margin_oov_sub;
            case "margin_known": return R.string.variant_b_param_group_margin_known_sub;
            case "reliefs": return R.string.variant_b_param_group_reliefs_sub;
            default: return 0;
        }
    }

    private String groupDescriptionText(TuningParam param) {
        int res = groupDescriptionFor(param);
        return res == 0 ? "" : getString(res);
    }

    private String paramTitle(TuningParam param) {
        if ("lengths".equals(param.subgroup)) {
            if (param.key.endsWith(".short_max_len")) {
                return getString(R.string.variant_b_param_label_length_short);
            }
            if (param.key.endsWith(".medium_max_len")) {
                return getString(R.string.variant_b_param_label_length_medium);
            }
            return getString(R.string.variant_b_param_label_length_long);
        }
        if ("reliefs".equals(param.subgroup)) {
            if (param.key.endsWith("elongation_confidence_relief")) {
                return getString(R.string.variant_b_tuning_primary_relief_elongation);
            }
            if (param.key.endsWith("user_confidence_relief")) {
                return getString(R.string.variant_b_tuning_primary_relief_user);
            }
            return getString(R.string.variant_b_param_label_elongation_margin_relief);
        }
        return getString(groupTitleFor(param.subgroup));
    }

    private String paramSubtitle(TuningParam param) {
        if ("lengths".equals(param.subgroup) || "reliefs".equals(param.subgroup)) {
            return param.key;
        }
        String lang = "en".equalsIgnoreCase(param.lang)
                ? getString(R.string.variant_b_param_lang_en)
                : getString(R.string.variant_b_param_lang_ru);
        String bucket;
        if ("short".equals(param.bucket)) bucket = getString(R.string.variant_b_param_bucket_short);
        else if ("medium".equals(param.bucket)) bucket = getString(R.string.variant_b_param_bucket_medium);
        else if ("long".equals(param.bucket)) bucket = getString(R.string.variant_b_param_bucket_long);
        else bucket = getString(R.string.variant_b_param_bucket_extra_long);
        return lang + " · " + bucket;
    }

    private TextView buildWhatChanges(TuningParam param) {
        String desc = groupDescriptionText(param);
        if (desc == null || desc.isEmpty()) return null;
        String prefix = getString(R.string.variant_b_param_what);
        SpannableString text = new SpannableString(prefix + " " + desc);
        text.setSpan(new ForegroundColorSpan(palette.accentText), 0, prefix.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        TextView view = ui.body(text, 12f, palette.ink);
        view.setLineSpacing(0f, 1.16f);
        view.setPadding(dp(11f), dp(9f), dp(11f), dp(9f));
        view.setBackground(ui.rounded(palette.cardSoft, 12f));
        return view;
    }

    private int seekMax(TuningParam param) {
        double span = param.maxValue - param.minValue;
        double step = param.step > 0 ? param.step : 1.0;
        return Math.max(1, (int) Math.round(span / step));
    }

    private int progressFor(TuningParam param, double value) {
        double step = param.step > 0 ? param.step : 1.0;
        int progress = (int) Math.round((value - param.minValue) / step);
        return Math.max(0, Math.min(seekMax(param), progress));
    }

    private double valueForProgress(TuningParam param, int progress) {
        double step = param.step > 0 ? param.step : 1.0;
        double value = param.minValue + progress * step;
        return VariantBTuningModel.snapToStep(value, param.minValue, param.maxValue, step);
    }

    private Slider buildParamSlider(TuningParam param, float progress) {
        Slider slider = ui.slider(0f, seekMax(param), 1f, progress);
        slider.setLabelFormatter(v -> formatParamValue(param,
                valueForProgress(param, Math.round(v))));
        slider.setContentDescription(paramTitle(param));
        return slider;
    }

    private void addPrimaryParamCard(String key, int titleRes) {
        TuningParam param = engine.tuningParam(key);
        if (param == null) return;
        double current = tuningValueOr(key, param.defaultValue);
        MaterialCardView card = ui.card();
        LinearLayout col = ui.column();
        col.setPadding(dp(16f), dp(14f), dp(16f), dp(14f));
        LinearLayout titleRow = ui.row();
        titleRow.addView(ui.heading(getString(titleRes), 15.5f, palette.ink),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final TextView valuePill = ui.pill(formatParamValue(param, current), palette.accentSoft,
                palette.accentText);
        LinearLayout.LayoutParams pillLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pillLp.leftMargin = dp(8f);
        titleRow.addView(valuePill, pillLp);
        col.addView(titleRow);
        TextView meta = ui.body(getString(R.string.variant_b_param_range_default,
                formatNumber(param.minValue, param.isInt()),
                formatNumber(param.maxValue, param.isInt()),
                formatNumber(param.step, param.isInt()),
                formatParamValue(param, param.defaultValue)), 11.5f, palette.muted);
        LinearLayout.LayoutParams metaLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        metaLp.topMargin = dp(4f);
        col.addView(meta, metaLp);
        final Slider slider = buildParamSlider(param, progressFor(param, current));
        col.addView(slider);
        TextView what = buildWhatChanges(param);
        if (what != null) {
            LinearLayout.LayoutParams whatLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            whatLp.topMargin = dp(4f);
            col.addView(what, whatLp);
        }
        final MaterialButton reset = ui.button(getString(R.string.variant_b_param_reset_action),
                VariantBUIKit.BUTTON_TEXT);
        reset.setMinimumHeight(dp(40f));
        reset.setVisibility(VariantBTuningModel.differs(current, param.defaultValue, param.step)
                ? View.VISIBLE : View.GONE);
        reset.setContentDescription(getString(R.string.variant_b_param_reset_action)
                + " " + getString(titleRes));
        reset.setOnClickListener(v -> {
            if (applyTuningValue(param.key, param.defaultValue)) {
                double actual = tuningValueOr(param.key, param.defaultValue);
                slider.setValue(progressFor(param, actual));
                valuePill.setText(formatParamValue(param, actual));
                reset.setVisibility(VariantBTuningModel.differs(actual, param.defaultValue,
                        param.step) ? View.VISIBLE : View.GONE);
                rebuildTuningExample();
            }
        });
        LinearLayout.LayoutParams resetLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        resetLp.topMargin = dp(2f);
        col.addView(reset, resetLp);
        slider.addOnChangeListener((s, value, fromUser) -> {
            if (!fromUser) return;
            double v = valueForProgress(param, Math.round(value));
            valuePill.setText(formatParamValue(param, v));
        });
        slider.addOnSliderTouchListener(new Slider.OnSliderTouchListener() {
            @Override public void onStartTrackingTouch(@NonNull Slider s) {}
            @Override public void onStopTrackingTouch(@NonNull Slider s) {
                double value = valueForProgress(param, Math.round(s.getValue()));
                if (!VariantBTuningModel.differs(value,
                        tuningValueOr(param.key, param.defaultValue), param.step)) return;
                if (applyTuningValue(param.key, value)) {
                    double actual = tuningValueOr(param.key, param.defaultValue);
                    valuePill.setText(formatParamValue(param, actual));
                    reset.setVisibility(VariantBTuningModel.differs(actual, param.defaultValue,
                            param.step) ? View.VISIBLE : View.GONE);
                    rebuildTuningExample();
                } else {
                    double actual = tuningValueOr(param.key, param.defaultValue);
                    s.setValue(progressFor(param, actual));
                    valuePill.setText(formatParamValue(param, actual));
                }
            }
        });
        card.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, card, 10f);
    }

    private boolean applyTuningValue(String key, double value) {
        boolean ok = engine.setTuningValue(key, value);
        if (!ok) {
            trace("tuning.set.failed", "key=" + key + " value=" + formatLogValue(value));
            toast(getString(R.string.variant_b_param_sheet_failed, key));
            return false;
        }
        engine.flushState();
        trace("tuning.set", "key=" + key + " value=" + formatLogValue(value));
        notifyService();
        return true;
    }

    private void addParamGroup(LinearLayout parent, String subgroup, int titleRes,
            List<TuningParam> catalog) {
        List<TuningParam> params = new ArrayList<>();
        for (TuningParam p : catalog) if (subgroup.equals(p.subgroup)) params.add(p);
        if (params.isEmpty()) return;
        int modified = 0;
        for (TuningParam p : params) {
            double current = tuningValueOr(p.key, p.defaultValue);
            if (VariantBTuningModel.differs(current, p.defaultValue, p.step)) modified++;
        }
        final boolean open = paramGroupOpen.containsKey(subgroup)
                ? Boolean.TRUE.equals(paramGroupOpen.get(subgroup))
                : ("lengths".equals(subgroup) || "reliefs".equals(subgroup));
        MaterialCardView card = ui.card();
        LinearLayout col = ui.column();
        col.setPadding(dp(14f), dp(6f), dp(14f), dp(6f));
        LinearLayout header = ui.row();
        header.setMinimumHeight(dp(56f));
        header.setBackground(ui.rowRipple());
        header.setClickable(true);
        header.setFocusable(true);
        LinearLayout texts = ui.column();
        texts.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        texts.addView(ui.heading(getString(titleRes), 15f, palette.ink));
        int descRes = groupDescriptionFor(params.get(0));
        String subText = getString(R.string.variant_b_param_group_count, params.size());
        if (descRes != 0) subText = getString(descRes) + " · " + subText;
        TextView subView = ui.body(subText, 11.5f, palette.muted);
        subView.setMaxLines(2);
        subView.setEllipsize(android.text.TextUtils.TruncateAt.END);
        texts.addView(subView);
        header.addView(texts);
        if (modified > 0) {
            LinearLayout.LayoutParams modLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            modLp.leftMargin = dp(6f);
            header.addView(ui.pill(getString(R.string.variant_b_param_changed_count, modified),
                    palette.accentSoft, palette.accentText), modLp);
        }
        ImageView chev = iconView(open ? R.drawable.variant_b_ic_up : R.drawable.variant_b_ic_down,
                20, palette.muted);
        LinearLayout.LayoutParams chevLp = new LinearLayout.LayoutParams(dp(20f), dp(20f));
        chevLp.leftMargin = dp(6f);
        header.addView(chev, chevLp);
        header.setOnClickListener(v -> {
            paramGroupOpen.put(subgroup, !open);
            saveScroll();
            render();
        });
        col.addView(header);
        if (open) {
            ui.addDivider(col, 0f);
            for (TuningParam p : params) col.addView(buildParamRow(p));
        }
        card.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(parent, card, 10f);
    }

    private View buildParamRow(TuningParam p) {
        double current = tuningValueOr(p.key, p.defaultValue);
        boolean modified = VariantBTuningModel.differs(current, p.defaultValue, p.step);
        LinearLayout row = ui.row();
        row.setPadding(0, dp(8f), 0, dp(8f));
        row.setMinimumHeight(dp(56f));
        row.setBackground(ui.rowRipple());
        row.setClickable(true);
        row.setFocusable(true);
        LinearLayout texts = ui.column();
        texts.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        texts.addView(ui.heading(paramTitle(p), 13.5f, palette.ink));
        String sub = paramSubtitle(p);
        if (modified) sub = getString(R.string.variant_b_param_modified) + " · " + sub;
        TextView subView = ui.body(sub, 11f, modified ? palette.accentText : palette.muted);
        subView.setSingleLine(true);
        subView.setEllipsize(android.text.TextUtils.TruncateAt.END);
        texts.addView(subView);
        row.addView(texts);
        LinearLayout.LayoutParams valueLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        valueLp.leftMargin = dp(8f);
        row.addView(ui.pill(formatParamValue(p, current),
                modified ? palette.accentSoft : palette.cardSoft,
                modified ? palette.accentText : palette.ink), valueLp);
        row.setContentDescription(paramTitle(p) + ", " + formatParamValue(p, current));
        row.setOnClickListener(v -> showParamEditor(p));
        return row;
    }

    private void showParamEditor(TuningParam param) {
        double initial = tuningValueOr(param.key, param.defaultValue);
        BottomSheetDialog dialog = new BottomSheetDialog(this);
        activeSheet = dialog;
        LinearLayout content = ui.column();
        content.setPadding(dp(20f), dp(8f), dp(20f), dp(24f));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(palette.card);
        float corner = dp(28f);
        bg.setCornerRadii(new float[]{corner, corner, corner, corner, 0f, 0f, 0f, 0f});
        content.setBackground(bg);
        View handle = new View(this);
        LinearLayout.LayoutParams handleLp = new LinearLayout.LayoutParams(dp(38f), dp(5f));
        handleLp.gravity = Gravity.CENTER_HORIZONTAL;
        handleLp.bottomMargin = dp(16f);
        handle.setLayoutParams(handleLp);
        handle.setBackground(ui.rounded(palette.lineStrong, 999f));
        content.addView(handle);
        content.addView(ui.label(getString(R.string.variant_b_param_sheet_title), 11.5f,
                palette.accentText));
        content.addView(ui.heading(paramTitle(param), 21f, palette.ink));
        content.addView(ui.body(paramSubtitle(param), 12f, palette.muted));
        final TextView valueView = ui.heading(formatParamValue(param, initial), 30f,
                palette.ink);
        LinearLayout.LayoutParams valueLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        valueLp.topMargin = dp(14f);
        content.addView(valueView, valueLp);
        final Slider slider = buildParamSlider(param, progressFor(param, initial));
        content.addView(slider);
        TextView meta = ui.body(getString(R.string.variant_b_param_sheet_range,
                formatNumber(param.minValue, param.isInt()),
                formatNumber(param.maxValue, param.isInt()),
                formatNumber(param.step, param.isInt()))
                + "\n" + getString(R.string.variant_b_param_sheet_default,
                formatParamValue(param, param.defaultValue))
                + "\n" + getString(R.string.variant_b_param_sheet_key, param.key),
                12f, palette.muted);
        meta.setLineSpacing(0f, 1.25f);
        content.addView(meta);
        TextView what = buildWhatChanges(param);
        if (what != null) {
            LinearLayout.LayoutParams whatLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            whatLp.topMargin = dp(8f);
            content.addView(what, whatLp);
        }

        final boolean[] changed = {false};
        final double[] pending = {initial};
        final double[] lastApplied = {initial};
        slider.addOnChangeListener((s, value, fromUser) -> {
            if (!fromUser) return;
            double v = valueForProgress(param, Math.round(value));
            pending[0] = v;
            valueView.setText(formatParamValue(param, v));
        });
        slider.addOnSliderTouchListener(new Slider.OnSliderTouchListener() {
            @Override public void onStartTrackingTouch(@NonNull Slider s) {}
            @Override public void onStopTrackingTouch(@NonNull Slider s) {
                double value = valueForProgress(param, Math.round(s.getValue()));
                pending[0] = value;
                if (VariantBTuningModel.differs(value, lastApplied[0], param.step)) {
                    if (applyTuningValue(param.key, value)) {
                        lastApplied[0] = value;
                        changed[0] = true;
                    } else {
                        s.setValue(progressFor(param, lastApplied[0]));
                        pending[0] = lastApplied[0];
                        valueView.setText(formatParamValue(param, lastApplied[0]));
                    }
                }
            }
        });
        MaterialButton reset = ui.button(getString(R.string.variant_b_param_sheet_reset),
                VariantBUIKit.BUTTON_OUTLINED);
        LinearLayout.LayoutParams resetLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(48f));
        resetLp.topMargin = dp(14f);
        reset.setOnClickListener(v -> {
            double def = param.defaultValue;
            if (applyTuningValue(param.key, def)) {
                lastApplied[0] = def;
                pending[0] = def;
                changed[0] = true;
                slider.setValue(progressFor(param, def));
                valueView.setText(formatParamValue(param, def));
            }
        });
        content.addView(reset, resetLp);
        MaterialButton done = ui.button(getString(R.string.variant_b_param_sheet_done),
                VariantBUIKit.BUTTON_PRIMARY);
        LinearLayout.LayoutParams doneLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(48f));
        doneLp.topMargin = dp(10f);
        done.setOnClickListener(v -> {
            if (VariantBTuningModel.differs(pending[0], lastApplied[0], param.step)) {
                if (applyTuningValue(param.key, pending[0])) {
                    lastApplied[0] = pending[0];
                    changed[0] = true;
                }
            }
            dialog.dismiss();
        });
        content.addView(done, doneLp);
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.addView(content);
        dialog.setContentView(scroll);
        dialog.setOnShowListener(d -> {
            View sheet = dialog.findViewById(
                    com.google.android.material.R.id.design_bottom_sheet);
            if (sheet != null) sheet.setBackgroundColor(Color.TRANSPARENT);
        });
        dialog.setOnDismissListener(d -> {
            if (activeSheet == dialog) activeSheet = null;
            if (changed[0]) {
                saveScroll();
                render();
            }
        });
        dialog.show();
    }

    private void rebuildTuningExample() {
        if (tuningExampleHost == null) return;
        tuningExampleHost.removeAllViews();
        MaterialCardView card = buildTuningExampleCard();
        tuningExampleHost.addView(card, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private MaterialCardView buildTuningExampleCard() {
        String lang = tuningLang();
        String bucket = bucketForLength(VariantBTuningModel.WORD_BEFORE.length());
        double confidence = tuningValueOr("calibration.confidence_known." + lang + "." + bucket,
                0.42);
        double evidence = tuningValueOr("calibration.evidence_known." + lang + "." + bucket, 0.60);
        double margin = tuningValueOr("calibration.margin_known." + lang + "." + bucket, 0.01);
        VariantBTuningModel.Example ex = VariantBTuningModel.evaluate(
                flag("auto_correct"), flag("autocorrect_after_punctuation"),
                flag("smart_space"), flag("next_word_predictions"), flag("context_model"),
                flag("emoji_suggestions"), flag("swipe_typing"), confidence, evidence, margin);
        int bg = palette.inverseBg;
        int ink = palette.inverseInk;
        int muted = palette.inverseMuted;
        int accent = palette.inverseAccent;
        int okText = VariantBPalette.readableColor(bg, palette.teal, ink, 4.5);
        int chipOnBg = palette.withAlpha(okText, 0x26);
        int chipOffBg = palette.withAlpha(ink, 0x12);
        MaterialCardView card = ui.card(bg, 0, 24f);
        LinearLayout col = ui.column();
        col.setPadding(dp(18f), dp(16f), dp(18f), dp(16f));
        LinearLayout top = ui.row();
        top.addView(ui.label(getString(R.string.variant_b_example_label), 11.5f, accent),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        int badgeRes;
        if (ex.corrected()) badgeRes = R.string.variant_b_example_badge_fixed;
        else if (ex.status == VariantBTuningModel.Status.OFF) {
            badgeRes = R.string.variant_b_example_badge_off;
        } else {
            badgeRes = R.string.variant_b_example_badge_left;
        }
        LinearLayout.LayoutParams badgeLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        badgeLp.leftMargin = dp(8f);
        top.addView(ui.pill(getString(badgeRes), ex.corrected() ? palette.teal : chipOffBg,
                ex.corrected() ? VariantBPalette.readableColor(palette.teal, bg, ink, 4.5)
                        : muted), badgeLp);
        col.addView(top);

        LinearLayout words = ui.row();
        LinearLayout.LayoutParams wordsLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wordsLp.topMargin = dp(12f);
        TextView before = ui.heading(ex.beforeWord, 19f, ink);
        if (ex.corrected()) {
            SpannableString struck = new SpannableString(ex.beforeWord);
            struck.setSpan(new StrikethroughSpan(), 0, struck.length(), 0);
            before.setText(struck);
        }
        before.setGravity(Gravity.CENTER);
        before.setPadding(dp(13f), dp(8f), dp(13f), dp(8f));
        before.setBackground(ui.rounded(chipOffBg, 14f));
        words.addView(before);
        TextView arrow = ui.heading("→", 19f, accent);
        LinearLayout.LayoutParams arrowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        arrowLp.leftMargin = dp(8f);
        arrowLp.rightMargin = dp(8f);
        words.addView(arrow, arrowLp);
        TextView after = ui.heading(ex.afterWord, 19f, ex.corrected() ? bg : ink);
        after.setGravity(Gravity.CENTER);
        after.setPadding(dp(13f), dp(8f), dp(13f), dp(8f));
        after.setBackground(ui.rounded(ex.corrected() ? ink : chipOffBg, 14f));
        words.addView(after);
        col.addView(words, wordsLp);

        int captionRes;
        int captionColor;
        switch (ex.status) {
            case OFF:
                captionRes = R.string.variant_b_example_caption_off;
                captionColor = muted;
                break;
            case LEFT_STRICT:
                captionRes = R.string.variant_b_example_caption_left;
                captionColor = muted;
                break;
            case FIXED_PUNCT:
                captionRes = R.string.variant_b_example_caption_punct;
                captionColor = okText;
                break;
            case FIXED:
            default:
                captionRes = R.string.variant_b_example_caption_fixed;
                captionColor = okText;
                break;
        }
        TextView caption = ui.body(getString(captionRes), 12.5f, captionColor);
        LinearLayout.LayoutParams capLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        capLp.topMargin = dp(8f);
        col.addView(caption, capLp);
        int statusRes;
        if (ex.status == VariantBTuningModel.Status.OFF) {
            statusRes = R.string.variant_b_example_status_off;
        } else if (ex.status == VariantBTuningModel.Status.LEFT_STRICT) {
            statusRes = R.string.variant_b_example_status_left;
        } else if (ex.status == VariantBTuningModel.Status.FIXED_PUNCT) {
            statusRes = R.string.variant_b_example_status_punct;
        } else {
            statusRes = R.string.variant_b_example_status_fixed;
        }
        TextView status = ui.body((ex.corrected() ? "✓ " : "• ") + getString(statusRes), 13f,
                ink);
        LinearLayout.LayoutParams statusLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        statusLp.topMargin = dp(8f);
        col.addView(status, statusLp);
        TextView metrics = ui.text(getString(R.string.variant_b_example_metrics,
                formatNumber(confidence, false), formatNumber(evidence, false),
                formatNumber(margin, false)), 12f, ink, ui.medium());
        metrics.setPadding(dp(12f), dp(10f), dp(12f), dp(10f));
        metrics.setBackground(ui.rounded(palette.withAlpha(ink, 0x12), 12f));
        LinearLayout.LayoutParams metricsLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        metricsLp.topMargin = dp(10f);
        col.addView(metrics, metricsLp);

        LinearLayout chips = ui.row();
        LinearLayout.LayoutParams chipsLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        chipsLp.topMargin = dp(10f);
        addEvidenceChip(chips, R.string.variant_b_evidence_dictionary, ex.evidenceDictionary,
                okText, muted, chipOnBg, chipOffBg);
        addEvidenceChip(chips, R.string.variant_b_evidence_frequency, ex.evidenceFrequency,
                okText, muted, chipOnBg, chipOffBg);
        addEvidenceChip(chips, R.string.variant_b_evidence_context, ex.evidenceContext,
                okText, muted, chipOnBg, chipOffBg);
        col.addView(chips, chipsLp);
        TextView evidenceNote = ui.body(getString(R.string.variant_b_evidence_note,
                "en".equals(lang) ? "English" : "Русский", bucket), 11f, muted);
        LinearLayout.LayoutParams evNoteLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        evNoteLp.topMargin = dp(6f);
        col.addView(evidenceNote, evNoteLp);

        LinearLayout nextRow = ui.row();
        LinearLayout.LayoutParams nextLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nextLp.topMargin = dp(10f);
        nextRow.addView(ui.body(getString(R.string.variant_b_example_next_prefix)
                + (ex.nextSuggestions ? " " + getString(R.string.variant_b_example_next_value)
                : " " + getString(R.string.variant_b_example_next_disabled)), 12.5f, ink),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (ex.emojiSuggestions) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.leftMargin = dp(6f);
            nextRow.addView(ui.pill(getString(R.string.variant_b_example_candidate_emoji),
                    chipOnBg, okText), lp);
        }
        col.addView(nextRow, nextLp);

        LinearLayout swipeRow = ui.row();
        LinearLayout.LayoutParams swipeLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        swipeLp.topMargin = dp(10f);
        if (ex.swipeActive) {
            VariantBSwipeTrace swipe = new VariantBSwipeTrace(this, okText);
            swipeRow.addView(swipe, new LinearLayout.LayoutParams(dp(56f), dp(26f)));
        }
        LinearLayout swipeTexts = ui.column();
        LinearLayout.LayoutParams swipeTextLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        swipeTextLp.leftMargin = ex.swipeActive ? dp(8f) : 0;
        swipeRow.addView(swipeTexts, swipeTextLp);
        swipeTexts.addView(ui.heading(getString(R.string.variant_b_example_swipe_title), 12.5f,
                ink));
        swipeTexts.addView(ui.body(getString(ex.swipeActive
                ? R.string.variant_b_example_swipe_on : R.string.variant_b_example_swipe_off),
                11.5f, muted));
        col.addView(swipeRow, swipeLp);
        TextView illustrative = ui.body(getString(R.string.variant_b_example_illustrative),
                11f, muted);
        LinearLayout.LayoutParams illLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        illLp.topMargin = dp(8f);
        col.addView(illustrative, illLp);
        card.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return card;
    }

    private void addEvidenceChip(LinearLayout parent, int labelRes, boolean on, int onColor,
            int offColor, int onBg, int offBg) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = dp(6f);
        parent.addView(ui.pill((on ? "✓ " : "× ") + getString(labelRes),
                on ? onBg : offBg, on ? onColor : offColor), lp);
    }

    private void rebuildTunerCard() {
        if (tunerHost == null) return;
        tunerHost.removeAllViews();
        TunerStatus status = engine.tunerStatus();
        if (status == null) status = TunerStatus.defaults();
        final TunerStatus current = status;
        MaterialCardView card = ui.card();
        LinearLayout col = ui.column();
        col.setPadding(0, dp(4f), 0, dp(12f));
        col.addView(ui.switchRow(getString(R.string.variant_b_tuner_enable),
                getString(R.string.variant_b_tuner_enable_sub), current.enabled, on -> {
                    if (!engine.setTunerEnabled(on)) return false;
                    engine.flushState();
                    trace("tuner.enable", "on=" + on);
                    notifyService();
                    if (tunerHost != null) tunerHost.post(this::rebuildTunerCard);
                    return true;
                }));
        ui.addDivider(col, 16f);
        LinearLayout body = ui.column();
        body.setPadding(dp(16f), dp(10f), dp(16f), 0);
        String delta = String.format(Locale.ROOT, "%+.3f", current.lastDeltaMilli / 1000.0);
        body.addView(ui.body(getString(R.string.variant_b_tuner_status,
                current.enabled ? getString(R.string.variant_b_tuner_enabled_on)
                        : getString(R.string.variant_b_tuner_enabled_off),
                current.windowSignals, current.totalSignals), 12.5f, palette.ink));
        TextView counts = ui.body(getString(R.string.variant_b_tuner_counts,
                current.acceptedCorrections, current.manualPicks, current.undos, current.reverts,
                current.backspacesAfterCommit), 11.5f, palette.muted);
        body.addView(counts);
        body.addView(ui.body(getString(R.string.variant_b_tuner_applies,
                current.applies, delta), 11.5f, palette.muted));
        if (engine.incognito()) {
            body.addView(ui.body(getString(R.string.variant_b_tuner_incognito), 11.5f,
                    palette.warn));
        }
        body.addView(ui.body(getString(R.string.variant_b_tuner_apply_hint), 11.5f,
                palette.muted));
        LinearLayout buttons = ui.row();
        LinearLayout.LayoutParams btnLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        btnLp.topMargin = dp(10f);
        MaterialButton apply = ui.button(getString(R.string.variant_b_tuner_apply),
                VariantBUIKit.BUTTON_TONAL);
        LinearLayout.LayoutParams applyLp = new LinearLayout.LayoutParams(0, dp(48f), 1f);
        applyLp.rightMargin = dp(8f);
        apply.setOnClickListener(v -> applyTunerAction());
        buttons.addView(apply, applyLp);
        MaterialButton reset = ui.button(getString(R.string.variant_b_tuner_reset),
                VariantBUIKit.BUTTON_OUTLINED);
        reset.setOnClickListener(v -> resetTunerAction());
        buttons.addView(reset, new LinearLayout.LayoutParams(0, dp(48f), 1f));
        body.addView(buttons, btnLp);
        col.addView(body);
        card.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        tunerHost.addView(card, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void applyTunerAction() {
        TunerStatus status = engine.tunerStatus();
        if (status == null) status = TunerStatus.defaults();
        if (!status.enabled) {
            toast(getString(R.string.variant_b_tuner_apply_disabled));
            return;
        }
        long have = Math.max(status.windowSignals, status.sampleSize());
        if (have < 24) {
            toast(getString(R.string.variant_b_tuner_apply_need, have));
            return;
        }
        boolean ok = engine.applyTuner();
        engine.flushState();
        trace("tuner.apply", "ok=" + ok);
        TunerStatus after = engine.tunerStatus();
        long delta = after == null ? 0L : after.lastDeltaMilli;
        if (ok && delta != 0L) {
            toast(getString(R.string.variant_b_tuner_applied,
                    String.format(Locale.ROOT, "%+.3f", delta / 1000.0)));
        } else {
            toast(getString(R.string.variant_b_tuner_no_change));
        }
        notifyService();
        rebuildTunerCard();
        rebuildTuningExample();
    }

    private void resetTunerAction() {
        boolean ok = engine.resetTuner();
        engine.flushState();
        trace("tuner.reset", "ok=" + ok);
        toast(getString(R.string.variant_b_tuner_reset_done));
        notifyService();
        rebuildTunerCard();
        rebuildTuningExample();
    }

    // ---------------------------------------------------------------------
    // APPEARANCE
    // ---------------------------------------------------------------------

    private LinearLayout buildAppearance() {
        LinearLayout page = newPage();
        MaterialToolbar toolbar = ui.toolbar(getString(R.string.variant_b_appearance_title),
                null, true, v -> goBack());
        ui.addToolbarAction(toolbar, R.drawable.variant_b_ic_fullscreen,
                getString(R.string.variant_b_open_preview),
                () -> navigate(Screen.PREVIEW, null));
        page.addView(toolbar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout previewHost = ui.column();
        previewHost.setPadding(dp(16f), dp(2f), dp(16f), dp(8f));
        buildAppearancePreview(previewHost);
        page.addView(previewHost, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        NestedScrollView scroll = new NestedScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(palette.bg);
        scroll.setClipToPadding(false);
        LinearLayout inner = ui.column();
        inner.setPadding(dp(16f), dp(2f), dp(16f), dp(28f));
        scroll.addView(inner, new NestedScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        page.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        this.scrollView = scroll;
        this.content = inner;
        buildAppearanceSettings(inner);
        return page;
    }

    private void buildAppearancePreview(LinearLayout host) {
        final Engine.Theme activeTheme = engine.theme();
        int surface = themeSurfaceColor(activeTheme);
        MaterialCardView previewCard = ui.card(palette.card, palette.line, 20f);
        LinearLayout col = ui.column();
        col.setPadding(dp(12f), dp(10f), dp(12f), dp(12f));

        LinearLayout incomingRow = ui.row();
        TextView incoming = ui.body(getString(R.string.variant_b_preview_chat_incoming),
                14f, palette.ink);
        incoming.setPadding(dp(12f), dp(8f), dp(12f), dp(8f));
        incoming.setBackground(ui.rounded(palette.cardSoft, 16f));
        incomingRow.addView(incoming);
        col.addView(incomingRow);

        LinearLayout outgoingRow = ui.row();
        outgoingRow.setGravity(Gravity.END);
        appearanceBubbleView = ui.body("", 14.5f, palette.muted);
        appearanceBubbleView.setPadding(dp(12f), dp(8f), dp(12f), dp(8f));
        outgoingRow.addView(appearanceBubbleView);
        LinearLayout.LayoutParams outgoingLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        outgoingLp.topMargin = dp(6f);
        col.addView(outgoingRow, outgoingLp);
        updateAppearanceBubble(engine.text());

        FrameLayout keyboardFrame = new FrameLayout(this);
        keyboardFrame.setBackground(ui.roundedStroke(surface, palette.line, 1f, 18f));
        keyboardFrame.setClipToOutline(true);
        keyboardView = new KeyboardView(this);
        keyboardView.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        keyboardView.setListener(new KeyboardView.Listener() {
            @Override public void onTextChanged(String text) {
                updateAppearanceBubble(text);
            }
        });
        keyboardFrame.addView(keyboardView);
        LinearLayout.LayoutParams frameLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        frameLp.topMargin = dp(8f);
        col.addView(keyboardFrame, frameLp);
        previewCard.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        host.addView(previewCard);

        LinearLayout selectedRow = ui.row();
        LinearLayout.LayoutParams selectedLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        selectedLp.topMargin = dp(8f);
        LinearLayout swatches = ui.row();
        int[] colors = {activeTheme.bg1, activeTheme.keyBg, activeTheme.actionBg};
        for (int i = 0; i < colors.length; i++) {
            View dot = new View(this);
            int color = colors[i];
            if ((color >>> 24) == 0) color = surface;
            dot.setBackground(ui.circle(color, palette.lineStrong, 1f));
            LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(dp(12f), dp(12f));
            if (i > 0) dotLp.leftMargin = dp(4f);
            swatches.addView(dot, dotLp);
        }
        selectedRow.addView(swatches);
        LinearLayout selectedTexts = ui.column();
        LinearLayout.LayoutParams stLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        stLp.leftMargin = dp(10f);
        selectedRow.addView(selectedTexts, stLp);
        String stored = selectedStoredTheme();
        String title = ThemeResolver.isSystem(stored)
                ? getString(R.string.variant_b_theme_system) + " → "
                    + displayThemeName(activeTheme)
                : displayThemeName(activeTheme);
        selectedTexts.addView(ui.heading(title, 14.5f, palette.ink));
        selectedTexts.addView(ui.body(themeCaption(activeTheme), 12f, palette.muted));
        host.addView(selectedRow, selectedLp);

        keyboardView.start();
        updateAppearanceBubble(engine.text());
    }

    private void updateAppearanceBubble(String text) {
        if (appearanceBubbleView == null) return;
        String shown = text == null ? "" : text;
        boolean empty = shown.isEmpty();
        appearanceBubbleView.setText(empty ? getString(R.string.variant_b_preview_chat_empty)
                : shown);
        appearanceBubbleView.setTextColor(empty ? palette.muted : palette.onAccent);
        appearanceBubbleView.setBackground(ui.rounded(
                empty ? palette.cardSoft : palette.accent, 16f));
    }

    private void buildAppearanceSettings(LinearLayout parent) {
        addSection(parent, getString(R.string.variant_b_theme_section));
        final List<Engine.Theme> themes = themeChoices();
        final String stored = selectedStoredTheme();
        int selectedIndex = 0;
        Engine.Theme systemDisplay = engine.theme();
        for (int i = 0; i < themes.size(); i++) {
            if (VariantBThemeState.matches(stored, themes.get(i).key,
                    ThemeResolver.isSystem(themes.get(i).key))) {
                selectedIndex = i;
                break;
            }
        }
        appearanceThemeScroll = new HorizontalScrollView(this);
        appearanceThemeScroll.setHorizontalScrollBarEnabled(false);
        appearanceThemeScroll.setClipToPadding(false);
        appearanceThemeScroll.setBackgroundColor(Color.TRANSPARENT);
        LinearLayout themeRow = ui.row();
        themeRow.setPadding(0, dp(2f), dp(2f), dp(4f));
        final int selectedPos = selectedIndex;
        for (int i = 0; i < themes.size(); i++) {
            Engine.Theme theme = themes.get(i);
            boolean system = ThemeResolver.isSystem(theme.key);
            Engine.Theme display = system ? systemDisplay : theme;
            boolean selected = VariantBThemeState.matches(stored, theme.key, system);
            MaterialCardView card = buildThemeCard(theme, display, selected);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    dp(176f), ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = dp(10f);
            themeRow.addView(card, lp);
        }
        appearanceThemeScroll.addView(themeRow);
        final HorizontalScrollView themeScrollRef = appearanceThemeScroll;
        themeScrollRef.postDelayed(() -> {
            if (appearanceThemeScroll == themeScrollRef) {
                themeScrollRef.scrollTo(appearanceThemeScrollX, 0);
                if (appearanceThemeScrollX == 0 && selectedPos > 0) {
                    View child = themeScrollRef.getChildAt(0);
                    if (child instanceof ViewGroup && selectedPos < ((ViewGroup) child).getChildCount()) {
                        View selectedView = ((ViewGroup) child).getChildAt(selectedPos);
                        themeScrollRef.smoothScrollTo(Math.max(0,
                                selectedView.getLeft() - dp(8f)), 0);
                    }
                }
            }
        }, 60L);
        parent.addView(appearanceThemeScroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        anchor("control:theme", appearanceThemeScroll);

        addSection(parent, getString(R.string.variant_b_size_title));
        MaterialCardView sizeCard = ui.card();
        LinearLayout sizeCol = ui.column();
        sizeCol.setPadding(dp(16f), dp(12f), dp(16f), dp(12f));
        String savedSize = KeyboardSize.normalize(prefs.getString("keyboard_size", "M"));
        int sizeIndex = KeyboardSize.index(savedSize);
        LinearLayout sizeHead = ui.row();
        sizeHead.addView(ui.heading(getString(R.string.variant_b_size_title), 15.5f,
                palette.ink), new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final TextView sizePill = ui.pill(savedSize, palette.accentSoft, palette.accentText);
        sizeHead.addView(sizePill);
        sizeCol.addView(sizeHead);
        final Slider sizeSlider = ui.slider(0f, (float) (KeyboardSize.KEYS.length - 1), 1f,
                (float) sizeIndex);
        sizeSlider.setLabelFormatter(v -> KeyboardSize.KEYS[Math.max(0, Math.min(
                KeyboardSize.KEYS.length - 1, Math.round(v)))]);
        sizeSlider.setContentDescription(getString(R.string.variant_b_size_title));
        sizeCol.addView(sizeSlider);
        final TextView[] sizeTicks = new TextView[KeyboardSize.KEYS.length];
        LinearLayout tickRow = ui.row();
        for (int i = 0; i < KeyboardSize.KEYS.length; i++) {
            TextView tick = ui.text(KeyboardSize.KEYS[i], 9f,
                    i == sizeIndex ? palette.accentText : palette.muted,
                    i == sizeIndex ? ui.bold() : ui.medium());
            tick.setGravity(Gravity.CENTER);
            tick.setLayoutParams(new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            sizeTicks[i] = tick;
            tickRow.addView(tick);
        }
        sizeCol.addView(tickRow);
        final TextView sizeCaption = ui.body(sizeCaption(sizeIndex), 12.5f, palette.muted);
        LinearLayout.LayoutParams sizeCapLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sizeCapLp.topMargin = dp(2f);
        sizeCol.addView(sizeCaption, sizeCapLp);
        sizeSlider.addOnChangeListener((slider, value, fromUser) -> {
            if (!fromUser) return;
            int idx = Math.max(0, Math.min(KeyboardSize.KEYS.length - 1, Math.round(value)));
            String key = KeyboardSize.KEYS[idx];
            sizePill.setText(key);
            sizeCaption.setText(sizeCaption(idx));
            for (int i = 0; i < sizeTicks.length; i++) {
                sizeTicks[i].setTextColor(i == idx ? palette.accentText : palette.muted);
                sizeTicks[i].setTypeface(i == idx ? ui.bold() : ui.medium());
            }
            if (keyboardView != null) {
                keyboardView.setKeyboardSize(key);
                keyboardView.requestLayout();
            } else {
                prefs.edit().putString("keyboard_size", key).apply();
            }
            notifyService();
        });
        sizeSlider.addOnSliderTouchListener(new Slider.OnSliderTouchListener() {
            @Override public void onStartTrackingTouch(@NonNull Slider s) {}
            @Override public void onStopTrackingTouch(@NonNull Slider s) {
                if (keyboardView != null) {
                    trace("keyboard.size", "value=" + keyboardView.keyboardSize());
                }
            }
        });
        sizeCard.addView(sizeCol, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(parent, sizeCard, 0f);
        anchor("control:size", sizeCard);

        addSection(parent, getString(R.string.variant_b_text_size_title));
        String savedTextSize = KeyboardTextSize.normalize(
                prefs.getString(KeyboardTextSize.PREFS_KEY, KeyboardTextSize.DEFAULT));
        int textSizeIndex = 0;
        for (int i = 0; i < KeyboardTextSize.KEYS.length; i++) {
            if (KeyboardTextSize.KEYS[i].equals(savedTextSize)) textSizeIndex = i;
        }
        final String[] textSizeLabels = {
                getString(R.string.variant_b_text_size_adaptive),
                getString(R.string.variant_b_text_size_small),
                getString(R.string.variant_b_text_size_large),
                getString(R.string.variant_b_text_size_xlarge)};
        final String[] textSizeCd = {
                getString(R.string.variant_b_text_size_adaptive_cd),
                getString(R.string.variant_b_text_size_small),
                getString(R.string.variant_b_text_size_large),
                getString(R.string.variant_b_text_size_xlarge)};
        VariantBUIKit.Segment textSegment = ui.segment(textSizeLabels, textSizeIndex, index -> {
            String key = KeyboardTextSize.KEYS[Math.max(0,
                    Math.min(KeyboardTextSize.KEYS.length - 1, index))];
            if (keyboardView != null) {
                keyboardView.setKeyTextSize(key);
            } else {
                prefs.edit().putString(KeyboardTextSize.PREFS_KEY, key).apply();
            }
            notifyService();
            trace("key.text_size", "value=" + key);
        });
        parent.addView(textSegment, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        anchor("control:text_size", textSegment);

        addSection(parent, getString(R.string.variant_b_font_title));
        MaterialCardView fontCard = ui.card();
        LinearLayout fontCol = ui.column();
        fontCol.setPadding(dp(16f), dp(10f), dp(16f), dp(12f));
        HorizontalScrollView fontScroll = new HorizontalScrollView(this);
        fontScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout fontRow = ui.row();
        final String currentFont = KeyboardFonts.normalize(
                prefs.getString(KeyboardFonts.PREFS_KEY, KeyboardFonts.DEFAULT_FILE));
        final List<FontRef> fontRefs = new ArrayList<>();
        for (KeyboardFonts.Entry entry : KeyboardFonts.selectable()) {
            boolean selected = entry.file.equals(currentFont);
            MaterialCardView sampleCard = ui.clickableCard(palette.card,
                    selected ? palette.accent : palette.line, 15f, v -> applyFont(entry.file));
            if (selected) sampleCard.setStrokeWidth(dp(2f));
            LinearLayout sampleCol = ui.column();
            sampleCol.setPadding(dp(10f), dp(10f), dp(10f), dp(8f));
            Typeface typeface = VariantBUIKit.assetTypeface(this, "data/fonts/" + entry.file,
                    ui.medium());
            sampleCol.addView(ui.text(getString(R.string.variant_b_font_sample), 17f,
                    palette.ink, typeface));
            TextView name = ui.body(entry.name, 9.5f, palette.muted);
            name.setSingleLine(true);
            name.setEllipsize(android.text.TextUtils.TruncateAt.END);
            sampleCol.addView(name);
            sampleCard.addView(sampleCol, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            sampleCard.setContentDescription(entry.name);
            LinearLayout.LayoutParams sampleLp = new LinearLayout.LayoutParams(dp(104f),
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            sampleLp.rightMargin = dp(8f);
            fontRow.addView(sampleCard, sampleLp);
            FontRef ref = new FontRef();
            ref.card = sampleCard;
            ref.file = entry.file;
            fontRefs.add(ref);
        }
        fontScroll.addView(fontRow);
        fontCol.addView(fontScroll);
        fontCard.addView(fontCol, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(parent, fontCard, 0f);
        anchor("control:font", fontCard);

        addSection(parent, getString(R.string.variant_b_keys_title));
        MaterialCardView optionsCard = ui.card();
        LinearLayout optionsCol = ui.column();
        optionsCol.setPadding(0, dp(4f), 0, dp(4f));
        optionsCol.addView(ui.switchRow(getString(R.string.variant_b_keys_transparent),
                getString(R.string.variant_b_keys_transparent_sub),
                prefs.getBoolean(KeySurfaceStyle.PREFS_KEY, false), on -> {
                    if (keyboardView != null) keyboardView.setTransparentKeys(on);
                    else prefs.edit().putBoolean(KeySurfaceStyle.PREFS_KEY, on).apply();
                    notifyService();
                    trace("key.transparent", "on=" + on);
                    return true;
                }));
        View transparentRow = optionsCol.getChildAt(0);
        anchor("toggle:transparent_keys", transparentRow);
        ui.addDivider(optionsCol, 16f);
        optionsCol.addView(ui.switchRow(getString(R.string.variant_b_keys_boxed),
                getString(R.string.variant_b_keys_boxed_sub),
                prefs.getBoolean("boxed_keys", false), on -> {
                    prefs.edit().putBoolean("boxed_keys", on).apply();
                    if (keyboardView != null) keyboardView.reloadFromState();
                    notifyService();
                    trace("key.boxed", "on=" + on);
                    return true;
                }));
        View boxedRow = optionsCol.getChildAt(2);
        anchor("toggle:boxed_keys", boxedRow);
        ui.addDivider(optionsCol, 16f);
        optionsCol.addView(ui.switchRow(getString(R.string.variant_b_keys_hints),
                getString(R.string.variant_b_keys_hints_sub),
                KeyHints.normalize(prefs.getBoolean(KeyHints.PREFS_KEY, KeyHints.DEFAULT)),
                on -> {
                    if (keyboardView != null) keyboardView.setKeyHintsEnabled(on);
                    else prefs.edit().putBoolean(KeyHints.PREFS_KEY, on).apply();
                    notifyService();
                    trace("key.hints", "on=" + on);
                    return true;
                }));
        View hintsRow = optionsCol.getChildAt(4);
        anchor("toggle:key_hints", hintsRow);
        optionsCard.addView(optionsCol, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(parent, optionsCard, 0f);

        addSection(parent, getString(R.string.variant_b_keys_icon_style));
        String iconStyle = IconStyle.normalize(prefs.getString(IconStyle.PREFS_KEY,
                IconStyle.OUTLINE));
        VariantBUIKit.Segment iconSegment = ui.segment(
                new String[]{getString(R.string.variant_b_keys_icon_outline),
                        getString(R.string.variant_b_keys_icon_filled)},
                IconStyle.FILLED.equals(iconStyle) ? 1 : 0, index -> {
                    String style = index == 1 ? IconStyle.FILLED : IconStyle.OUTLINE;
                    prefs.edit().putString(IconStyle.PREFS_KEY, style).apply();
                    if (keyboardView != null) keyboardView.reloadAppearance();
                    notifyService();
                    trace("key.icon_style", "value=" + style);
                });
        parent.addView(iconSegment, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        anchor("control:icon_style", iconSegment);
    }

    private static final class FontRef {
        MaterialCardView card;
        String file;
    }

    private MaterialCardView buildThemeCard(Engine.Theme theme, Engine.Theme display,
            boolean selected) {
        boolean system = ThemeResolver.isSystem(theme.key);
        MaterialCardView card = ui.clickableCard(palette.card,
                selected ? palette.accent : palette.line, 20f,
                v -> onThemePicked(theme.key, system));
        if (selected) card.setStrokeWidth(dp(2f));
        LinearLayout col = ui.column();
        col.setPadding(dp(10f), dp(10f), dp(10f), dp(10f));
        VariantBMiniKeyboard mini = new VariantBMiniKeyboard(this, display, false);
        col.addView(mini, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(82f)));
        TextView name = ui.heading(displayThemeName(theme), 14f, palette.ink);
        name.setMaxLines(2);
        LinearLayout.LayoutParams nameLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nameLp.topMargin = dp(8f);
        col.addView(name, nameLp);
        TextView caption = ui.body(themeCaption(theme), 11.5f, palette.muted);
        caption.setMaxLines(3);
        caption.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams capLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        capLp.topMargin = dp(3f);
        col.addView(caption, capLp);
        LinearLayout.LayoutParams actionLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(40f));
        actionLp.topMargin = dp(8f);
        if (selected) {
            LinearLayout chosenRow = ui.row();
            chosenRow.setGravity(Gravity.CENTER);
            chosenRow.addView(iconView(R.drawable.variant_b_ic_check, 16, palette.accentText));
            TextView chosen = ui.label(getString(R.string.variant_b_theme_selected), 12f,
                    palette.accentText);
            LinearLayout.LayoutParams chosenLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            chosenLp.leftMargin = dp(4f);
            chosenRow.addView(chosen, chosenLp);
            col.addView(chosenRow, actionLp);
        } else {
            MaterialButton apply = ui.button(getString(R.string.variant_b_theme_apply),
                    VariantBUIKit.BUTTON_TONAL);
            apply.setMinimumHeight(dp(40f));
            apply.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
            apply.setPadding(dp(8f), dp(6f), dp(8f), dp(6f));
            apply.setOnClickListener(v -> onThemePicked(theme.key, system));
            col.addView(apply, actionLp);
        }
        card.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        card.setContentDescription(displayThemeName(theme) + ", " + themeCaption(theme));
        return card;
    }

    private void onThemePicked(String themeKey, boolean system) {
        saveAppearanceThemeScroll();
        if (!selectTheme(themeKey, system)) return;
        saveScroll();
        render();
    }

    private void applyFont(String file) {
        String normalized = KeyboardFonts.normalize(file);
        prefs.edit().putString(KeyboardFonts.PREFS_KEY, normalized).apply();
        if (keyboardView != null) keyboardView.reloadAppearance();
        notifyService();
        trace("key.font", "file=" + normalized);
        saveScroll();
        render();
    }

    private String sizeCaption(int index) {
        if (index <= 2) return getString(R.string.variant_b_size_small);
        if (index <= 5) return getString(R.string.variant_b_size_normal);
        return getString(R.string.variant_b_size_large);
    }

    // ---------------------------------------------------------------------
    // FULLSCREEN PREVIEW
    // ---------------------------------------------------------------------

    private LinearLayout buildPreview() {
        LinearLayout page = standardPage(R.string.variant_b_preview_title, 0);
        Engine.Theme theme = engine.theme();
        String stored = selectedStoredTheme();
        String subtitle = ThemeResolver.isSystem(stored)
                ? getString(R.string.variant_b_theme_system) + " → " + displayThemeName(theme)
                : displayThemeName(theme) + " · " + themeCaption(theme);
        toolbar.setSubtitle(subtitle);
        toolbar.setSubtitleTextColor(palette.muted);
        toolbar.setSubtitleTextAppearance(this, R.style.variant_b_toolbar_subtitle);

        MaterialCardView chatCard = ui.card();
        LinearLayout chatCol = ui.column();
        chatCol.setPadding(dp(14f), dp(14f), dp(14f), dp(14f));
        LinearLayout incomingRow = ui.row();
        LinearLayout incomingCol = ui.column();
        TextView incoming = ui.body(getString(R.string.variant_b_preview_chat_incoming), 14.5f,
                palette.ink);
        incoming.setPadding(dp(12f), dp(8f), dp(12f), dp(8f));
        incoming.setBackground(ui.rounded(palette.cardSoft, 16f));
        incomingCol.addView(incoming);
        incomingCol.addView(ui.body(getString(R.string.variant_b_preview_chat_time), 10.5f,
                palette.muted));
        incomingRow.addView(incomingCol);
        chatCol.addView(incomingRow);

        final TextView[] bubble = new TextView[1];
        LinearLayout outgoingRow = ui.row();
        outgoingRow.setGravity(Gravity.END);
        TextView bubbleView = ui.body("", 15f, palette.onAccent);
        bubbleView.setPadding(dp(14f), dp(9f), dp(14f), dp(9f));
        outgoingRow.addView(bubbleView);
        LinearLayout.LayoutParams outgoingLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        outgoingLp.topMargin = dp(10f);
        chatCol.addView(outgoingRow, outgoingLp);
        bubble[0] = bubbleView;
        chatCard.addView(chatCol, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, chatCard, 4f);

        FrameLayout keyboardFrame = new FrameLayout(this);
        keyboardFrame.setBackground(ui.roundedStroke(themeSurfaceColor(theme), palette.line,
                1f, 22f));
        keyboardFrame.setClipToOutline(true);
        keyboardView = new KeyboardView(this);
        keyboardView.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        keyboardView.setListener(new KeyboardView.Listener() {
            @Override public void onTextChanged(String text) {
                updatePreviewBubble(bubble[0], text);
            }
        });
        keyboardFrame.addView(keyboardView);
        LinearLayout.LayoutParams kbLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        kbLp.topMargin = dp(12f);
        content.addView(keyboardFrame, kbLp);
        keyboardView.start();
        updatePreviewBubble(bubble[0], engine.text());

        List<Engine.Theme> themes = themeChoices();
        int idx = 0;
        for (int i = 0; i < themes.size(); i++) {
            if (VariantBThemeState.matches(stored, themes.get(i).key,
                    ThemeResolver.isSystem(themes.get(i).key))) {
                idx = i;
                break;
            }
        }
        LinearLayout controls = ui.row();
        LinearLayout.LayoutParams controlsLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        controlsLp.topMargin = dp(12f);
        MaterialButton prev = ui.button(getString(R.string.variant_b_preview_prev_theme),
                VariantBUIKit.BUTTON_OUTLINED);
        prev.setOnClickListener(v -> stepPreviewTheme(-1));
        controls.addView(prev, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(46f)));
        TextView counter = ui.heading(getString(R.string.variant_b_preview_counter, idx + 1,
                themes.size()), 14f, palette.ink);
        counter.setGravity(Gravity.CENTER);
        controls.addView(counter, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        MaterialButton next = ui.button(getString(R.string.variant_b_preview_next_theme),
                VariantBUIKit.BUTTON_OUTLINED);
        next.setOnClickListener(v -> stepPreviewTheme(1));
        controls.addView(next, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(46f)));
        content.addView(controls, controlsLp);
        TextView hint = ui.body(getString(R.string.variant_b_preview_hint), 12.5f, palette.muted);
        hint.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams hintLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hintLp.topMargin = dp(10f);
        content.addView(hint, hintLp);
        return page;
    }

    private void updatePreviewBubble(TextView bubble, String text) {
        if (bubble == null) return;
        String shown = text == null ? "" : text;
        boolean empty = shown.isEmpty();
        bubble.setText(empty ? getString(R.string.variant_b_preview_chat_empty) : shown);
        bubble.setTextColor(empty ? palette.muted : palette.onAccent);
        bubble.setBackground(ui.rounded(empty ? palette.cardSoft : palette.accent, 16f));
    }

    private void stepPreviewTheme(int delta) {
        List<Engine.Theme> themes = themeChoices();
        String stored = selectedStoredTheme();
        int idx = 0;
        for (int i = 0; i < themes.size(); i++) {
            if (VariantBThemeState.matches(stored, themes.get(i).key,
                    ThemeResolver.isSystem(themes.get(i).key))) {
                idx = i;
                break;
            }
        }
        Engine.Theme target = themes.get(((idx + delta) % themes.size()
                + themes.size()) % themes.size());
        if (selectTheme(target.key, ThemeResolver.isSystem(target.key))) {
            saveScroll();
            render();
        }
    }

    // ---------------------------------------------------------------------
    // SOUND
    // ---------------------------------------------------------------------

    private LinearLayout buildSound() {
        LinearLayout page = standardPage(R.string.variant_b_sound_title, 0);
        addSection(content, getString(R.string.variant_b_sound_section));
        MaterialCardView soundCard = ui.card();
        LinearLayout soundCol = ui.column();
        soundCol.setPadding(0, dp(4f), 0, dp(10f));
        boolean soundOn = prefs.getBoolean("sound", true);
        final Slider[] volumeRef = new Slider[1];
        soundCol.addView(ui.switchRow(getString(R.string.variant_b_sound_enabled),
                getString(R.string.variant_b_sound_enabled_sub), soundOn, on -> {
                    prefs.edit().putBoolean("sound", on).apply();
                    Slider slider = volumeRef[0];
                    if (slider != null) {
                        slider.setEnabled(on);
                        slider.setAlpha(on ? 1f : 0.45f);
                    }
                    logSetting("sound", String.valueOf(on));
                    notifyService();
                    return true;
                }));
        ui.addDivider(soundCol, 16f);
        int volume = Math.max(0, Math.min(100,
                Math.round(prefs.getInt("sound_volume", 60) / 5f) * 5));
        LinearLayout volumeBox = ui.column();
        volumeBox.setPadding(dp(16f), dp(10f), dp(16f), dp(8f));
        LinearLayout volumeHead = ui.row();
        volumeHead.addView(ui.heading(getString(R.string.variant_b_sound_volume), 15.5f,
                palette.ink), new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final TextView volumePill = ui.pill(getString(R.string.variant_b_sound_volume_value,
                volume), palette.cardSoft, palette.ink);
        volumeHead.addView(volumePill);
        volumeBox.addView(volumeHead);
        final Slider volumeSlider = ui.slider(0f, 100f, 5f, (float) volume);
        volumeSlider.setEnabled(soundOn);
        volumeSlider.setAlpha(soundOn ? 1f : 0.45f);
        volumeSlider.setContentDescription(getString(R.string.variant_b_sound_volume));
        volumeSlider.addOnChangeListener((slider, value, fromUser) -> {
            if (!fromUser) return;
            int v = Math.max(0, Math.min(100, Math.round(value)));
            volumePill.setText(getString(R.string.variant_b_sound_volume_value, v));
            prefs.edit().putInt("sound_volume", v).apply();
            notifyService();
        });
        volumeSlider.addOnSliderTouchListener(new Slider.OnSliderTouchListener() {
            @Override public void onStartTrackingTouch(@NonNull Slider s) {}
            @Override public void onStopTrackingTouch(@NonNull Slider s) {
                trace("sound.volume", "value=" + prefs.getInt("sound_volume", 60));
            }
        });
        volumeRef[0] = volumeSlider;
        volumeBox.addView(volumeSlider);
        soundCol.addView(volumeBox);
        anchor("slider:volume", volumeBox);
        soundCard.addView(soundCol, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, soundCard, 0f);
        anchor("toggle:sound", soundCard);

        addSection(content, getString(R.string.variant_b_vibration_section));
        MaterialCardView vibrateCard = ui.card();
        LinearLayout vibrateCol = ui.column();
        vibrateCol.setPadding(0, dp(4f), 0, dp(10f));
        boolean vibrateOn = prefs.getBoolean("vibrate", true);
        vibrateCol.addView(ui.switchRow(getString(R.string.variant_b_vibrate_enabled),
                getString(R.string.variant_b_vibrate_enabled_sub), vibrateOn, on -> {
                    prefs.edit().putBoolean("vibrate", on).apply();
                    logSetting("vibrate", String.valueOf(on));
                    notifyService();
                    return true;
                }));
        ui.addDivider(vibrateCol, 16f);
        final LinearLayout[] durationBoxRef = new LinearLayout[1];
        boolean ticksOn = flag("flag_haptic_ticks");
        vibrateCol.addView(ui.switchRow(getString(R.string.variant_b_haptic_ticks),
                getString(R.string.variant_b_haptic_ticks_sub), ticksOn, on -> {
                    if (!engine.setSetting("flag_haptic_ticks", on)) return false;
                    engine.flushState();
                    logSetting("haptic_ticks", String.valueOf(on));
                    notifyService();
                    if (durationBoxRef[0] != null) {
                        durationBoxRef[0].setVisibility(on ? View.VISIBLE : View.GONE);
                    }
                    return true;
                }));
        ui.addDivider(vibrateCol, 16f);
        int duration = HapticSettings.clampDuration(prefs.getInt(
                HapticSettings.DURATION_KEY, HapticSettings.DEFAULT_DURATION_MS));
        LinearLayout durationBox = ui.column();
        durationBox.setPadding(dp(16f), dp(10f), dp(16f), dp(8f));
        durationBox.setVisibility(ticksOn ? View.VISIBLE : View.GONE);
        LinearLayout durationHead = ui.row();
        durationHead.addView(ui.heading(getString(R.string.variant_b_haptic_duration), 15.5f,
                palette.ink), new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final TextView durationPill = ui.pill(getString(
                R.string.variant_b_haptic_duration_value, duration), palette.cardSoft,
                palette.ink);
        durationHead.addView(durationPill);
        durationBox.addView(durationHead);
        final Slider durationSlider = ui.slider(HapticSettings.MIN_DURATION_MS,
                HapticSettings.MAX_DURATION_MS, 1f, duration);
        durationSlider.setLabelFormatter(v -> getString(
                R.string.variant_b_haptic_duration_value, Math.round(v)));
        durationSlider.setContentDescription(getString(R.string.variant_b_haptic_duration));
        durationSlider.addOnChangeListener((slider, value, fromUser) -> {
            if (!fromUser) return;
            int v = HapticSettings.clampDuration(Math.round(value));
            durationPill.setText(getString(R.string.variant_b_haptic_duration_value, v));
            prefs.edit().putInt(HapticSettings.DURATION_KEY, v).apply();
            notifyService();
        });
        durationSlider.addOnSliderTouchListener(new Slider.OnSliderTouchListener() {
            @Override public void onStartTrackingTouch(@NonNull Slider s) {}
            @Override public void onStopTrackingTouch(@NonNull Slider s) {
                trace("haptic.duration", "value=" + prefs.getInt(
                        HapticSettings.DURATION_KEY, HapticSettings.DEFAULT_DURATION_MS));
            }
        });
        durationBox.addView(durationSlider);
        vibrateCol.addView(durationBox);
        durationBoxRef[0] = durationBox;
        vibrateCard.addView(vibrateCol, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, vibrateCard, 0f);
        anchor("toggle:vibrate", vibrateCard);
        anchor("slider:haptic_duration", durationBox);

        addSection(content, getString(R.string.variant_b_sound_test_section));
        MaterialCardView testCard = ui.card();
        LinearLayout testCol = ui.column();
        testCol.setPadding(dp(16f), dp(14f), dp(16f), dp(14f));
        testCol.addView(ui.heading(getString(R.string.variant_b_sound_test_title), 16f,
                palette.ink));
        TextView testSub = ui.body(getString(R.string.variant_b_sound_test_sub), 12.5f,
                palette.muted);
        LinearLayout.LayoutParams testSubLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        testSubLp.topMargin = dp(3f);
        testCol.addView(testSub, testSubLp);
        final TextView testResult = ui.body(getString(R.string.variant_b_sound_test_idle),
                13f, palette.muted);
        testResult.setPadding(dp(12f), dp(10f), dp(12f), dp(10f));
        testResult.setBackground(ui.rounded(palette.cardSoft, 12f));
        LinearLayout.LayoutParams resultLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        resultLp.topMargin = dp(10f);
        testCol.addView(testResult, resultLp);
        MaterialButton testButton = ui.button(getString(R.string.variant_b_sound_test_button),
                VariantBUIKit.BUTTON_PRIMARY);
        LinearLayout.LayoutParams testBtnLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(48f));
        testBtnLp.topMargin = dp(10f);
        testButton.setOnClickListener(v -> runFeedbackTest(testResult));
        testCol.addView(testButton, testBtnLp);
        testCard.addView(testCol, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, testCard, 0f);
        anchor("sound:test", testCard);
        return page;
    }

    private void runFeedbackTest(TextView resultView) {
        boolean soundOn = prefs.getBoolean("sound", true);
        boolean vibrateOn = prefs.getBoolean("vibrate", true);
        int volume = Math.max(0, Math.min(100, prefs.getInt("sound_volume", 60)));
        int ms = HapticSettings.clampDuration(prefs.getInt(HapticSettings.DURATION_KEY,
                HapticSettings.DEFAULT_DURATION_MS));
        if (!soundOn && !vibrateOn) {
            resultView.setText(R.string.variant_b_sound_test_off);
            toast(getString(R.string.variant_b_sound_test_off));
            return;
        }
        String soundStatus = soundOn
                ? getString(R.string.variant_b_sound_test_sound_on, volume)
                : getString(R.string.variant_b_sound_test_sound_off);
        String vibStatus = vibrateOn
                ? getString(R.string.variant_b_sound_test_vib_on, ms)
                : getString(R.string.variant_b_sound_test_vib_off);
        boolean soundPlayed = false;
        boolean toneStarted = false;
        if (soundOn) {
            prefs.edit().putInt("sound_volume", volume).apply();
            AudioManager audio = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            if (audio != null) {
                try {
                    audio.loadSoundEffects();
                } catch (Exception ignored) {
                }
                try {
                    audio.playSoundEffect(AudioManager.FX_KEYPRESS_STANDARD, volume / 100f);
                    soundPlayed = true;
                } catch (Exception ex) {
                    trace("sound.test.sound_failed", "reason=exception");
                }
            }
            if (volume > 0) {
                try {
                    ToneGenerator tone = new ToneGenerator(AudioManager.STREAM_MUSIC,
                            Math.max(20, Math.min(100, volume)));
                    tone.startTone(ToneGenerator.TONE_PROP_BEEP, 80);
                    toneStarted = true;
                    new Handler(Looper.getMainLooper()).postDelayed(tone::release, 240L);
                } catch (Exception ex) {
                    trace("sound.test.tone_failed", "reason=exception");
                }
            }
        }
        boolean vibrated = false;
        if (vibrateOn) {
            vibrated = vibrateNow(flag("flag_haptic_ticks") ? ms : 15);
            if (!vibrated) {
                vibStatus = getString(R.string.variant_b_sound_test_vib_failed);
            }
        }
        String result = getString(R.string.variant_b_sound_test_result, soundStatus, vibStatus);
        resultView.setText(result);
        resultView.setTextColor(soundPlayed || toneStarted || vibrated ? palette.ink
                : palette.muted);
        toast(getString(R.string.variant_b_sound_test_toast, soundStatus, vibStatus));
        trace("sound.test", "sound=" + soundOn + " vibrate=" + vibrateOn + " ms=" + ms
                + " volume=" + volume + " sound_played=" + soundPlayed
                + " tone=" + toneStarted + " vibrated=" + vibrated);
    }

    private boolean vibrateNow(int ms) {
        try {
            Vibrator vibrator = null;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                VibratorManager manager = (VibratorManager) getSystemService(
                        Context.VIBRATOR_MANAGER_SERVICE);
                if (manager != null) vibrator = manager.getDefaultVibrator();
            } else {
                vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
            }
            if (vibrator != null && vibrator.hasVibrator()) {
                vibrator.vibrate(VibrationEffect.createOneShot(Math.max(1, ms),
                        VibrationEffect.DEFAULT_AMPLITUDE));
                return true;
            }
            trace("sound.test.vibrate", "reason=no_vibrator");
        } catch (Exception ex) {
            trace("sound.test.vibrate", "reason=exception");
        }
        return false;
    }

    // ---------------------------------------------------------------------
    // LANGUAGE / LAYOUT
    // ---------------------------------------------------------------------

    private static final class LanguageOption {
        final String code;
        final String title;
        final String subtitle;

        LanguageOption(String code, String title, String subtitle) {
            this.code = code;
            this.title = title;
            this.subtitle = subtitle;
        }
    }

    private void ensureLanguageOptions() {
        languageOptions.clear();
        addLanguageOption("ru", getString(R.string.variant_b_lang_ru),
                getString(R.string.variant_b_lang_ru_sub));
        addLanguageOption("en", getString(R.string.variant_b_lang_en),
                getString(R.string.variant_b_lang_en_sub));
        String current = engine.lang() == null ? "ru" : engine.lang().toLowerCase(Locale.ROOT);
        boolean found = false;
        for (LanguageOption option : languageOptions) {
            if (option.code.equals(current)) {
                found = true;
                break;
            }
        }
        if (!found) {
            addLanguageOption(current, current.toUpperCase(Locale.ROOT),
                    getString(R.string.variant_b_lang_current_sub));
        }
    }

    private void addLanguageOption(String code, String title, String subtitle) {
        for (LanguageOption option : languageOptions) {
            if (option.code.equals(code)) return;
        }
        languageOptions.add(new LanguageOption(code, title, subtitle));
    }

    private LinearLayout buildLanguage() {
        LinearLayout page = standardPage(R.string.variant_b_language_title, 0);
        addSection(content, getString(R.string.variant_b_lang_section));
        ensureLanguageOptions();
        MaterialCardView langCard = ui.card();
        languageRecycler = new RecyclerView(this);
        languageRecycler.setLayoutManager(new LinearLayoutManager(this));
        languageRecycler.setNestedScrollingEnabled(false);
        languageAdapter = new LanguageAdapter();
        languageRecycler.setAdapter(languageAdapter);
        langCard.addView(languageRecycler, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, langCard, 0f);
        anchor("lang:list", langCard);

        MaterialCardView phoneticCard = ui.card();
        LinearLayout phoneticCol = ui.column();
        phoneticCol.setPadding(0, dp(4f), 0, dp(4f));
        phoneticCol.addView(ui.switchRow(getString(R.string.variant_b_phonetic),
                getString(R.string.variant_b_phonetic_sub), engine.phonetic(), on -> {
                    if (!engine.setPhonetic(on)) return false;
                    engine.flushState();
                    logSetting("phonetic", String.valueOf(on));
                    notifyService();
                    return true;
                }));
        phoneticCard.addView(phoneticCol, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        View phoneticRow = phoneticCol.getChildAt(0);
        anchor("toggle:phonetic", phoneticRow);
        addCard(content, phoneticCard, 10f);

        addSection(content, getString(R.string.variant_b_layout_section));
        languageInfoView = ui.body("", 14f, palette.ink);
        languageInfoView.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        languageInfoView.setBackground(ui.roundedStroke(palette.cardSoft, palette.line,
                1f, 20f));
        languageInfoView.setMinimumHeight(dp(60f));
        languageInfoView.setPadding(dp(16f), dp(14f), dp(16f), dp(14f));
        updateLanguageInfo();
        addCard(content, languageInfoView, 0f);
        TextView layoutHint = ui.body(getString(R.string.variant_b_layout_hint), 12f,
                palette.muted);
        LinearLayout.LayoutParams hintLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hintLp.topMargin = dp(6f);
        content.addView(layoutHint, hintLp);

        String side = prefs.getString("one_handed_side", "off");
        int sideIndex = "left".equals(side) ? 1 : ("right".equals(side) ? 2 : 0);
        MaterialCardView sideCard = ui.card();
        LinearLayout sideCol = ui.column();
        sideCol.setPadding(dp(16f), dp(12f), dp(16f), dp(14f));
        sideCol.addView(ui.heading(getString(R.string.variant_b_one_handed), 15.5f,
                palette.ink));
        sideCol.addView(ui.body(getString(R.string.variant_b_one_handed_sub), 12.5f,
                palette.muted));
        VariantBUIKit.Segment sideSegment = ui.segment(new String[]{
                getString(R.string.variant_b_one_handed_full),
                getString(R.string.variant_b_one_handed_left),
                getString(R.string.variant_b_one_handed_right)}, sideIndex, index -> {
            String value = index == 1 ? "left" : (index == 2 ? "right" : "off");
            prefs.edit().putString("one_handed_side", value).apply();
            notifyService();
            trace("one_handed", "value=" + value);
        });
        LinearLayout.LayoutParams sideSegLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sideSegLp.topMargin = dp(10f);
        sideCol.addView(sideSegment, sideSegLp);
        sideCard.addView(sideCol, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, sideCard, 10f);
        anchor("control:one_handed", sideCard);

        String spaceLabel = prefs.getString("space_label", "layout");
        int spaceIndex = "app".equals(spaceLabel) ? 1 : ("off".equals(spaceLabel) ? 2 : 0);
        MaterialCardView spaceCard = ui.card();
        LinearLayout spaceCol = ui.column();
        spaceCol.setPadding(dp(16f), dp(12f), dp(16f), dp(14f));
        spaceCol.addView(ui.heading(getString(R.string.variant_b_space_label), 15.5f,
                palette.ink));
        spaceCol.addView(ui.body(getString(R.string.variant_b_space_label_sub), 12.5f,
                palette.muted));
        VariantBUIKit.Segment spaceSegment = ui.segment(new String[]{
                getString(R.string.variant_b_space_label_layout),
                getString(R.string.variant_b_space_label_app),
                getString(R.string.variant_b_space_label_off)}, spaceIndex, index -> {
            String value = index == 1 ? "app" : (index == 2 ? "off" : "layout");
            prefs.edit().putString("space_label", value).apply();
            notifyService();
            trace("space_label", "value=" + value);
        });
        LinearLayout.LayoutParams spaceSegLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        spaceSegLp.topMargin = dp(10f);
        spaceCol.addView(spaceSegment, spaceSegLp);
        spaceCard.addView(spaceCol, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, spaceCard, 10f);
        anchor("control:space_label", spaceCard);
        return page;
    }

    private void updateLanguageInfo() {
        if (languageInfoView == null) return;
        String lang = engine.lang() == null ? "ru" : engine.lang().toLowerCase(Locale.ROOT);
        String langLabel = "en".equals(lang) ? getString(R.string.variant_b_lang_en)
                : ("ru".equals(lang) ? getString(R.string.variant_b_lang_ru)
                : lang.toUpperCase(Locale.ROOT));
        languageInfoView.setText(getString(R.string.variant_b_layout_current,
                engine.layoutKey(), langLabel));
    }

    private void selectLanguage(String code) {
        String previous = engine.lang();
        if (!engine.setLanguage(code)) {
            toast(getString(R.string.variant_b_lang_change_failed, code));
            return;
        }
        prefs.edit().putString("language", code).apply();
        engine.flushState();
        logSetting("language", code);
        notifyService();
        updateLanguageInfo();
        if (languageAdapter != null) languageAdapter.notifyDataSetChanged();
        toast(getString(R.string.variant_b_lang_changed, languageTitle(code)));
        if (previous != null && !previous.equals(code)) trace("language.change", "from="
                + previous + " to=" + code);
    }

    private String languageTitle(String code) {
        for (LanguageOption option : languageOptions) {
            if (option.code.equals(code)) return option.title;
        }
        return code == null ? "" : code.toUpperCase(Locale.ROOT);
    }

    private final class LanguageAdapter extends RecyclerView.Adapter<LanguageHolder> {
        @NonNull
        @Override
        public LanguageHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            LinearLayout row = ui.row();
            row.setMinimumHeight(dp(64f));
            row.setPadding(dp(16f), dp(10f), dp(12f), dp(10f));
            row.setBackground(ui.rowRipple());
            row.setClickable(true);
            row.setFocusable(true);
            LinearLayout texts = ui.column();
            texts.setLayoutParams(new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView title = ui.heading("", 15.5f, palette.ink);
            TextView sub = ui.body("", 12.5f, palette.muted);
            texts.addView(title);
            texts.addView(sub);
            row.addView(texts);
            MaterialRadioButton radio = new MaterialRadioButton(SettingsVariantBActivity.this);
            radio.setClickable(false);
            radio.setFocusable(false);
            radio.setButtonTintList(new ColorStateList(
                    new int[][]{{android.R.attr.state_checked}, {}},
                    new int[]{palette.accent, palette.lineStrong}));
            radio.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            row.addView(radio);
            return new LanguageHolder(row, title, sub, radio);
        }

        @Override
        public void onBindViewHolder(@NonNull LanguageHolder holder, int position) {
            final LanguageOption option = languageOptions.get(position);
            holder.title.setText(option.title);
            holder.sub.setText(option.subtitle);
            String current = engine.lang() == null ? "ru" : engine.lang().toLowerCase(Locale.ROOT);
            holder.radio.setChecked(option.code.equals(current));
            holder.row.setContentDescription(option.title + ", " + option.subtitle);
            holder.row.setOnClickListener(v -> selectLanguage(option.code));
            View divider = holder.itemView.getTag() instanceof View ? (View) holder.itemView.getTag() : null;
            if (holder.itemView instanceof LinearLayout && ((LinearLayout) holder.itemView).getChildCount() > 3) {
                View last = ((LinearLayout) holder.itemView).getChildAt(
                        ((LinearLayout) holder.itemView).getChildCount() - 1);
                if (last != null && last.getId() == android.R.id.widget_frame) {
                    last.setVisibility(position < languageOptions.size() - 1
                            ? View.VISIBLE : View.GONE);
                }
            }
        }

        @Override
        public int getItemCount() {
            return languageOptions.size();
        }
    }

    private static final class LanguageHolder extends RecyclerView.ViewHolder {
        final LinearLayout row;
        final TextView title;
        final TextView sub;
        final MaterialRadioButton radio;

        LanguageHolder(LinearLayout row, TextView title, TextView sub,
                MaterialRadioButton radio) {
            super(row);
            this.row = row;
            this.title = title;
            this.sub = sub;
            this.radio = radio;
        }
    }

    // ---------------------------------------------------------------------
    // GESTURES
    // ---------------------------------------------------------------------

    private LinearLayout buildGestures() {
        LinearLayout page = standardPage(R.string.variant_b_gestures_title, 0);
        MaterialCardView schema = ui.card(palette.cardSoft, palette.line, 18f);
        LinearLayout schemaCol = ui.column();
        schemaCol.setPadding(dp(16f), dp(12f), dp(16f), dp(12f));
        String[] lines = {
                getString(R.string.variant_b_gesture_diagram_swipe),
                getString(R.string.variant_b_gesture_diagram_space),
                getString(R.string.variant_b_gesture_diagram_swipe_typing),
                getString(R.string.variant_b_gesture_diagram_hold)};
        for (int i = 0; i < lines.length; i++) {
            TextView line = ui.body(lines[i], 13f, i == 0 ? palette.accentText : palette.ink);
            if (i > 0) {
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.topMargin = dp(4f);
                schemaCol.addView(line, lp);
            } else {
                schemaCol.addView(line);
            }
        }
        schema.addView(schemaCol, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, schema, 6f);

        addSection(content, getString(R.string.variant_b_gesture_section));
        MaterialCardView group = ui.card();
        LinearLayout list = ui.column();
        list.setPadding(0, dp(4f), 0, dp(4f));
        String[] keys = {"swipe_typing", "swipeLeft", "swipeRightToAddSpace",
                "holdSwipeDelete", "slide_modifiers"};
        int[] titles = {R.string.variant_b_gesture_swipe_typing,
                R.string.variant_b_gesture_swipe_left,
                R.string.variant_b_gesture_swipe_right,
                R.string.variant_b_gesture_hold_delete,
                R.string.variant_b_gesture_slide_modifiers};
        int[] subs = {R.string.variant_b_gesture_swipe_typing_sub,
                R.string.variant_b_gesture_swipe_left_sub,
                R.string.variant_b_gesture_swipe_right_sub,
                R.string.variant_b_gesture_hold_delete_sub,
                R.string.variant_b_gesture_slide_modifiers_sub};
        for (int i = 0; i < keys.length; i++) {
            if (i > 0) ui.addDivider(list, 16f);
            addEngineSwitch(list, keys[i], titles[i], subs[i], false, false, true);
        }
        group.addView(list, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, group, 0f);
        TextView note = ui.body(getString(R.string.variant_b_gesture_note), 12f, palette.muted);
        LinearLayout.LayoutParams noteLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        noteLp.topMargin = dp(10f);
        content.addView(note, noteLp);
        return page;
    }

    // ---------------------------------------------------------------------
    // DICTIONARY
    // ---------------------------------------------------------------------

    private LinearLayout buildDictionary() {
        LinearLayout page = standardPage(R.string.variant_b_dictionary_title, 0);
        LinearLayout searchRow = ui.row();
        searchRow.setGravity(Gravity.BOTTOM);
        final TextInputLayout searchLayout = ui.input(
                getString(R.string.variant_b_dict_search_hint), InputType.TYPE_CLASS_TEXT,
                EditorInfo.IME_ACTION_DONE, true);
        searchLayout.setStartIconDrawable(R.drawable.variant_b_ic_search);
        searchLayout.setStartIconTintList(ColorStateList.valueOf(palette.muted));
        dictSearchEdit = (TextInputEditText) searchLayout.getEditText();
        searchRow.addView(searchLayout, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        MaterialButton addButton = ui.button(getString(R.string.variant_b_dict_add_button),
                VariantBUIKit.BUTTON_PRIMARY);
        LinearLayout.LayoutParams addLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(48f));
        addLp.leftMargin = dp(8f);
        addLp.bottomMargin = dp(6f);
        addButton.setLayoutParams(addLp);
        searchRow.addView(addButton);
        LinearLayout.LayoutParams searchRowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        searchRowLp.topMargin = dp(4f);
        content.addView(searchRow, searchRowLp);
        anchor("dict:search", searchRow);
        if (dictSearchEdit != null) {
            dictSearchEdit.setText(dictQuery);
            if (!dictQuery.isEmpty()) dictSearchEdit.setSelection(dictSearchEdit.getText().length());
            dictSearchEdit.setOnEditorActionListener((v, actionId, event) -> {
                if (actionId == EditorInfo.IME_ACTION_DONE
                        || actionId == EditorInfo.IME_ACTION_SEARCH) {
                    submitDictionaryQuery();
                    hideKeyboard(dictSearchEdit);
                    return true;
                }
                return false;
            });
            dictSearchEdit.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
                @Override public void afterTextChanged(Editable s) {
                    dictQuery = s == null ? "" : s.toString();
                    refreshDictionaryList();
                }
            });
        }
        addButton.setOnClickListener(v -> {
            submitDictionaryQuery();
            hideKeyboard(dictSearchEdit);
        });

        dictTabs = new TabLayout(this);
        dictTabs.setTabMode(TabLayout.MODE_FIXED);
        dictTabs.setTabGravity(TabLayout.GRAVITY_FILL);
        dictTabs.setSelectedTabIndicatorColor(palette.accent);
        dictTabs.setTabTextColors(palette.muted, palette.ink);
        dictTabs.setBackgroundColor(Color.TRANSPARENT);
        dictTabs.setSelectedTabIndicatorHeight(dp(3f));
        dictTabs.setTabIndicatorFullWidth(true);
        for (int i = 0; i < 3; i++) {
            TabLayout.Tab tab = dictTabs.newTab();
            tab.setText("");
            dictTabs.addTab(tab, false);
        }
        dictTabs.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override public void onTabSelected(TabLayout.Tab tab) {
                if (dictTabsGuard > 0) return;
                dictTab = tab.getPosition();
                refreshDictionaryList();
            }
            @Override public void onTabUnselected(TabLayout.Tab tab) {}
            @Override public void onTabReselected(TabLayout.Tab tab) {}
        });
        LinearLayout.LayoutParams tabsLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tabsLp.topMargin = dp(8f);
        content.addView(dictTabs, tabsLp);

        dictListContainer = ui.column();
        LinearLayout.LayoutParams listLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        listLp.topMargin = dp(8f);
        content.addView(dictListContainer, listLp);

        MaterialButton transfer = ui.button(getString(R.string.variant_b_dict_open_full),
                VariantBUIKit.BUTTON_OUTLINED);
        transfer.setOnClickListener(v -> {
            trace("dictionary.open_full", "");
            UiDialogs.showDictionary(this, null);
        });
        LinearLayout.LayoutParams transferLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(48f));
        transferLp.topMargin = dp(16f);
        content.addView(transfer, transferLp);
        anchor("dict:full", transfer);
        refreshDictionaryTabs();
        if (dictTabs != null) {
            dictTabsGuard++;
            TabLayout.Tab tab = dictTabs.getTabAt(Math.max(0, Math.min(2, dictTab)));
            if (tab != null) tab.select();
            dictTabsGuard--;
        }
        refreshDictionaryList();
        return page;
    }

    private void refreshDictionaryTabs() {
        if (dictTabs == null) return;
        int[] counts = {engine.userWords().size(), engine.blockedWords().size(),
                engine.learnedWords().size()};
        int[] labels = {R.string.variant_b_dict_tab_user, R.string.variant_b_dict_tab_blocked,
                R.string.variant_b_dict_tab_learned};
        for (int i = 0; i < 3; i++) {
            TabLayout.Tab tab = dictTabs.getTabAt(i);
            if (tab != null) tab.setText(getString(labels[i], counts[i]));
        }
    }

    private void submitDictionaryQuery() {
        String word = dictQuery == null ? "" : dictQuery.trim();
        if (dictSearchEdit != null && dictSearchEdit.getText() != null) {
            word = dictSearchEdit.getText().toString().trim();
        }
        if (word.isEmpty()) {
            toast(getString(R.string.variant_b_dict_empty_input));
            return;
        }
        if (containsWord(engine.userWords(), word)) {
            dictTab = 0;
            selectDictTab(0);
            dictQuery = word;
            if (dictSearchEdit != null) {
                dictSearchEdit.setText(word);
                dictSearchEdit.setSelection(dictSearchEdit.getText().length());
            }
            toast(getString(R.string.variant_b_dict_exists_user, word));
            return;
        }
        if (containsWord(engine.blockedWords(), word)) {
            dictTab = 1;
            selectDictTab(1);
            dictQuery = word;
            if (dictSearchEdit != null) {
                dictSearchEdit.setText(word);
                dictSearchEdit.setSelection(dictSearchEdit.getText().length());
            }
            toast(getString(R.string.variant_b_dict_exists_blocked, word));
            return;
        }
        if (!engine.addWord(word)) {
            toast(getString(R.string.variant_b_dict_add_failed, word));
            return;
        }
        engine.flushState();
        trace("dictionary.add", "ok=true");
        notifyService();
        dictQuery = "";
        dictTab = 0;
        if (dictSearchEdit != null) dictSearchEdit.setText("");
        selectDictTab(0);
        refreshDictionaryTabs();
        refreshDictionaryList();
        toast(getString(R.string.variant_b_dict_added, word));
    }

    private void selectDictTab(int index) {
        dictTab = Math.max(0, Math.min(2, index));
        if (dictTabs != null) {
            dictTabsGuard++;
            TabLayout.Tab tab = dictTabs.getTabAt(dictTab);
            if (tab != null) tab.select();
            dictTabsGuard--;
        }
        refreshDictionaryList();
    }

    private boolean containsWord(List<String> words, String word) {
        if (words == null || word == null) return false;
        for (String item : words) if (item.equalsIgnoreCase(word)) return true;
        return false;
    }

    private void refreshDictionaryList() {
        if (dictListContainer == null) return;
        dictListContainer.removeAllViews();
        String query = dictQuery == null ? "" : dictQuery.trim();
        List<String> source;
        int headerRes;
        int emptyRes;
        switch (dictTab) {
            case 1:
                source = engine.blockedWords();
                headerRes = R.string.variant_b_dict_blocked_header;
                emptyRes = R.string.variant_b_dict_empty_blocked;
                break;
            case 2:
                source = engine.learnedWords();
                headerRes = R.string.variant_b_dict_learned_header;
                emptyRes = R.string.variant_b_dict_empty_learned;
                break;
            case 0:
            default:
                source = engine.userWords();
                headerRes = R.string.variant_b_dict_user_header;
                emptyRes = R.string.variant_b_dict_empty_user;
                break;
        }
        List<String> items = new ArrayList<>();
        for (String word : source) {
            if (query.isEmpty() || word.toLowerCase(Locale.ROOT).contains(
                    query.toLowerCase(Locale.ROOT))) {
                items.add(word);
            }
        }
        if (dictTab == 2 && !source.isEmpty()) {
            MaterialButton clear = ui.button(getString(R.string.variant_b_dict_clear_learned),
                    VariantBUIKit.BUTTON_OUTLINED);
            LinearLayout.LayoutParams clearLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(48f));
            clearLp.bottomMargin = dp(10f);
            clear.setOnClickListener(v -> {
                if (engine.clearLearnedWords()) {
                    engine.flushState();
                    trace("dictionary.clear_learned", "ok=true");
                    notifyService();
                    toast(getString(R.string.variant_b_dict_clear_done));
                    refreshDictionaryTabs();
                    refreshDictionaryList();
                }
            });
            dictListContainer.addView(clear, clearLp);
        }
        TextView header = ui.body(query.isEmpty() ? getString(headerRes, source.size())
                : getString(R.string.variant_b_dict_filtered_header, items.size(), source.size()),
                12.5f, palette.muted);
        LinearLayout.LayoutParams headerLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        headerLp.bottomMargin = dp(6f);
        dictListContainer.addView(header, headerLp);
        if (items.isEmpty()) {
            MaterialCardView empty = ui.card(palette.cardSoft, palette.line, 18f);
            LinearLayout col = ui.column();
            col.setPadding(dp(16f), dp(16f), dp(16f), dp(16f));
            String message = query.isEmpty() ? getString(emptyRes)
                    : getString(R.string.variant_b_dict_empty_filtered);
            col.addView(ui.body(message, 13f, palette.muted));
            if (!query.isEmpty()) {
                MaterialButton add = ui.button(getString(
                        R.string.variant_b_dict_empty_filtered_action, query),
                        VariantBUIKit.BUTTON_TONAL);
                LinearLayout.LayoutParams addLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, dp(44f));
                addLp.topMargin = dp(10f);
                add.setOnClickListener(v -> submitDictionaryQuery());
                col.addView(add, addLp);
            }
            empty.addView(col, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            dictListContainer.addView(empty);
            return;
        }
        MaterialCardView card = ui.card();
        LinearLayout list = ui.column();
        list.setPadding(0, dp(4f), 0, dp(4f));
        for (int i = 0; i < items.size(); i++) {
            final String word = items.get(i);
            if (i > 0) ui.addDivider(list, 16f);
            LinearLayout row = ui.row();
            row.setMinimumHeight(dp(60f));
            row.setPadding(dp(16f), dp(6f), dp(8f), dp(6f));
            LinearLayout texts = ui.column();
            texts.setLayoutParams(new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            texts.addView(ui.heading(highlight(word, query, palette.ink, palette.accentText),
                    15f, palette.ink));
            int subRes = dictTab == 1 ? R.string.variant_b_dict_row_blocked
                    : (dictTab == 2 ? R.string.variant_b_dict_row_learned
                    : R.string.variant_b_dict_row_own);
            texts.addView(ui.body(getString(subRes), 11.5f, palette.muted));
            row.addView(texts);
            if (dictTab == 1) {
                MaterialButton unblock = ui.button(getString(R.string.variant_b_dict_action_unblock),
                        VariantBUIKit.BUTTON_TEXT);
                unblock.setMinimumHeight(dp(44f));
                unblock.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
                unblock.setPadding(dp(8f), dp(8f), dp(8f), dp(8f));
                unblock.setOnClickListener(v -> {
                    if (engine.unblockWord(word)) {
                        engine.flushState();
                        trace("dictionary.unblock", "ok=true");
                        notifyService();
                        toast(getString(R.string.variant_b_dict_unblocked, word));
                        refreshDictionaryTabs();
                        refreshDictionaryList();
                    }
                });
                row.addView(unblock);
            } else {
                MaterialButton block = ui.button(getString(R.string.variant_b_dict_action_block),
                        VariantBUIKit.BUTTON_TEXT);
                block.setMinimumHeight(dp(44f));
                block.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
                block.setPadding(dp(6f), dp(8f), dp(6f), dp(8f));
                block.setOnClickListener(v -> blockDictionaryWord(word));
                row.addView(block);
                MaterialButton forget = ui.button(getString(R.string.variant_b_dict_action_forget),
                        VariantBUIKit.BUTTON_DANGER_TEXT);
                forget.setMinimumHeight(dp(44f));
                forget.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
                forget.setPadding(dp(6f), dp(8f), dp(6f), dp(8f));
                forget.setOnClickListener(v -> forgetDictionaryWord(word));
                row.addView(forget);
            }
            list.addView(row);
        }
        card.addView(list, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        dictListContainer.addView(card);
    }

    private void blockDictionaryWord(String word) {
        if (!engine.blockWord(word)) {
            toast(getString(R.string.variant_b_dict_add_failed, word));
            return;
        }
        if (containsWord(engine.userWords(), word)) engine.removeWord(word);
        engine.removeLearnedWord(word);
        engine.flushState();
        trace("dictionary.block", "ok=true");
        notifyService();
        toast(getString(R.string.variant_b_dict_blocked, word));
        refreshDictionaryTabs();
        refreshDictionaryList();
    }

    private void forgetDictionaryWord(String word) {
        boolean ok;
        if (dictTab == 2) ok = engine.removeLearnedWord(word);
        else ok = engine.removeWord(word);
        if (!ok) {
            toast(getString(R.string.variant_b_dict_add_failed, word));
            return;
        }
        engine.flushState();
        trace("dictionary.forget", "ok=true");
        notifyService();
        toast(getString(R.string.variant_b_dict_forgotten, word));
        refreshDictionaryTabs();
        refreshDictionaryList();
    }

    // ---------------------------------------------------------------------
    // QUICK ACTIONS
    // ---------------------------------------------------------------------

    private void resetQuickState() {
        List<String> saved = QuickActionsPrefs.load(this);
        quickActive.clear();
        quickActive.addAll(VariantBQuickModel.active(saved, QuickActionsPrefs.ACTIONS));
        quickHidden.clear();
        quickHidden.addAll(VariantBQuickModel.hidden(quickActive, QuickActionsPrefs.ACTIONS));
    }

    private LinearLayout buildQuick() {
        LinearLayout page = standardPage(R.string.variant_b_quick_title, 0);
        TextView note = ui.body(getString(R.string.variant_b_quick_note), 12.5f, palette.muted);
        content.addView(note);
        quickCountView = ui.heading("", 14.5f, palette.ink);
        LinearLayout.LayoutParams countLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        countLp.topMargin = dp(10f);
        countLp.bottomMargin = dp(8f);
        content.addView(quickCountView, countLp);
        updateQuickCount();

        quickRecycler = new RecyclerView(this);
        quickRecycler.setLayoutManager(new LinearLayoutManager(this));
        quickRecycler.setNestedScrollingEnabled(false);
        quickRecycler.setClipToPadding(false);
        quickAdapter = new QuickActiveAdapter();
        quickRecycler.setAdapter(quickAdapter);
        quickTouchHelper = new ItemTouchHelper(new ItemTouchHelper.SimpleCallback(
                ItemTouchHelper.UP | ItemTouchHelper.DOWN, 0) {
            @Override
            public boolean onMove(@NonNull RecyclerView recyclerView,
                    @NonNull RecyclerView.ViewHolder viewHolder,
                    @NonNull RecyclerView.ViewHolder target) {
                int from = viewHolder.getAdapterPosition();
                int to = target.getAdapterPosition();
                if (from < 0 || to < 0) return false;
                List<String> moved = VariantBQuickModel.move(quickActive, from, to);
                quickActive.clear();
                quickActive.addAll(moved);
                quickAdapter.notifyItemMoved(from, to);
                persistQuick();
                return true;
            }

            @Override
            public void onSwiped(@NonNull RecyclerView.ViewHolder viewHolder, int direction) {
            }

            @Override
            public void onSelectedChanged(RecyclerView.ViewHolder viewHolder, int actionState) {
                super.onSelectedChanged(viewHolder, actionState);
                if (viewHolder != null && actionState == ItemTouchHelper.ACTION_STATE_DRAG) {
                    viewHolder.itemView.setElevation(dp(4f));
                }
            }

            @Override
            public void clearView(@NonNull RecyclerView recyclerView,
                    @NonNull RecyclerView.ViewHolder viewHolder) {
                super.clearView(recyclerView, viewHolder);
                viewHolder.itemView.setElevation(0f);
            }
        });
        quickTouchHelper.attachToRecyclerView(quickRecycler);
        content.addView(quickRecycler, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        quickAdapter.notifyDataSetChanged();

        View divider = new View(this);
        divider.setBackgroundColor(palette.line);
        LinearLayout.LayoutParams dividerLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1f));
        dividerLp.topMargin = dp(18f);
        dividerLp.bottomMargin = dp(10f);
        content.addView(divider, dividerLp);

        addSection(content, getString(R.string.variant_b_quick_hidden_section));
        quickHiddenContainer = ui.column();
        content.addView(quickHiddenContainer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        rebuildQuickHidden();
        return page;
    }

    private void persistQuick() {
        QuickActionsPrefs.save(this, quickActive);
        quickHidden.clear();
        quickHidden.addAll(VariantBQuickModel.hidden(quickActive, QuickActionsPrefs.ACTIONS));
        notifyService();
        trace("quick_actions.change", "enabled=" + quickActive.size());
        updateQuickCount();
    }

    private void updateQuickCount() {
        if (quickCountView == null) return;
        quickCountView.setText(getString(R.string.variant_b_quick_count, quickActive.size(),
                QuickActionsPrefs.ACTIONS.length));
    }

    private void rebuildQuickHidden() {
        if (quickHiddenContainer == null) return;
        quickHiddenContainer.removeAllViews();
        if (quickHidden.isEmpty()) {
            quickHiddenContainer.addView(ui.body(
                    getString(R.string.variant_b_quick_hidden_empty), 12.5f, palette.muted));
            return;
        }
        MaterialCardView card = ui.card(palette.cardSoft, palette.line, 18f);
        LinearLayout list = ui.column();
        list.setPadding(0, dp(4f), 0, dp(4f));
        for (int i = 0; i < quickHidden.size(); i++) {
            final String action = quickHidden.get(i);
            if (i > 0) ui.addDivider(list, 16f);
            LinearLayout row = ui.row();
            row.setMinimumHeight(dp(60f));
            row.setPadding(dp(16f), dp(8f), dp(10f), dp(8f));
            LinearLayout texts = ui.column();
            texts.setLayoutParams(new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            texts.addView(ui.heading(getString(quickLabelRes(action)), 14.5f, palette.ink));
            texts.addView(ui.body(getString(quickSubRes(action)), 12f, palette.muted));
            row.addView(texts);
            MaterialButton restore = ui.button(getString(R.string.variant_b_quick_restore),
                    VariantBUIKit.BUTTON_TONAL);
            restore.setMinimumHeight(dp(44f));
            restore.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
            restore.setPadding(dp(10f), dp(8f), dp(10f), dp(8f));
            restore.setContentDescription(getString(R.string.variant_b_quick_restore_cd,
                    getString(quickLabelRes(action))));
            restore.setOnClickListener(v -> {
                List<String> restored = VariantBQuickModel.restore(quickActive, action,
                        QuickActionsPrefs.ACTIONS);
                quickActive.clear();
                quickActive.addAll(restored);
                persistQuick();
                quickAdapter.notifyItemInserted(quickActive.size() - 1);
                rebuildQuickHidden();
            });
            row.addView(restore);
            list.addView(row);
        }
        card.addView(list, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        quickHiddenContainer.addView(card);
    }

    private int quickLabelRes(String action) {
        switch (action) {
            case "clipboard": return R.string.variant_b_quick_clipboard;
            case "editor": return R.string.variant_b_quick_editor;
            case "launcher": return R.string.variant_b_quick_launcher;
            case "themes": return R.string.variant_b_quick_themes;
            case "settings":
            default: return R.string.variant_b_quick_settings;
        }
    }

    private int quickSubRes(String action) {
        switch (action) {
            case "clipboard": return R.string.variant_b_quick_clipboard_sub;
            case "editor": return R.string.variant_b_quick_editor_sub;
            case "launcher": return R.string.variant_b_quick_launcher_sub;
            case "themes": return R.string.variant_b_quick_themes_sub;
            case "settings":
            default: return R.string.variant_b_quick_settings_sub;
        }
    }

    private final class QuickActiveAdapter extends RecyclerView.Adapter<QuickHolder> {
        @NonNull
        @Override
        public QuickHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            MaterialCardView card = ui.card();
            LinearLayout row = ui.row();
            row.setMinimumHeight(dp(64f));
            row.setPadding(dp(4f), dp(8f), dp(8f), dp(8f));
            ImageView drag = iconView(R.drawable.variant_b_ic_drag, 24, palette.muted);
            drag.setPadding(dp(12f), 0, dp(12f), 0);
            drag.setLayoutParams(new LinearLayout.LayoutParams(dp(48f), dp(48f)));
            row.addView(drag);
            LinearLayout texts = ui.column();
            texts.setLayoutParams(new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView title = ui.heading("", 15f, palette.ink);
            TextView sub = ui.body("", 12f, palette.muted);
            texts.addView(title);
            texts.addView(sub);
            row.addView(texts);
            MaterialButton hide = ui.button(getString(R.string.variant_b_quick_hide),
                    VariantBUIKit.BUTTON_TEXT);
            hide.setMinimumHeight(dp(44f));
            hide.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
            hide.setPadding(dp(8f), dp(8f), dp(8f), dp(8f));
            row.addView(hide);
            card.addView(row, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            return new QuickHolder(card, drag, title, sub, hide);
        }

        @Override
        public void onBindViewHolder(@NonNull QuickHolder holder, int position) {
            final String action = quickActive.get(position);
            String title = getString(quickLabelRes(action));
            holder.title.setText(title);
            holder.sub.setText(getString(quickSubRes(action)));
            holder.hide.setText(R.string.variant_b_quick_hide);
            holder.hide.setContentDescription(getString(R.string.variant_b_quick_hide_cd, title));
            holder.hide.setOnClickListener(v -> {
                int pos = holder.getAdapterPosition();
                if (pos < 0 || pos >= quickActive.size()) return;
                String removed = quickActive.remove(pos);
                persistQuick();
                quickAdapter.notifyItemRemoved(pos);
                rebuildQuickHidden();
            });
            holder.drag.setContentDescription(getString(R.string.variant_b_quick_drag_cd, title));
            holder.drag.setOnTouchListener((v, event) -> {
                if (event.getActionMasked() == android.view.MotionEvent.ACTION_DOWN
                        && quickTouchHelper != null) {
                    quickTouchHelper.startDrag(holder);
                }
                return false;
            });
            holder.card.setContentDescription(title + ", " + holder.sub.getText());
            RecyclerView.LayoutParams lp = (RecyclerView.LayoutParams) holder.itemView.getLayoutParams();
            if (lp == null) lp = new RecyclerView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(8f);
            holder.itemView.setLayoutParams(lp);
        }

        @Override
        public int getItemCount() {
            return quickActive.size();
        }
    }

    private static final class QuickHolder extends RecyclerView.ViewHolder {
        final MaterialCardView card;
        final ImageView drag;
        final TextView title;
        final TextView sub;
        final MaterialButton hide;

        QuickHolder(MaterialCardView card, ImageView drag, TextView title, TextView sub,
                MaterialButton hide) {
            super(card);
            this.card = card;
            this.drag = drag;
            this.title = title;
            this.sub = sub;
            this.hide = hide;
        }
    }

    // ---------------------------------------------------------------------
    // HELP
    // ---------------------------------------------------------------------

    private LinearLayout buildHelp() {
        LinearLayout page = standardPage(R.string.variant_b_help_title, 0);
        int[] questions = {R.string.variant_b_help_q1, R.string.variant_b_help_q2,
                R.string.variant_b_help_q3, R.string.variant_b_help_q4,
                R.string.variant_b_help_q5, R.string.variant_b_help_q6,
                R.string.variant_b_help_q7};
        int[] answers = {R.string.variant_b_help_a1, R.string.variant_b_help_a2,
                R.string.variant_b_help_a3, R.string.variant_b_help_a4,
                R.string.variant_b_help_a5, R.string.variant_b_help_a6,
                R.string.variant_b_help_a7};
        for (int i = 0; i < questions.length; i++) {
            final String key = "q" + i;
            MaterialCardView card = ui.card();
            card.setClickable(true);
            card.setFocusable(true);
            card.setRippleColor(ColorStateList.valueOf(palette.withAlpha(palette.ink, 0x16)));
            LinearLayout col = ui.column();
            col.setPadding(dp(14f), dp(10f), dp(14f), dp(10f));
            LinearLayout head = ui.row();
            head.setMinimumHeight(dp(44f));
            head.addView(ui.heading(getString(questions[i]), 14.5f, palette.ink),
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            final ImageView chev = iconView(R.drawable.variant_b_ic_chevron, 20, palette.muted);
            head.addView(chev);
            col.addView(head);
            final TextView answer = ui.body(getString(answers[i]), 13f, palette.muted);
            answer.setLineSpacing(0f, 1.18f);
            LinearLayout.LayoutParams answerLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            answerLp.topMargin = dp(6f);
            boolean open = Boolean.TRUE.equals(helpOpen.get(key));
            answer.setVisibility(open ? View.VISIBLE : View.GONE);
            chev.setRotation(open ? 90f : 0f);
            col.addView(answer, answerLp);
            card.addView(col, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            card.setOnClickListener(v -> {
                boolean nowOpen = !Boolean.TRUE.equals(helpOpen.get(key));
                helpOpen.put(key, nowOpen);
                answer.setVisibility(nowOpen ? View.VISIBLE : View.GONE);
                chev.animate().rotation(nowOpen ? 90f : 0f).setDuration(150L).start();
            });
            addCard(content, card, i == 0 ? 6f : 8f);
        }
        addSection(content, getString(R.string.variant_b_help_links_title));
        MaterialCardView links = ui.card();
        LinearLayout list = ui.column();
        list.setPadding(0, dp(4f), 0, dp(4f));
        addHomeRow(list, R.string.variant_b_help_link_typing,
                R.string.variant_b_task_typing_sub, null, true,
                () -> navigate(Screen.TUNING, null));
        ui.addDivider(list, 16f);
        addHomeRow(list, R.string.variant_b_help_link_appearance,
                R.string.variant_b_task_appearance_sub, null, true,
                () -> navigate(Screen.APPEARANCE, null));
        ui.addDivider(list, 16f);
        addHomeRow(list, R.string.variant_b_help_link_about,
                R.string.variant_b_task_about_sub, null, true,
                () -> navigate(Screen.ABOUT, null));
        links.addView(list, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, links, 0f);
        return page;
    }

    // ---------------------------------------------------------------------
    // ABOUT
    // ---------------------------------------------------------------------

    private LinearLayout buildAbout() {
        LinearLayout page = standardPage(R.string.variant_b_about_title, 0);
        MaterialCardView intro = ui.card();
        LinearLayout col = ui.column();
        col.setPadding(dp(16f), dp(16f), dp(16f), dp(16f));
        LinearLayout brandRow = ui.row();
        FrameLayout logo = new FrameLayout(this);
        logo.setBackground(ui.rounded(palette.accent, 14f));
        TextView logoText = ui.heading("bk", 17f, palette.onAccent);
        logo.addView(logoText, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER));
        brandRow.addView(logo, new LinearLayout.LayoutParams(dp(44f), dp(44f)));
        LinearLayout.LayoutParams brandLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        brandLp.leftMargin = dp(10f);
        brandRow.addView(ui.heading("betterkb", 21f, palette.ink), brandLp);
        col.addView(brandRow);
        TextView introText = ui.body(getString(R.string.variant_b_about_intro), 13.5f,
                palette.muted);
        introText.setLineSpacing(0f, 1.18f);
        LinearLayout.LayoutParams introLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        introLp.topMargin = dp(12f);
        col.addView(introText, introLp);
        intro.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, intro, 6f);

        addSection(content, getString(R.string.variant_b_about_title));
        MaterialCardView facts = ui.card();
        LinearLayout factsCol = ui.column();
        factsCol.setPadding(0, dp(4f), 0, dp(4f));
        String lang = "en".equalsIgnoreCase(engine.lang())
                ? getString(R.string.variant_b_lang_en) : getString(R.string.variant_b_lang_ru);
        addFactRow(factsCol, R.string.variant_b_about_fact_version, BuildConfig.VERSION_NAME);
        ui.addDivider(factsCol, 16f);
        addFactRow(factsCol, R.string.variant_b_about_fact_language, lang);
        ui.addDivider(factsCol, 16f);
        addFactRow(factsCol, R.string.variant_b_about_fact_themes,
                String.valueOf(engine.themes().size()));
        ui.addDivider(factsCol, 16f);
        addFactRow(factsCol, R.string.variant_b_about_fact_licenses,
                String.valueOf(LicenseCatalog.allDocuments().size()));
        facts.addView(factsCol, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, facts, 0f);

        addSection(content, getString(R.string.variant_b_about_section_features));
        MaterialCardView features = ui.card();
        LinearLayout featCol = ui.column();
        featCol.setPadding(0, dp(4f), 0, dp(4f));
        addFeatureRow(featCol, R.string.variant_b_about_feature_local,
                R.string.variant_b_about_feature_local_sub);
        ui.addDivider(featCol, 16f);
        addFeatureRow(featCol, R.string.variant_b_about_feature_open,
                R.string.variant_b_about_feature_open_sub);
        ui.addDivider(featCol, 16f);
        addFeatureRow(featCol, R.string.variant_b_about_feature_offline,
                R.string.variant_b_about_feature_offline_sub);
        features.addView(featCol, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, features, 0f);

        MaterialButton licenses = ui.button(getString(R.string.variant_b_about_open_licenses),
                VariantBUIKit.BUTTON_PRIMARY);
        licenses.setOnClickListener(v -> {
            trace("about.licenses.open", "");
            startActivity(new Intent(this, LicenseActivity.class));
        });
        LinearLayout.LayoutParams licLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(50f));
        licLp.topMargin = dp(18f);
        content.addView(licenses, licLp);
        MaterialButton help = ui.button(getString(R.string.variant_b_about_open_help),
                VariantBUIKit.BUTTON_OUTLINED);
        help.setOnClickListener(v -> navigate(Screen.HELP, null));
        LinearLayout.LayoutParams helpLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(50f));
        helpLp.topMargin = dp(10f);
        content.addView(help, helpLp);
        return page;
    }

    private void addFactRow(LinearLayout parent, int labelRes, String value) {
        LinearLayout row = ui.row();
        row.setMinimumHeight(dp(52f));
        row.setPadding(dp(16f), dp(10f), dp(16f), dp(10f));
        row.addView(ui.body(getString(labelRes), 14f, palette.muted),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(ui.heading(value, 14f, palette.ink));
        parent.addView(row);
    }

    private void addFeatureRow(LinearLayout parent, int titleRes, int subRes) {
        LinearLayout col = ui.column();
        col.setPadding(dp(16f), dp(10f), dp(16f), dp(10f));
        col.addView(ui.heading(getString(titleRes), 14.5f, palette.ink));
        TextView sub = ui.body(getString(subRes), 12.5f, palette.muted);
        sub.setLineSpacing(0f, 1.15f);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = dp(2f);
        col.addView(sub, subLp);
        parent.addView(col);
    }

    // ---------------------------------------------------------------------
    // DEVELOPER
    // ---------------------------------------------------------------------

    private LinearLayout buildDeveloper() {
        LinearLayout page = standardPage(R.string.variant_b_dev_title_long, 0);
        if (toolbar != null) {
            toolbar.setSubtitle(getString(R.string.variant_b_dev_sub_long));
            toolbar.setSubtitleTextColor(palette.muted);
            toolbar.setSubtitleTextAppearance(this, R.style.variant_b_toolbar_subtitle);
        }

        LinearLayout intro = ui.column();
        intro.setPadding(dp(16f), dp(14f), dp(16f), dp(14f));
        intro.setBackground(ui.dashed(palette.cardSoft, palette.lineStrong, 18f));
        TextView introText = ui.body(getString(R.string.variant_b_dev_intro), 13f, palette.muted);
        introText.setLineSpacing(0f, 1.18f);
        intro.addView(introText);
        addCard(content, intro, 6f);

        addSection(content, getString(R.string.variant_b_dev_profile_section));
        String requested = DataProfile.persistedRequested(this);
        int profileIndex = DataProfile.PRIVATE.equals(requested) ? 1 : 0;
        VariantBUIKit.Segment profileSegment = ui.segment(new String[]{
                getString(R.string.variant_b_dev_profile_public),
                getString(R.string.variant_b_dev_profile_private)}, profileIndex,
                index -> switchProfile(index == 1 ? DataProfile.PRIVATE : DataProfile.PUBLIC));
        content.addView(profileSegment, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        anchor("profile", profileSegment);

        DataProfile.Resolution resolution = EngineHolder.activeResolution(this);
        MaterialCardView descCard = ui.card(palette.cardSoft, palette.line, 18f);
        LinearLayout descCol = ui.column();
        descCol.setPadding(dp(16f), dp(14f), dp(16f), dp(14f));
        descCol.addView(ui.body(getString(resolution.isPrivate()
                ? R.string.variant_b_dev_profile_private_desc
                : R.string.variant_b_dev_profile_public_desc), 13f, palette.ink));
        TextView status = ui.body(profileSummary(resolution), 12f, palette.muted);
        LinearLayout.LayoutParams statusLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        statusLp.topMargin = dp(6f);
        descCol.addView(status, statusLp);
        descCard.addView(descCol, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, descCard, 10f);

        addSection(content, getString(R.string.variant_b_dev_diagnostics_section));
        MaterialCardView share = ui.clickableCard(palette.inverseBg, palette.line, 20f,
                v -> openShareSheet());
        share.setRippleColor(ColorStateList.valueOf(
                palette.withAlpha(palette.inverseInk, 0x22)));
        LinearLayout shareRow = ui.row();
        shareRow.setPadding(dp(14f), dp(14f), dp(12f), dp(14f));
        shareRow.setMinimumHeight(dp(72f));
        FrameLayout shareIcon = new FrameLayout(this);
        shareIcon.setBackground(ui.circle(palette.inverseAccent, 0, 0));
        ImageView upload = new ImageView(this);
        upload.setImageResource(R.drawable.variant_b_ic_upload);
        upload.setImageTintList(ColorStateList.valueOf(palette.inverseBg));
        upload.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        shareIcon.addView(upload, new FrameLayout.LayoutParams(dp(21f), dp(21f), Gravity.CENTER));
        shareRow.addView(shareIcon, new LinearLayout.LayoutParams(dp(42f), dp(42f)));
        LinearLayout shareTexts = ui.column();
        LinearLayout.LayoutParams shareTextLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        shareTextLp.leftMargin = dp(12f);
        shareRow.addView(shareTexts, shareTextLp);
        shareTexts.addView(ui.heading(getString(R.string.variant_b_dev_share_title), 15.5f,
                palette.inverseInk));
        shareTexts.addView(ui.body(getString(R.string.variant_b_dev_share_sub), 12f,
                palette.inverseMuted));
        shareRow.addView(iconView(R.drawable.variant_b_ic_chevron, 20, palette.inverseInk));
        share.addView(shareRow, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, share, 0f);
        anchor("share_logs", share);

        addSection(content, getString(R.string.variant_b_dev_gestures_section));
        MaterialCardView gestures = ui.card();
        LinearLayout gesturesCol = ui.column();
        gesturesCol.setPadding(0, dp(4f), 0, dp(4f));
        addEngineSwitch(gesturesCol, "record_gestures",
                R.string.variant_b_dev_record_gestures,
                R.string.variant_b_dev_record_gestures_sub, false, false, true);
        gestures.addView(gesturesCol, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, gestures, 0f);
        return page;
    }

    private void openShareSheet() {
        if (engine == null || !engine.isOpen()) return;
        if (activeSheet != null) {
            try {
                activeSheet.dismiss();
            } catch (RuntimeException ignored) {
            }
            activeSheet = null;
        }
        activeSheet = VariantBShareSheet.show(this, engine, palette);
    }

    private String profileLabel(String profile) {
        if (DataProfile.PRIVATE.equals(profile)) {
            return getString(R.string.variant_b_dev_profile_private_label);
        }
        return getString(R.string.variant_b_dev_profile_public_label);
    }

    private String sourceLabel(String source) {
        if (DataProfile.SOURCE_PREF.equals(source)) {
            return getString(R.string.variant_b_dev_source_pref);
        }
        if (DataProfile.SOURCE_DEFAULT.equals(source)) {
            return getString(R.string.variant_b_dev_source_default);
        }
        if (DataProfile.SOURCE_INTENT.equals(source)) {
            return getString(R.string.variant_b_dev_source_intent);
        }
        if (DataProfile.SOURCE_ENV.equals(source)) {
            return getString(R.string.variant_b_dev_source_env);
        }
        if (DataProfile.SOURCE_RELEASE.equals(source)) {
            return getString(R.string.variant_b_dev_source_release);
        }
        return source == null ? "" : source;
    }

    private String profileSummary(DataProfile.Resolution res) {
        if (res == null) return "";
        if (res.fallback) {
            String reason = res.detail == null || res.detail.isEmpty()
                    ? res.reason : res.reason + " " + res.detail;
            return getString(R.string.variant_b_dev_profile_fallback,
                    profileLabel(res.active), profileLabel(res.requested), reason);
        }
        return getString(R.string.variant_b_dev_profile_status,
                profileLabel(res.active), sourceLabel(res.source));
    }

    private void switchProfile(String requested) {
        saveScroll();
        releaseKeyboard();
        engine = null;
        DataProfile.Resolution target = EngineHolder.switchProfile(this, requested);
        BetterKbService.notifyProfileChanged();
        trace("profile.switch", "requested=" + requested + " active=" + target.active
                + " fallback=" + target.fallback);
        toast(profileSummary(target));
        showLoading();
        EngineHolder.whenReady(this, e -> {
            if (isFinishing() || isDestroyed()) return;
            if (e != null && e.isOpen()) {
                engine = e;
                syncStoredTheme();
            }
            render();
        });
    }

    // ---------------------------------------------------------------------
    // Confirm dialog
    // ---------------------------------------------------------------------

    private void showConfirmDialog(String title, String message, String positive,
            boolean danger, Runnable onConfirm) {
        if (isFinishing() || isDestroyed()) return;
        final AlertDialog[] dialogRef = new AlertDialog[1];
        LinearLayout wrapper = ui.column();
        wrapper.setPadding(dp(20f), dp(20f), dp(20f), dp(20f));
        LinearLayout card = ui.column();
        card.setPadding(dp(20f), dp(20f), dp(20f), dp(20f));
        card.setBackground(ui.roundedStroke(palette.card, palette.line, 1f, 24f));
        card.addView(ui.heading(title, 19f, palette.ink));
        TextView body = ui.body(message, 13.5f, palette.muted);
        body.setLineSpacing(0f, 1.18f);
        LinearLayout.LayoutParams bodyLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bodyLp.topMargin = dp(8f);
        card.addView(body, bodyLp);
        LinearLayout buttons = ui.row();
        LinearLayout.LayoutParams buttonsLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        buttonsLp.topMargin = dp(16f);
        MaterialButton cancel = ui.button(getString(R.string.variant_b_confirm_cancel),
                VariantBUIKit.BUTTON_OUTLINED);
        LinearLayout.LayoutParams cancelLp = new LinearLayout.LayoutParams(0, dp(48f), 1f);
        cancelLp.rightMargin = dp(8f);
        cancel.setOnClickListener(v -> {
            if (dialogRef[0] != null) dialogRef[0].dismiss();
        });
        buttons.addView(cancel, cancelLp);
        MaterialButton ok = ui.button(positive, danger ? VariantBUIKit.BUTTON_DANGER
                : VariantBUIKit.BUTTON_PRIMARY);
        ok.setOnClickListener(v -> {
            if (dialogRef[0] != null) dialogRef[0].dismiss();
            onConfirm.run();
        });
        buttons.addView(ok, new LinearLayout.LayoutParams(0, dp(48f), 1f));
        card.addView(buttons, buttonsLp);
        wrapper.addView(card, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        AlertDialog dialog = new MaterialAlertDialogBuilder(this).setView(wrapper).create();
        dialogRef[0] = dialog;
        dialog.show();
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
        }
    }

    // ---------------------------------------------------------------------
    // SEARCH INDEX
    // ---------------------------------------------------------------------

    private static final class SearchEntry {
        final String title;
        final String subtitle;
        final String haystack;
        final Screen screen;
        final String anchor;

        SearchEntry(String title, String subtitle, String haystack, Screen screen, String anchor) {
            this.title = title;
            this.subtitle = subtitle;
            this.haystack = haystack.toLowerCase(Locale.ROOT);
            this.screen = screen;
            this.anchor = anchor;
        }
    }

    private void addSearchScreen(List<SearchEntry> out, int titleRes, int subRes, Screen screen,
            int aliasRes) {
        String title = getString(titleRes);
        String sub = getString(subRes);
        out.add(new SearchEntry(title, sub, title + " " + sub + " " + getString(aliasRes),
                screen, null));
    }

    private void addSearchSetting(List<SearchEntry> out, String title, String section,
            String keywords, Screen screen, String anchor) {
        out.add(new SearchEntry(title, section, title + " " + section + " " + keywords,
                screen, anchor));
    }

    private List<SearchEntry> allSearchEntries() {
        List<SearchEntry> out = new ArrayList<>();
        addSearchScreen(out, R.string.variant_b_task_typing_title,
                R.string.variant_b_task_typing_sub, Screen.TUNING,
                R.string.variant_b_search_alias_typing);
        addSearchScreen(out, R.string.variant_b_task_appearance_title,
                R.string.variant_b_task_appearance_sub, Screen.APPEARANCE,
                R.string.variant_b_search_alias_appearance);
        addSearchScreen(out, R.string.variant_b_task_sound_title,
                R.string.variant_b_task_sound_sub, Screen.SOUND,
                R.string.variant_b_search_alias_sound);
        addSearchScreen(out, R.string.variant_b_task_language_title,
                R.string.variant_b_task_language_sub, Screen.LANGUAGE,
                R.string.variant_b_search_alias_language);
        addSearchScreen(out, R.string.variant_b_task_gestures_title,
                R.string.variant_b_task_gestures_sub, Screen.GESTURES,
                R.string.variant_b_search_alias_gestures);
        addSearchScreen(out, R.string.variant_b_task_dictionary_title,
                R.string.variant_b_task_dictionary_sub, Screen.DICTIONARY,
                R.string.variant_b_search_alias_dictionary);
        addSearchScreen(out, R.string.variant_b_task_quick_title,
                R.string.variant_b_task_quick_sub, Screen.QUICK,
                R.string.variant_b_search_alias_quick);
        addSearchScreen(out, R.string.variant_b_task_help_title,
                R.string.variant_b_task_help_sub, Screen.HELP,
                R.string.variant_b_search_alias_help);
        addSearchScreen(out, R.string.variant_b_task_about_title,
                R.string.variant_b_task_about_sub, Screen.ABOUT,
                R.string.variant_b_search_alias_about);
        addSearchScreen(out, R.string.variant_b_dev_title,
                R.string.variant_b_dev_sub, Screen.DEVELOPER,
                R.string.variant_b_search_alias_developer);

        String typingSection = getString(R.string.variant_b_task_typing_title);
        String typingAlias = getString(R.string.variant_b_search_alias_typing);
        addSearchSetting(out, getString(R.string.variant_b_preset_strict), typingSection,
                typingAlias, Screen.TUNING, "presets");
        addSearchSetting(out, getString(R.string.variant_b_toggle_auto_correct),
                typingSection, typingAlias + " автокоррекция", Screen.TUNING,
                "toggle:auto_correct");
        addSearchSetting(out, getString(R.string.variant_b_toggle_autocorrect_after_punctuation),
                typingSection, typingAlias + " знак пунктуация", Screen.TUNING,
                "toggle:autocorrect_after_punctuation");
        addSearchSetting(out, getString(R.string.variant_b_toggle_smart_space), typingSection,
                typingAlias + " пробел", Screen.TUNING, "toggle:smart_space");
        addSearchSetting(out, getString(R.string.variant_b_toggle_doubleSpaceTapAddsPunctuation),
                typingSection, typingAlias + " точка", Screen.TUNING,
                "toggle:doubleSpaceTapAddsPunctuation");
        addSearchSetting(out, getString(R.string.variant_b_toggle_auto_learn), typingSection,
                typingAlias + " обучение", Screen.TUNING, "toggle:auto_learn");
        addSearchSetting(out, getString(R.string.variant_b_toggle_next_word_predictions),
                typingSection, typingAlias + " следующее слово", Screen.TUNING,
                "toggle:next_word_predictions");
        addSearchSetting(out, getString(R.string.variant_b_toggle_emoji_suggestions),
                typingSection, typingAlias + " эмодзи", Screen.TUNING,
                "toggle:emoji_suggestions");
        addSearchSetting(out, getString(R.string.variant_b_toggle_autoCapsBox), typingSection,
                typingAlias + " заглавная регистр", Screen.TUNING, "toggle:autoCapsBox");
        addSearchSetting(out, getString(R.string.variant_b_toggle_context_model), typingSection,
                typingAlias + " контекст", Screen.TUNING, "toggle:context_model");
        addSearchSetting(out, getString(R.string.variant_b_toggle_auto_yo), typingSection,
                typingAlias + " ё", Screen.TUNING, "toggle:auto_yo");
        addSearchSetting(out, getString(R.string.variant_b_toggle_incognito), typingSection,
                typingAlias + " приватность", Screen.TUNING, "toggle:incognito");
        addSearchSetting(out, getString(R.string.variant_b_tuning_primary_title), typingSection,
                typingAlias + " точная настройка калибровка", Screen.TUNING,
                "screen:tuning_advanced");
        addSearchSetting(out, getString(R.string.variant_b_tuner_title), typingSection,
                typingAlias + " адаптивный тюнер", Screen.TUNING, "screen:tuner");

        String lookSection = getString(R.string.variant_b_task_appearance_title);
        String lookAlias = getString(R.string.variant_b_search_alias_appearance);
        addSearchSetting(out, getString(R.string.variant_b_theme_section), lookSection,
                lookAlias, Screen.APPEARANCE, "control:theme");
        addSearchSetting(out, getString(R.string.variant_b_size_title), lookSection,
                lookAlias, Screen.APPEARANCE, "control:size");
        addSearchSetting(out, getString(R.string.variant_b_text_size_title), lookSection,
                lookAlias, Screen.APPEARANCE, "control:text_size");
        addSearchSetting(out, getString(R.string.variant_b_font_title), lookSection,
                lookAlias, Screen.APPEARANCE, "control:font");
        addSearchSetting(out, getString(R.string.variant_b_keys_transparent), lookSection,
                lookAlias, Screen.APPEARANCE, "toggle:transparent_keys");
        addSearchSetting(out, getString(R.string.variant_b_keys_boxed), lookSection,
                lookAlias, Screen.APPEARANCE, "toggle:boxed_keys");
        addSearchSetting(out, getString(R.string.variant_b_keys_hints), lookSection,
                lookAlias + " цифры символы", Screen.APPEARANCE, "toggle:key_hints");
        addSearchSetting(out, getString(R.string.variant_b_keys_icon_style), lookSection,
                lookAlias + " значки иконки", Screen.APPEARANCE, "control:icon_style");

        String soundSection = getString(R.string.variant_b_task_sound_title);
        String soundAlias = getString(R.string.variant_b_search_alias_sound);
        addSearchSetting(out, getString(R.string.variant_b_sound_enabled), soundSection,
                soundAlias, Screen.SOUND, "toggle:sound");
        addSearchSetting(out, getString(R.string.variant_b_sound_volume), soundSection,
                soundAlias, Screen.SOUND, "slider:volume");
        addSearchSetting(out, getString(R.string.variant_b_vibrate_enabled), soundSection,
                soundAlias, Screen.SOUND, "toggle:vibrate");
        addSearchSetting(out, getString(R.string.variant_b_haptic_ticks), soundSection,
                soundAlias, Screen.SOUND, "toggle:haptic_ticks");
        addSearchSetting(out, getString(R.string.variant_b_sound_test_title), soundSection,
                soundAlias + " проверка тест", Screen.SOUND, "sound:test");

        String langSection = getString(R.string.variant_b_task_language_title);
        String langAlias = getString(R.string.variant_b_search_alias_language);
        addSearchSetting(out, getString(R.string.variant_b_lang_ru), langSection,
                langAlias + " русский ru", Screen.LANGUAGE, "lang:list");
        addSearchSetting(out, getString(R.string.variant_b_lang_en), langSection,
                langAlias + " english en", Screen.LANGUAGE, "lang:list");
        addSearchSetting(out, getString(R.string.variant_b_phonetic), langSection,
                langAlias + " фонетика", Screen.LANGUAGE, "toggle:phonetic");
        addSearchSetting(out, getString(R.string.variant_b_one_handed), langSection,
                langAlias + " рука", Screen.LANGUAGE, "control:one_handed");
        addSearchSetting(out, getString(R.string.variant_b_space_label), langSection,
                langAlias + " пробел", Screen.LANGUAGE, "control:space_label");

        String gesturesSection = getString(R.string.variant_b_task_gestures_title);
        String gesturesAlias = getString(R.string.variant_b_search_alias_gestures);
        addSearchSetting(out, getString(R.string.variant_b_gesture_swipe_typing),
                gesturesSection, gesturesAlias + " свайп набор", Screen.GESTURES,
                "toggle:swipe_typing");
        addSearchSetting(out, getString(R.string.variant_b_gesture_swipe_left),
                gesturesSection, gesturesAlias + " влево удалить", Screen.GESTURES,
                "toggle:swipeLeft");
        addSearchSetting(out, getString(R.string.variant_b_gesture_swipe_right),
                gesturesSection, gesturesAlias + " вправо пробел", Screen.GESTURES,
                "toggle:swipeRightToAddSpace");
        addSearchSetting(out, getString(R.string.variant_b_gesture_hold_delete),
                gesturesSection, gesturesAlias + " удержание", Screen.GESTURES,
                "toggle:holdSwipeDelete");
        addSearchSetting(out, getString(R.string.variant_b_gesture_slide_modifiers),
                gesturesSection, gesturesAlias + " модификатор shift", Screen.GESTURES,
                "toggle:slide_modifiers");

        String dictSection = getString(R.string.variant_b_task_dictionary_title);
        String dictAlias = getString(R.string.variant_b_search_alias_dictionary);
        addSearchSetting(out, getString(R.string.variant_b_dict_search_hint), dictSection,
                dictAlias, Screen.DICTIONARY, "dict:search");
        addSearchSetting(out, getString(R.string.variant_b_dict_open_full), dictSection,
                dictAlias + " экспорт импорт", Screen.DICTIONARY, "dict:full");
        addSearchSetting(out, getString(R.string.variant_b_dev_share_title),
                getString(R.string.variant_b_dev_title),
                getString(R.string.variant_b_search_alias_developer) + " telegram логи",
                Screen.DEVELOPER, "share_logs");
        addSearchSetting(out, getString(R.string.variant_b_dev_profile_section),
                getString(R.string.variant_b_dev_title),
                getString(R.string.variant_b_search_alias_developer) + " профиль public private",
                Screen.DEVELOPER, "profile");
        addSearchSetting(out, getString(R.string.variant_b_dev_record_gestures),
                getString(R.string.variant_b_dev_title),
                getString(R.string.variant_b_search_alias_developer) + " жесты запись",
                Screen.DEVELOPER, "toggle:record_gestures");
        return out;
    }

    private List<SearchEntry> findSearchResults(String query) {
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        if (q.isEmpty()) return Collections.emptyList();
        List<SearchEntry> out = new ArrayList<>();
        for (SearchEntry entry : allSearchEntries()) {
            if (entry.haystack.contains(q)) out.add(entry);
        }
        return out;
    }
}
