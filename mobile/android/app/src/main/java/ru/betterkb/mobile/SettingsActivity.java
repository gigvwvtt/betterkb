package ru.betterkb.mobile;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.database.ContentObserver;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.media.ToneGenerator;
import android.net.Uri;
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
import android.text.util.Linkify;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.Window;
import android.view.ViewTreeObserver;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodInfo;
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
import com.google.android.material.progressindicator.CircularProgressIndicator;
import com.google.android.material.radiobutton.MaterialRadioButton;
import com.google.android.material.slider.Slider;
import com.google.android.material.tabs.TabLayout;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import ru.betterkb.mobile.engine.DataProfile;
import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.engine.EngineHolder;
import ru.betterkb.mobile.logging.DebugLog;
import ru.betterkb.mobile.logging.DebugMetrics;
import ru.betterkb.mobile.settings.AutocorrectFeatureSettings;
import ru.betterkb.mobile.settings.HapticSettings;
import ru.betterkb.mobile.settings.LicenseCatalog;
import ru.betterkb.mobile.settings.QuickActionsPrefs;
import ru.betterkb.mobile.settings.TunerStatus;
import ru.betterkb.mobile.settings.TuningParam;
import ru.betterkb.mobile.settings.TuningSettings;
import ru.betterkb.mobile.settings.variant.VariantFinalDictionary;
import ru.betterkb.mobile.settings.variant.VariantFinalMiniKeyboard;
import ru.betterkb.mobile.settings.variant.VariantFinalPalette;
import ru.betterkb.mobile.settings.variant.VariantFinalQuickModel;
import ru.betterkb.mobile.settings.variant.VariantFinalReadiness;
import ru.betterkb.mobile.settings.variant.VariantFinalSearch;
import ru.betterkb.mobile.settings.variant.VariantFinalShareSheet;
import ru.betterkb.mobile.settings.variant.VariantFinalThemeState;
import ru.betterkb.mobile.settings.variant.VariantFinalTuningModel;
import ru.betterkb.mobile.settings.variant.VariantFinalUIKit;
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

/** Native Material3 settings screen backed by the live engine and keyboard theme. */
public class SettingsActivity extends AppCompatActivity {
    private enum Screen {
        HOME, APPEARANCE, PREVIEW, TEXT, PRECISION, SOUND, LANGUAGE, GESTURES,
        DICTIONARY, QUICK, HELP, ABOUT, LICENSES, LICENSE_TEXT, DEVELOPER
    }

    private static final String UI_PREFS = "betterkb_ui";
    private static final String TAG = "betterkb.final";
    private static final String STATE_STACK = "variant_final_stack";
    private static final String STATE_HOME_TEXT = "variant_final_home_text";
    private static final String STATE_DICT_TAB = "variant_final_dict_tab";
    private static final String STATE_DICT_QUERY = "variant_final_dict_query";
    private static final String STATE_HOME_TESTED = "variant_final_home_tested";
    private static final String STATE_LICENSE_ASSET = "variant_final_license_asset";
    private static final String STATE_LICENSE_TITLE = "variant_final_license_title";
    private static final long ANIM_FAST_MS = 160L;
    private static final long ANIM_PAGE_MS = 180L;
    private static final long ANIM_CARD_MS = 220L;
    private static final long ANIM_EXPAND_MS = 200L;
    private static final long HOME_COLLAPSE_DELAY_MS = 1300L;
    private static final int SWIPE_TAB_DP = 56;
    private static final String PREF_PALETTE_PREFIX = "variant_final_palette_";

    private SharedPreferences prefs;
    private Engine engine;
    private FrameLayout root;
    private MaterialToolbar toolbar;
    private NestedScrollView scrollView;
    private LinearLayout content;
    private VariantFinalPalette palette;
    private VariantFinalUIKit ui;
    private KeyboardView keyboardView;
    private BottomSheetDialog activeSheet;

    private final List<Screen> backStack = new ArrayList<>();
    private final Map<String, Integer> savedScroll = new HashMap<>();
    private final Map<String, View> anchors = new HashMap<>();
    private final Map<String, Boolean> paramGroupOpen = new HashMap<>();
    private final Map<String, Boolean> helpOpen = new HashMap<>();
    private String renderedScreen;
    private String pendingAnchor;
    private boolean engineFailed;
    private boolean hasRendered;
    private boolean firstResume = true;
    private int navDirection = 0;
    private boolean pendingPaletteFade = false;
    private boolean homeTested;
    private boolean homeHasText;
    private String homeTestText = "";
    private String homeSearchQuery = "";
    private LinearLayout homeNormalContainer;
    private LinearLayout homeResultsContainer;
    private MaterialCardView homeChecklistCard;
    private boolean homeChecklistCollapsed;
    private LinearLayout homeWarningLine;
    private TextView homeWarningText;
    private EditText homeTestField;
    private TextView homeStep3Badge;
    private int homeNormalScrollY;
    private boolean homeShowingResults;
    private boolean homeChecklistAnimating;
    private boolean homeEnabledCheck;
    private boolean homeSelectedCheck;
    private boolean homeWarningShown;
    private TextView homeStep3Sub;
    private TextView homeStep1Badge;
    private TextView homeStep1Sub;
    private TextView homeStep2Badge;
    private TextView homeStep2Sub;
    private ContentObserver imeObserver;
    private FrameLayout blockingOverlay;
    private boolean profileSwitching;
    private DataProfile.Resolution lastProfileSwitchResolution;
    private String lastProfileSwitchRequested = "";
    private String lastProfileSwitchSummary;
    private FrameLayout appearanceKeyboardFrame;
    private ValueAnimator appearanceHeightAnimator;
    private int appearanceKeyboardFrameHeight;
    private AudioTrack activeTestBeep;
    private ToneGenerator activeTestTone;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private Runnable homeCollapseRunnable;
    private View quickDropZone;
    private MaterialCardView quickDropZoneCard;
    private View quickDragOverlay;
    private MaterialCardView quickDragOriginalCard;
    private String quickDraggingAction;
    private int quickDragFromIndex = -1;
    private int quickDragTargetIndex = -1;
    private float quickDragStartRawY;
    private boolean quickDropHover;
    private DictSwipeLayout dictSwipeHost;
    private FrameLayout dictContentHost;
    private int dictDragStartTab;
    private float dictDragWidth;
    private boolean dictDragging;
    private String licenseAsset = "";
    private String licenseTitle = "";
    private final Map<View, ValueAnimator> viewAnimators = new HashMap<>();
    private int dictScrollPosition = 0;

    private final List<PresetRef> presetRefs = new ArrayList<>();
    private TextView presetCustomNote;
    private FrameLayout tunerHost;

    private TextView appearanceBubbleView;
    private HorizontalScrollView appearanceThemeScroll;
    private int appearanceThemeScrollX = 0;

    private String dictQuery = "";
    private int dictTab = 0;
    private TabLayout dictTabs;
    private RecyclerView dictRecycler;
    private DictionaryAdapter dictAdapter;
    private LinearLayout dictEmptyContainer;
    private TextView dictEmptyText;
    private MaterialButton dictEmptyAdd;
    private MaterialButton dictForgetAllButton;
    private TextView dictHeaderView;
    private TextInputEditText dictSearchEdit;
    private final List<String> dictItems = new ArrayList<>();
    private final List<String> dictLower = new ArrayList<>();
    private int dictLowerTab = -1;
    private int dictLowerSize = -1;
    private boolean dictLowerDirty = true;
    private String dictSizeSignature = "";
    private int dictTabsGuard = 0;
    private boolean dictFilterPending;
    private final Runnable dictFilterRunnable = new Runnable() {
        @Override public void run() {
            dictFilterPending = false;
            if (dictAdapter != null) refreshDictionaryAdapter(true);
        }
    };

    private TextView languageInfoView;
    private final List<LanguageOption> languageOptions = new ArrayList<>();
    private RecyclerView languageRecycler;
    private LanguageAdapter languageAdapter;

    private final List<String> quickActive = new ArrayList<>();
    private final List<String> quickHidden = new ArrayList<>();
    private LinearLayout quickActiveContainer;
    private LinearLayout quickHiddenContainer;
    private TextView quickCountView;
    private final List<FrameLayout> quickPlacementChips = new ArrayList<>();
    private final List<ImageView> quickPlacementIcons = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences(UI_PREFS, Context.MODE_PRIVATE);
        if (savedInstanceState != null) {
            ArrayList<String> names = savedInstanceState.getStringArrayList(STATE_STACK);
            if (names != null) {
                for (String name : names) {
                    try {
                        Screen restored = Screen.valueOf(name);
                        if (restored == Screen.DEVELOPER && !BuildConfig.DEBUG) continue;
                        backStack.add(restored);
                    } catch (IllegalArgumentException ignored) {
                    }
                }
            }
            homeTestText = savedInstanceState.getString(STATE_HOME_TEXT, "");
            homeTested = savedInstanceState.getBoolean(STATE_HOME_TESTED, false);
            homeHasText = homeTestText != null && !homeTestText.trim().isEmpty();
            dictTab = savedInstanceState.getInt(STATE_DICT_TAB, 0);
            dictQuery = savedInstanceState.getString(STATE_DICT_QUERY, "");
            licenseAsset = savedInstanceState.getString(STATE_LICENSE_ASSET, "");
            licenseTitle = savedInstanceState.getString(STATE_LICENSE_TITLE, "");
        }
        if (backStack.isEmpty()) backStack.add(Screen.HOME);

        palette = paletteFromPrefs();
        ui = new VariantFinalUIKit(this, palette);
        root = new FrameLayout(this);
        root.setBackgroundColor(palette.bg);
        setContentView(root);
        EdgeToEdge.applyWithIme(this, root);

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (profileSwitching) return;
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
            engineFailed = false;
            syncStoredTheme();
            render();
            return;
        }
        engineFailed = false;
        render();
        awaitEngine();
    }

    private void awaitEngine() {
        EngineHolder.prewarm(this);
        EngineHolder.whenReady(this, e -> {
            if (isFinishing() || isDestroyed()) return;
            if (e != null && e.isOpen()) {
                engine = e;
                engineFailed = false;
                syncStoredTheme();
                trace("engine.ready", "");
                render();
            } else {
                engine = null;
                engineFailed = true;
                backStack.clear();
                backStack.add(Screen.HOME);
                savedScroll.clear();
                trace("engine.failed", "reason=init");
                render();
            }
        });
    }

    private void retryEngine() {
        if (engine != null && engine.isOpen()) {
            engineFailed = false;
            render();
            return;
        }
        engine = null;
        engineFailed = false;
        showLoading();
        awaitEngine();
    }

    @Override
    protected void onStart() {
        super.onStart();
        registerImeObserver();
        refreshHomeReadinessFromSystem(false);
    }

    @Override
    protected void onStop() {
        unregisterImeObserver();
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
            if (engine == null && !engineFailed) {
                Engine ready = EngineHolder.peek();
                if (ready != null && ready.isOpen()) {
                    engine = ready;
                    syncStoredTheme();
                    render();
                } else {
                    refreshHomeReadinessFromSystem(true);
                }
            } else {
                refreshHomeReadinessFromSystem(true);
            }
        } else if (hasRendered && engineFailed) {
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
        unregisterImeObserver();
        releaseKeyboard();
        cancelViewAnimators();
        cancelAppearanceHeightAnimator();
        releaseTestTone();
        if (activeSheet != null) {
            try {
                activeSheet.dismiss();
            } catch (Throwable ignored) {
            }
            activeSheet = null;
        }
        homeChecklistCard = null;
        homeStep1Badge = null;
        homeStep1Sub = null;
        homeStep2Badge = null;
        homeStep2Sub = null;
        homeStep3Badge = null;
        homeStep3Sub = null;
        cancelHomeCollapse();
        cleanupQuickDrag();
        blockingOverlay = null;
        quickDropZone = null;
        quickDropZoneCard = null;
        quickActiveContainer = null;
        engine = null;
        super.onDestroy();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (!hasFocus || !hasRendered) return;
        refreshHomeReadinessFromSystem(true);
        if (engine == null || !engine.isOpen()) return;
        if (currentScreen() == Screen.DICTIONARY && dictAdapter != null) {
            String signature = dictSourceSignature();
            if (!signature.equals(dictSizeSignature)) {
                refreshDictionaryTabs();
                refreshDictionaryAdapter(false);
            }
        }
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        ArrayList<String> names = new ArrayList<>();
        for (Screen screen : backStack) names.add(screen.name());
        outState.putStringArrayList(STATE_STACK, names);
        outState.putString(STATE_HOME_TEXT, homeTestText);
        outState.putBoolean(STATE_HOME_TESTED, homeTested || homeHasText);
        outState.putInt(STATE_DICT_TAB, dictTab);
        outState.putString(STATE_DICT_QUERY, dictQuery);
        outState.putString(STATE_LICENSE_ASSET, licenseAsset);
        outState.putString(STATE_LICENSE_TITLE, licenseTitle);
    }

    private Screen currentScreen() {
        return backStack.get(backStack.size() - 1);
    }

    private int dp(float value) {
        return ui.dp(value);
    }

    private void trace(String event, String fields) {
        if (!DebugLog.isEnabled()) return;
        DebugMetrics.increment("variant.final." + event);
        String line = "ev=variant.final." + event;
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
        String stored = VariantFinalThemeState.normalizeStored(prefs.getString("theme", ""));
        if (stored.isEmpty()) {
            String current = engine.theme() == null ? null : engine.theme().key;
            if (current != null && !current.isEmpty()) {
                prefs.edit().putString("theme", current).commit();
            }
            return;
        }
        String resolved = VariantFinalThemeState.resolveRequested(stored, isNightMode());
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
        pendingPaletteFade = true;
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
            system.name = getString(R.string.variant_final_theme_system);
            themes.add(0, system);
        }
        if (themes.isEmpty()) themes.add(engine.theme());
        return themes;
    }

    private boolean selectTheme(String themeKey, boolean system) {
        if (engine == null || !engine.isOpen()) return false;
        String requestedStored = system ? ThemeResolver.SYSTEM_KEY : themeKey;
        String resolved = VariantFinalThemeState.resolveRequested(requestedStored, isNightMode());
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
            toast(getString(R.string.variant_final_theme_change_failed));
            return false;
        }
        String actual = engine.theme() == null || engine.theme().key == null
                ? "" : engine.theme().key;
        if (actual.isEmpty() || !actual.equalsIgnoreCase(resolved)) {
            trace("theme.verify_failed", "requested=" + requestedStored
                    + " resolved=" + resolved + " actual=" + actual);
            toast(getString(R.string.variant_final_theme_change_failed));
            return false;
        }
        String stored = VariantFinalThemeState.storedAfterSelection(requestedStored, actual);
        prefs.edit().putString("theme", stored).commit();
        engine.flushState();
        pendingPaletteFade = true;
        trace("theme.change", "stored=" + stored + " resolved=" + actual);
        notifyService();
        return true;
    }

    private void refreshPalette() {
        Engine.Theme theme = engine != null && engine.isOpen() && engine.theme() != null
                ? engine.theme() : null;
        if (theme != null) cachePaletteTheme(theme);
        palette = theme != null ? VariantFinalPalette.from(theme) : paletteFromPrefs();
        ui = new VariantFinalUIKit(this, palette);
        root.setBackgroundColor(palette.bg);
        applySystemBars();
    }

    private void cachePaletteTheme(Engine.Theme theme) {
        if (theme == null || prefs == null) return;
        prefs.edit()
                .putBoolean(PREF_PALETTE_PREFIX + "cached", true)
                .putBoolean(PREF_PALETTE_PREFIX + "dark", theme.dark)
                .putBoolean(PREF_PALETTE_PREFIX + "companion_dark", theme.companionIsDark)
                .putInt(PREF_PALETTE_PREFIX + "bg1", theme.bg1)
                .putInt(PREF_PALETTE_PREFIX + "bg2", theme.bg2)
                .putInt(PREF_PALETTE_PREFIX + "key_fg", theme.keyFg)
                .putInt(PREF_PALETTE_PREFIX + "suggestion_fg", theme.suggestionFg)
                .putInt(PREF_PALETTE_PREFIX + "action_bg", theme.actionBg)
                .putInt(PREF_PALETTE_PREFIX + "action_fg", theme.actionFg)
                .putInt(PREF_PALETTE_PREFIX + "button_bg", theme.buttonBg)
                .putInt(PREF_PALETTE_PREFIX + "swipe", theme.swipe)
                .apply();
    }

    private VariantFinalPalette paletteFromPrefs() {
        if (prefs == null || !prefs.getBoolean(PREF_PALETTE_PREFIX + "cached", false)) {
            return VariantFinalPalette.from(new Engine.Theme());
        }
        Engine.Theme theme = new Engine.Theme();
        theme.dark = prefs.getBoolean(PREF_PALETTE_PREFIX + "dark", false);
        theme.companionIsDark = prefs.getBoolean(PREF_PALETTE_PREFIX + "companion_dark", false);
        theme.bg1 = prefs.getInt(PREF_PALETTE_PREFIX + "bg1", theme.bg1);
        theme.bg2 = prefs.getInt(PREF_PALETTE_PREFIX + "bg2", theme.bg2);
        theme.keyFg = prefs.getInt(PREF_PALETTE_PREFIX + "key_fg", theme.keyFg);
        theme.suggestionFg = prefs.getInt(PREF_PALETTE_PREFIX + "suggestion_fg",
                theme.suggestionFg);
        theme.actionBg = prefs.getInt(PREF_PALETTE_PREFIX + "action_bg", theme.actionBg);
        theme.actionFg = prefs.getInt(PREF_PALETTE_PREFIX + "action_fg", theme.actionFg);
        theme.buttonBg = prefs.getInt(PREF_PALETTE_PREFIX + "button_bg", theme.buttonBg);
        theme.swipe = prefs.getInt(PREF_PALETTE_PREFIX + "swipe", theme.swipe);
        return VariantFinalPalette.from(theme);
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
        if (ThemeResolver.isSystem(key)) return getString(R.string.variant_final_pill_system);
        if ("fresh".equals(key)) return getString(R.string.variant_final_theme_fresh);
        if ("graphite".equals(key)) return getString(R.string.variant_final_theme_graphite);
        if ("amoled".equals(key)) return getString(R.string.variant_final_theme_amoled);
        return theme == null ? key : theme.name;
    }

    private String displayThemeName(Engine.Theme theme) {
        if (theme == null) return "";
        String key = theme.key == null ? "" : theme.key;
        if (ThemeResolver.isSystem(key)) return getString(R.string.variant_final_theme_system);
        if ("fresh".equals(key)) return getString(R.string.variant_final_theme_fresh);
        if ("graphite".equals(key)) return getString(R.string.variant_final_theme_graphite);
        if ("amoled".equals(key)) return getString(R.string.variant_final_theme_amoled);
        return theme.name;
    }

    private String themeCaption(Engine.Theme theme) {
        if (theme == null) return "";
        String key = theme.key == null ? "" : theme.key;
        if (ThemeResolver.isSystem(key)) return getString(R.string.variant_final_theme_cap_system);
        if ("amoled".equals(key)) return getString(R.string.variant_final_theme_cap_amoled);
        if ("graphite".equals(key)) return getString(R.string.variant_final_theme_cap_graphite);
        if ("fresh".equals(key)) return getString(R.string.variant_final_theme_cap_fresh);
        String lower = key.toLowerCase(Locale.ROOT);
        if (lower.startsWith("catppuccin")) return getString(R.string.variant_final_theme_cap_catppuccin);
        if (lower.startsWith("nord")) return getString(R.string.variant_final_theme_cap_nord);
        if (lower.startsWith("dracula")) return getString(R.string.variant_final_theme_cap_dracula);
        if (lower.startsWith("gruvbox")) return getString(R.string.variant_final_theme_cap_gruvbox);
        if (lower.startsWith("solarized")) return getString(R.string.variant_final_theme_cap_solarized);
        if (lower.startsWith("rose_pine")) return getString(R.string.variant_final_theme_cap_rose_pine);
        boolean dark = ThemeRoles.isDarkSurface(theme.bg1, theme.dark, theme.companionIsDark);
        return getString(dark ? R.string.variant_final_theme_cap_dark
                : R.string.variant_final_theme_cap_light);
    }

    private int themeSurfaceColor(Engine.Theme theme) {
        boolean dark = ThemeRoles.isDarkSurface(theme.bg1, theme.dark, theme.companionIsDark);
        return ThemeRoles.surfaceColor(theme.bg1, theme.bg2, dark);
    }

    private String selectedStoredTheme() {
        String engineKey = engine != null && engine.theme() != null ? engine.theme().key : "";
        return VariantFinalThemeState.selectedKey(prefs.getString("theme", ""), engineKey);
    }

    // ---------------------------------------------------------------------
    // Navigation / render
    // ---------------------------------------------------------------------

    private void releaseKeyboard() {
        cancelAppearanceHeightAnimator();
        if (keyboardView != null) {
            keyboardView.release();
            keyboardView = null;
        }
    }

    private void cancelAppearanceHeightAnimator() {
        ValueAnimator old = appearanceHeightAnimator;
        appearanceHeightAnimator = null;
        if (old != null) old.cancel();
    }

    private int measureKeyboardHeight(KeyboardView view, int widthPx) {
        if (view == null || widthPx <= 0) return dp(160f);
        view.measure(View.MeasureSpec.makeMeasureSpec(widthPx, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        return Math.max(dp(88f), view.getMeasuredHeight());
    }

    private void updateAppearancePreviewHeight(boolean animate) {
        final FrameLayout frame = appearanceKeyboardFrame;
        final KeyboardView view = keyboardView;
        if (frame == null || view == null) return;
        int width = frame.getWidth();
        if (width <= 0) {
            width = Math.max(dp(200f), getResources().getDisplayMetrics().widthPixels
                    - dp(32f) - dp(24f));
        }
        int target = measureKeyboardHeight(view, width);
        ViewGroup.LayoutParams childLp = view.getLayoutParams();
        if (childLp != null && childLp.height != target) {
            childLp.height = target;
            view.setLayoutParams(childLp);
        }
        ViewGroup.LayoutParams frameLp = frame.getLayoutParams();
        if (frameLp == null) return;
        int start = frame.getHeight() > 0
                ? frame.getHeight()
                : (appearanceKeyboardFrameHeight > 0 ? appearanceKeyboardFrameHeight
                        : Math.max(dp(88f), target));
        cancelAppearanceHeightAnimator();
        if (!animate || start == target) {
            appearanceKeyboardFrameHeight = target;
            frameLp.height = target;
            frame.setLayoutParams(frameLp);
            return;
        }
        appearanceKeyboardFrameHeight = start;
        final ValueAnimator animator = ValueAnimator.ofInt(start, target);
        appearanceHeightAnimator = animator;
        animator.setDuration(ANIM_CARD_MS);
        animator.setInterpolator(new DecelerateInterpolator());
        animator.addUpdateListener(a -> {
            if (appearanceHeightAnimator != animator || appearanceKeyboardFrame != frame) return;
            int h = (Integer) a.getAnimatedValue();
            appearanceKeyboardFrameHeight = h;
            ViewGroup.LayoutParams lp = frame.getLayoutParams();
            if (lp != null) {
                lp.height = h;
                frame.setLayoutParams(lp);
            }
        });
        animator.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                if (appearanceHeightAnimator != animator) return;
                appearanceHeightAnimator = null;
                appearanceKeyboardFrameHeight = target;
                if (appearanceKeyboardFrame != frame) return;
                ViewGroup.LayoutParams lp = frame.getLayoutParams();
                if (lp != null) {
                    lp.height = target;
                    frame.setLayoutParams(lp);
                }
            }
        });
        animator.start();
    }

    private void saveScroll() {
        if (scrollView != null) savedScroll.put(currentScreen().name(), scrollView.getScrollY());
    }

    private void saveDictScroll() {
        if (currentScreen() == Screen.DICTIONARY && dictRecycler != null
                && dictRecycler.getLayoutManager() instanceof LinearLayoutManager) {
            dictScrollPosition = ((LinearLayoutManager) dictRecycler.getLayoutManager())
                    .findFirstVisibleItemPosition();
            if (dictScrollPosition < 0) dictScrollPosition = 0;
        }
    }

    private void navigate(Screen screen, String anchor, boolean keepTuningMode) {
        if (screen == Screen.DEVELOPER && !BuildConfig.DEBUG) return;
        saveScroll();
        saveDictScroll();
        pendingAnchor = anchor;
        if (screen == Screen.PREVIEW) saveAppearanceThemeScroll();
        if (screen == Screen.QUICK) resetQuickState();
        if (currentScreen() == screen) {
            render();
            return;
        }
        backStack.add(screen);
        navDirection = 1;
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
        saveDictScroll();
        backStack.remove(backStack.size() - 1);
        pendingAnchor = null;
        navDirection = -1;
        render();
    }

    private void saveAppearanceThemeScroll() {
        if (currentScreen() == Screen.APPEARANCE && appearanceThemeScroll != null) {
            appearanceThemeScrollX = appearanceThemeScroll.getScrollX();
        }
    }

    private void render() {
        boolean engineReady = engine != null && engine.isOpen();
        if (!engineReady && !engineFailed) {
            showLoading();
            return;
        }
        Screen screen = engineFailed ? Screen.HOME : currentScreen();
        int restore = 0;
        if (!engineFailed) {
            if (scrollView != null && screen.name().equals(renderedScreen)) {
                restore = scrollView.getScrollY();
            } else {
                Integer saved = savedScroll.get(screen.name());
                if (saved != null) restore = saved;
            }
        }
        releaseKeyboard();
        cancelViewAnimators();
        cancelAppearanceHeightAnimator();
        root.removeAllViews();
        anchors.clear();
        toolbar = null;
        scrollView = null;
        content = null;
        appearanceBubbleView = null;
        appearanceThemeScroll = null;
        tunerHost = null;
        presetRefs.clear();
        presetCustomNote = null;
        homeNormalContainer = null;
        homeResultsContainer = null;
        homeChecklistCard = null;
        homeWarningLine = null;
        homeWarningText = null;
        homeTestField = null;
        homeStep1Badge = null;
        homeStep1Sub = null;
        homeStep2Badge = null;
        homeStep2Sub = null;
        homeStep3Badge = null;
        homeStep3Sub = null;
        homeChecklistCollapsed = false;
        homeChecklistAnimating = false;
        appearanceKeyboardFrame = null;
        appearanceKeyboardFrameHeight = 0;
        quickDropZone = null;
        quickDropZoneCard = null;
        quickDraggingAction = null;
        dictSwipeHost = null;
        dictContentHost = null;
        dictDragging = false;
        dictTabs = null;
        dictRecycler = null;
        dictAdapter = null;
        dictEmptyContainer = null;
        dictEmptyText = null;
        dictEmptyAdd = null;
        dictForgetAllButton = null;
        dictHeaderView = null;
        dictSearchEdit = null;
        dictItems.clear();
        dictLower.clear();
        dictLowerTab = -1;
        dictLowerSize = -1;
        dictLowerDirty = true;
        dictSizeSignature = "";
        languageRecycler = null;
        languageAdapter = null;
        languageInfoView = null;
        quickActiveContainer = null;
        quickHiddenContainer = null;
        quickCountView = null;
        quickPlacementChips.clear();
        quickPlacementIcons.clear();
        if (!engineFailed && screen == Screen.QUICK) resetQuickState();
        refreshPalette();
        LinearLayout page = buildScreen(screen);
        boolean animateIn = navDirection != 0 || pendingPaletteFade;
        if (animateIn) {
            if (pendingPaletteFade && navDirection == 0) {
                page.setAlpha(0.86f);
            } else {
                page.setAlpha(0f);
                page.setTranslationX((navDirection < 0 ? -1f : 1f) * dp(18f));
            }
        }
        root.addView(page, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        if (animateIn) {
            page.animate().alpha(1f).translationX(0f)
                    .setDuration(pendingPaletteFade && navDirection == 0
                            ? ANIM_FAST_MS : ANIM_PAGE_MS)
                    .setInterpolator(new android.view.animation.DecelerateInterpolator())
                    .start();
        }
        renderedScreen = screen.name();
        hasRendered = true;
        pendingPaletteFade = false;
        navDirection = 0;
        root.requestApplyInsets();
        final String anchorKey = pendingAnchor;
        pendingAnchor = null;
        if (scrollView != null && !engineFailed) restoreScrollBeforeDraw(scrollView, restore, anchorKey);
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

    private void cancelViewAnimators() {
        if (viewAnimators.isEmpty()) return;
        for (ValueAnimator animator : new ArrayList<>(viewAnimators.values())) {
            if (animator != null) animator.cancel();
        }
        viewAnimators.clear();
    }

    private void showLoading() {
        releaseKeyboard();
        cancelViewAnimators();
        cancelAppearanceHeightAnimator();
        root.removeAllViews();
        scrollView = null;
        content = null;
        renderedScreen = null;
        if (palette == null) palette = paletteFromPrefs();
        ui = new VariantFinalUIKit(this, palette);
        root.setBackgroundColor(palette.bg);
        applySystemBars();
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
    }

    private void showProfileSwitchOverlay(String requested) {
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
    }

    private void dismissBlockingOverlay(boolean animate) {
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

    private LinearLayout buildEngineFailurePage() {
        LinearLayout page = newPage();
        MaterialToolbar bar = ui.toolbar(getString(R.string.variant_final_home_title), null,
                false, null);
        this.toolbar = bar;
        page.addView(bar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(64f)));
        NestedScrollView scroll = new NestedScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(palette.bg);
        scroll.setClipToPadding(false);
        LinearLayout inner = ui.column();
        inner.setPadding(dp(16f), dp(8f), dp(16f), dp(28f));
        scroll.addView(inner, new NestedScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        page.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        this.scrollView = scroll;
        this.content = inner;

        LinearLayout warn = ui.row();
        warn.setPadding(dp(12f), dp(9f), dp(12f), dp(9f));
        warn.setBackground(ui.roundedStroke(palette.warnSoft, palette.line, 1f, 12f));
        TextView glyph = ui.heading("!", 13f, palette.warn);
        glyph.setGravity(Gravity.CENTER);
        warn.addView(glyph, new LinearLayout.LayoutParams(dp(18f), dp(18f)));
        TextView warnText = ui.body(getString(R.string.variant_final_warn_engine_failed), 13f,
                palette.warn);
        LinearLayout.LayoutParams warnTextLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        warnTextLp.leftMargin = dp(6f);
        warn.addView(warnText, warnTextLp);
        inner.addView(warn);

        TextView detail = ui.body(getString(R.string.variant_final_warn_engine_detail), 12.5f,
                palette.muted);
        detail.setLineSpacing(0f, 1.16f);
        LinearLayout.LayoutParams detailLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        detailLp.topMargin = dp(8f);
        inner.addView(detail, detailLp);
        MaterialButton retry = ui.button(getString(R.string.variant_final_engine_retry),
                VariantFinalUIKit.BUTTON_PRIMARY);
        retry.setMinimumHeight(dp(46f));
        retry.setOnClickListener(v -> retryEngine());
        LinearLayout.LayoutParams retryLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(46f));
        retryLp.topMargin = dp(10f);
        retryLp.bottomMargin = dp(12f);
        inner.addView(retry, retryLp);

        boolean enabled = isBetterKbEnabled();
        boolean selected = isBetterKbCurrent();
        homeEnabledCheck = enabled;
        homeSelectedCheck = selected;
        homeHasText = homeTestText != null && !homeTestText.trim().isEmpty();
        homeWarningShown = false;
        homeChecklistCollapsed = false;
        final MaterialCardView card = ui.card(palette.card, palette.line, 22f);
        homeChecklistCard = card;
        LinearLayout col = ui.column();
        col.setPadding(dp(16f), dp(14f), dp(16f), dp(14f));
        col.addView(ui.heading(getString(R.string.variant_final_home_checklist_title), 18f,
                palette.ink));
        final TextView[] step1SubRef = new TextView[1];
        homeStep1Badge = addFinalStep(col, 1, getString(R.string.variant_final_step_enable),
                getString(R.string.variant_final_step_enable_sub), enabled,
                v -> openImeSettings(), step1SubRef);
        homeStep1Sub = step1SubRef[0];
        final TextView[] step2SubRef = new TextView[1];
        homeStep2Badge = addFinalStep(col, 2, getString(R.string.variant_final_step_pick),
                getString(R.string.variant_final_step_pick_sub), selected,
                v -> showPicker(), step2SubRef);
        homeStep2Sub = step2SubRef[0];
        final TextView[] step3SubRef = new TextView[1];
        homeStep3Badge = addFinalStep(col, 3, getString(R.string.variant_final_step_check),
                getString(R.string.variant_final_step_check_sub), homeHasText,
                v -> {
                    if (homeTestField != null) {
                        homeTestField.requestFocus();
                        showKeyboard(homeTestField);
                    }
                }, step3SubRef);
        homeStep3Sub = step3SubRef[0];
        TextInputLayout testLayout = ui.input(getString(R.string.variant_final_home_test_hint),
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_AUTO_CORRECT,
                EditorInfo.IME_ACTION_DONE, false);
        final EditText testField = testLayout.getEditText();
        if (testField != null) {
            testField.setSingleLine(true);
            testField.setMaxLines(1);
            testField.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
            testField.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
            testField.setText(homeTestText);
            testField.setSelection(testField.getText().length());
            homeTestField = testField;
            testField.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
                @Override public void afterTextChanged(Editable s) {
                    homeTestText = s == null ? "" : s.toString();
                    homeHasText = !homeTestText.trim().isEmpty();
                    styleStepBadge(homeStep3Badge, 3, homeHasText);
                    if (homeStep3Sub != null) {
                        homeStep3Sub.setText(getString(homeHasText
                                ? R.string.variant_final_home_step_check_done
                                : R.string.variant_final_step_check_sub));
                    }
                }
            });
        }
        LinearLayout.LayoutParams testLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        testLp.topMargin = dp(6f);
        col.addView(testLayout, testLp);
        card.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        inner.addView(card, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return page;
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
        if (engineFailed) return buildEngineFailurePage();
        switch (screen) {
            case APPEARANCE: return buildAppearance();
            case PREVIEW: return buildPreview();
            case TEXT: return buildText();
            case PRECISION: return buildPrecision();
            case SOUND: return buildSound();
            case LANGUAGE: return buildLanguage();
            case GESTURES: return buildGestures();
            case DICTIONARY: return buildDictionary();
            case QUICK: return buildQuick();
            case HELP: return buildHelp();
            case ABOUT: return buildAbout();
            case LICENSES: return buildLicenses();
            case LICENSE_TEXT: return buildLicenseText();
            case DEVELOPER: return BuildConfig.DEBUG ? buildDeveloper() : buildHome();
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
                ViewGroup.LayoutParams.MATCH_PARENT, dp(64f)));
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
        if (mod10 == 1 && mod100 != 11) return getString(R.string.variant_final_word_one);
        if (mod10 >= 2 && mod10 <= 4 && (mod100 < 12 || mod100 > 14)) {
            return getString(R.string.variant_final_word_few);
        }
        return getString(R.string.variant_final_word_many);
    }

    private String wordsCount(int count) {
        return getString(R.string.variant_final_words_count, count, pluralWords(count));
    }

    // ---------------------------------------------------------------------
    // HOME
    // ---------------------------------------------------------------------

    private LinearLayout buildHome() {
        LinearLayout page = newPage();
        MaterialToolbar bar = ui.toolbar(getString(R.string.variant_final_home_title), null,
                false, null);
        this.toolbar = bar;
        page.addView(bar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(64f)));

        final TextInputLayout searchLayout = ui.input(
                getString(R.string.variant_final_search_hint), InputType.TYPE_CLASS_TEXT,
                EditorInfo.IME_ACTION_SEARCH, true);
        searchLayout.setStartIconDrawable(R.drawable.variant_final_ic_search);
        searchLayout.setStartIconTintList(ColorStateList.valueOf(palette.muted));
        ui.applyInputPadding(searchLayout, true, true);
        LinearLayout.LayoutParams searchLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        searchLp.leftMargin = dp(16f);
        searchLp.rightMargin = dp(16f);
        searchLp.topMargin = dp(2f);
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
        homeShowingResults = false;

        buildHomeNormal(homeNormalContainer, scroll);

        final Runnable updateSearch = () -> {
            String q = homeSearchQuery == null ? "" : homeSearchQuery.trim();
            if (q.isEmpty()) {
                boolean wasResults = homeShowingResults;
                homeShowingResults = false;
                homeNormalContainer.setVisibility(View.VISIBLE);
                homeResultsContainer.setVisibility(View.GONE);
                homeResultsContainer.removeAllViews();
                if (wasResults) {
                    homeNormalContainer.setAlpha(0f);
                    homeNormalContainer.animate().alpha(1f)
                            .setDuration(ANIM_FAST_MS).start();
                    scroll.post(() -> scroll.scrollTo(0, homeNormalScrollY));
                }
            } else {
                if (!homeShowingResults) {
                    homeNormalScrollY = scroll.getScrollY();
                    homeShowingResults = true;
                    scroll.scrollTo(0, 0);
                }
                homeNormalContainer.setVisibility(View.GONE);
                homeResultsContainer.setVisibility(View.VISIBLE);
                populateHomeResults(homeResultsContainer, q);
                homeResultsContainer.setAlpha(0.55f);
                homeResultsContainer.setTranslationY(dp(6f));
                homeResultsContainer.animate().alpha(1f).translationY(0f)
                        .setDuration(ANIM_FAST_MS).start();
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
        boolean selected = isBetterKbCurrent();
        homeEnabledCheck = enabled;
        homeSelectedCheck = selected;
        homeHasText = homeTestText != null && !homeTestText.trim().isEmpty();
        VariantFinalReadiness.State state = VariantFinalReadiness.evaluate(
                enabled, selected, homeHasText, false);

        // Thin warning line above the checklist.
        homeWarningLine = ui.row();
        homeWarningLine.setPadding(dp(12f), dp(8f), dp(12f), dp(8f));
        homeWarningLine.setBackground(ui.roundedStroke(palette.warnSoft, palette.line, 1f, 12f));
        TextView warnGlyph = ui.heading("!", 13f, palette.warn);
        warnGlyph.setGravity(Gravity.CENTER);
        homeWarningLine.addView(warnGlyph, new LinearLayout.LayoutParams(dp(18f), dp(18f)));
        homeWarningText = ui.body("", 12.5f, palette.warn);
        LinearLayout.LayoutParams warnLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        warnLp.leftMargin = dp(6f);
        homeWarningLine.addView(homeWarningText, warnLp);
        homeWarningLine.setVisibility(View.GONE);
        LinearLayout.LayoutParams warnLineLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        warnLineLp.bottomMargin = dp(8f);
        parent.addView(homeWarningLine, warnLineLp);

        // Checklist card "Клавиатура готова".
        final MaterialCardView checkCard = ui.card(palette.card, palette.line, 22f);
        homeChecklistCard = checkCard;
        LinearLayout col = ui.column();
        col.setPadding(dp(16f), dp(14f), dp(16f), dp(14f));
        LinearLayout head = ui.row();
        head.addView(ui.heading(getString(R.string.variant_final_home_checklist_title), 18f,
                palette.ink), new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (state.allStepsDone()) {
            head.addView(ui.pill(getString(R.string.variant_final_home_step_done),
                    palette.tealSoft, palette.teal));
        }
        col.addView(head);

        final TextView[] step1SubRef = new TextView[1];
        homeStep1Badge = addFinalStep(col, 1, getString(R.string.variant_final_step_enable),
                getString(R.string.variant_final_step_enable_sub), enabled,
                v -> openImeSettings(), step1SubRef);
        homeStep1Sub = step1SubRef[0];
        final TextView[] step2SubRef = new TextView[1];
        homeStep2Badge = addFinalStep(col, 2, getString(R.string.variant_final_step_pick),
                getString(R.string.variant_final_step_pick_sub), selected,
                v -> showPicker(), step2SubRef);
        homeStep2Sub = step2SubRef[0];
        final TextView[] step3SubRef = new TextView[1];
        homeStep3Badge = addFinalStep(col, 3, getString(R.string.variant_final_step_check),
                getString(R.string.variant_final_step_check_sub), homeHasText,
                v -> {
                    if (homeTestField != null) {
                        homeTestField.requestFocus();
                        showKeyboard(homeTestField);
                    }
                }, step3SubRef);
        homeStep3Sub = step3SubRef[0];

        final TextInputLayout testLayout = ui.input(
                getString(R.string.variant_final_home_test_hint),
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_AUTO_CORRECT,
                EditorInfo.IME_ACTION_DONE, false);
        final EditText testField = testLayout.getEditText();
        if (testField != null) {
            testField.setSingleLine(true);
            testField.setMaxLines(1);
            testField.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
            testField.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
            testField.setText(homeTestText);
            testField.setSelection(testField.getText().length());
            homeTestField = testField;
            testField.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
                @Override public void afterTextChanged(Editable s) {
                    homeTestText = s == null ? "" : s.toString();
                    homeHasText = !homeTestText.trim().isEmpty();
                    if (homeHasText) homeTested = true;
                    styleStepBadge(homeStep3Badge, 3, homeHasText);
                    if (homeStep3Sub != null) {
                        homeStep3Sub.setText(getString(homeHasText
                                ? R.string.variant_final_home_step_check_done
                                : R.string.variant_final_step_check_sub));
                    }
                    updateHomeReadiness(true);
                }
            });
            testField.setOnFocusChangeListener((v, hasFocus) -> {
                if (hasFocus) {
                    scroll.postDelayed(() -> scroll.smoothScrollTo(0, Math.max(0,
                            offsetInContent(checkCard) - dp(8f))), 220L);
                }
            });
        }
        LinearLayout.LayoutParams testLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        testLp.topMargin = dp(6f);
        col.addView(testLayout, testLp);
        checkCard.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardLp.bottomMargin = dp(4f);
        parent.addView(checkCard, cardLp);

        VariantFinalReadiness.State initialState = VariantFinalReadiness.evaluate(
                homeEnabledCheck, homeSelectedCheck, homeHasText, false);
        homeChecklistCollapsed = VariantFinalReadiness.shouldCollapseChecklist(initialState);
        updateHomeWarning(initialState, false);
        if (homeChecklistCollapsed) {
            checkCard.setVisibility(View.GONE);
            checkCard.setAlpha(0f);
        }

        addPrimaryTiles(parent);
        addSecondaryMenu(parent);
    }

    private TextView addFinalStep(LinearLayout parent, int number, String title, String sub,
            boolean done, View.OnClickListener click, TextView[] subOut) {
        LinearLayout row = ui.row();
        row.setMinimumHeight(dp(56f));
        row.setPadding(0, dp(6f), 0, dp(6f));
        row.setBackground(ui.rowRipple());
        row.setClickable(true);
        row.setFocusable(true);
        TextView badge = ui.text(done ? "✓" : String.valueOf(number), 13f,
                palette.onAccent, ui.bold());
        badge.setGravity(Gravity.CENTER);
        styleStepBadge(badge, number, done);
        row.addView(badge, new LinearLayout.LayoutParams(dp(28f), dp(28f)));
        LinearLayout texts = ui.column();
        LinearLayout.LayoutParams textLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        textLp.leftMargin = dp(10f);
        row.addView(texts, textLp);
        texts.addView(ui.heading(title, 14.5f, palette.ink));
        TextView subView = ui.body(sub, 12f, palette.muted);
        texts.addView(subView);
        if (subOut != null && subOut.length > 0) subOut[0] = subView;
        row.addView(iconView(R.drawable.variant_final_ic_chevron, 18, palette.muted));
        row.setOnClickListener(click);
        row.setContentDescription(title + ", " + sub);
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

    private void updateHomeReadiness(boolean animate) {
        VariantFinalReadiness.State state = VariantFinalReadiness.evaluate(
                homeEnabledCheck, homeSelectedCheck, homeHasText, false);
        updateHomeWarning(state, animate);
        boolean collapse = VariantFinalReadiness.shouldCollapseChecklist(state);
        if (!collapse) {
            cancelHomeCollapse();
            if (homeChecklistCollapsed && homeChecklistCard != null) {
                homeChecklistCollapsed = false;
                animateViewVisibility(homeChecklistCard, true, animate, ANIM_CARD_MS);
            }
            return;
        }
        if (!homeChecklistCollapsed && homeChecklistCard != null) {
            scheduleHomeCollapse();
        }
    }

    private void cancelHomeCollapse() {
        if (homeCollapseRunnable != null) {
            mainHandler.removeCallbacks(homeCollapseRunnable);
            homeCollapseRunnable = null;
        }
    }

    private void scheduleHomeCollapse() {
        cancelHomeCollapse();
        final MaterialCardView card = homeChecklistCard;
        if (card == null) return;
        final Runnable runnable = new Runnable() {
            @Override public void run() {
                if (homeCollapseRunnable != this) return;
                homeCollapseRunnable = null;
                if (!hasRendered || engineFailed || profileSwitching) return;
                if (currentScreen() != Screen.HOME || homeChecklistCard != card
                        || homeChecklistCollapsed) return;
                VariantFinalReadiness.State current = VariantFinalReadiness.evaluate(
                        homeEnabledCheck, homeSelectedCheck, homeHasText, false);
                if (!VariantFinalReadiness.shouldCollapseChecklist(current)) return;
                homeChecklistCollapsed = true;
                animateViewVisibility(card, false, true, ANIM_CARD_MS);
                trace("home.checklist.collapse", "delay_ms=" + HOME_COLLAPSE_DELAY_MS);
            }
        };
        homeCollapseRunnable = runnable;
        mainHandler.postDelayed(runnable, HOME_COLLAPSE_DELAY_MS);
    }

    private void updateHomeWarning(VariantFinalReadiness.State state, boolean animate) {
        if (homeWarningLine == null || homeWarningText == null) return;
        VariantFinalReadiness.Warning warning = VariantFinalReadiness.warning(state);
        boolean show = warning != VariantFinalReadiness.Warning.NONE;
        if (show) {
            int textRes = warning == VariantFinalReadiness.Warning.KEYBOARD_DISABLED
                    ? R.string.variant_final_warn_keyboard_disabled
                    : R.string.variant_final_warn_keyboard_not_selected;
            homeWarningText.setText(textRes);
        }
        if (show != homeWarningShown) {
            homeWarningShown = show;
            animateViewVisibility(homeWarningLine, show, animate, ANIM_FAST_MS);
        }
    }

    private void animateViewVisibility(final View view, final boolean show,
            boolean animate, long duration) {
        if (view == null) return;
        ValueAnimator previous = viewAnimators.remove(view);
        if (previous != null) previous.cancel();
        if (!animate) {
            ViewGroup.LayoutParams lp = view.getLayoutParams();
            lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
            view.setLayoutParams(lp);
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
        animator.setInterpolator(new android.view.animation.DecelerateInterpolator());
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

    private Drawable homeCardBackground(int fill, int border, float radiusDp) {
        GradientDrawable face = new GradientDrawable();
        face.setColor(fill);
        face.setCornerRadius(dp(radiusDp));
        face.setStroke(dp(1.2f), border);
        GradientDrawable shadow = new GradientDrawable();
        shadow.setColor(palette.dark ? 0x66000000 : palette.withAlpha(palette.ink, 0x24));
        shadow.setCornerRadius(dp(radiusDp));
        LayerDrawable layers = new LayerDrawable(new Drawable[]{shadow, face});
        int shift = dp(3f);
        layers.setLayerInset(0, 0, shift, 0, 0);
        layers.setLayerInset(1, 0, 0, 0, shift);
        return ui.ripple(layers, palette.withAlpha(palette.ink, 0x16));
    }

    private void addPrimaryTiles(LinearLayout parent) {
        Engine.Theme theme = engine.theme();
        boolean dark = palette.dark;
        int lookSeed = palette.teal;
        int lookFill = ThemeRoles.blendColor(palette.card, lookSeed, dark ? 0.20f : 0.13f);
        int lookBorder = ThemeRoles.blendColor(lookFill, lookSeed, dark ? 0.42f : 0.30f);
        int lookInk = VariantFinalPalette.readableColor(lookFill, palette.ink, palette.ink, 7.0);
        int lookMuted = VariantFinalPalette.readableColor(lookFill, palette.muted, palette.ink, 4.5);
        int lookAccent = VariantFinalPalette.readableColor(lookFill, lookSeed, palette.ink, 4.5);

        int typingSeed = dark ? 0xFFE0A080 : 0xFFB56245;
        int typingFill = ThemeRoles.blendColor(palette.card, typingSeed, dark ? 0.20f : 0.13f);
        int typingBorder = ThemeRoles.blendColor(typingFill, typingSeed, dark ? 0.42f : 0.30f);
        int typingInk = VariantFinalPalette.readableColor(typingFill, palette.ink, palette.ink, 7.0);
        int typingMuted = VariantFinalPalette.readableColor(typingFill, palette.muted, palette.ink, 4.5);
        int typingAccent = VariantFinalPalette.readableColor(typingFill, typingSeed, palette.ink, 4.5);

        int soundSeed = dark ? 0xFF9BB6FF : 0xFF4F73C7;
        int soundFill = ThemeRoles.blendColor(palette.card, soundSeed, dark ? 0.20f : 0.13f);
        int soundBorder = ThemeRoles.blendColor(soundFill, soundSeed, dark ? 0.42f : 0.30f);
        int soundInk = VariantFinalPalette.readableColor(soundFill, palette.ink, palette.ink, 7.0);
        int soundMuted = VariantFinalPalette.readableColor(soundFill, palette.muted, palette.ink, 4.5);
        int soundAccent = VariantFinalPalette.readableColor(soundFill, soundSeed, palette.ink, 4.5);

        String stored = selectedStoredTheme();
        String themeName = ThemeResolver.isSystem(stored)
                ? getString(R.string.variant_final_theme_system) : displayThemeName(theme);
        int sizeIdx = sizeBucket(KeyboardSize.normalize(prefs.getString("keyboard_size", "M")));
        boolean transparent = prefs.getBoolean(KeySurfaceStyle.PREFS_KEY, false);
        String lookSummary = getString(R.string.variant_final_home_look_summary,
                themeName == null ? "" : themeName,
                getString(sizeShortRes(sizeIdx)),
                transparent ? getString(R.string.variant_final_home_look_transparent) : "");

        LinearLayout lookTile = ui.row();
        lookTile.setGravity(Gravity.CENTER_VERTICAL);
        lookTile.setBackground(homeCardBackground(lookFill, lookBorder, 22f));
        lookTile.setPadding(dp(14f), dp(14f), dp(12f), dp(17f));
        lookTile.setClickable(true);
        lookTile.setFocusable(true);
        lookTile.setOnClickListener(v -> navigate(Screen.APPEARANCE, null));
        LinearLayout lookCopy = ui.column();
        lookCopy.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        lookCopy.addView(ui.label(getString(R.string.variant_final_home_tile_look_tag), 9.5f,
                lookAccent));
        TextView lookTitle = ui.heading(getString(R.string.variant_final_home_tile_look_title),
                19f, lookInk);
        lookTitle.setMaxLines(2);
        LinearLayout.LayoutParams lookTitleLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lookTitleLp.topMargin = dp(6f);
        lookCopy.addView(lookTitle, lookTitleLp);
        TextView lookSummaryView = ui.body(lookSummary, 12f, lookMuted);
        lookSummaryView.setMaxLines(3);
        lookSummaryView.setLineSpacing(0f, 1.15f);
        LinearLayout.LayoutParams lookSummaryLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lookSummaryLp.topMargin = dp(5f);
        lookCopy.addView(lookSummaryView, lookSummaryLp);
        LinearLayout lookGo = ui.row();
        lookGo.setGravity(Gravity.CENTER_VERTICAL);
        lookGo.addView(ui.text(getString(R.string.variant_final_home_tile_look_go), 11.5f,
                lookInk, ui.bold()));
        TextView lookArrow = ui.heading("→", 12.5f, lookInk);
        LinearLayout.LayoutParams arrowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        arrowLp.leftMargin = dp(5f);
        lookGo.addView(lookArrow, arrowLp);
        LinearLayout.LayoutParams lookGoLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lookGoLp.topMargin = dp(12f);
        lookCopy.addView(lookGo, lookGoLp);
        lookTile.addView(lookCopy);

        FrameLayout miniFrame = new FrameLayout(this);
        miniFrame.setBackground(ui.roundedStroke(themeSurfaceColor(theme), palette.line,
                1f, 14f));
        VariantFinalMiniKeyboard mini = new VariantFinalMiniKeyboard(this, theme, false);
        FrameLayout.LayoutParams miniInnerLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        miniInnerLp.setMargins(dp(6f), dp(6f), dp(6f), dp(8f));
        miniFrame.addView(mini, miniInnerLp);
        LinearLayout.LayoutParams miniLp = new LinearLayout.LayoutParams(dp(106f), dp(78f));
        miniLp.leftMargin = dp(6f);
        lookTile.addView(miniFrame, miniLp);
        lookTile.setContentDescription(getString(R.string.variant_final_home_tile_look_title)
                + ", " + lookSummary);
        LinearLayout.LayoutParams lookLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lookLp.topMargin = dp(14f);
        parent.addView(lookTile, lookLp);

        LinearLayout tileRow = ui.row();
        tileRow.setBaselineAligned(false);
        LinearLayout.LayoutParams tileRowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tileRowLp.topMargin = dp(10f);
        parent.addView(tileRow, tileRowLp);

        LinearLayout typingTile = ui.column();
        typingTile.setBackground(homeCardBackground(typingFill, typingBorder, 20f));
        typingTile.setPadding(dp(12f), dp(12f), dp(12f), dp(15f));
        typingTile.setMinimumHeight(dp(196f));
        typingTile.setClickable(true);
        typingTile.setFocusable(true);
        typingTile.setOnClickListener(v -> navigate(Screen.TEXT, null));
        typingTile.addView(ui.label(getString(R.string.variant_final_home_tile_typing_tag), 9.5f,
                typingAccent));
        TextView typingTitle = ui.heading(
                getString(R.string.variant_final_home_tile_typing_title), 17f, typingInk);
        typingTitle.setMaxLines(2);
        LinearLayout.LayoutParams typingTitleLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        typingTitleLp.topMargin = dp(8f);
        typingTile.addView(typingTitle, typingTitleLp);
        TextView sample = ui.body(
                getString(R.string.variant_final_home_tile_typing_sample), 11.5f, typingMuted);
        sample.setMaxLines(3);
        sample.setLineSpacing(0f, 1.15f);
        sample.setPadding(dp(8f), dp(7f), dp(8f), dp(7f));
        sample.setBackground(ui.roundedStroke(palette.card, typingBorder, 1f, 12f));
        LinearLayout.LayoutParams sampleLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sampleLp.topMargin = dp(10f);
        typingTile.addView(sample, sampleLp);
        TextView profileLine = ui.body(typingSummary(), 11.5f, typingMuted);
        profileLine.setMaxLines(1);
        profileLine.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams profileLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        profileLp.topMargin = dp(8f);
        typingTile.addView(profileLine, profileLp);
        LinearLayout typingGo = ui.row();
        typingGo.setGravity(Gravity.CENTER_VERTICAL);
        TextView typingGoText = ui.text(getString(R.string.variant_final_home_tile_typing_go),
                11.5f, typingInk, ui.bold());
        typingGoText.setMaxLines(2);
        typingGoText.setLineSpacing(0f, 1.05f);
        typingGo.addView(typingGoText, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView typingArrow = ui.heading("→", 12.5f, typingInk);
        LinearLayout.LayoutParams typingArrowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        typingArrowLp.leftMargin = dp(5f);
        typingGo.addView(typingArrow, typingArrowLp);
        LinearLayout.LayoutParams typingGoLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        typingGoLp.topMargin = dp(10f);
        typingTile.addView(typingGo, typingGoLp);
        typingTile.setContentDescription(getString(R.string.variant_final_home_tile_typing_title)
                + ", " + typingSummary());
        LinearLayout.LayoutParams leftTileLp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        leftTileLp.rightMargin = dp(5f);
        tileRow.addView(typingTile, leftTileLp);

        boolean soundOn = prefs.getBoolean("sound", true);
        boolean vibrateOn = prefs.getBoolean("vibrate", true);
        int volume = Math.max(0, Math.min(100,
                Math.round(prefs.getInt("sound_volume", 60) / 5f) * 5));
        boolean hapticOn = flag("flag_haptic_ticks");
        int hapticDuration = HapticSettings.clampDuration(prefs.getInt(
                HapticSettings.DURATION_KEY, HapticSettings.DEFAULT_DURATION_MS));
        LinearLayout soundTile = ui.column();
        soundTile.setBackground(homeCardBackground(soundFill, soundBorder, 20f));
        soundTile.setPadding(dp(12f), dp(12f), dp(12f), dp(15f));
        soundTile.setMinimumHeight(dp(196f));
        soundTile.setClickable(true);
        soundTile.setFocusable(true);
        soundTile.setOnClickListener(v -> navigate(Screen.SOUND, null));
        soundTile.addView(ui.label(getString(R.string.variant_final_home_tile_sound_tag), 9.5f,
                soundAccent));
        TextView soundTitle = ui.heading(
                getString(R.string.variant_final_home_tile_sound_title), 17f, soundInk);
        soundTitle.setMaxLines(2);
        LinearLayout.LayoutParams soundTitleLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        soundTitleLp.topMargin = dp(8f);
        soundTile.addView(soundTitle, soundTitleLp);
        LinearLayout eq = ui.row();
        eq.setGravity(Gravity.BOTTOM);
        eq.setMinimumHeight(dp(34f));
        float[] barBase = {0.5f, 0.72f, 0.95f, 0.62f, 0.82f, 1f, 0.56f, 0.78f, 0.9f,
                0.66f, 0.8f, 0.52f};
        for (float base : barBase) {
            View bar = new View(this);
            int h = Math.max(8, Math.round(base * (soundOn ? Math.max(18, volume) / 100f
                    : 0.22f) * 32f));
            LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(
                    dp(4f), dp(h));
            barLp.rightMargin = dp(2f);
            bar.setBackground(ui.rounded(soundOn ? soundAccent
                    : palette.withAlpha(soundAccent, 0x55), 2f));
            eq.addView(bar, barLp);
        }
        LinearLayout.LayoutParams eqLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        eqLp.topMargin = dp(10f);
        soundTile.addView(eq, eqLp);
        String soundSummary = homeSoundSummary(soundOn, vibrateOn, volume, hapticOn,
                hapticDuration);
        TextView soundSummaryView = ui.body(soundSummary, 11f, soundMuted);
        soundSummaryView.setMaxLines(2);
        LinearLayout.LayoutParams soundSummaryLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        soundSummaryLp.topMargin = dp(8f);
        soundTile.addView(soundSummaryView, soundSummaryLp);
        LinearLayout soundGo = ui.row();
        soundGo.setGravity(Gravity.CENTER_VERTICAL);
        TextView soundGoText = ui.text(getString(R.string.variant_final_home_tile_sound_go),
                11.5f, soundInk, ui.bold());
        soundGoText.setMaxLines(2);
        soundGoText.setLineSpacing(0f, 1.05f);
        soundGo.addView(soundGoText, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView soundArrow = ui.heading("→", 12.5f, soundInk);
        LinearLayout.LayoutParams soundArrowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        soundArrowLp.leftMargin = dp(5f);
        soundGo.addView(soundArrow, soundArrowLp);
        LinearLayout.LayoutParams soundGoLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        soundGoLp.topMargin = dp(10f);
        soundTile.addView(soundGo, soundGoLp);
        soundTile.setContentDescription(getString(R.string.variant_final_home_tile_sound_title)
                + ", " + soundSummary);
        LinearLayout.LayoutParams rightTileLp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        rightTileLp.leftMargin = dp(5f);
        tileRow.addView(soundTile, rightTileLp);
    }

    private int sizeBucket(String key) {
        String k = KeyboardSize.normalize(key);
        if ("XXS".equals(k) || "XS".equals(k) || "S".equals(k)) return 0;
        if ("M".equals(k) || "M+".equals(k)) return 1;
        if ("L".equals(k)) return 2;
        return 3;
    }

    private int sizeShortRes(int bucket) {
        if (bucket <= 0) return R.string.variant_final_size_short_compact;
        if (bucket == 1) return R.string.variant_final_size_short_normal;
        if (bucket == 2) return R.string.variant_final_size_short_tall;
        return R.string.variant_final_size_short_xl;
    }

    private String homeSoundSummary(boolean soundOn, boolean vibrateOn, int volume,
            boolean hapticOn, int hapticDuration) {
        if (!soundOn && !vibrateOn) return getString(R.string.variant_final_home_sound_off);
        String vib = vibrateOn
                ? (hapticOn ? getString(R.string.variant_final_home_sound_haptic, hapticDuration)
                : getString(R.string.variant_final_home_sound_vib_on))
                : getString(R.string.variant_final_home_sound_no_vib);
        if (!soundOn) return getString(R.string.variant_final_home_sound_no_sound, vib);
        return getString(R.string.variant_final_home_sound_full, volume, vib);
    }

    private void addSecondaryMenu(LinearLayout parent) {
        LinearLayout section = ui.row();
        section.setGravity(Gravity.CENTER_VERTICAL);
        section.addView(ui.label(getString(R.string.variant_final_home_section_what), 11.5f,
                palette.muted), new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        section.addView(ui.body(getString(R.string.variant_final_home_section_count), 11.5f,
                palette.muted));
        LinearLayout.LayoutParams sectionLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sectionLp.topMargin = dp(18f);
        sectionLp.bottomMargin = dp(8f);
        parent.addView(section, sectionLp);

        LinearLayout menu = ui.column();
        menu.setBackground(ui.roundedStroke(palette.card, palette.line, 1f, 20f));
        menu.setPadding(dp(4f), dp(2f), dp(4f), dp(2f));
        parent.addView(menu, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        int langSeed = palette.dark ? 0xFFDDA0B7 : 0xFFC96B8E;
        int dictSeed = palette.dark ? 0xFFC2D28A : 0xFF7F9048;
        int gestureSeed = palette.dark ? 0xFFD9B183 : 0xFFA97845;
        int quickSeed = palette.dark ? 0xFF9BB6FF : 0xFF4F73C7;
        addFinalMenuRow(menu, R.drawable.variant_final_ic_globe, langSeed,
                getString(R.string.variant_final_home_lang_title), homeLanguageSummary(),
                true, v -> navigate(Screen.LANGUAGE, null));
        addFinalMenuRow(menu, R.drawable.variant_final_ic_book, dictSeed,
                getString(R.string.variant_final_home_dict_title),
                getString(R.string.variant_final_home_dict_summary,
                        engine.userWords().size(), engine.blockedWords().size()),
                true, v -> navigate(Screen.DICTIONARY, null));
        addFinalMenuRow(menu, R.drawable.variant_final_ic_bolt, gestureSeed,
                getString(R.string.variant_final_home_gestures_title),
                getString(R.string.variant_final_home_gestures_summary,
                        getString(flag("swipe_typing") ? R.string.variant_final_pill_on
                                : R.string.variant_final_pill_off)),
                true, v -> navigate(Screen.GESTURES, null));
        addFinalMenuRow(menu, R.drawable.variant_final_ic_bolt, quickSeed,
                getString(R.string.variant_final_home_quick_title), homeQuickSummary(),
                false, v -> navigate(Screen.QUICK, null));

        LinearLayout links = ui.row();
        links.setGravity(Gravity.CENTER);
        links.addView(homeFooterLink(getString(R.string.variant_final_home_help),
                v -> navigate(Screen.HELP, null)));
        TextView dot = ui.body("·", 13f, palette.muted);
        dot.setPadding(dp(3f), 0, dp(3f), 0);
        links.addView(dot);
        links.addView(homeFooterLink(getString(R.string.variant_final_home_about),
                v -> navigate(Screen.ABOUT, null)));
        LinearLayout.LayoutParams linksLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        linksLp.topMargin = dp(8f);
        parent.addView(links, linksLp);

        if (BuildConfig.DEBUG) {
            LinearLayout dev = ui.row();
            dev.setGravity(Gravity.CENTER_VERTICAL);
            dev.setMinimumHeight(dp(60f));
            dev.setPadding(dp(12f), dp(10f), dp(12f), dp(10f));
            dev.setBackground(ui.ripple(ui.dashed(palette.cardSoft, palette.lineStrong, 18f),
                    palette.withAlpha(palette.ink, 0x16)));
            dev.setClickable(true);
            dev.setFocusable(true);
            dev.setOnClickListener(v -> navigate(Screen.DEVELOPER, null));
            ImageView devIcon = iconView(R.drawable.variant_final_ic_terminal, 20, palette.muted);
            LinearLayout.LayoutParams devIconLp = new LinearLayout.LayoutParams(dp(20f), dp(20f));
            devIconLp.rightMargin = dp(10f);
            dev.addView(devIcon, devIconLp);
            LinearLayout devCopy = ui.column();
            devCopy.setLayoutParams(new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            devCopy.addView(ui.heading(getString(R.string.variant_final_home_dev), 14f,
                    palette.ink));
            devCopy.addView(ui.body(getString(R.string.variant_final_home_dev_sub), 11.5f,
                    palette.muted));
            dev.addView(devCopy);
            dev.addView(ui.pill(getString(R.string.variant_final_home_dev_badge),
                    palette.amberSoft, palette.amber));
            dev.addView(iconView(R.drawable.variant_final_ic_chevron, 18, palette.muted));
            LinearLayout.LayoutParams devLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            devLp.topMargin = dp(14f);
            parent.addView(dev, devLp);
        }
    }

    private LinearLayout addFinalMenuRow(LinearLayout parent, int iconRes, int seed,
            String title, String sub, boolean divider, View.OnClickListener click) {
        LinearLayout row = ui.row();
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(64f));
        row.setPadding(dp(10f), dp(10f), dp(10f), dp(10f));
        row.setClickable(true);
        row.setFocusable(true);
        row.setBackground(ui.rowRipple());
        row.setOnClickListener(click);
        int fill = ThemeRoles.blendColor(palette.card, seed, palette.dark ? 0.22f : 0.14f);
        int accent = VariantFinalPalette.readableColor(fill, seed, palette.ink, 4.5);
        FrameLayout iconBox = new FrameLayout(this);
        iconBox.setBackground(ui.rounded(fill, 12f));
        ImageView icon = iconView(iconRes, 20, accent);
        FrameLayout.LayoutParams innerLp = new FrameLayout.LayoutParams(dp(20f), dp(20f),
                Gravity.CENTER);
        iconBox.addView(icon, innerLp);
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(dp(40f), dp(40f));
        iconLp.rightMargin = dp(12f);
        row.addView(iconBox, iconLp);
        LinearLayout copy = ui.column();
        copy.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        copy.addView(ui.heading(title, 15f, palette.ink));
        TextView subView = ui.body(sub, 11.5f, palette.muted);
        subView.setLineSpacing(0f, 1.15f);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = dp(2f);
        copy.addView(subView, subLp);
        row.addView(copy);
        row.addView(iconView(R.drawable.variant_final_ic_chevron, 18, palette.muted));
        row.setContentDescription(title + ", " + sub);
        parent.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        if (divider) {
            View line = new View(this);
            line.setBackgroundColor(palette.line);
            LinearLayout.LayoutParams lineLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(1f));
            lineLp.leftMargin = dp(62f);
            parent.addView(line, lineLp);
        }
        return row;
    }

    private TextView homeFooterLink(String text, View.OnClickListener click) {
        TextView tv = ui.text(text, 13f, palette.muted, ui.medium());
        tv.setMinHeight(dp(48f));
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(8f), dp(10f), dp(8f), dp(10f));
        tv.setClickable(true);
        tv.setFocusable(true);
        tv.setBackground(ui.rowRipple());
        tv.setOnClickListener(click);
        return tv;
    }

    private String homeQuickSummary() {
        int n = QuickActionsPrefs.load(this).size();
        if (n <= 0) return getString(R.string.variant_final_home_quick_zero);
        int mod100 = n % 100;
        int mod10 = mod100 % 10;
        int res;
        if (mod100 > 10 && mod100 < 20) res = R.string.variant_final_home_quick_many;
        else if (mod10 == 1) res = R.string.variant_final_home_quick_one;
        else if (mod10 >= 2 && mod10 <= 4) res = R.string.variant_final_home_quick_few;
        else res = R.string.variant_final_home_quick_many;
        return getString(res, n);
    }

    private String homeLanguageSummary() {
        boolean ru = !"en".equalsIgnoreCase(engine.lang());
        String first = getString(ru ? R.string.variant_final_home_lang_ru
                : R.string.variant_final_home_lang_en);
        String second = getString(ru ? R.string.variant_final_home_lang_en
                : R.string.variant_final_home_lang_ru);
        String phon = getString(engine.phonetic() ? R.string.variant_final_home_phonetic_on
                : R.string.variant_final_home_phonetic_off);
        return getString(R.string.variant_final_home_lang_summary, first, second, phon);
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
            ImageView chev = iconView(R.drawable.variant_final_ic_chevron, 20, palette.muted);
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
        if (preset == null) return getString(R.string.variant_final_pill_preset_custom);
        return presetName(preset);
    }

    private String appearanceSummary() {
        String stored = selectedStoredTheme();
        if (ThemeResolver.isSystem(stored)) return getString(R.string.variant_final_pill_system);
        return shortThemeName(stored, engine.theme());
    }

    private String soundSummary() {
        boolean sound = prefs.getBoolean("sound", true);
        boolean vibrate = prefs.getBoolean("vibrate", true);
        int volume = Math.max(0, Math.min(100,
                Math.round(prefs.getInt("sound_volume", 60) / 5f) * 5));
        if (!sound && !vibrate) return getString(R.string.variant_final_pill_sound_off);
        if (!sound) return getString(R.string.variant_final_pill_vibrate_only);
        if (vibrate) return getString(R.string.variant_final_pill_sound_on, volume);
        return getString(R.string.variant_final_pill_volume, volume);
    }

    private String languageSummary() {
        String code = engine.lang() == null ? "ru" : engine.lang().toLowerCase(Locale.ROOT);
        return "en".equals(code) ? getString(R.string.variant_final_lang_en)
                : getString(R.string.variant_final_lang_ru);
    }

    private void populateHomeResults(LinearLayout container, String query) {
        container.removeAllViews();
        List<SearchEntry> results = findSearchResults(query);
        TextView header = ui.heading(getString(R.string.variant_final_search_found, results.size()),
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
            col.addView(ui.heading(getString(R.string.variant_final_search_empty_title), 16f,
                    palette.ink));
            TextView body = ui.body(getString(R.string.variant_final_search_empty_body), 13f,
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
            row.addView(iconView(R.drawable.variant_final_ic_chevron, 20, palette.muted));
            row.setOnClickListener(v -> openSearchEntry(entry));
            list.addView(row);
        }
        card.addView(list, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(container, card, 0f);
    }

    private CharSequence highlight(String text, String query, int baseColor, int accentColor) {
        if (text == null) return "";
        int[] range = VariantFinalSearch.range(text, query);
        if (range == null) return text;
        SpannableString span = new SpannableString(text);
        span.setSpan(new ForegroundColorSpan(accentColor), range[0], range[1],
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        span.setSpan(new StyleSpan(Typeface.BOLD), range[0], range[1],
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return span;
    }

    private void openSearchEntry(SearchEntry entry) {
        hideKeyboard(null);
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
        refreshHomeReadinessLater();
    }

    private void showPicker() {
        trace("ime.picker", "");
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (imm != null) imm.showInputMethodPicker();
        refreshHomeReadinessLater();
    }

    private void refreshHomeReadinessLater() {
        if (root == null) return;
        root.postDelayed(() -> refreshHomeReadinessFromSystem(true), 450L);
    }

    private boolean isOurImeInfo(InputMethodInfo info) {
        if (info == null) return false;
        String pkg = getPackageName();
        if (!pkg.equals(info.getPackageName())) return false;
        String serviceClass = BetterKbService.class.getName();
        String service = info.getServiceName();
        if (serviceClass.equals(service)) return true;
        if (service != null && !service.isEmpty()
                && VariantFinalReadiness.matchesIme(pkg, serviceClass, pkg + "/" + service)) {
            return true;
        }
        return VariantFinalReadiness.matchesIme(pkg, serviceClass, info.getId());
    }

    private boolean detectBetterKbEnabled() {
        String pkg = getPackageName();
        String serviceClass = BetterKbService.class.getName();
        try {
            InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            if (imm != null) {
                List<InputMethodInfo> installed = imm.getEnabledInputMethodList();
                if (installed != null) {
                    for (InputMethodInfo info : installed) {
                        if (isOurImeInfo(info)) return true;
                    }
                }
            }
        } catch (Exception ex) {
            trace("ime.enabled_list_failed", "reason=exception");
        }
        try {
            String enabled = Settings.Secure.getString(getContentResolver(),
                    Settings.Secure.ENABLED_INPUT_METHODS);
            if (enabled != null) {
                for (String id : enabled.split(":")) {
                    if (VariantFinalReadiness.matchesIme(pkg, serviceClass, id)) return true;
                }
            }
        } catch (Exception ex) {
            trace("ime.enabled_secure_failed", "reason=exception");
        }
        return false;
    }

    private boolean isBetterKbEnabled() {
        return VariantFinalReadiness.effectiveEnabled(
                detectBetterKbEnabled(), isBetterKbCurrent());
    }

    private boolean isBetterKbCurrent() {
        try {
            String current = Settings.Secure.getString(getContentResolver(),
                    Settings.Secure.DEFAULT_INPUT_METHOD);
            return VariantFinalReadiness.matchesIme(getPackageName(),
                    BetterKbService.class.getName(), current);
        } catch (Exception ex) {
            trace("ime.current_failed", "reason=exception");
            return false;
        }
    }

    private void registerImeObserver() {
        if (imeObserver != null) return;
        imeObserver = new ContentObserver(new Handler(Looper.getMainLooper())) {
            @Override
            public void onChange(boolean selfChange) {
                refreshHomeReadinessFromSystem(true);
            }
        };
        try {
            ContentResolver resolver = getContentResolver();
            resolver.registerContentObserver(
                    Settings.Secure.getUriFor(Settings.Secure.ENABLED_INPUT_METHODS),
                    false, imeObserver);
            resolver.registerContentObserver(
                    Settings.Secure.getUriFor(Settings.Secure.DEFAULT_INPUT_METHOD),
                    false, imeObserver);
        } catch (Exception ex) {
            imeObserver = null;
            trace("ime.observer_failed", "reason=exception");
        }
    }

    private void unregisterImeObserver() {
        if (imeObserver == null) return;
        try {
            getContentResolver().unregisterContentObserver(imeObserver);
        } catch (Exception ignored) {
        }
        imeObserver = null;
    }

    private void refreshHomeReadinessFromSystem(boolean animate) {
        if (isFinishing() || isDestroyed()) return;
        if (!hasRendered || profileSwitching || currentScreen() != Screen.HOME) return;
        if (homeChecklistCard == null) return;
        boolean selected = isBetterKbCurrent();
        boolean enabled = isBetterKbEnabled();
        boolean changed = enabled != homeEnabledCheck || selected != homeSelectedCheck;
        if (!changed) return;
        homeEnabledCheck = enabled;
        homeSelectedCheck = selected;
        styleStepBadge(homeStep1Badge, 1, enabled);
        styleStepBadge(homeStep2Badge, 2, selected);
        if (!engineFailed) updateHomeReadiness(animate);
        trace("ime.readiness", "enabled=" + enabled + " selected=" + selected);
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
        if (TuningSettings.PRESET_STRICT.equals(id)) return getString(R.string.variant_final_preset_strict);
        if (TuningSettings.PRESET_RELAXED.equals(id)) return getString(R.string.variant_final_preset_relaxed);
        return getString(R.string.variant_final_preset_balanced);
    }

    private int presetDescRes(String id) {
        if (TuningSettings.PRESET_STRICT.equals(id)) return R.string.variant_final_preset_strict_desc;
        if (TuningSettings.PRESET_RELAXED.equals(id)) return R.string.variant_final_preset_relaxed_desc;
        return R.string.variant_final_preset_balanced_desc;
    }

    private int[] presetTags(String id) {
        if (TuningSettings.PRESET_STRICT.equals(id)) {
            return new int[]{R.string.variant_final_preset_strict_tag1,
                    R.string.variant_final_preset_strict_tag2, R.string.variant_final_preset_strict_tag3};
        }
        if (TuningSettings.PRESET_RELAXED.equals(id)) {
            return new int[]{R.string.variant_final_preset_relaxed_tag1,
                    R.string.variant_final_preset_relaxed_tag2, R.string.variant_final_preset_relaxed_tag3};
        }
        return new int[]{R.string.variant_final_preset_balanced_tag1};
    }

    private LinearLayout buildText() {
        LinearLayout page = standardPage(R.string.variant_final_text_title, 0);
        buildTextSimple();
        return page;
    }

    private void buildTextSimple() {
        addSection(content, getString(R.string.variant_final_tuning_presets));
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
        presetCustomNote = ui.body(getString(R.string.variant_final_preset_custom_note), 12.5f,
                palette.accentText);
        presetCustomNote.setVisibility(currentPreset == null ? View.VISIBLE : View.GONE);
        presetCustomNote.setPadding(dp(4f), dp(8f), dp(4f), 0);
        content.addView(presetCustomNote);

        addTextToggleGroup(R.string.variant_final_text_group_corrections,
                new String[]{"auto_correct", "autocorrect_after_punctuation", "typo_guard",
                        "backspace_undo_autocorrection"},
                new int[]{R.string.variant_final_toggle_auto_correct,
                        R.string.variant_final_toggle_autocorrect_after_punctuation,
                        R.string.variant_final_toggle_typo_guard,
                        R.string.variant_final_toggle_backspace_undo_autocorrection},
                new int[]{R.string.variant_final_toggle_auto_correct_sub,
                        R.string.variant_final_toggle_autocorrect_after_punctuation_sub,
                        R.string.variant_final_toggle_typo_guard_sub,
                        R.string.variant_final_toggle_backspace_undo_autocorrection_sub});
        addTextToggleGroup(R.string.variant_final_text_group_spaces,
                new String[]{"smart_space", "doubleSpaceTapAddsPunctuation",
                        "multipleSpaceTapAddsPunctuation", "autoCapsBox"},
                new int[]{R.string.variant_final_toggle_smart_space,
                        R.string.variant_final_toggle_doubleSpaceTapAddsPunctuation,
                        R.string.variant_final_toggle_multipleSpaceTapAddsPunctuation,
                        R.string.variant_final_toggle_autoCapsBox},
                new int[]{R.string.variant_final_toggle_smart_space_sub,
                        R.string.variant_final_toggle_doubleSpaceTapAddsPunctuation_sub,
                        R.string.variant_final_toggle_multipleSpaceTapAddsPunctuation_sub,
                        R.string.variant_final_toggle_autoCapsBox_sub});
        addTextToggleGroup(R.string.variant_final_text_group_hints,
                new String[]{"next_word_predictions", "context_model", "emoji_suggestions",
                        "auto_learn", "auto_yo"},
                new int[]{R.string.variant_final_toggle_next_word_predictions,
                        R.string.variant_final_toggle_context_model,
                        R.string.variant_final_toggle_emoji_suggestions,
                        R.string.variant_final_toggle_auto_learn,
                        R.string.variant_final_toggle_auto_yo},
                new int[]{R.string.variant_final_toggle_next_word_predictions_sub,
                        R.string.variant_final_toggle_context_model_sub,
                        R.string.variant_final_toggle_emoji_suggestions_sub,
                        R.string.variant_final_toggle_auto_learn_sub,
                        R.string.variant_final_toggle_auto_yo_sub});
        addTextToggleGroup(R.string.variant_final_text_group_privacy,
                new String[]{"incognito"},
                new int[]{R.string.variant_final_toggle_incognito},
                new int[]{R.string.variant_final_toggle_incognito_sub});

        MaterialCardView precision = ui.clickableCard(palette.card, palette.line, 20f,
                v -> navigate(Screen.PRECISION, null));
        LinearLayout pRow = ui.row();
        pRow.setPadding(dp(16f), dp(14f), dp(12f), dp(14f));
        pRow.setMinimumHeight(dp(68f));
        LinearLayout pTexts = ui.column();
        pTexts.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        pTexts.addView(ui.heading(getString(R.string.variant_final_precision_entry), 15.5f,
                palette.ink));
        pTexts.addView(ui.body(getString(R.string.variant_final_precision_entry_sub), 12.5f,
                palette.muted));
        pRow.addView(pTexts);
        pRow.addView(iconView(R.drawable.variant_final_ic_chevron, 20, palette.muted));
        precision.addView(pRow, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        anchor("precision_entry", precision);
        addCard(content, precision, 18f);
    }

    private void addTextToggleGroup(int titleRes, String[] keys, int[] titles, int[] subs) {
        addSection(content, getString(titleRes));
        MaterialCardView group = ui.card();
        LinearLayout list = ui.column();
        list.setPadding(0, dp(4f), 0, dp(4f));
        for (int i = 0; i < keys.length; i++) {
            if (i > 0) ui.addDivider(list, 16f);
            addEngineSwitch(list, keys[i], titles[i], subs[i], false, false, true);
        }
        group.addView(list, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, group, 0f);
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
        TextView badge = ui.pill(getString(R.string.variant_final_preset_selected),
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
                + (selected ? ", " + getString(R.string.variant_final_preset_selected) : ""));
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
            toast(getString(R.string.variant_final_preset_unknown, id));
        } else if (!result.failed.isEmpty()) {
            toast(getString(R.string.variant_final_preset_apply_failed,
                    String.join(", ", result.failed)));
        } else {
            toast(getString(R.string.variant_final_preset_applied, presetName(id)));
        }
        saveScroll();
        render();
    }

    private LinearLayout buildPrecision() {
        LinearLayout page = standardPage(R.string.variant_final_precision_title, 0);
        View marker = new View(this);
        marker.setLayoutParams(new LinearLayout.LayoutParams(1, 1));
        anchor("screen:precision", marker);
        content.addView(marker);
        TextView note = ui.body(getString(R.string.variant_final_precision_note), 12.5f,
                palette.muted);
        note.setLineSpacing(0f, 1.16f);
        content.addView(note);

        addSection(content, getString(R.string.variant_final_tuning_primary_title));
        TextView primarySub = ui.body(getString(R.string.variant_final_tuning_primary_sub,
                getString("en".equals(tuningLang())
                        ? R.string.variant_final_lang_en : R.string.variant_final_lang_ru)),
                12f, palette.muted);
        LinearLayout.LayoutParams primarySubLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        primarySubLp.bottomMargin = dp(4f);
        content.addView(primarySub, primarySubLp);
        String lang = tuningLang();
        addPrimaryParamCard("calibration.confidence_known." + lang + ".medium",
                R.string.variant_final_tuning_primary_confidence_known);
        addPrimaryParamCard("calibration.confidence_oov." + lang + ".medium",
                R.string.variant_final_tuning_primary_confidence_oov);
        addPrimaryParamCard("calibration.evidence_known." + lang + ".medium",
                R.string.variant_final_tuning_primary_evidence_known);
        addPrimaryParamCard("calibration.margin_known." + lang + ".medium",
                R.string.variant_final_tuning_primary_margin_known);
        addPrimaryParamCard("calibration.elongation_confidence_relief",
                R.string.variant_final_tuning_primary_relief_elongation);
        addPrimaryParamCard("calibration.user_confidence_relief",
                R.string.variant_final_tuning_primary_relief_user);

        addSection(content, getString(R.string.variant_final_tuning_all_params_title));
        List<TuningParam> catalog = engine.tuningCatalog();
        TextView paramsNote = ui.body(getString(R.string.variant_final_param_group_count,
                catalog.size()) + " · " + getString(R.string.variant_final_param_changed_count,
                countModifiedParams(catalog)), 12f, palette.muted);
        LinearLayout.LayoutParams paramsNoteLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        paramsNoteLp.bottomMargin = dp(4f);
        content.addView(paramsNote, paramsNoteLp);
        addParamGroup(content, "lengths", R.string.variant_final_param_group_lengths, catalog);
        addParamGroup(content, "confidence_oov",
                R.string.variant_final_param_group_confidence_oov, catalog);
        addParamGroup(content, "confidence_known",
                R.string.variant_final_param_group_confidence_known, catalog);
        addParamGroup(content, "evidence_oov",
                R.string.variant_final_param_group_evidence_oov, catalog);
        addParamGroup(content, "evidence_known",
                R.string.variant_final_param_group_evidence_known, catalog);
        addParamGroup(content, "margin_oov", R.string.variant_final_param_group_margin_oov, catalog);
        addParamGroup(content, "margin_known", R.string.variant_final_param_group_margin_known,
                catalog);
        addParamGroup(content, "reliefs", R.string.variant_final_param_group_reliefs, catalog);

        addSection(content, getString(R.string.variant_final_precision_rare_title));
        MaterialCardView rare = ui.card();
        LinearLayout rareList = ui.column();
        rareList.setPadding(0, dp(4f), 0, dp(4f));
        addEngineSwitch(rareList, "record_gestures",
                R.string.variant_final_dev_record_gestures,
                R.string.variant_final_dev_record_gestures_sub, false, false, true);
        rare.addView(rareList, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, rare, 0f);

        addSection(content, getString(R.string.variant_final_tuner_title));
        tunerHost = new FrameLayout(this);
        anchor("screen:tuner", tunerHost);
        content.addView(tunerHost);
        rebuildTunerCard();
        addResetTuningCard();
        return page;
    }

    private void addEngineSwitch(LinearLayout parent, String key, int titleRes, int subRes,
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
            if (refreshTuner) rebuildTunerCard();
            updatePresetSelectionInPlace();
            return true;
        });
        if (anchorIt) anchor("toggle:" + key, row);
        parent.addView(row);
    }

    private void addResetTuningCard() {
        MaterialCardView card = ui.clickableCard(palette.card, palette.line, 18f,
                v -> showConfirmDialog(getString(R.string.variant_final_reset_confirm_title),
                        getString(R.string.variant_final_reset_confirm_message),
                        getString(R.string.variant_final_reset_confirm_ok), true,
                        this::resetTuningBackend));
        LinearLayout col = ui.column();
        col.setPadding(dp(16f), dp(12f), dp(16f), dp(12f));
        col.addView(ui.heading(getString(R.string.variant_final_reset_tuning), 14.5f, palette.warn));
        TextView sub = ui.body(getString(R.string.variant_final_reset_tuning_sub), 12f,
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
            toast(getString(R.string.variant_final_reset_failed,
                    String.join(", ", result.failed)));
        } else {
            toast(getString(R.string.variant_final_reset_done));
        }
        saveScroll();
        render();
    }

    private void logTuningApply(String presetId, TuningSettings.ApplyResult result) {
        String fields = "ok=" + result.ok() + " unknown=" + result.unknown
                + " applied=" + result.applied.size() + " failed=" + result.failed.size()
                + (presetId != null ? " id=" + presetId : "");
        trace(presetId != null ? "tuning.preset" : "tuning.reset", fields);
    }

    private int countModifiedParams(List<TuningParam> catalog) {
        int count = 0;
        for (TuningParam param : catalog) {
            double current = tuningValueOr(param.key, param.defaultValue);
            if (VariantFinalTuningModel.differs(current, param.defaultValue, param.step)) count++;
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
            return number + " " + getString(R.string.variant_final_param_unit_chars);
        }
        return number;
    }

    private int groupTitleFor(String subgroup) {
        switch (subgroup == null ? "" : subgroup) {
            case "lengths": return R.string.variant_final_param_group_lengths;
            case "confidence_oov": return R.string.variant_final_param_group_confidence_oov;
            case "confidence_known": return R.string.variant_final_param_group_confidence_known;
            case "evidence_oov": return R.string.variant_final_param_group_evidence_oov;
            case "evidence_known": return R.string.variant_final_param_group_evidence_known;
            case "margin_oov": return R.string.variant_final_param_group_margin_oov;
            case "margin_known": return R.string.variant_final_param_group_margin_known;
            case "reliefs": return R.string.variant_final_param_group_reliefs;
            default: return R.string.variant_final_tuning_advanced_title;
        }
    }

    private int groupDescriptionFor(TuningParam param) {
        if (param == null) return 0;
        switch (param.subgroup == null ? "" : param.subgroup) {
            case "lengths": return R.string.variant_final_param_group_lengths_sub;
            case "confidence_oov": return R.string.variant_final_param_group_confidence_oov_sub;
            case "confidence_known": return R.string.variant_final_param_group_confidence_known_sub;
            case "evidence_oov": return R.string.variant_final_param_group_evidence_oov_sub;
            case "evidence_known": return R.string.variant_final_param_group_evidence_known_sub;
            case "margin_oov": return R.string.variant_final_param_group_margin_oov_sub;
            case "margin_known": return R.string.variant_final_param_group_margin_known_sub;
            case "reliefs": return R.string.variant_final_param_group_reliefs_sub;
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
                return getString(R.string.variant_final_param_label_length_short);
            }
            if (param.key.endsWith(".medium_max_len")) {
                return getString(R.string.variant_final_param_label_length_medium);
            }
            return getString(R.string.variant_final_param_label_length_long);
        }
        if ("reliefs".equals(param.subgroup)) {
            if (param.key.endsWith("elongation_confidence_relief")) {
                return getString(R.string.variant_final_tuning_primary_relief_elongation);
            }
            if (param.key.endsWith("user_confidence_relief")) {
                return getString(R.string.variant_final_tuning_primary_relief_user);
            }
            return getString(R.string.variant_final_param_label_elongation_margin_relief);
        }
        return getString(groupTitleFor(param.subgroup));
    }

    private String paramSubtitle(TuningParam param) {
        if ("lengths".equals(param.subgroup) || "reliefs".equals(param.subgroup)) {
            return param.key;
        }
        String lang = "en".equalsIgnoreCase(param.lang)
                ? getString(R.string.variant_final_param_lang_en)
                : getString(R.string.variant_final_param_lang_ru);
        String bucket;
        if ("short".equals(param.bucket)) bucket = getString(R.string.variant_final_param_bucket_short);
        else if ("medium".equals(param.bucket)) bucket = getString(R.string.variant_final_param_bucket_medium);
        else if ("long".equals(param.bucket)) bucket = getString(R.string.variant_final_param_bucket_long);
        else bucket = getString(R.string.variant_final_param_bucket_extra_long);
        return lang + " · " + bucket;
    }

    private TextView buildWhatChanges(TuningParam param) {
        String desc = groupDescriptionText(param);
        if (desc == null || desc.isEmpty()) return null;
        String prefix = getString(R.string.variant_final_param_what);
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
        return VariantFinalTuningModel.snapToStep(value, param.minValue, param.maxValue, step);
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
        TextView meta = ui.body(getString(R.string.variant_final_param_range_default,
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
        final MaterialButton reset = ui.button(getString(R.string.variant_final_param_reset_action),
                VariantFinalUIKit.BUTTON_TEXT);
        reset.setMinimumHeight(dp(40f));
        reset.setVisibility(VariantFinalTuningModel.differs(current, param.defaultValue, param.step)
                ? View.VISIBLE : View.GONE);
        reset.setContentDescription(getString(R.string.variant_final_param_reset_action)
                + " " + getString(titleRes));
        reset.setOnClickListener(v -> {
            if (applyTuningValue(param.key, param.defaultValue)) {
                double actual = tuningValueOr(param.key, param.defaultValue);
                slider.setValue(progressFor(param, actual));
                valuePill.setText(formatParamValue(param, actual));
                reset.setVisibility(VariantFinalTuningModel.differs(actual, param.defaultValue,
                        param.step) ? View.VISIBLE : View.GONE);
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
                if (!VariantFinalTuningModel.differs(value,
                        tuningValueOr(param.key, param.defaultValue), param.step)) return;
                if (applyTuningValue(param.key, value)) {
                    double actual = tuningValueOr(param.key, param.defaultValue);
                    valuePill.setText(formatParamValue(param, actual));
                    reset.setVisibility(VariantFinalTuningModel.differs(actual, param.defaultValue,
                            param.step) ? View.VISIBLE : View.GONE);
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
            toast(getString(R.string.variant_final_param_sheet_failed, key));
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
            if (VariantFinalTuningModel.differs(current, p.defaultValue, p.step)) modified++;
        }
        final boolean open = paramGroupOpen.containsKey(subgroup)
                ? Boolean.TRUE.equals(paramGroupOpen.get(subgroup))
                : ("lengths".equals(subgroup) || "reliefs".equals(subgroup));
        paramGroupOpen.put(subgroup, open);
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
        String subText = getString(R.string.variant_final_param_group_count, params.size());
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
            header.addView(ui.pill(getString(R.string.variant_final_param_changed_count, modified),
                    palette.accentSoft, palette.accentText), modLp);
        }
        ImageView chev = iconView(open ? R.drawable.variant_final_ic_up
                : R.drawable.variant_final_ic_down, 20, palette.muted);
        LinearLayout.LayoutParams chevLp = new LinearLayout.LayoutParams(dp(20f), dp(20f));
        chevLp.leftMargin = dp(6f);
        header.addView(chev, chevLp);
        col.addView(header);

        LinearLayout body = ui.column();
        View divider = ui.divider();
        body.addView(divider, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1f)));
        for (TuningParam p : params) body.addView(buildParamRow(p));
        if (open) {
            body.setVisibility(View.VISIBLE);
            body.setAlpha(1f);
        } else {
            body.setVisibility(View.GONE);
            body.setAlpha(0f);
            LinearLayout.LayoutParams bodyLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0);
            body.setLayoutParams(bodyLp);
        }
        col.addView(body);
        header.setOnClickListener(v -> {
            boolean nowOpen = !Boolean.TRUE.equals(paramGroupOpen.get(subgroup));
            paramGroupOpen.put(subgroup, nowOpen);
            chev.animate().rotation(nowOpen ? 180f : 0f)
                    .setDuration(ANIM_FAST_MS).start();
            animateViewVisibility(body, nowOpen, true, ANIM_EXPAND_MS);
            trace("precision.group", "group=" + subgroup + " open=" + nowOpen);
        });
        chev.setRotation(0f);
        chev.setContentDescription(getString(titleRes));
        card.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(parent, card, 10f);
    }

    private View buildParamRow(TuningParam p) {
        double current = tuningValueOr(p.key, p.defaultValue);
        boolean modified = VariantFinalTuningModel.differs(current, p.defaultValue, p.step);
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
        if (modified) sub = getString(R.string.variant_final_param_modified) + " · " + sub;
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
        content.addView(ui.label(getString(R.string.variant_final_param_sheet_title), 11.5f,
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
        TextView meta = ui.body(getString(R.string.variant_final_param_sheet_range,
                formatNumber(param.minValue, param.isInt()),
                formatNumber(param.maxValue, param.isInt()),
                formatNumber(param.step, param.isInt()))
                + "\n" + getString(R.string.variant_final_param_sheet_default,
                formatParamValue(param, param.defaultValue))
                + "\n" + getString(R.string.variant_final_param_sheet_key, param.key),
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
                if (VariantFinalTuningModel.differs(value, lastApplied[0], param.step)) {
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
        MaterialButton reset = ui.button(getString(R.string.variant_final_param_sheet_reset),
                VariantFinalUIKit.BUTTON_OUTLINED);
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
        MaterialButton done = ui.button(getString(R.string.variant_final_param_sheet_done),
                VariantFinalUIKit.BUTTON_PRIMARY);
        LinearLayout.LayoutParams doneLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(48f));
        doneLp.topMargin = dp(10f);
        done.setOnClickListener(v -> {
            if (VariantFinalTuningModel.differs(pending[0], lastApplied[0], param.step)) {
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
            VariantFinalUIKit.styleBottomSheetWindow(dialog, palette);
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

    private void rebuildTunerCard() {
        if (tunerHost == null) return;
        tunerHost.removeAllViews();
        TunerStatus status = engine.tunerStatus();
        if (status == null) status = TunerStatus.defaults();
        final TunerStatus current = status;
        MaterialCardView card = ui.card();
        LinearLayout col = ui.column();
        col.setPadding(0, dp(4f), 0, dp(12f));
        col.addView(ui.switchRow(getString(R.string.variant_final_tuner_enable),
                getString(R.string.variant_final_tuner_enable_sub), current.enabled, on -> {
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
        body.addView(ui.body(getString(R.string.variant_final_tuner_status,
                current.enabled ? getString(R.string.variant_final_tuner_enabled_on)
                        : getString(R.string.variant_final_tuner_enabled_off),
                current.windowSignals, current.totalSignals), 12.5f, palette.ink));
        TextView counts = ui.body(getString(R.string.variant_final_tuner_counts,
                current.acceptedCorrections, current.manualPicks, current.undos, current.reverts,
                current.backspacesAfterCommit), 11.5f, palette.muted);
        body.addView(counts);
        body.addView(ui.body(getString(R.string.variant_final_tuner_applies,
                current.applies, delta), 11.5f, palette.muted));
        if (engine.incognito()) {
            body.addView(ui.body(getString(R.string.variant_final_tuner_incognito), 11.5f,
                    palette.warn));
        }
        body.addView(ui.body(getString(R.string.variant_final_tuner_apply_hint), 11.5f,
                palette.muted));
        LinearLayout buttons = ui.row();
        LinearLayout.LayoutParams btnLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        btnLp.topMargin = dp(10f);
        MaterialButton apply = ui.button(getString(R.string.variant_final_tuner_apply),
                VariantFinalUIKit.BUTTON_TONAL);
        LinearLayout.LayoutParams applyLp = new LinearLayout.LayoutParams(0, dp(48f), 1f);
        applyLp.rightMargin = dp(8f);
        apply.setOnClickListener(v -> applyTunerAction());
        buttons.addView(apply, applyLp);
        MaterialButton reset = ui.button(getString(R.string.variant_final_tuner_reset),
                VariantFinalUIKit.BUTTON_OUTLINED);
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
            toast(getString(R.string.variant_final_tuner_apply_disabled));
            return;
        }
        long have = Math.max(status.windowSignals, status.sampleSize());
        if (have < 24) {
            toast(getString(R.string.variant_final_tuner_apply_need, have));
            return;
        }
        boolean ok = engine.applyTuner();
        engine.flushState();
        trace("tuner.apply", "ok=" + ok);
        TunerStatus after = engine.tunerStatus();
        long delta = after == null ? 0L : after.lastDeltaMilli;
        if (ok && delta != 0L) {
            toast(getString(R.string.variant_final_tuner_applied,
                    String.format(Locale.ROOT, "%+.3f", delta / 1000.0)));
        } else {
            toast(getString(R.string.variant_final_tuner_no_change));
        }
        notifyService();
        rebuildTunerCard();
    }

    private void resetTunerAction() {
        boolean ok = engine.resetTuner();
        engine.flushState();
        trace("tuner.reset", "ok=" + ok);
        toast(getString(R.string.variant_final_tuner_reset_done));
        notifyService();
        rebuildTunerCard();
    }

    // ---------------------------------------------------------------------
    // APPEARANCE
    // ---------------------------------------------------------------------

    private LinearLayout buildAppearance() {
        LinearLayout page = newPage();
        MaterialToolbar toolbar = ui.toolbar(getString(R.string.variant_final_appearance_title),
                null, true, v -> goBack());
        this.toolbar = toolbar;
        page.addView(toolbar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(64f)));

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

        LinearLayout previewHead = ui.row();
        previewHead.setGravity(Gravity.CENTER_VERTICAL);
        previewHead.addView(ui.label(getString(R.string.variant_final_appearance_title), 10.5f,
                palette.muted), new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        MaterialButton fullscreen = ui.button(getString(R.string.variant_final_open_preview),
                VariantFinalUIKit.BUTTON_TONAL);
        fullscreen.setMinimumHeight(dp(36f));
        fullscreen.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        fullscreen.setPadding(dp(8f), dp(4f), dp(8f), dp(4f));
        fullscreen.setIconResource(R.drawable.variant_final_ic_fullscreen);
        fullscreen.setIconSize(dp(16f));
        fullscreen.setIconPadding(dp(4f));
        fullscreen.setIconTint(ColorStateList.valueOf(palette.accentText));
        fullscreen.setOnClickListener(v -> navigate(Screen.PREVIEW, null));
        previewHead.addView(fullscreen);
        LinearLayout.LayoutParams headLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        headLp.bottomMargin = dp(6f);
        host.addView(previewHead, headLp);

        MaterialCardView previewCard = ui.card(palette.card, palette.line, 20f);
        LinearLayout col = ui.column();
        col.setPadding(dp(12f), dp(10f), dp(12f), dp(12f));

        LinearLayout incomingRow = ui.row();
        TextView incoming = ui.body(getString(R.string.variant_final_preview_chat_incoming),
                14f, palette.ink);
        incoming.setPadding(dp(12f), dp(8f), dp(12f), dp(8f));
        incoming.setBackground(ui.rounded(palette.cardSoft, 16f));
        incoming.setMaxLines(1);
        incoming.setEllipsize(android.text.TextUtils.TruncateAt.END);
        incomingRow.addView(incoming);
        col.addView(incomingRow);

        LinearLayout outgoingRow = ui.row();
        outgoingRow.setGravity(Gravity.END);
        appearanceBubbleView = ui.body("", 14.5f, palette.onAccent);
        appearanceBubbleView.setPadding(dp(12f), dp(8f), dp(12f), dp(8f));
        appearanceBubbleView.setSingleLine(true);
        appearanceBubbleView.setEllipsize(android.text.TextUtils.TruncateAt.END);
        appearanceBubbleView.setMaxWidth(dp(220f));
        appearanceBubbleView.setBackground(ui.rounded(palette.accent, 16f));
        outgoingRow.addView(appearanceBubbleView);
        LinearLayout.LayoutParams outgoingLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        outgoingLp.topMargin = dp(6f);
        col.addView(outgoingRow, outgoingLp);
        updateAppearanceBubble(engine.text());

        int screenWidth = getResources().getDisplayMetrics().widthPixels;
        int frameWidth = Math.max(dp(200f), screenWidth - dp(32f) - dp(24f));
        final FrameLayout keyboardFrame = new FrameLayout(this);
        appearanceKeyboardFrame = keyboardFrame;
        keyboardFrame.setBackground(ui.roundedStroke(surface, palette.line, 1f, 18f));
        keyboardFrame.setClipToOutline(true);
        keyboardFrame.setClipChildren(true);
        keyboardView = new KeyboardView(this);
        keyboardView.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP));
        keyboardView.setListener(new KeyboardView.Listener() {
            @Override public void onTextChanged(String text) {
                updateAppearanceBubble(text);
            }
        });
        keyboardFrame.addView(keyboardView);
        keyboardView.start();
        int initialHeight = measureKeyboardHeight(keyboardView, frameWidth);
        appearanceKeyboardFrameHeight = initialHeight;
        ViewGroup.LayoutParams kbLp = keyboardView.getLayoutParams();
        kbLp.height = initialHeight;
        keyboardView.setLayoutParams(kbLp);
        LinearLayout.LayoutParams frameLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, initialHeight);
        frameLp.topMargin = dp(8f);
        col.addView(keyboardFrame, frameLp);
        previewCard.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        host.addView(previewCard);
        keyboardFrame.post(() -> {
            if (appearanceKeyboardFrame != keyboardFrame) return;
            int actualWidth = keyboardFrame.getWidth();
            if (actualWidth > 0 && Math.abs(actualWidth - frameWidth) > 1) {
                updateAppearancePreviewHeight(false);
            }
        });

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
                ? getString(R.string.variant_final_theme_system) + " → "
                    + displayThemeName(activeTheme)
                : displayThemeName(activeTheme);
        TextView titleView = ui.heading(title, 14.5f, palette.ink);
        titleView.setSingleLine(true);
        titleView.setEllipsize(android.text.TextUtils.TruncateAt.END);
        selectedTexts.addView(titleView);
        TextView captionView = ui.body(themeCaption(activeTheme), 12f, palette.muted);
        captionView.setSingleLine(true);
        captionView.setEllipsize(android.text.TextUtils.TruncateAt.END);
        selectedTexts.addView(captionView);
        host.addView(selectedRow, selectedLp);

        updateAppearanceBubble(engine.text());
    }

    private void updateAppearanceBubble(String text) {
        if (appearanceBubbleView == null) return;
        String shown = text == null ? "" : text;
        appearanceBubbleView.setText(shown.isEmpty()
                ? getString(R.string.variant_final_preview_chat_empty) : shown);
        appearanceBubbleView.setTextColor(palette.onAccent);
    }

    private void buildAppearanceSettings(LinearLayout parent) {
        addSection(parent, getString(R.string.variant_final_theme_section));
        final List<Engine.Theme> themes = themeChoices();
        final String stored = selectedStoredTheme();
        int selectedIndex = 0;
        Engine.Theme systemDisplay = engine.theme();
        for (int i = 0; i < themes.size(); i++) {
            if (VariantFinalThemeState.matches(stored, themes.get(i).key,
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
            boolean selected = VariantFinalThemeState.matches(stored, theme.key, system);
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

        addSection(parent, getString(R.string.variant_final_size_title));
        MaterialCardView sizeCard = ui.card();
        LinearLayout sizeCol = ui.column();
        sizeCol.setPadding(dp(16f), dp(12f), dp(16f), dp(12f));
        String savedSize = KeyboardSize.normalize(prefs.getString("keyboard_size", "M"));
        int sizeIndex = KeyboardSize.index(savedSize);
        LinearLayout sizeHead = ui.row();
        sizeHead.addView(ui.heading(getString(R.string.variant_final_size_title), 15.5f,
                palette.ink), new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final TextView sizePill = ui.pill(savedSize, palette.accentSoft, palette.accentText);
        sizeHead.addView(sizePill);
        sizeCol.addView(sizeHead);
        final Slider sizeSlider = ui.slider(0f, (float) (KeyboardSize.KEYS.length - 1), 1f,
                (float) sizeIndex);
        sizeSlider.setLabelFormatter(v -> KeyboardSize.KEYS[Math.max(0, Math.min(
                KeyboardSize.KEYS.length - 1, Math.round(v)))]);
        sizeSlider.setContentDescription(getString(R.string.variant_final_size_title));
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
                updateAppearancePreviewHeight(true);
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

        addSection(parent, getString(R.string.variant_final_text_size_title));
        String savedTextSize = KeyboardTextSize.normalize(
                prefs.getString(KeyboardTextSize.PREFS_KEY, KeyboardTextSize.DEFAULT));
        int textSizeIndex = 0;
        for (int i = 0; i < KeyboardTextSize.KEYS.length; i++) {
            if (KeyboardTextSize.KEYS[i].equals(savedTextSize)) textSizeIndex = i;
        }
        final String[] textSizeLabels = {
                getString(R.string.variant_final_text_size_adaptive),
                getString(R.string.variant_final_text_size_small),
                getString(R.string.variant_final_text_size_large),
                getString(R.string.variant_final_text_size_xlarge)};
        final String[] textSizeCd = {
                getString(R.string.variant_final_text_size_adaptive_cd),
                getString(R.string.variant_final_text_size_small),
                getString(R.string.variant_final_text_size_large),
                getString(R.string.variant_final_text_size_xlarge)};
        VariantFinalUIKit.Segment textSegment = ui.segment(textSizeLabels, textSizeIndex, index -> {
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

        addSection(parent, getString(R.string.variant_final_font_title));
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
            Typeface typeface = VariantFinalUIKit.assetTypeface(this, "data/fonts/" + entry.file,
                    ui.medium());
            sampleCol.addView(ui.text(getString(R.string.variant_final_font_sample), 17f,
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

        addSection(parent, getString(R.string.variant_final_keys_title));
        MaterialCardView optionsCard = ui.card();
        LinearLayout optionsCol = ui.column();
        optionsCol.setPadding(0, dp(4f), 0, dp(4f));
        optionsCol.addView(ui.switchRow(getString(R.string.variant_final_keys_transparent),
                getString(R.string.variant_final_keys_transparent_sub),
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
        optionsCol.addView(ui.switchRow(getString(R.string.variant_final_keys_boxed),
                getString(R.string.variant_final_keys_boxed_sub),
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
        optionsCol.addView(ui.switchRow(getString(R.string.variant_final_keys_hints),
                getString(R.string.variant_final_keys_hints_sub),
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

        addSection(parent, getString(R.string.variant_final_space_label));
        TextView spaceSub = ui.body(getString(R.string.variant_final_space_label_sub), 12f,
                palette.muted);
        LinearLayout.LayoutParams spaceSubLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        spaceSubLp.bottomMargin = dp(6f);
        parent.addView(spaceSub, spaceSubLp);
        String spaceLabel = prefs.getString("space_label", "layout");
        int spaceIndex = "app".equals(spaceLabel) ? 1 : ("off".equals(spaceLabel) ? 2 : 0);
        VariantFinalUIKit.Segment spaceSegment = ui.segment(new String[]{
                getString(R.string.variant_final_space_label_layout),
                getString(R.string.variant_final_space_label_app),
                getString(R.string.variant_final_space_label_off)}, spaceIndex, index -> {
            String value = index == 1 ? "app" : (index == 2 ? "off" : "layout");
            prefs.edit().putString("space_label", value).apply();
            if (keyboardView != null) keyboardView.setSpaceLabelMode(value);
            notifyService();
            trace("appearance.space_label", "value=" + value);
        });
        parent.addView(spaceSegment, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        anchor("control:space_label", spaceSegment);

        addSection(parent, getString(R.string.variant_final_keys_icon_style));
        String iconStyle = IconStyle.normalize(prefs.getString(IconStyle.PREFS_KEY,
                IconStyle.OUTLINE));
        VariantFinalUIKit.Segment iconSegment = ui.segment(
                new String[]{getString(R.string.variant_final_keys_icon_outline),
                        getString(R.string.variant_final_keys_icon_filled)},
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
        VariantFinalMiniKeyboard mini = new VariantFinalMiniKeyboard(this, display, false);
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
            chosenRow.addView(iconView(R.drawable.variant_final_ic_check, 16, palette.accentText));
            TextView chosen = ui.label(getString(R.string.variant_final_theme_selected), 12f,
                    palette.accentText);
            LinearLayout.LayoutParams chosenLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            chosenLp.leftMargin = dp(4f);
            chosenRow.addView(chosen, chosenLp);
            col.addView(chosenRow, actionLp);
        } else {
            MaterialButton apply = ui.button(getString(R.string.variant_final_theme_apply),
                    VariantFinalUIKit.BUTTON_TONAL);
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
        if (index <= 2) return getString(R.string.variant_final_size_small);
        if (index <= 5) return getString(R.string.variant_final_size_normal);
        return getString(R.string.variant_final_size_xlarge);
    }

    // ---------------------------------------------------------------------
    // FULLSCREEN PREVIEW
    // ---------------------------------------------------------------------

    private LinearLayout buildPreview() {
        LinearLayout page = standardPage(R.string.variant_final_preview_title, 0);
        Engine.Theme theme = engine.theme();
        String stored = selectedStoredTheme();
        TextView themeInfo = ui.body(ThemeResolver.isSystem(stored)
                ? getString(R.string.variant_final_theme_system) + " → "
                    + displayThemeName(theme)
                : displayThemeName(theme) + " · " + themeCaption(theme), 12.5f,
                palette.muted);
        content.addView(themeInfo, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        MaterialCardView chatCard = ui.card();
        LinearLayout chatCol = ui.column();
        chatCol.setPadding(dp(14f), dp(14f), dp(14f), dp(14f));
        LinearLayout incomingRow = ui.row();
        LinearLayout incomingCol = ui.column();
        TextView incoming = ui.body(getString(R.string.variant_final_preview_chat_incoming), 14.5f,
                palette.ink);
        incoming.setPadding(dp(12f), dp(8f), dp(12f), dp(8f));
        incoming.setBackground(ui.rounded(palette.cardSoft, 16f));
        incomingCol.addView(incoming);
        incomingCol.addView(ui.body(getString(R.string.variant_final_preview_chat_time), 10.5f,
                palette.muted));
        incomingRow.addView(incomingCol);
        chatCol.addView(incomingRow);

        final TextView[] bubble = new TextView[1];
        LinearLayout outgoingRow = ui.row();
        outgoingRow.setGravity(Gravity.END);
        TextView bubbleView = ui.body("", 15f, palette.onAccent);
        bubbleView.setPadding(dp(14f), dp(9f), dp(14f), dp(9f));
        bubbleView.setSingleLine(true);
        bubbleView.setEllipsize(android.text.TextUtils.TruncateAt.END);
        bubbleView.setMaxWidth(dp(230f));
        bubbleView.setBackground(ui.rounded(palette.accent, 16f));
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
            if (VariantFinalThemeState.matches(stored, themes.get(i).key,
                    ThemeResolver.isSystem(themes.get(i).key))) {
                idx = i;
                break;
            }
        }
        LinearLayout controls = ui.row();
        LinearLayout.LayoutParams controlsLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        controlsLp.topMargin = dp(12f);
        MaterialButton prev = ui.button(getString(R.string.variant_final_preview_prev_theme),
                VariantFinalUIKit.BUTTON_OUTLINED);
        prev.setOnClickListener(v -> stepPreviewTheme(-1));
        controls.addView(prev, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(46f)));
        TextView counter = ui.heading(getString(R.string.variant_final_preview_counter, idx + 1,
                themes.size()), 14f, palette.ink);
        counter.setGravity(Gravity.CENTER);
        controls.addView(counter, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        MaterialButton next = ui.button(getString(R.string.variant_final_preview_next_theme),
                VariantFinalUIKit.BUTTON_OUTLINED);
        next.setOnClickListener(v -> stepPreviewTheme(1));
        controls.addView(next, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(46f)));
        content.addView(controls, controlsLp);
        TextView hint = ui.body(getString(R.string.variant_final_preview_hint), 12.5f, palette.muted);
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
        bubble.setText(empty ? getString(R.string.variant_final_preview_chat_empty) : shown);
        bubble.setTextColor(palette.onAccent);
    }

    private void stepPreviewTheme(int delta) {
        List<Engine.Theme> themes = themeChoices();
        String stored = selectedStoredTheme();
        int idx = 0;
        for (int i = 0; i < themes.size(); i++) {
            if (VariantFinalThemeState.matches(stored, themes.get(i).key,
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
        LinearLayout page = standardPage(R.string.variant_final_sound_title, 0);
        addSection(content, getString(R.string.variant_final_sound_section));
        MaterialCardView soundCard = ui.card();
        LinearLayout soundCol = ui.column();
        soundCol.setPadding(0, dp(4f), 0, dp(10f));
        boolean soundOn = prefs.getBoolean("sound", true);
        final Slider[] volumeRef = new Slider[1];
        soundCol.addView(ui.switchRow(getString(R.string.variant_final_sound_enabled),
                getString(R.string.variant_final_sound_enabled_sub), soundOn, on -> {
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
        volumeHead.addView(ui.heading(getString(R.string.variant_final_sound_volume), 15.5f,
                palette.ink), new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final TextView volumePill = ui.pill(getString(R.string.variant_final_sound_volume_value,
                volume), palette.cardSoft, palette.ink);
        volumeHead.addView(volumePill);
        volumeBox.addView(volumeHead);
        final Slider volumeSlider = ui.slider(0f, 100f, 5f, (float) volume);
        volumeSlider.setEnabled(soundOn);
        volumeSlider.setAlpha(soundOn ? 1f : 0.45f);
        volumeSlider.setContentDescription(getString(R.string.variant_final_sound_volume));
        volumeSlider.addOnChangeListener((slider, value, fromUser) -> {
            if (!fromUser) return;
            int v = Math.max(0, Math.min(100, Math.round(value)));
            volumePill.setText(getString(R.string.variant_final_sound_volume_value, v));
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

        addSection(content, getString(R.string.variant_final_vibration_section));
        MaterialCardView vibrateCard = ui.card();
        LinearLayout vibrateCol = ui.column();
        vibrateCol.setPadding(0, dp(4f), 0, dp(10f));
        boolean vibrateOn = prefs.getBoolean("vibrate", true);
        vibrateCol.addView(ui.switchRow(getString(R.string.variant_final_vibrate_enabled),
                getString(R.string.variant_final_vibrate_enabled_sub), vibrateOn, on -> {
                    prefs.edit().putBoolean("vibrate", on).apply();
                    logSetting("vibrate", String.valueOf(on));
                    notifyService();
                    return true;
                }));
        ui.addDivider(vibrateCol, 16f);
        final LinearLayout[] durationBoxRef = new LinearLayout[1];
        boolean ticksOn = flag("flag_haptic_ticks");
        LinearLayout ticksRow = ui.switchRow(getString(R.string.variant_final_haptic_ticks),
                getString(R.string.variant_final_haptic_ticks_sub), ticksOn, on -> {
                    if (!engine.setSetting("flag_haptic_ticks", on)) return false;
                    engine.flushState();
                    logSetting("haptic_ticks", String.valueOf(on));
                    notifyService();
                    if (durationBoxRef[0] != null) {
                        durationBoxRef[0].setVisibility(on ? View.VISIBLE : View.GONE);
                    }
                    return true;
                });
        vibrateCol.addView(ticksRow);
        anchor("toggle:haptic_ticks", ticksRow);
        ui.addDivider(vibrateCol, 16f);
        int duration = HapticSettings.clampDuration(prefs.getInt(
                HapticSettings.DURATION_KEY, HapticSettings.DEFAULT_DURATION_MS));
        LinearLayout durationBox = ui.column();
        durationBox.setPadding(dp(16f), dp(10f), dp(16f), dp(8f));
        durationBox.setVisibility(ticksOn ? View.VISIBLE : View.GONE);
        LinearLayout durationHead = ui.row();
        durationHead.addView(ui.heading(getString(R.string.variant_final_haptic_duration), 15.5f,
                palette.ink), new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final TextView durationPill = ui.pill(getString(
                R.string.variant_final_haptic_duration_value, duration), palette.cardSoft,
                palette.ink);
        durationHead.addView(durationPill);
        durationBox.addView(durationHead);
        final Slider durationSlider = ui.slider(HapticSettings.MIN_DURATION_MS,
                HapticSettings.MAX_DURATION_MS, 1f, duration);
        durationSlider.setLabelFormatter(v -> getString(
                R.string.variant_final_haptic_duration_value, Math.round(v)));
        durationSlider.setContentDescription(getString(R.string.variant_final_haptic_duration));
        durationSlider.addOnChangeListener((slider, value, fromUser) -> {
            if (!fromUser) return;
            int v = HapticSettings.clampDuration(Math.round(value));
            durationPill.setText(getString(R.string.variant_final_haptic_duration_value, v));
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

        addSection(content, getString(R.string.variant_final_sound_test_section));
        MaterialCardView testCard = ui.card();
        LinearLayout testCol = ui.column();
        testCol.setPadding(dp(16f), dp(14f), dp(16f), dp(14f));
        testCol.addView(ui.heading(getString(R.string.variant_final_sound_test_title), 16f,
                palette.ink));
        TextView testSub = ui.body(getString(R.string.variant_final_sound_test_sub), 12.5f,
                palette.muted);
        LinearLayout.LayoutParams testSubLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        testSubLp.topMargin = dp(3f);
        testCol.addView(testSub, testSubLp);
        final TextView testResult = ui.body(getString(R.string.variant_final_sound_test_idle),
                13f, palette.muted);
        testResult.setPadding(dp(12f), dp(10f), dp(12f), dp(10f));
        testResult.setBackground(ui.rounded(palette.cardSoft, 12f));
        LinearLayout.LayoutParams resultLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        resultLp.topMargin = dp(10f);
        testCol.addView(testResult, resultLp);
        MaterialButton testButton = ui.button(getString(R.string.variant_final_sound_test_button),
                VariantFinalUIKit.BUTTON_PRIMARY);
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

    private void releaseTestTone() {
        AudioTrack track = activeTestBeep;
        activeTestBeep = null;
        if (track != null) {
            try {
                if (track.getPlayState() == AudioTrack.PLAYSTATE_PLAYING) track.stop();
            } catch (Throwable ignored) {
            }
            try {
                track.release();
            } catch (Throwable ignored) {
            }
        }
        ToneGenerator tone = activeTestTone;
        activeTestTone = null;
        if (tone != null) {
            try {
                tone.release();
            } catch (Throwable ignored) {
            }
        }
    }

    private boolean playPcmBeep(int volume) {
        releaseTestTone();
        final int sampleRate = 44100;
        final int durationMs = 140;
        int count = sampleRate * durationMs / 1000;
        short[] pcm = new short[count];
        double amplitude = 0.58;
        int fadeIn = 180;
        int fadeOut = 1200;
        for (int i = 0; i < count; i++) {
            double envelope = Math.min(1.0, Math.min(i / (double) fadeIn,
                    (count - 1 - i) / (double) fadeOut));
            double wave = Math.sin(2.0 * Math.PI * 880.0 * i / sampleRate);
            pcm[i] = (short) (wave * amplitude * envelope * Short.MAX_VALUE);
        }
        AudioTrack track = null;
        try {
            AudioAttributes attrs = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build();
            AudioFormat format = new AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build();
            track = new AudioTrack.Builder()
                    .setAudioAttributes(attrs)
                    .setAudioFormat(format)
                    .setBufferSizeInBytes(pcm.length * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build();
            if (track.getState() != AudioTrack.STATE_INITIALIZED) {
                trace("sound.test.audio_track", "reason=not_initialized");
                track.release();
                return false;
            }
            int written = track.write(pcm, 0, pcm.length);
            if (written <= 0) {
                trace("sound.test.audio_track", "reason=write_failed written=" + written);
                track.release();
                return false;
            }
            track.setVolume(Math.max(0.08f, Math.min(1f, volume / 100f)));
            track.play();
            final AudioTrack active = track;
            activeTestBeep = active;
            mainHandler.postDelayed(() -> {
                if (activeTestBeep == active) {
                    activeTestBeep = null;
                    try {
                        active.stop();
                    } catch (Throwable ignored) {
                    }
                    try {
                        active.release();
                    } catch (Throwable ignored) {
                    }
                }
            }, durationMs + 180L);
            trace("sound.test.audio_track", "ok=true volume=" + volume);
            return true;
        } catch (Throwable ex) {
            trace("sound.test.audio_track", "reason=exception");
            if (track != null) {
                try {
                    track.release();
                } catch (Throwable ignored) {
                }
            }
            return false;
        }
    }

    private boolean playToneFallback(int volume) {
        ToneGenerator tone = null;
        try {
            tone = new ToneGenerator(AudioManager.STREAM_MUSIC,
                    Math.max(20, Math.min(100, volume)));
            tone.startTone(ToneGenerator.TONE_PROP_BEEP, 140);
            final ToneGenerator active = tone;
            activeTestTone = active;
            mainHandler.postDelayed(() -> {
                if (activeTestTone == active) {
                    activeTestTone = null;
                    try {
                        active.release();
                    } catch (Throwable ignored) {
                    }
                }
            }, 320L);
            trace("sound.test.tone", "ok=true volume=" + volume);
            return true;
        } catch (Throwable ex) {
            trace("sound.test.tone", "reason=exception");
            if (tone != null) {
                try {
                    tone.release();
                } catch (Throwable ignored) {
                }
            }
            return false;
        }
    }

    private void runFeedbackTest(TextView resultView) {
        if (resultView == null) return;
        boolean soundOn = prefs.getBoolean("sound", true);
        boolean vibrateOn = prefs.getBoolean("vibrate", true);
        int volume = Math.max(0, Math.min(100, prefs.getInt("sound_volume", 60)));
        int ms = HapticSettings.clampDuration(prefs.getInt(HapticSettings.DURATION_KEY,
                HapticSettings.DEFAULT_DURATION_MS));
        if (!soundOn && !vibrateOn) {
            resultView.setText(R.string.variant_final_sound_test_off);
            resultView.setTextColor(palette.muted);
            toast(getString(R.string.variant_final_sound_test_off));
            trace("sound.test", "result=off sound_on=false vibrate_on=false reason=toggles_off");
            return;
        }
        String soundStatus = getString(R.string.variant_final_sound_test_sound_off);
        String soundReason = "disabled";
        boolean soundStarted = false;
        int streamVolume = -1;
        if (soundOn) {
            prefs.edit().putInt("sound_volume", volume).apply();
            AudioManager audio = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            if (audio != null) streamVolume = audio.getStreamVolume(AudioManager.STREAM_MUSIC);
            if (volume <= 0) {
                soundStatus = getString(R.string.variant_final_sound_test_sound_on, 0);
                soundReason = "volume_zero";
            } else {
                boolean started = playPcmBeep(volume);
                if (!started) started = playToneFallback(volume);
                if (started) {
                    soundStarted = true;
                    soundReason = streamVolume == 0 ? "stream_muted" : "played";
                    soundStatus = streamVolume == 0
                            ? getString(R.string.variant_final_sound_test_sound_muted, volume)
                            : getString(R.string.variant_final_sound_test_sound_on, volume);
                } else {
                    soundReason = "failed";
                    soundStatus = getString(R.string.variant_final_sound_test_sound_failed);
                }
            }
        }
        String vibStatus = getString(R.string.variant_final_sound_test_vib_off);
        boolean vibrated = false;
        int vibrateMs = 0;
        if (vibrateOn) {
            vibrateMs = flag("flag_haptic_ticks") ? Math.max(15, ms) : Math.max(35, ms);
            vibrated = vibrateNow(vibrateMs);
            if (vibrated) {
                vibStatus = getString(R.string.variant_final_sound_test_vib_on, vibrateMs);
            } else {
                vibStatus = getString(R.string.variant_final_sound_test_vib_failed);
            }
        }
        String result = getString(R.string.variant_final_sound_test_result, soundStatus, vibStatus);
        resultView.setText(result);
        resultView.setTextColor(soundStarted || vibrated ? palette.ink : palette.muted);
        toast(getString(R.string.variant_final_sound_test_toast, soundStatus, vibStatus));
        trace("sound.test", "sound_on=" + soundOn + " vibrate_on=" + vibrateOn
                + " ms=" + ms + " volume=" + volume + " stream_volume=" + streamVolume
                + " sound_started=" + soundStarted + " sound_reason=" + soundReason
                + " vibrated=" + vibrated + " vibrate_ms=" + vibrateMs);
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
        addLanguageOption("ru", getString(R.string.variant_final_lang_ru),
                getString(R.string.variant_final_lang_ru_sub));
        addLanguageOption("en", getString(R.string.variant_final_lang_en),
                getString(R.string.variant_final_lang_en_sub));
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
                    getString(R.string.variant_final_lang_current_sub));
        }
    }

    private void addLanguageOption(String code, String title, String subtitle) {
        for (LanguageOption option : languageOptions) {
            if (option.code.equals(code)) return;
        }
        languageOptions.add(new LanguageOption(code, title, subtitle));
    }

    private LinearLayout buildLanguage() {
        LinearLayout page = standardPage(R.string.variant_final_language_title, 0);
        addSection(content, getString(R.string.variant_final_lang_section));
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
        phoneticCol.addView(ui.switchRow(getString(R.string.variant_final_phonetic),
                getString(R.string.variant_final_phonetic_sub), engine.phonetic(), on -> {
                    if (!engine.setPhonetic(on)) return false;
                    engine.flushState();
                    logSetting("phonetic", String.valueOf(on));
                    notifyService();
                    updateLanguageInfo();
                    return true;
                }));
        phoneticCard.addView(phoneticCol, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        View phoneticRow = phoneticCol.getChildAt(0);
        anchor("toggle:phonetic", phoneticRow);
        addCard(content, phoneticCard, 10f);

        addSection(content, getString(R.string.variant_final_layout_section));
        languageInfoView = ui.body("", 14f, palette.ink);
        languageInfoView.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        languageInfoView.setBackground(ui.roundedStroke(palette.cardSoft, palette.line,
                1f, 20f));
        languageInfoView.setMinimumHeight(dp(60f));
        languageInfoView.setPadding(dp(16f), dp(14f), dp(16f), dp(14f));
        updateLanguageInfo();
        addCard(content, languageInfoView, 0f);
        TextView layoutHint = ui.body(getString(R.string.variant_final_layout_hint), 12f,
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
        sideCol.addView(ui.heading(getString(R.string.variant_final_one_handed), 15.5f,
                palette.ink));
        sideCol.addView(ui.body(getString(R.string.variant_final_one_handed_sub), 12.5f,
                palette.muted));
        VariantFinalUIKit.Segment sideSegment = ui.segment(new String[]{
                getString(R.string.variant_final_one_handed_full),
                getString(R.string.variant_final_one_handed_left),
                getString(R.string.variant_final_one_handed_right)}, sideIndex, index -> {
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

        return page;
    }

    private void updateLanguageInfo() {
        if (languageInfoView == null) return;
        String lang = engine.lang() == null ? "ru" : engine.lang().toLowerCase(Locale.ROOT);
        String langLabel = "en".equals(lang) ? getString(R.string.variant_final_lang_en)
                : ("ru".equals(lang) ? getString(R.string.variant_final_lang_ru)
                : lang.toUpperCase(Locale.ROOT));
        languageInfoView.setText(getString(R.string.variant_final_layout_current,
                engine.layoutKey(), langLabel));
    }

    private void selectLanguage(String code) {
        String previous = engine.lang();
        if (!engine.setLanguage(code)) {
            toast(getString(R.string.variant_final_lang_change_failed, code));
            return;
        }
        prefs.edit().putString("language", code).apply();
        engine.flushState();
        logSetting("language", code);
        notifyService();
        updateLanguageInfo();
        if (languageAdapter != null) languageAdapter.notifyDataSetChanged();
        toast(getString(R.string.variant_final_lang_changed, languageTitle(code)));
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
            LinearLayout wrapper = ui.column();
            wrapper.setLayoutParams(new RecyclerView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            LinearLayout row = ui.row();
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinimumHeight(dp(68f));
            row.setPadding(dp(16f), dp(12f), dp(10f), dp(12f));
            row.setBackground(ui.rowRipple());
            row.setClickable(true);
            row.setFocusable(true);
            LinearLayout texts = ui.column();
            texts.setLayoutParams(new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView title = ui.heading("", 15.5f, palette.ink);
            TextView sub = ui.body("", 12f, palette.muted);
            LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            subLp.topMargin = dp(2f);
            texts.addView(title);
            texts.addView(sub, subLp);
            row.addView(texts);
            FrameLayout radioBox = new FrameLayout(SettingsActivity.this);
            MaterialRadioButton radio = new MaterialRadioButton(SettingsActivity.this);
            radio.setClickable(false);
            radio.setFocusable(false);
            radio.setGravity(Gravity.CENTER);
            radio.setButtonTintList(new ColorStateList(
                    new int[][]{{android.R.attr.state_checked}, {}},
                    new int[]{palette.accent, palette.lineStrong}));
            radio.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            radioBox.addView(radio, new FrameLayout.LayoutParams(dp(48f), dp(48f), Gravity.CENTER));
            row.addView(radioBox, new LinearLayout.LayoutParams(dp(48f), dp(48f)));
            wrapper.addView(row, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            View divider = ui.divider();
            LinearLayout.LayoutParams divLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(1f));
            divLp.leftMargin = dp(16f);
            wrapper.addView(divider, divLp);
            return new LanguageHolder(wrapper, row, title, sub, radio, divider);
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
            holder.divider.setVisibility(position < languageOptions.size() - 1
                    ? View.VISIBLE : View.GONE);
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
        final View divider;

        LanguageHolder(LinearLayout wrapper, LinearLayout row, TextView title, TextView sub,
                MaterialRadioButton radio, View divider) {
            super(wrapper);
            this.row = row;
            this.title = title;
            this.sub = sub;
            this.radio = radio;
            this.divider = divider;
        }
    }

    // ---------------------------------------------------------------------
    // GESTURES
    // ---------------------------------------------------------------------

    private LinearLayout buildGestures() {
        LinearLayout page = standardPage(R.string.variant_final_gestures_title, 0);
        MaterialCardView schema = ui.card(palette.cardSoft, palette.line, 18f);
        LinearLayout schemaCol = ui.column();
        schemaCol.setPadding(dp(16f), dp(12f), dp(16f), dp(12f));
        String[] lines = {
                getString(R.string.variant_final_gesture_diagram_swipe),
                getString(R.string.variant_final_gesture_diagram_space),
                getString(R.string.variant_final_gesture_diagram_swipe_typing),
                getString(R.string.variant_final_gesture_diagram_hold)};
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

        addSection(content, getString(R.string.variant_final_gesture_section));
        MaterialCardView group = ui.card();
        LinearLayout list = ui.column();
        list.setPadding(0, dp(4f), 0, dp(4f));
        String[] keys = {"swipe_typing", "swipeLeft", "swipeRightToAddSpace",
                "holdSwipeDelete", "slide_modifiers"};
        int[] titles = {R.string.variant_final_gesture_swipe_typing,
                R.string.variant_final_gesture_swipe_left,
                R.string.variant_final_gesture_swipe_right,
                R.string.variant_final_gesture_hold_delete,
                R.string.variant_final_gesture_slide_modifiers};
        int[] subs = {R.string.variant_final_gesture_swipe_typing_sub,
                R.string.variant_final_gesture_swipe_left_sub,
                R.string.variant_final_gesture_swipe_right_sub,
                R.string.variant_final_gesture_hold_delete_sub,
                R.string.variant_final_gesture_slide_modifiers_sub};
        for (int i = 0; i < keys.length; i++) {
            if (i > 0) ui.addDivider(list, 16f);
            addEngineSwitch(list, keys[i], titles[i], subs[i], false, false, true);
        }
        group.addView(list, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, group, 0f);
        TextView note = ui.body(getString(R.string.variant_final_gesture_note), 12f, palette.muted);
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
        LinearLayout page = newPage();
        MaterialToolbar bar = ui.toolbar(getString(R.string.variant_final_dictionary_title),
                null, true, v -> goBack());
        this.toolbar = bar;
        page.addView(bar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(64f)));

        LinearLayout body = ui.column();
        body.setPadding(dp(16f), dp(8f), dp(16f), dp(10f));
        LinearLayout.LayoutParams bodyLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        page.addView(body, bodyLp);

        LinearLayout searchRow = ui.row();
        searchRow.setGravity(Gravity.CENTER_VERTICAL);
        final TextInputLayout searchLayout = ui.input(
                getString(R.string.variant_final_dict_search_hint),
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS,
                EditorInfo.IME_ACTION_DONE, true);
        searchLayout.setStartIconDrawable(R.drawable.variant_final_ic_search);
        searchLayout.setStartIconTintList(ColorStateList.valueOf(palette.muted));
        ui.applyInputPadding(searchLayout, true, true);
        dictSearchEdit = (TextInputEditText) searchLayout.getEditText();
        searchRow.addView(searchLayout, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        MaterialButton addButton = ui.button(getString(R.string.variant_final_dict_add_button),
                VariantFinalUIKit.BUTTON_PRIMARY);
        addButton.setMinimumHeight(dp(48f));
        addButton.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        addButton.setPadding(dp(12f), dp(8f), dp(12f), dp(8f));
        LinearLayout.LayoutParams addLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(52f));
        addLp.leftMargin = dp(8f);
        searchRow.addView(addButton, addLp);
        body.addView(searchRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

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
                    scheduleDictFilter();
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
                int pos = tab.getPosition();
                int dir = pos > dictTab ? 1 : (pos < dictTab ? -1 : 0);
                dictTab = pos;
                animateDictContent(dir);
                refreshDictionaryAdapter(true);
            }
            @Override public void onTabUnselected(TabLayout.Tab tab) {}
            @Override public void onTabReselected(TabLayout.Tab tab) {}
        });
        LinearLayout.LayoutParams tabsLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tabsLp.topMargin = dp(4f);
        body.addView(dictTabs, tabsLp);

        dictForgetAllButton = ui.button(getString(R.string.variant_final_dict_forget_all),
                VariantFinalUIKit.BUTTON_OUTLINED);
        dictForgetAllButton.setMinimumHeight(dp(42f));
        dictForgetAllButton.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        dictForgetAllButton.setOnClickListener(v -> confirmForgetAllLearned());
        LinearLayout.LayoutParams forgetLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(42f));
        forgetLp.topMargin = dp(4f);
        body.addView(dictForgetAllButton, forgetLp);

        dictHeaderView = ui.body("", 12f, palette.muted);
        LinearLayout.LayoutParams headLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        headLp.topMargin = dp(6f);
        headLp.bottomMargin = dp(4f);
        body.addView(dictHeaderView, headLp);

        dictSwipeHost = new DictSwipeLayout(this);
        dictSwipeHost.setBackground(ui.roundedStroke(palette.card, palette.line, 1f, 18f));
        dictSwipeHost.setClipToOutline(true);
        dictSwipeHost.setOutlineProvider(android.view.ViewOutlineProvider.BACKGROUND);
        dictSwipeHost.setClipChildren(true);
        dictContentHost = new FrameLayout(this);
        dictRecycler = new RecyclerView(this);
        dictRecycler.setLayoutManager(new LinearLayoutManager(this));
        dictRecycler.setHasFixedSize(true);
        dictRecycler.setItemAnimator(null);
        dictRecycler.setItemViewCacheSize(16);
        dictRecycler.setClipToPadding(false);
        dictRecycler.setPadding(0, dp(2f), 0, dp(2f));
        dictAdapter = new DictionaryAdapter();
        dictRecycler.setAdapter(dictAdapter);
        dictContentHost.addView(dictRecycler, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        dictEmptyContainer = ui.column();
        dictEmptyContainer.setGravity(Gravity.CENTER);
        dictEmptyContainer.setPadding(dp(24f), dp(18f), dp(24f), dp(18f));
        dictEmptyText = ui.body("", 13f, palette.muted);
        dictEmptyText.setGravity(Gravity.CENTER);
        dictEmptyContainer.addView(dictEmptyText);
        dictEmptyAdd = ui.button("", VariantFinalUIKit.BUTTON_TONAL);
        dictEmptyAdd.setMinimumHeight(dp(42f));
        dictEmptyAdd.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        dictEmptyAdd.setOnClickListener(v -> submitDictionaryQuery());
        LinearLayout.LayoutParams emptyAddLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(42f));
        emptyAddLp.topMargin = dp(10f);
        dictEmptyContainer.addView(dictEmptyAdd, emptyAddLp);
        dictEmptyContainer.setVisibility(View.GONE);
        dictContentHost.addView(dictEmptyContainer, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER));
        dictSwipeHost.addView(dictContentHost, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        LinearLayout.LayoutParams listLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        body.addView(dictSwipeHost, listLp);

        MaterialButton transfer = ui.button(getString(R.string.variant_final_dict_open_full),
                VariantFinalUIKit.BUTTON_OUTLINED);
        transfer.setMinimumHeight(dp(46f));
        transfer.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        transfer.setOnClickListener(v -> {
            trace("dictionary.open_full", "");
            UiDialogs.showDictionary(this, null);
        });
        LinearLayout.LayoutParams transferLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(46f));
        transferLp.topMargin = dp(8f);
        body.addView(transfer, transferLp);

        refreshDictionaryTabs();
        if (dictTabs != null) {
            dictTabsGuard++;
            TabLayout.Tab tab = dictTabs.getTabAt(Math.max(0, Math.min(2, dictTab)));
            if (tab != null) tab.select();
            dictTabsGuard--;
        }
        dictLowerDirty = true;
        final int restorePos = dictScrollPosition;
        dictRecycler.post(() -> {
            if (dictRecycler == null) return;
            refreshDictionaryAdapter(false);
            if (dictRecycler != null
                    && dictRecycler.getLayoutManager() instanceof LinearLayoutManager
                    && restorePos > 0 && dictItems.size() > restorePos) {
                ((LinearLayoutManager) dictRecycler.getLayoutManager())
                        .scrollToPositionWithOffset(restorePos, 0);
            }
        });
        return page;
    }

    private final class DictSwipeLayout extends FrameLayout {
        private float downX;
        private float downY;
        private boolean tracking;
        private int pointerId = -1;

        DictSwipeLayout(Context context) {
            super(context);
        }

        @Override
        public boolean onInterceptTouchEvent(MotionEvent e) {
            int action = e.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                downX = e.getX();
                downY = e.getY();
                tracking = true;
                pointerId = e.getPointerId(0);
                return false;
            }
            if (action == MotionEvent.ACTION_MOVE && tracking) {
                int idx = e.findPointerIndex(pointerId);
                if (idx < 0) return false;
                float dx = e.getX(idx) - downX;
                float dy = e.getY(idx) - downY;
                if (Math.abs(dx) > dp(8f) && Math.abs(dx) > Math.abs(dy) * 1.2f) {
                    tracking = false;
                    beginDictDrag();
                    if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                    updateDictDrag(dx);
                    return true;
                }
                if (Math.abs(dy) > dp(8f) && Math.abs(dy) > Math.abs(dx) * 1.2f) tracking = false;
                return false;
            }
            if (action == MotionEvent.ACTION_CANCEL) tracking = false;
            return false;
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            if (!dictDragging) return false;
            int action = e.getActionMasked();
            if (action == MotionEvent.ACTION_MOVE) {
                int idx = e.findPointerIndex(pointerId);
                if (idx >= 0) updateDictDrag(e.getX(idx) - downX);
                return true;
            }
            if (action == MotionEvent.ACTION_UP) {
                int idx = e.findPointerIndex(pointerId);
                float dx = idx >= 0 ? e.getX(idx) - downX : e.getX() - downX;
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
                finishDictDrag(dx);
                return true;
            }
            if (action == MotionEvent.ACTION_CANCEL) {
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
                cancelDictDrag();
                return true;
            }
            return true;
        }
    }

    private void beginDictDrag() {
        if (dictContentHost == null) return;
        dictDragging = true;
        dictDragStartTab = dictTab;
        dictDragWidth = Math.max(1f, dictSwipeHost != null
                ? dictSwipeHost.getWidth() : dp(240f));
        dictContentHost.animate().cancel();
    }

    private void updateDictDrag(float dx) {
        if (dictContentHost == null || !dictDragging) return;
        float width = Math.max(1f, dictDragWidth);
        if ((dictDragStartTab == 0 && dx > 0) || (dictDragStartTab == 2 && dx < 0)) {
            dx *= 0.28f;
        }
        dx = Math.max(-width, Math.min(width, dx));
        dictContentHost.setTranslationX(dx);
        dictContentHost.setAlpha(1f - Math.min(0.32f, Math.abs(dx) / width * 0.38f));
        if (dictTabs != null) {
            float position = dictDragStartTab - dx / width;
            position = Math.max(0f, Math.min(2f, position));
            int index = (int) Math.floor(position);
            float offset = position - index;
            if (index >= 2) {
                index = 2;
                offset = 0f;
            }
            dictTabs.setScrollPosition(index, offset, false);
        }
    }

    private void finishDictDrag(float dx) {
        if (dictContentHost == null) {
            dictDragging = false;
            return;
        }
        dictDragging = false;
        float width = Math.max(1f, dictDragWidth);
        float effective = dx;
        if ((dictDragStartTab == 0 && effective > 0)
                || (dictDragStartTab == 2 && effective < 0)) {
            effective *= 0.28f;
        }
        float threshold = Math.max(dp(SWIPE_TAB_DP), width * 0.22f);
        int direction = effective < 0 ? 1 : (effective > 0 ? -1 : 0);
        int target = dictDragStartTab + direction;
        final FrameLayout host = dictContentHost;
        if (Math.abs(effective) >= threshold && direction != 0 && target >= 0 && target <= 2) {
            final int targetTab = target;
            final int dragDirection = direction;
            final int startTab = dictDragStartTab;
            host.animate().cancel();
            host.animate().translationX(-dragDirection * width * 0.34f).alpha(0.35f)
                    .setDuration(130L)
                    .setInterpolator(new DecelerateInterpolator())
                    .withEndAction(() -> {
                        if (dictContentHost != host) return;
                        selectDictTab(targetTab);
                        if (dictContentHost != host) return;
                        host.animate().cancel();
                        float enter = dragDirection * Math.min(dp(72f), width * 0.22f);
                        host.setTranslationX(enter);
                        host.setAlpha(0.65f);
                        host.animate().translationX(0f).alpha(1f)
                                .setDuration(ANIM_PAGE_MS)
                                .setInterpolator(new DecelerateInterpolator())
                                .start();
                        trace("dictionary.swipe", "from=" + startTab + " to=" + targetTab
                                + " dir=" + dragDirection);
                    }).start();
        } else {
            if (dictTabs != null) dictTabs.setScrollPosition(dictDragStartTab, 0f, false);
            host.animate().cancel();
            host.animate().translationX(0f).alpha(1f)
                    .setDuration(ANIM_FAST_MS)
                    .setInterpolator(new DecelerateInterpolator())
                    .start();
        }
    }

    private void cancelDictDrag() {
        dictDragging = false;
        if (dictContentHost == null) return;
        if (dictTabs != null) dictTabs.setScrollPosition(dictDragStartTab, 0f, false);
        dictContentHost.animate().cancel();
        dictContentHost.animate().translationX(0f).alpha(1f)
                .setDuration(ANIM_FAST_MS)
                .setInterpolator(new DecelerateInterpolator())
                .start();
    }

    private void animateDictContent(int direction) {
        if (dictContentHost == null) return;
        float width = dictSwipeHost != null ? dictSwipeHost.getWidth() : dp(320f);
        float offset = direction == 0 ? 0f
                : (direction > 0 ? 1f : -1f) * Math.min(dp(96f), Math.max(dp(24f), width * 0.24f));
        dictContentHost.animate().cancel();
        dictContentHost.setTranslationX(offset);
        dictContentHost.setAlpha(0.55f);
        dictContentHost.animate().translationX(0f).alpha(1f)
                .setDuration(ANIM_FAST_MS)
                .setInterpolator(new DecelerateInterpolator())
                .start();
    }

    private void refreshDictionaryTabs() {
        if (dictTabs == null || engine == null) return;
        int[] counts = dictionaryCounts();
        int[] labels = {R.string.variant_final_dict_tab_user,
                R.string.variant_final_dict_tab_blocked,
                R.string.variant_final_dict_tab_learned};
        for (int i = 0; i < 3; i++) {
            TabLayout.Tab tab = dictTabs.getTabAt(i);
            if (tab != null) tab.setText(getString(labels[i], counts[i]));
        }
        if (dictForgetAllButton != null) {
            dictForgetAllButton.setVisibility(dictTab == 2 && counts[2] > 0
                    ? View.VISIBLE : View.GONE);
        }
    }

    private int[] dictionaryCounts() {
        if (engine == null) return new int[]{0, 0, 0};
        return new int[]{engine.userWords().size(), engine.blockedWords().size(),
                engine.learnedWords().size()};
    }

    private String dictSourceSignature() {
        int[] counts = dictionaryCounts();
        return counts[0] + "/" + counts[1] + "/" + counts[2];
    }


    private void scheduleDictFilter() {
        if (dictFilterPending && dictRecycler != null) {
            dictRecycler.removeCallbacks(dictFilterRunnable);
        }
        dictFilterPending = true;
        if (dictRecycler != null) {
            dictRecycler.postDelayed(dictFilterRunnable, 120L);
        } else {
            dictFilterPending = false;
            refreshDictionaryAdapter(true);
        }
    }

    private void submitDictionaryQuery() {
        String raw = dictSearchEdit != null && dictSearchEdit.getText() != null
                ? dictSearchEdit.getText().toString() : dictQuery;
        String word = VariantFinalDictionary.normalize(raw);
        if (word.isEmpty()) {
            toast(getString(R.string.variant_final_dict_empty_input));
            return;
        }
        VariantFinalDictionary.AddResult result = VariantFinalDictionary.classify(
                word, engine.userWords(), engine.blockedWords(), engine.learnedWords());
        if (result == VariantFinalDictionary.AddResult.NEW_WORD) {
            if (!engine.addWord(word)) {
                toast(getString(R.string.variant_final_dict_add_failed, word));
                return;
            }
            engine.flushState();
            dictLowerDirty = true;
            trace("dictionary.add", "ok=true");
            notifyService();
            dictQuery = "";
            if (dictSearchEdit != null) dictSearchEdit.setText("");
            dictTab = 0;
            refreshDictionaryTabs();
            selectDictTabInternal(0, 1);
            toast(getString(R.string.variant_final_dict_added, word));
            return;
        }
        int targetTab = VariantFinalDictionary.tabForResult(result);
        dictQuery = word;
        if (dictSearchEdit != null) {
            dictSearchEdit.setText(word);
            dictSearchEdit.setSelection(dictSearchEdit.getText().length());
        }
        refreshDictionaryTabs();
        selectDictTabInternal(targetTab, targetTab > dictTab ? 1 : (targetTab < dictTab ? -1 : 0));
        if (result == VariantFinalDictionary.AddResult.EXISTS_USER) {
            toast(getString(R.string.variant_final_dict_exists_user, word));
        } else if (result == VariantFinalDictionary.AddResult.EXISTS_BLOCKED) {
            toast(getString(R.string.variant_final_dict_exists_blocked, word));
        } else if (result == VariantFinalDictionary.AddResult.EXISTS_LEARNED) {
            toast(getString(R.string.variant_final_dict_exists_learned, word));
        }
    }

    private void selectDictTab(int index) {
        int target = Math.max(0, Math.min(2, index));
        int dir = target > dictTab ? 1 : (target < dictTab ? -1 : 0);
        dictTab = target;
        if (dictTabs != null) {
            dictTabsGuard++;
            TabLayout.Tab tab = dictTabs.getTabAt(dictTab);
            if (tab != null) tab.select();
            dictTabsGuard--;
        }
        refreshDictionaryTabs();
        animateDictContent(dir);
        refreshDictionaryAdapter(true);
    }

    private void selectDictTabInternal(int index, int direction) {
        dictTab = Math.max(0, Math.min(2, index));
        if (dictTabs != null) {
            dictTabsGuard++;
            TabLayout.Tab tab = dictTabs.getTabAt(dictTab);
            if (tab != null) tab.select();
            dictTabsGuard--;
        }
        refreshDictionaryTabs();
        animateDictContent(direction);
        refreshDictionaryAdapter(true);
    }

    private void refreshDictionaryAdapter(boolean scrollTop) {
        if (dictAdapter == null || engine == null) return;
        List<String> source;
        int headerRes;
        int emptyRes;
        switch (dictTab) {
            case 1:
                source = engine.blockedWords();
                headerRes = R.string.variant_final_dict_blocked_header;
                emptyRes = R.string.variant_final_dict_empty_blocked;
                break;
            case 2:
                source = engine.learnedWords();
                headerRes = R.string.variant_final_dict_learned_header;
                emptyRes = R.string.variant_final_dict_empty_learned;
                break;
            case 0:
            default:
                source = engine.userWords();
                headerRes = R.string.variant_final_dict_user_header;
                emptyRes = R.string.variant_final_dict_empty_user;
                break;
        }
        String query = VariantFinalDictionary.normalize(dictQuery);
        List<String> lower = null;
        if (!query.isEmpty()) {
            if (dictLowerDirty || dictLowerTab != dictTab || dictLowerSize != source.size()) {
                VariantFinalDictionary.fillLower(source, dictLower);
                dictLowerTab = dictTab;
                dictLowerSize = source.size();
                dictLowerDirty = false;
            }
            lower = dictLower;
        }
        VariantFinalDictionary.filterInto(source, lower, query, dictItems);
        dictSizeSignature = dictSourceSignature();
        dictAdapter.setQuery(query);
        dictAdapter.notifyDataSetChanged();
        if (dictHeaderView != null) {
            dictHeaderView.setText(query.isEmpty()
                    ? getString(headerRes, source.size())
                    : getString(R.string.variant_final_dict_filtered_header,
                    dictItems.size(), source.size()));
        }
        if (dictForgetAllButton != null) {
            dictForgetAllButton.setVisibility(dictTab == 2 && !source.isEmpty()
                    ? View.VISIBLE : View.GONE);
        }
        if (dictRecycler != null && scrollTop) dictRecycler.scrollToPosition(0);
        if (dictEmptyContainer != null) {
            boolean empty = dictItems.isEmpty();
            dictEmptyContainer.setVisibility(empty ? View.VISIBLE : View.GONE);
            if (empty) {
                dictEmptyText.setText(query.isEmpty() ? getString(emptyRes)
                        : getString(R.string.variant_final_dict_empty_filtered));
                boolean canAdd = !query.isEmpty() && dictTab != 1;
                dictEmptyAdd.setVisibility(canAdd ? View.VISIBLE : View.GONE);
                if (canAdd) {
                    dictEmptyAdd.setText(getString(
                            R.string.variant_final_dict_empty_filtered_action, query));
                }
            }
        }
    }

    private void blockDictionaryWord(String word) {
        if (!engine.blockWord(word)) {
            toast(getString(R.string.variant_final_dict_add_failed, word));
            return;
        }
        if (containsWord(engine.userWords(), word)) engine.removeWord(word);
        engine.removeLearnedWord(word);
        engine.flushState();
        dictLowerDirty = true;
        trace("dictionary.block", "ok=true");
        notifyService();
        toast(getString(R.string.variant_final_dict_blocked, word));
        refreshDictionaryTabs();
        refreshDictionaryAdapter(true);
    }

    private void unblockDictionaryWord(String word) {
        if (!engine.unblockWord(word)) {
            toast(getString(R.string.variant_final_dict_add_failed, word));
            return;
        }
        engine.flushState();
        dictLowerDirty = true;
        trace("dictionary.unblock", "ok=true");
        notifyService();
        toast(getString(R.string.variant_final_dict_unblocked, word));
        refreshDictionaryTabs();
        refreshDictionaryAdapter(true);
    }

    private void forgetDictionaryWord(String word) {
        boolean ok = dictTab == 2 ? engine.removeLearnedWord(word) : engine.removeWord(word);
        if (!ok) {
            toast(getString(R.string.variant_final_dict_add_failed, word));
            return;
        }
        engine.flushState();
        dictLowerDirty = true;
        trace("dictionary.forget", "ok=true");
        notifyService();
        toast(getString(R.string.variant_final_dict_forgotten, word));
        refreshDictionaryTabs();
        refreshDictionaryAdapter(true);
    }

    private void confirmForgetAllLearned() {
        showConfirmDialog(getString(R.string.variant_final_dict_forget_all_confirm_title),
                getString(R.string.variant_final_dict_forget_all_confirm_message),
                getString(R.string.variant_final_dict_forget_all_confirm_ok), true, () -> {
                    if (engine.clearLearnedWords()) {
                        engine.flushState();
                        dictLowerDirty = true;
                        trace("dictionary.forget_all", "ok=true");
                        notifyService();
                        toast(getString(R.string.variant_final_dict_forget_all_done));
                        refreshDictionaryTabs();
                        refreshDictionaryAdapter(true);
                    }
                });
    }

    private boolean containsWord(List<String> words, String word) {
        return VariantFinalDictionary.containsIgnoreCase(words, word);
    }

    private final class DictionaryAdapter extends RecyclerView.Adapter<DictHolder> {
        private final String subBlocked = getString(R.string.variant_final_dict_row_blocked);
        private final String subLearned = getString(R.string.variant_final_dict_row_learned);
        private final String subOwn = getString(R.string.variant_final_dict_row_own);
        private final String blockLabel = getString(R.string.variant_final_dict_action_block);
        private final String unblockLabel = getString(R.string.variant_final_dict_action_unblock);
        private final String forgetLabel = getString(R.string.variant_final_dict_action_forget);
        private String query = "";

        void setQuery(String value) {
            query = value == null ? "" : value;
        }

        @NonNull
        @Override
        public DictHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            LinearLayout wrapper = ui.column();
            wrapper.setLayoutParams(new RecyclerView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(65f)));
            LinearLayout row = ui.row();
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(12f), dp(6f), dp(8f), dp(6f));
            row.setBackground(ui.rowRipple());
            LinearLayout texts = ui.column();
            texts.setLayoutParams(new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView title = ui.heading("", 14.5f, palette.ink);
            title.setSingleLine(true);
            title.setEllipsize(android.text.TextUtils.TruncateAt.END);
            TextView sub = ui.body("", 11.5f, palette.muted);
            sub.setSingleLine(true);
            sub.setEllipsize(android.text.TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            subLp.topMargin = dp(1f);
            texts.addView(title);
            texts.addView(sub, subLp);
            row.addView(texts);
            TextView block = dictAction(blockLabel, palette.ink);
            row.addView(block);
            TextView forget = dictAction(forgetLabel, palette.warn);
            row.addView(forget);
            wrapper.addView(row, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(64f)));
            View divider = ui.divider();
            LinearLayout.LayoutParams divLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(1f));
            divLp.leftMargin = dp(12f);
            wrapper.addView(divider, divLp);
            DictHolder holder = new DictHolder(wrapper, row, title, sub, block, forget, divider);
            block.setOnClickListener(v -> {
                String word = holder.word;
                if (word == null || word.isEmpty()) return;
                if (dictTab == 1) unblockDictionaryWord(word);
                else blockDictionaryWord(word);
            });
            forget.setOnClickListener(v -> {
                String word = holder.word;
                if (word == null || word.isEmpty()) return;
                forgetDictionaryWord(word);
            });
            return holder;
        }

        @Override
        public void onBindViewHolder(@NonNull DictHolder holder, int position) {
            final String word = dictItems.get(position);
            holder.word = word;
            holder.title.setText(query.isEmpty() ? word
                    : highlight(word, query, palette.ink, palette.accentText));
            String subText = dictTab == 1 ? subBlocked : (dictTab == 2 ? subLearned : subOwn);
            holder.sub.setText(subText);
            if (dictTab == 1) {
                holder.block.setVisibility(View.VISIBLE);
                holder.block.setText(unblockLabel);
                holder.block.setContentDescription(unblockLabel + " " + word);
                holder.forget.setVisibility(View.GONE);
            } else {
                holder.block.setVisibility(View.VISIBLE);
                holder.block.setText(blockLabel);
                holder.block.setContentDescription(blockLabel + " " + word);
                holder.forget.setVisibility(View.VISIBLE);
                holder.forget.setContentDescription(forgetLabel + " " + word);
            }
            holder.divider.setVisibility(position < getItemCount() - 1
                    ? View.VISIBLE : View.GONE);
            holder.row.setContentDescription(word + ", " + subText);
        }

        @Override
        public int getItemCount() {
            return dictItems.size();
        }
    }

    private TextView dictAction(String label, int color) {
        TextView action = ui.text(label, 11.5f, color, ui.semibold());
        action.setGravity(Gravity.CENTER);
        action.setSingleLine(true);
        action.setMinHeight(dp(40f));
        action.setMinWidth(dp(52f));
        action.setPadding(dp(8f), dp(6f), dp(8f), dp(6f));
        action.setBackground(ui.ripple(ui.roundedStroke(palette.cardSoft, palette.line,
                1f, 10f), palette.withAlpha(palette.ink, 0x16)));
        action.setClickable(true);
        action.setFocusable(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(40f));
        lp.leftMargin = dp(4f);
        action.setLayoutParams(lp);
        return action;
    }

    private static final class DictHolder extends RecyclerView.ViewHolder {
        final LinearLayout row;
        final TextView title;
        final TextView sub;
        final TextView block;
        final TextView forget;
        final View divider;
        String word = "";

        DictHolder(LinearLayout wrapper, LinearLayout row, TextView title, TextView sub,
                TextView block, TextView forget, View divider) {
            super(wrapper);
            this.row = row;
            this.title = title;
            this.sub = sub;
            this.block = block;
            this.forget = forget;
            this.divider = divider;
        }
    }

    // ---------------------------------------------------------------------
    // QUICK ACTIONS
    // ---------------------------------------------------------------------

    private void resetQuickState() {
        List<String> saved = QuickActionsPrefs.load(this);
        quickActive.clear();
        quickActive.addAll(VariantFinalQuickModel.active(saved, QuickActionsPrefs.ACTIONS));
        quickHidden.clear();
        quickHidden.addAll(VariantFinalQuickModel.hidden(quickActive, QuickActionsPrefs.ACTIONS));
    }

    private LinearLayout buildQuick() {
        LinearLayout page = standardPage(R.string.variant_final_quick_title, 0);
        TextView note = ui.body(getString(R.string.variant_final_quick_note), 12.5f, palette.muted);
        note.setLineSpacing(0f, 1.16f);
        content.addView(note);
        addQuickPlacementPreview(content);

        quickCountView = ui.heading("", 14.5f, palette.ink);
        LinearLayout.LayoutParams countLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        countLp.topMargin = dp(12f);
        countLp.bottomMargin = dp(8f);
        content.addView(quickCountView, countLp);
        updateQuickCount();

        quickActiveContainer = ui.column();
        content.addView(quickActiveContainer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        View divider = new View(this);
        divider.setBackgroundColor(palette.line);
        LinearLayout.LayoutParams dividerLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1f));
        dividerLp.topMargin = dp(10f);
        dividerLp.bottomMargin = dp(10f);
        content.addView(divider, dividerLp);

        addSection(content, getString(R.string.variant_final_quick_hidden_section));
        quickHiddenContainer = ui.column();
        content.addView(quickHiddenContainer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        rebuildQuickHidden();
        rebuildQuickActive();

        quickDropZoneCard = ui.card(palette.card, palette.accent, 18f);
        quickDropZoneCard.setStrokeWidth(dp(2f));
        quickDropZoneCard.setCardElevation(dp(6f));
        quickDropZoneCard.setClickable(false);
        quickDropZoneCard.setFocusable(false);
        LinearLayout zoneRow = ui.row();
        zoneRow.setGravity(Gravity.CENTER_VERTICAL);
        zoneRow.setPadding(dp(16f), dp(8f), dp(16f), dp(8f));
        zoneRow.setMinimumHeight(dp(50f));
        ImageView zoneIcon = iconView(R.drawable.variant_final_ic_down, 20, palette.accent);
        LinearLayout.LayoutParams zoneIconLp = new LinearLayout.LayoutParams(dp(20f), dp(20f));
        zoneIconLp.rightMargin = dp(10f);
        zoneRow.addView(zoneIcon, zoneIconLp);
        TextView zoneLabel = ui.heading(getString(R.string.variant_final_quick_drop_hide), 14f,
                palette.ink);
        zoneLabel.setSingleLine(true);
        zoneLabel.setEllipsize(android.text.TextUtils.TruncateAt.END);
        zoneRow.addView(zoneLabel, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        quickDropZoneCard.addView(zoneRow, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout zoneWrap = ui.column();
        zoneWrap.setPadding(dp(16f), dp(4f), dp(16f), dp(8f));
        zoneWrap.addView(quickDropZoneCard, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        zoneWrap.setVisibility(View.GONE);
        zoneWrap.setAlpha(0f);
        zoneWrap.setTranslationY(dp(8f));
        page.addView(zoneWrap, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        quickDropZone = zoneWrap;
        return page;
    }

    private void addQuickPlacementPreview(LinearLayout parent) {
        MaterialCardView card = ui.card(palette.cardSoft, palette.line, 18f);
        LinearLayout row = ui.row();
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12f), dp(10f), dp(12f), dp(10f));
        LinearLayout copy = ui.column();
        LinearLayout.LayoutParams copyLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        copy.setLayoutParams(copyLp);
        copy.addView(ui.label(getString(R.string.variant_final_quick_placement_title), 11.5f,
                palette.accentText));
        TextView sub = ui.body(getString(R.string.variant_final_quick_placement_sub), 11.5f,
                palette.ink);
        sub.setLineSpacing(0f, 1.12f);
        sub.setMaxLines(3);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = dp(3f);
        copy.addView(sub, subLp);
        row.addView(copy);

        FrameLayout preview = new FrameLayout(this);
        preview.setBackground(ui.roundedStroke(palette.card, palette.line, 1f, 12f));
        preview.setPadding(dp(6f), dp(6f), dp(6f), dp(6f));
        LinearLayout stack = ui.column();
        LinearLayout toolbar = ui.row();
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        quickPlacementChips.clear();
        quickPlacementIcons.clear();
        for (int i = 0; i < QuickActionsPrefs.ACTIONS.length; i++) {
            String action = QuickActionsPrefs.ACTIONS[i];
            boolean active = quickActive.contains(action);
            FrameLayout chip = new FrameLayout(this);
            chip.setBackground(ui.roundedStroke(active ? palette.accentSoft : palette.card,
                    active ? palette.accent : palette.line, 1f, 6f));
            ImageView icon = iconView(quickIconRes(action), 11,
                    active ? palette.accentText : palette.faint);
            chip.addView(icon, new FrameLayout.LayoutParams(dp(11f), dp(11f), Gravity.CENTER));
            chip.setContentDescription(getString(quickLabelRes(action)));
            LinearLayout.LayoutParams chipLp = new LinearLayout.LayoutParams(
                    0, dp(20f), 1f);
            if (i > 0) chipLp.leftMargin = dp(3f);
            toolbar.addView(chip, chipLp);
            quickPlacementChips.add(chip);
            quickPlacementIcons.add(icon);
        }
        stack.addView(toolbar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        int[] keyCounts = {8, 7};
        for (int r = 0; r < keyCounts.length; r++) {
            LinearLayout keys = ui.row();
            for (int k = 0; k < keyCounts[r]; k++) {
                View key = new View(this);
                key.setBackground(ui.rounded(palette.cardSoft, 3f));
                LinearLayout.LayoutParams keyLp = new LinearLayout.LayoutParams(
                        0, dp(r == 0 ? 9f : 11f), r == 1 && k == 3 ? 2.4f : 1f);
                keyLp.leftMargin = dp(2f);
                keys.addView(key, keyLp);
            }
            LinearLayout.LayoutParams keysLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            keysLp.topMargin = dp(r == 0 ? 3f : 2f);
            stack.addView(keys, keysLp);
        }
        preview.addView(stack, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams previewLp = new LinearLayout.LayoutParams(
                dp(104f), dp(64f));
        previewLp.leftMargin = dp(10f);
        row.addView(preview, previewLp);
        card.addView(row, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(parent, card, 10f);
    }

    private MaterialCardView createQuickActiveRow(final String action, final int index,
            boolean interactive) {
        final MaterialCardView card = ui.card();
        LinearLayout row = ui.row();
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(4f), dp(8f), dp(8f), dp(8f));
        ImageView drag = iconView(R.drawable.variant_final_ic_drag, 24, palette.muted);
        drag.setPadding(dp(10f), 0, dp(10f), 0);
        drag.setLayoutParams(new LinearLayout.LayoutParams(dp(44f), dp(48f)));
        drag.setClickable(true);
        drag.setFocusable(false);
        row.addView(drag);
        LinearLayout texts = ui.column();
        texts.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final TextView title = ui.heading(getString(quickLabelRes(action)), 15f, palette.ink);
        final TextView sub = ui.body(getString(quickSubRes(action)), 12f, palette.muted);
        texts.addView(title);
        texts.addView(sub);
        row.addView(texts);
        MaterialButton hide = ui.button(getString(R.string.variant_final_quick_hide),
                VariantFinalUIKit.BUTTON_TEXT);
        hide.setMinimumHeight(dp(40f));
        hide.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        hide.setPadding(dp(8f), dp(6f), dp(8f), dp(6f));
        hide.setContentDescription(getString(R.string.variant_final_quick_hide_cd,
                title.getText()));
        row.addView(hide);
        card.addView(row, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        card.setContentDescription(title.getText() + ", " + sub.getText());
        if (interactive) {
            card.setClickable(true);
            card.setFocusable(true);
            card.setRippleColor(ColorStateList.valueOf(
                    palette.withAlpha(palette.ink, 0x1C)));
            card.setOnClickListener(v -> openQuickPreview(action));
            drag.setContentDescription(getString(R.string.variant_final_quick_drag_cd,
                    title.getText()));
            hide.setOnClickListener(v -> hideQuickAction(action));
            drag.setOnTouchListener((v, event) -> {
                int kind = event.getActionMasked();
                if (kind == MotionEvent.ACTION_DOWN) {
                    ViewParent parent = v.getParent();
                    if (parent != null) parent.requestDisallowInterceptTouchEvent(true);
                    beginQuickDrag(card, action, index, event.getRawY());
                    return true;
                }
                if (kind == MotionEvent.ACTION_MOVE) {
                    updateQuickDrag(event.getRawY());
                    return true;
                }
                if (kind == MotionEvent.ACTION_UP) {
                    ViewParent parent = v.getParent();
                    if (parent != null) parent.requestDisallowInterceptTouchEvent(false);
                    finishQuickDrag(event.getRawY(), true);
                    return true;
                }
                if (kind == MotionEvent.ACTION_CANCEL) {
                    ViewParent parent = v.getParent();
                    if (parent != null) parent.requestDisallowInterceptTouchEvent(false);
                    finishQuickDrag(event.getRawY(), false);
                    return true;
                }
                return false;
            });
        }
        return card;
    }

    private void rebuildQuickActive() {
        if (quickActiveContainer == null) return;
        quickActiveContainer.removeAllViews();
        if (quickActive.isEmpty()) {
            quickActiveContainer.addView(ui.body(
                    getString(R.string.variant_final_quick_active_empty), 12.5f, palette.muted));
            return;
        }
        for (int i = 0; i < quickActive.size(); i++) {
            String action = quickActive.get(i);
            MaterialCardView card = createQuickActiveRow(action, i, true);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(8f);
            quickActiveContainer.addView(card, lp);
        }
    }

    private void beginQuickDrag(MaterialCardView source, String action, int index, float rawY) {
        if (root == null || source == null || action == null) return;
        cleanupQuickDrag();
        quickDraggingAction = action;
        quickDragFromIndex = index;
        quickDragTargetIndex = index;
        quickDragStartRawY = rawY;
        quickDragOriginalCard = source;
        source.setAlpha(0.18f);
        MaterialCardView overlay = createQuickActiveRow(action, index, false);
        int[] rootLoc = new int[2];
        int[] sourceLoc = new int[2];
        root.getLocationOnScreen(rootLoc);
        source.getLocationOnScreen(sourceLoc);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                Math.max(1, source.getWidth()), Math.max(1, source.getHeight()));
        lp.leftMargin = sourceLoc[0] - rootLoc[0] - root.getPaddingLeft();
        lp.topMargin = sourceLoc[1] - rootLoc[1] - root.getPaddingTop();
        overlay.setTranslationZ(dp(16f));
        overlay.setScaleX(1.02f);
        overlay.setScaleY(1.02f);
        overlay.setAlpha(0.98f);
        root.addView(overlay, lp);
        quickDragOverlay = overlay;
        setQuickDropHover(false);
        setQuickDropZoneVisible(true);
        trace("quick.drag.start", "action=" + action + " index=" + index);
    }

    private void updateQuickDrag(float rawY) {
        if (quickDragOverlay == null) return;
        quickDragOverlay.setTranslationY(rawY - quickDragStartRawY);
        boolean over = isOverQuickDropZone(rawY);
        if (over != quickDropHover) {
            quickDropHover = over;
            setQuickDropHover(over);
        }
        if (quickActiveContainer != null && !quickActive.isEmpty()) {
            int count = quickActive.size();
            int gap = count;
            for (int i = 0; i < quickActiveContainer.getChildCount() && i < count; i++) {
                View child = quickActiveContainer.getChildAt(i);
                int[] loc = new int[2];
                child.getLocationOnScreen(loc);
                if (rawY < loc[1] + child.getHeight() / 2f) {
                    gap = i;
                    break;
                }
            }
            quickDragTargetIndex = VariantFinalQuickModel.destinationForGap(
                    quickDragFromIndex, gap, count);
        }
    }

    private void finishQuickDrag(float rawY, boolean commit) {
        if (quickDragOverlay == null) {
            cleanupQuickDrag();
            return;
        }
        if (commit) updateQuickDrag(rawY);
        String action = quickDraggingAction;
        int from = quickDragFromIndex;
        int target = quickDragTargetIndex;
        boolean over = commit && isOverQuickDropZone(rawY);
        cleanupQuickDrag();
        if (!commit || action == null) return;
        if (over) {
            int pos = quickActive.indexOf(action);
            if (pos < 0) return;
            quickActive.remove(pos);
            persistQuick();
            rebuildQuickActive();
            rebuildQuickHidden();
            trace("quick.drag_hide", "action=" + action + " from=" + pos + " mode=drop_zone");
            return;
        }
        if (target >= 0 && target != from && target < quickActive.size()) {
            List<String> moved = VariantFinalQuickModel.move(quickActive, from, target);
            quickActive.clear();
            quickActive.addAll(moved);
            persistQuick();
            rebuildQuickActive();
            trace("quick.drag_reorder", "action=" + action + " from=" + from + " to=" + target);
        }
    }

    private void cleanupQuickDrag() {
        if (quickDragOverlay != null) {
            ViewParent parent = quickDragOverlay.getParent();
            if (parent instanceof ViewGroup) {
                try {
                    ((ViewGroup) parent).removeView(quickDragOverlay);
                } catch (Throwable ignored) {
                }
            }
            quickDragOverlay = null;
        }
        if (quickDragOriginalCard != null) {
            quickDragOriginalCard.setAlpha(1f);
            quickDragOriginalCard = null;
        }
        if (quickDropZoneCard != null) {
            quickDropZoneCard.setStrokeWidth(dp(2f));
            quickDropZoneCard.setCardBackgroundColor(palette.card);
        }
        setQuickDropZoneVisible(false);
        quickDraggingAction = null;
        quickDragFromIndex = -1;
        quickDragTargetIndex = -1;
        quickDragStartRawY = 0f;
        quickDropHover = false;
    }

    private void setQuickDropZoneVisible(boolean show) {
        View zone = quickDropZone;
        if (zone == null) return;
        zone.animate().cancel();
        if (show) {
            zone.setVisibility(View.VISIBLE);
            zone.setAlpha(0f);
            zone.setTranslationY(dp(8f));
            zone.animate().alpha(1f).translationY(0f)
                    .setDuration(ANIM_FAST_MS).start();
        } else if (zone.getVisibility() == View.VISIBLE) {
            zone.animate().alpha(0f).translationY(dp(8f)).setDuration(120L)
                    .withEndAction(() -> {
                        if (quickDropZone == zone) zone.setVisibility(View.GONE);
                    }).start();
        }
    }

    private void setQuickDropHover(boolean over) {
        if (quickDropZoneCard == null) return;
        quickDropZoneCard.setStrokeWidth(dp(over ? 3f : 2f));
        quickDropZoneCard.setCardBackgroundColor(over ? palette.accentSoft : palette.card);
        quickDropZoneCard.setAlpha(over ? 1f : 0.94f);
    }

    private boolean isOverQuickDropZone(float rawY) {
        View zone = quickDropZone;
        if (zone == null || zone.getVisibility() != View.VISIBLE) return false;
        int[] location = new int[2];
        zone.getLocationOnScreen(location);
        return rawY >= location[1] - dp(4f)
                && rawY <= location[1] + zone.getHeight() + dp(4f);
    }

    private void hideQuickAction(String action) {
        if (action == null) return;
        int pos = quickActive.indexOf(action);
        if (pos < 0) return;
        quickActive.remove(pos);
        persistQuick();
        rebuildQuickActive();
        rebuildQuickHidden();
        trace("quick.hide", "action=" + action + " from=" + pos);
    }

    private void persistQuick() {
        QuickActionsPrefs.save(this, quickActive);
        quickHidden.clear();
        quickHidden.addAll(VariantFinalQuickModel.hidden(quickActive, QuickActionsPrefs.ACTIONS));
        notifyService();
        trace("quick_actions.change", "enabled=" + quickActive.size());
        updateQuickCount();
    }

    private void updateQuickCount() {
        if (quickCountView == null) return;
        quickCountView.setText(getString(R.string.variant_final_quick_count, quickActive.size(),
                QuickActionsPrefs.ACTIONS.length));
        refreshQuickPlacementPreview();
    }

    private void refreshQuickPlacementPreview() {
        int count = Math.min(QuickActionsPrefs.ACTIONS.length,
                Math.min(quickPlacementChips.size(), quickPlacementIcons.size()));
        for (int i = 0; i < count; i++) {
            boolean active = quickActive.contains(QuickActionsPrefs.ACTIONS[i]);
            quickPlacementChips.get(i).setBackground(ui.roundedStroke(
                    active ? palette.accentSoft : palette.card,
                    active ? palette.accent : palette.line, 1f, 6f));
            quickPlacementIcons.get(i).setImageTintList(ColorStateList.valueOf(
                    active ? palette.accentText : palette.faint));
        }
    }

    private void rebuildQuickHidden() {
        if (quickHiddenContainer == null) return;
        quickHiddenContainer.removeAllViews();
        if (quickHidden.isEmpty()) {
            quickHiddenContainer.addView(ui.body(
                    getString(R.string.variant_final_quick_hidden_empty), 12.5f, palette.muted));
            quickHiddenContainer.setAlpha(0.55f);
            quickHiddenContainer.setTranslationY(dp(6f));
            quickHiddenContainer.animate().alpha(1f).translationY(0f)
                    .setDuration(ANIM_FAST_MS).start();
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
            row.setBackground(ui.rowRipple());
            row.setClickable(true);
            row.setFocusable(true);
            row.setOnClickListener(v -> openQuickPreview(action));
            LinearLayout texts = ui.column();
            texts.setLayoutParams(new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            texts.addView(ui.heading(getString(quickLabelRes(action)), 14.5f, palette.ink));
            texts.addView(ui.body(getString(quickSubRes(action)), 12f, palette.muted));
            row.addView(texts);
            MaterialButton restore = ui.button(getString(R.string.variant_final_quick_restore),
                    VariantFinalUIKit.BUTTON_TONAL);
            restore.setMinimumHeight(dp(44f));
            restore.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
            restore.setPadding(dp(10f), dp(8f), dp(10f), dp(8f));
            restore.setContentDescription(getString(R.string.variant_final_quick_restore_cd,
                    getString(quickLabelRes(action))));
            restore.setOnClickListener(v -> {
                List<String> restored = VariantFinalQuickModel.restore(quickActive, action,
                        QuickActionsPrefs.ACTIONS);
                quickActive.clear();
                quickActive.addAll(restored);
                persistQuick();
                rebuildQuickActive();
                rebuildQuickHidden();
                trace("quick.restore", "action=" + action);
            });
            row.addView(restore);
            list.addView(row);
        }
        card.addView(list, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        quickHiddenContainer.addView(card);
        quickHiddenContainer.setAlpha(0.55f);
        quickHiddenContainer.setTranslationY(dp(6f));
        quickHiddenContainer.animate().alpha(1f).translationY(0f)
                .setDuration(ANIM_FAST_MS).start();
    }

    private int quickLabelRes(String action) {
        switch (action) {
            case "clipboard": return R.string.variant_final_quick_clipboard;
            case "editor": return R.string.variant_final_quick_editor;
            case "launcher": return R.string.variant_final_quick_launcher;
            case "themes": return R.string.variant_final_quick_themes;
            case "settings":
            default: return R.string.variant_final_quick_settings;
        }
    }

    private int quickSubRes(String action) {
        switch (action) {
            case "clipboard": return R.string.variant_final_quick_clipboard_sub;
            case "editor": return R.string.variant_final_quick_editor_sub;
            case "launcher": return R.string.variant_final_quick_launcher_sub;
            case "themes": return R.string.variant_final_quick_themes_sub;
            case "settings":
            default: return R.string.variant_final_quick_settings_sub;
        }
    }

    private int quickIconRes(String action) {
        switch (action) {
            case "clipboard": return R.drawable.variant_final_ic_clipboard;
            case "editor": return R.drawable.variant_final_ic_editor;
            case "launcher": return R.drawable.variant_final_ic_launcher;
            case "themes": return R.drawable.variant_final_ic_themes;
            case "settings":
            default: return R.drawable.variant_final_ic_settings;
        }
    }

    private void openQuickPreview(String action) {
        if (engine == null || !engine.isOpen()) return;
        if (isFinishing() || isDestroyed()) return;
        if (activeSheet != null) {
            try {
                activeSheet.dismiss();
            } catch (Throwable ignored) {
            }
            activeSheet = null;
        }
        BottomSheetDialog dialog = null;
        try {
            dialog = new BottomSheetDialog(this);
            VariantFinalUIKit kit = ui;
            VariantFinalPalette p = palette;
            LinearLayout sheet = kit.column();
            sheet.setPadding(kit.dp(20f), kit.dp(8f), kit.dp(20f), kit.dp(24f));
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(p.card);
            float corner = kit.dp(28f);
            bg.setCornerRadii(new float[]{corner, corner, corner, corner, 0f, 0f, 0f, 0f});
            sheet.setBackground(bg);
            View handle = new View(this);
            LinearLayout.LayoutParams handleLp = new LinearLayout.LayoutParams(
                    kit.dp(38f), kit.dp(5f));
            handleLp.gravity = Gravity.CENTER_HORIZONTAL;
            handleLp.bottomMargin = kit.dp(14f);
            handle.setLayoutParams(handleLp);
            handle.setBackground(kit.rounded(p.lineStrong, 999f));
            sheet.addView(handle);

            LinearLayout head = kit.row();
            FrameLayout iconBox = new FrameLayout(this);
            iconBox.setBackground(kit.rounded(p.accentSoft, 14f));
            ImageView icon = iconView(quickIconRes(action), 24, p.accentText);
            iconBox.addView(icon, new FrameLayout.LayoutParams(kit.dp(24f), kit.dp(24f),
                    Gravity.CENTER));
            LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(
                    kit.dp(46f), kit.dp(46f));
            iconLp.rightMargin = kit.dp(12f);
            head.addView(iconBox, iconLp);
            LinearLayout headTexts = kit.column();
            headTexts.setLayoutParams(new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            headTexts.addView(kit.heading(getString(quickLabelRes(action)), 20f, p.ink));
            headTexts.addView(kit.body(getString(quickSubRes(action)), 13f, p.muted));
            head.addView(headTexts);
            sheet.addView(head);

            TextView note = kit.label(getString(R.string.variant_final_quick_preview_note),
                    10.5f, p.muted);
            LinearLayout.LayoutParams noteLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            noteLp.topMargin = kit.dp(12f);
            noteLp.bottomMargin = kit.dp(8f);
            sheet.addView(note, noteLp);

            MaterialCardView panel = kit.card(p.cardSoft, p.line, 18f);
            LinearLayout panelContent = kit.column();
            panelContent.setPadding(kit.dp(14f), kit.dp(12f), kit.dp(14f), kit.dp(12f));
            panelContent.addView(kit.label(getString(
                    R.string.variant_final_quick_preview_panel_title), 10.5f, p.muted));
            buildQuickPreviewPanel(panelContent, action, kit, p);
            panel.addView(panelContent, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            LinearLayout.LayoutParams panelLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            panelLp.bottomMargin = kit.dp(16f);
            sheet.addView(panel, panelLp);

            MaterialButton close = kit.button(
                    getString(R.string.variant_final_quick_preview_close),
                    VariantFinalUIKit.BUTTON_PRIMARY);
            close.setMinimumHeight(kit.dp(46f));
            final BottomSheetDialog shown = dialog;
            close.setOnClickListener(v -> shown.dismiss());
            sheet.addView(close, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, kit.dp(46f)));

            ScrollView scroll = new ScrollView(this);
            scroll.setFillViewport(true);
            scroll.setClipToPadding(false);
            scroll.addView(sheet);
            shown.setContentView(scroll);
            shown.setOnShowListener(d -> {
                View sheetView = shown.findViewById(
                        com.google.android.material.R.id.design_bottom_sheet);
                if (sheetView != null) sheetView.setBackgroundColor(Color.TRANSPARENT);
                VariantFinalUIKit.styleBottomSheetWindow(shown, p);
            });
            shown.setOnDismissListener(d -> {
                if (activeSheet == shown) activeSheet = null;
            });
            activeSheet = shown;
            shown.show();
            trace("quick.preview.open", "action=" + action);
        } catch (Throwable t) {
            trace("quick.preview.failed", "reason=exception");
            if (dialog != null) {
                try {
                    dialog.dismiss();
                } catch (Throwable ignored) {
                }
            }
            activeSheet = null;
            toast(getString(R.string.variant_final_quick_preview_error));
        }
    }

    private void buildQuickPreviewPanel(LinearLayout panel, String action,
            VariantFinalUIKit kit, VariantFinalPalette p) {
        switch (action) {
            case "clipboard": {
                List<Engine.ClipboardEntry> entries = engine.clipboardEntries();
                TextView count = kit.body(getString(
                        R.string.variant_final_quick_preview_clipboard_count,
                        entries == null ? 0 : entries.size()), 12f, p.muted);
                LinearLayout.LayoutParams countLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                countLp.topMargin = kit.dp(6f);
                panel.addView(count, countLp);
                if (entries == null || entries.isEmpty()) {
                    TextView empty = kit.body(getString(
                            R.string.variant_final_quick_preview_clipboard_empty), 12.5f, p.ink);
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    lp.topMargin = kit.dp(8f);
                    panel.addView(empty, lp);
                } else {
                    int shown = Math.min(3, entries.size());
                    for (int i = 0; i < shown; i++) {
                        String text = entries.get(i) == null ? "" : entries.get(i).text;
                        text = text.replace('\n', ' ').trim();
                        if (text.length() > 48) text = text.substring(0, 47) + "…";
                        if (text.isEmpty()) text = "…";
                        TextView row = kit.body(text, 12f, p.ink);
                        row.setSingleLine(true);
                        row.setEllipsize(android.text.TextUtils.TruncateAt.END);
                        row.setPadding(kit.dp(10f), kit.dp(8f), kit.dp(10f), kit.dp(8f));
                        row.setBackground(kit.roundedStroke(p.card, p.line, 1f, 10f));
                        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT);
                        lp.topMargin = kit.dp(6f);
                        panel.addView(row, lp);
                    }
                }
                break;
            }
            case "editor": {
                TextView sample = kit.body(getString(
                        R.string.variant_final_quick_preview_editor_sample), 13f, p.ink);
                sample.setLineSpacing(0f, 1.18f);
                sample.setPadding(kit.dp(12f), kit.dp(10f), kit.dp(12f), kit.dp(10f));
                sample.setBackground(kit.roundedStroke(p.card, p.line, 1f, 12f));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.topMargin = kit.dp(8f);
                panel.addView(sample, lp);
                break;
            }
            case "launcher": {
                LinearLayout tiles = kit.row();
                String[] labels = {"Aa", "B", "C", "D"};
                int[] seeds = {p.teal, p.amber, p.accent, p.warn};
                for (int i = 0; i < labels.length; i++) {
                    int fill = ThemeRoles.blendColor(p.card, seeds[i], p.dark ? 0.24f : 0.14f);
                    TextView tile = kit.heading(labels[i], 14f,
                            VariantFinalPalette.readableColor(fill, seeds[i], p.ink, 4.5));
                    tile.setGravity(Gravity.CENTER);
                    tile.setBackground(kit.roundedStroke(fill, p.line, 1f, 14f));
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                            0, kit.dp(46f), 1f);
                    if (i > 0) lp.leftMargin = kit.dp(8f);
                    tiles.addView(tile, lp);
                }
                LinearLayout.LayoutParams tilesLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                tilesLp.topMargin = kit.dp(8f);
                panel.addView(tiles, tilesLp);
                TextView note = kit.body(getString(
                        R.string.variant_final_quick_preview_launcher_note), 11.5f, p.muted);
                LinearLayout.LayoutParams noteLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                noteLp.topMargin = kit.dp(8f);
                panel.addView(note, noteLp);
                break;
            }
            case "themes": {
                LinearLayout row = kit.row();
                List<Engine.Theme> choices = themeChoices();
                Engine.Theme current = engine.theme();
                Engine.Theme second = null;
                for (Engine.Theme t : choices) {
                    if (t == null) continue;
                    if (current != null && t.key != null && t.key.equals(current.key)) continue;
                    second = t;
                    break;
                }
                addThemePreviewMini(row, current, kit, p);
                if (second != null) addThemePreviewMini(row, second, kit, p);
                LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rowLp.topMargin = kit.dp(8f);
                panel.addView(row, rowLp);
                TextView note = kit.body(getString(
                        R.string.variant_final_quick_preview_themes_note), 11.5f, p.muted);
                LinearLayout.LayoutParams noteLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                noteLp.topMargin = kit.dp(8f);
                panel.addView(note, noteLp);
                break;
            }
            case "settings":
            default: {
                addQuickSettingsPreviewRow(panel, R.drawable.variant_final_ic_themes,
                        getString(R.string.variant_final_home_tile_look_title), kit, p, true);
                addQuickSettingsPreviewRow(panel, R.drawable.variant_final_ic_editor,
                        getString(R.string.variant_final_home_tile_typing_title), kit, p, true);
                addQuickSettingsPreviewRow(panel, R.drawable.variant_final_ic_settings,
                        getString(R.string.variant_final_home_tile_sound_title), kit, p, false);
                TextView note = kit.body(getString(
                        R.string.variant_final_quick_preview_settings_note), 11.5f, p.muted);
                LinearLayout.LayoutParams noteLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                noteLp.topMargin = kit.dp(8f);
                panel.addView(note, noteLp);
                break;
            }
        }
    }

    private void addThemePreviewMini(LinearLayout parent, Engine.Theme theme,
            VariantFinalUIKit kit, VariantFinalPalette p) {
        if (theme == null) return;
        LinearLayout col = kit.column();
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        if (parent.getChildCount() > 0) lp.leftMargin = kit.dp(8f);
        col.setLayoutParams(lp);
        VariantFinalMiniKeyboard mini = new VariantFinalMiniKeyboard(this, theme, false);
        col.addView(mini, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, kit.dp(76f)));
        TextView name = kit.body(displayThemeName(theme), 11f, p.muted);
        name.setSingleLine(true);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams nameLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nameLp.topMargin = kit.dp(4f);
        col.addView(name, nameLp);
        parent.addView(col);
    }

    private void addQuickSettingsPreviewRow(LinearLayout parent, int iconRes, String title,
            VariantFinalUIKit kit, VariantFinalPalette p, boolean divider) {
        LinearLayout row = kit.row();
        row.setMinimumHeight(kit.dp(42f));
        FrameLayout iconBox = new FrameLayout(this);
        int fill = ThemeRoles.blendColor(p.card, p.teal, p.dark ? 0.20f : 0.12f);
        iconBox.setBackground(kit.rounded(fill, 10f));
        ImageView icon = iconView(iconRes, 18, VariantFinalPalette.readableColor(fill,
                p.teal, p.ink, 4.5));
        iconBox.addView(icon, new FrameLayout.LayoutParams(kit.dp(18f), kit.dp(18f),
                Gravity.CENTER));
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(
                kit.dp(34f), kit.dp(34f));
        iconLp.rightMargin = kit.dp(10f);
        row.addView(iconBox, iconLp);
        row.addView(kit.body(title, 13f, p.ink), new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rowLp.topMargin = kit.dp(6f);
        parent.addView(row, rowLp);
        if (divider) {
            View line = new View(this);
            line.setBackgroundColor(p.line);
            LinearLayout.LayoutParams lineLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, kit.dp(1f));
            lineLp.topMargin = kit.dp(6f);
            parent.addView(line, lineLp);
        }
    }

    // ---------------------------------------------------------------------
    // HELP
    // ---------------------------------------------------------------------

    private LinearLayout buildHelp() {
        LinearLayout page = standardPage(R.string.variant_final_help_title, 0);
        int[] questions = {R.string.variant_final_help_q1, R.string.variant_final_help_q2,
                R.string.variant_final_help_q3, R.string.variant_final_help_q4,
                R.string.variant_final_help_q5, R.string.variant_final_help_q6,
                R.string.variant_final_help_q7};
        int[] answers = {R.string.variant_final_help_a1, R.string.variant_final_help_a2,
                R.string.variant_final_help_a3, R.string.variant_final_help_a4,
                R.string.variant_final_help_a5, R.string.variant_final_help_a6,
                R.string.variant_final_help_a7};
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
            final ImageView chev = iconView(R.drawable.variant_final_ic_chevron, 20, palette.muted);
            head.addView(chev);
            col.addView(head);
            final TextView answer = ui.body(getString(answers[i]), 13f, palette.muted);
            answer.setLineSpacing(0f, 1.18f);
            LinearLayout.LayoutParams answerLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            answerLp.topMargin = dp(6f);
            boolean open = Boolean.TRUE.equals(helpOpen.get(key));
            answer.setVisibility(open ? View.VISIBLE : View.GONE);
            if (!open) {
                ViewGroup.LayoutParams ansLp = answerLp;
                ansLp.height = 0;
                answer.setLayoutParams(ansLp);
                answer.setAlpha(0f);
            }
            chev.setRotation(open ? 90f : 0f);
            col.addView(answer, answerLp);
            card.addView(col, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            card.setOnClickListener(v -> {
                boolean nowOpen = !Boolean.TRUE.equals(helpOpen.get(key));
                helpOpen.put(key, nowOpen);
                chev.animate().rotation(nowOpen ? 90f : 0f)
                        .setDuration(ANIM_FAST_MS).start();
                animateViewVisibility(answer, nowOpen, true, ANIM_EXPAND_MS);
            });
            addCard(content, card, i == 0 ? 6f : 8f);
        }
        addSection(content, getString(R.string.variant_final_help_links_title));
        MaterialCardView links = ui.card();
        LinearLayout list = ui.column();
        list.setPadding(0, dp(4f), 0, dp(4f));
        addHomeRow(list, R.string.variant_final_help_link_typing,
                R.string.variant_final_task_typing_sub, null, true,
                v -> navigate(Screen.TEXT, null));
        ui.addDivider(list, 16f);
        addHomeRow(list, R.string.variant_final_help_link_appearance,
                R.string.variant_final_task_appearance_sub, null, true,
                v -> navigate(Screen.APPEARANCE, null));
        ui.addDivider(list, 16f);
        addHomeRow(list, R.string.variant_final_help_link_about,
                R.string.variant_final_task_about_sub, null, true,
                v -> navigate(Screen.ABOUT, null));
        links.addView(list, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, links, 0f);
        return page;
    }

    // ---------------------------------------------------------------------
    // ABOUT
    // ---------------------------------------------------------------------

    private LinearLayout buildAbout() {
        LinearLayout page = standardPage(R.string.variant_final_about_title, 0);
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
        TextView introText = ui.body(getString(R.string.variant_final_about_intro), 13.5f,
                palette.muted);
        introText.setLineSpacing(0f, 1.18f);
        LinearLayout.LayoutParams introLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        introLp.topMargin = dp(12f);
        col.addView(introText, introLp);
        intro.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, intro, 6f);

        addSection(content, getString(R.string.variant_final_about_title));
        MaterialCardView facts = ui.card();
        LinearLayout factsCol = ui.column();
        factsCol.setPadding(0, dp(4f), 0, dp(4f));
        String lang = "en".equalsIgnoreCase(engine.lang())
                ? getString(R.string.variant_final_lang_en) : getString(R.string.variant_final_lang_ru);
        addFactRow(factsCol, R.string.variant_final_about_fact_version, BuildConfig.VERSION_NAME);
        ui.addDivider(factsCol, 16f);
        addFactRow(factsCol, R.string.variant_final_about_fact_language, lang);
        ui.addDivider(factsCol, 16f);
        addFactRow(factsCol, R.string.variant_final_about_fact_themes,
                String.valueOf(engine.themes().size()));
        ui.addDivider(factsCol, 16f);
        addFactRow(factsCol, R.string.variant_final_about_fact_licenses,
                String.valueOf(LicenseCatalog.allDocuments().size()));
        facts.addView(factsCol, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, facts, 0f);

        addSection(content, getString(R.string.variant_final_about_section_features));
        MaterialCardView features = ui.card();
        LinearLayout featCol = ui.column();
        featCol.setPadding(0, dp(4f), 0, dp(4f));
        addFeatureRow(featCol, R.string.variant_final_about_feature_local,
                R.string.variant_final_about_feature_local_sub);
        ui.addDivider(featCol, 16f);
        addFeatureRow(featCol, R.string.variant_final_about_feature_open,
                R.string.variant_final_about_feature_open_sub);
        ui.addDivider(featCol, 16f);
        addFeatureRow(featCol, R.string.variant_final_about_feature_offline,
                R.string.variant_final_about_feature_offline_sub);
        features.addView(featCol, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, features, 0f);

        MaterialButton licenses = ui.button(getString(R.string.variant_final_about_open_licenses),
                VariantFinalUIKit.BUTTON_PRIMARY);
        licenses.setOnClickListener(v -> {
            trace("about.licenses.open", "");
            navigate(Screen.LICENSES, null);
        });
        LinearLayout.LayoutParams licLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(50f));
        licLp.topMargin = dp(18f);
        content.addView(licenses, licLp);
        MaterialButton help = ui.button(getString(R.string.variant_final_about_open_help),
                VariantFinalUIKit.BUTTON_OUTLINED);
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
    // LICENSES
    // ---------------------------------------------------------------------

    private LinearLayout buildLicenses() {
        LinearLayout page = standardPage(R.string.variant_final_licenses_title, 0);
        TextView intro = ui.body(getString(R.string.variant_final_licenses_intro), 13f,
                palette.muted);
        intro.setLineSpacing(0f, 1.16f);
        LinearLayout.LayoutParams introLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        introLp.topMargin = dp(4f);
        introLp.bottomMargin = dp(4f);
        content.addView(intro, introLp);
        for (LicenseCatalog.Section section : LicenseCatalog.sections()) {
            addSection(content, getString(licenseSectionTitleRes(section.id)));
            MaterialCardView card = ui.card();
            LinearLayout list = ui.column();
            list.setPadding(0, dp(4f), 0, dp(4f));
            for (int i = 0; i < section.documents.size(); i++) {
                LicenseCatalog.Document doc = section.documents.get(i);
                if (i > 0) ui.addDivider(list, 16f);
                final String title = licenseTitleFor(doc);
                final String detail = licenseDetailFor(doc);
                LinearLayout row = ui.row();
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setMinimumHeight(dp(64f));
                row.setPadding(dp(14f), dp(10f), dp(12f), dp(10f));
                row.setBackground(ui.rowRipple());
                row.setClickable(true);
                row.setFocusable(true);
                LinearLayout copy = ui.column();
                copy.setLayoutParams(new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                copy.addView(ui.heading(title, 14.5f, palette.ink));
                if (!detail.isEmpty()) {
                    TextView detailView = ui.body(detail, 12f, palette.muted);
                    detailView.setLineSpacing(0f, 1.15f);
                    LinearLayout.LayoutParams detailLp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    detailLp.topMargin = dp(2f);
                    copy.addView(detailView, detailLp);
                }
                row.addView(copy);
                row.addView(iconView(R.drawable.variant_final_ic_chevron, 20, palette.muted));
                row.setContentDescription(title + ", " + detail);
                row.setOnClickListener(v -> {
                    licenseAsset = doc.assetPath;
                    licenseTitle = title;
                    trace("license.open", "asset=" + doc.assetPath);
                    navigate(Screen.LICENSE_TEXT, null);
                });
                list.addView(row);
            }
            card.addView(list, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            addCard(content, card, 0f);
        }
        return page;
    }

    private LinearLayout buildLicenseText() {
        LinearLayout page = standardPage(R.string.variant_final_licenses_title, 0);
        String title = licenseTitle == null || licenseTitle.isEmpty()
                ? getString(R.string.variant_final_licenses_title) : licenseTitle;
        if (toolbar != null) toolbar.setTitle(title);
        if (licenseAsset != null && !licenseAsset.isEmpty()) {
            TextView pathView = ui.label(licenseAsset, 10.5f, palette.muted);
            pathView.setPadding(dp(2f), dp(4f), dp(2f), dp(2f));
            content.addView(pathView);
        }
        MaterialCardView card = ui.card();
        LinearLayout col = ui.column();
        col.setPadding(dp(16f), dp(14f), dp(16f), dp(16f));
        TextView body = ui.body(readLicenseAsset(licenseAsset), 13f, palette.ink);
        body.setLineSpacing(0f, 1.18f);
        body.setTextIsSelectable(true);
        Linkify.addLinks(body, Linkify.WEB_URLS);
        col.addView(body, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        card.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, card, 8f);
        return page;
    }

    private String readLicenseAsset(String asset) {
        if (asset == null || asset.isEmpty()) {
            return getString(R.string.variant_final_licenses_missing);
        }
        try (InputStream input = getAssets().open(asset);
                BufferedReader reader = new BufferedReader(
                        new InputStreamReader(input, StandardCharsets.UTF_8))) {
            StringBuilder out = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) out.append(line).append('\n');
            return out.toString();
        } catch (Exception ex) {
            trace("license.read_failed", "asset=" + asset);
            return getString(R.string.variant_final_licenses_missing) + "\n" + asset;
        }
    }

    private String licenseTitleFor(LicenseCatalog.Document doc) {
        if (doc == null) return "";
        int res = licenseTitleRes(doc.assetPath);
        return res == 0 ? doc.title : getString(res);
    }

    private String licenseDetailFor(LicenseCatalog.Document doc) {
        if (doc == null) return "";
        int res = licenseDetailRes(doc.assetPath);
        return res == 0 ? doc.detail : getString(res);
    }

    private int licenseSectionTitleRes(String id) {
        if ("public".equals(id)) return R.string.variant_final_licenses_section_public;
        if ("q6".equals(id)) return R.string.variant_final_licenses_section_q6;
        if ("morphology".equals(id)) return R.string.variant_final_licenses_section_morphology;
        if ("themes".equals(id)) return R.string.variant_final_licenses_section_themes;
        if ("fonts".equals(id)) return R.string.variant_final_licenses_section_fonts;
        if ("icons".equals(id)) return R.string.variant_final_licenses_section_icons;
        return 0;
    }

    private int licenseTitleRes(String asset) {
        if (asset == null) return 0;
        switch (asset) {
            case "licenses/public-pack/NOTICE.txt":
                return R.string.variant_final_license_public_pack_notice_title;
            case "licenses/public-pack/manifest.json":
                return R.string.variant_final_license_public_pack_manifest_title;
            case "licenses/public/Apache-2.0.txt":
                return R.string.variant_final_license_apache_2_title;
            case "licenses/public/AOSP-LatinIME-NOTICE.txt":
                return R.string.variant_final_license_aosp_latinime_notice_title;
            case "licenses/public/Unicode-3.0.txt":
                return R.string.variant_final_license_unicode_3_title;
            case "licenses/public/MIT-emojilib.txt":
                return R.string.variant_final_license_emojilib_mit_title;
            case "licenses/public/MIT-betterkb.txt":
                return R.string.variant_final_license_betterkb_mit_title;
            case "licenses/Tatoeba-CC-BY-2.0-FR.txt":
                return R.string.variant_final_license_tatoeba_cc_by_title;
            case "licenses/q6/manifest.json":
                return R.string.variant_final_license_q6_manifest_title;
            case "licenses/q6/attribution-ru.txt":
                return R.string.variant_final_license_q6_attribution_ru_title;
            case "licenses/q6/attribution-en.txt":
                return R.string.variant_final_license_q6_attribution_en_title;
            case "licenses/open_morphology/manifest.json":
                return R.string.variant_final_license_morph_manifest_title;
            case "licenses/open_morphology/README.md":
                return R.string.variant_final_license_morph_readme_title;
            case "licenses/open_morphology/licenses/Apache-2.0.txt":
                return R.string.variant_final_license_morph_apache_title;
            case "licenses/open_morphology/licenses/AOSP-NOTICE.txt":
                return R.string.variant_final_license_morph_aosp_notice_title;
            case "licenses/open_morphology/licenses/Hunspell-ru_RU-README.txt":
                return R.string.variant_final_license_hunspell_readme_title;
            case "licenses/open_morphology/licenses/SCOWL-Copyright.txt":
                return R.string.variant_final_license_scowl_copyright_title;
            case "licenses/themes/MIT-Catppuccin.txt":
                return R.string.variant_final_license_theme_catppuccin_title;
            case "licenses/themes/MIT-Dracula.txt":
                return R.string.variant_final_license_theme_dracula_title;
            case "licenses/themes/MIT-Gruvbox.txt":
                return R.string.variant_final_license_theme_gruvbox_title;
            case "licenses/themes/MIT-Nord.txt":
                return R.string.variant_final_license_theme_nord_title;
            case "licenses/themes/MIT-RosePine.txt":
                return R.string.variant_final_license_theme_rose_pine_title;
            case "licenses/themes/MIT-Solarized.txt":
                return R.string.variant_final_license_theme_solarized_title;
            case "licenses/fonts/Apache-2.0-Roboto.txt":
                return R.string.variant_final_license_font_roboto_title;
            case "licenses/fonts/OFL-FiraSans.txt":
                return R.string.variant_final_license_font_fira_sans_title;
            case "licenses/fonts/OFL-Manrope.txt":
                return R.string.variant_final_license_font_manrope_title;
            case "licenses/fonts/OFL-Montserrat.txt":
                return R.string.variant_final_license_font_montserrat_title;
            case "licenses/fonts/OFL-Oswald.txt":
                return R.string.variant_final_license_font_oswald_title;
            case "licenses/fonts/OFL-TitilliumWeb.txt":
                return R.string.variant_final_license_font_titillium_web_title;
            case "licenses/fonts/OFL-ZillaSlab.txt":
                return R.string.variant_final_license_font_zilla_slab_title;
            case "licenses/icons/Apache-2.0-MaterialIcons.txt":
                return R.string.variant_final_license_icons_material_title;
            default:
                return 0;
        }
    }

    private int licenseDetailRes(String asset) {
        if (asset == null) return 0;
        switch (asset) {
            case "licenses/public-pack/NOTICE.txt":
                return R.string.variant_final_license_public_pack_notice_detail;
            case "licenses/public-pack/manifest.json":
                return R.string.variant_final_license_public_pack_manifest_detail;
            case "licenses/public/Apache-2.0.txt":
                return R.string.variant_final_license_apache_2_detail;
            case "licenses/public/AOSP-LatinIME-NOTICE.txt":
                return R.string.variant_final_license_aosp_latinime_notice_detail;
            case "licenses/public/Unicode-3.0.txt":
                return R.string.variant_final_license_unicode_3_detail;
            case "licenses/public/MIT-emojilib.txt":
                return R.string.variant_final_license_emojilib_mit_detail;
            case "licenses/public/MIT-betterkb.txt":
                return R.string.variant_final_license_betterkb_mit_detail;
            case "licenses/Tatoeba-CC-BY-2.0-FR.txt":
                return R.string.variant_final_license_tatoeba_cc_by_detail;
            case "licenses/q6/manifest.json":
                return R.string.variant_final_license_q6_manifest_detail;
            case "licenses/q6/attribution-ru.txt":
                return R.string.variant_final_license_q6_attribution_ru_detail;
            case "licenses/q6/attribution-en.txt":
                return R.string.variant_final_license_q6_attribution_en_detail;
            case "licenses/open_morphology/manifest.json":
                return R.string.variant_final_license_morph_manifest_detail;
            case "licenses/open_morphology/README.md":
                return R.string.variant_final_license_morph_readme_detail;
            case "licenses/open_morphology/licenses/Apache-2.0.txt":
                return R.string.variant_final_license_morph_apache_detail;
            case "licenses/open_morphology/licenses/AOSP-NOTICE.txt":
                return R.string.variant_final_license_morph_aosp_notice_detail;
            case "licenses/open_morphology/licenses/Hunspell-ru_RU-README.txt":
                return R.string.variant_final_license_hunspell_readme_detail;
            case "licenses/open_morphology/licenses/SCOWL-Copyright.txt":
                return R.string.variant_final_license_scowl_copyright_detail;
            case "licenses/themes/MIT-Catppuccin.txt":
                return R.string.variant_final_license_theme_catppuccin_detail;
            case "licenses/themes/MIT-Dracula.txt":
                return R.string.variant_final_license_theme_dracula_detail;
            case "licenses/themes/MIT-Gruvbox.txt":
                return R.string.variant_final_license_theme_gruvbox_detail;
            case "licenses/themes/MIT-Nord.txt":
                return R.string.variant_final_license_theme_nord_detail;
            case "licenses/themes/MIT-RosePine.txt":
                return R.string.variant_final_license_theme_rose_pine_detail;
            case "licenses/themes/MIT-Solarized.txt":
                return R.string.variant_final_license_theme_solarized_detail;
            case "licenses/fonts/Apache-2.0-Roboto.txt":
                return R.string.variant_final_license_font_roboto_detail;
            case "licenses/fonts/OFL-FiraSans.txt":
                return R.string.variant_final_license_font_fira_sans_detail;
            case "licenses/fonts/OFL-Manrope.txt":
                return R.string.variant_final_license_font_manrope_detail;
            case "licenses/fonts/OFL-Montserrat.txt":
                return R.string.variant_final_license_font_montserrat_detail;
            case "licenses/fonts/OFL-Oswald.txt":
                return R.string.variant_final_license_font_oswald_detail;
            case "licenses/fonts/OFL-TitilliumWeb.txt":
                return R.string.variant_final_license_font_titillium_web_detail;
            case "licenses/fonts/OFL-ZillaSlab.txt":
                return R.string.variant_final_license_font_zilla_slab_detail;
            case "licenses/icons/Apache-2.0-MaterialIcons.txt":
                return R.string.variant_final_license_icons_material_detail;
            default:
                return 0;
        }
    }

    // ---------------------------------------------------------------------
    // DEVELOPER
    // ---------------------------------------------------------------------

    private LinearLayout buildDeveloper() {
        LinearLayout page = standardPage(R.string.variant_final_dev_title_long, 0);
        LinearLayout intro = ui.column();
        intro.setPadding(dp(16f), dp(14f), dp(16f), dp(14f));
        intro.setBackground(ui.dashed(palette.cardSoft, palette.lineStrong, 18f));
        TextView introText = ui.body(getString(R.string.variant_final_dev_intro), 13f, palette.muted);
        introText.setLineSpacing(0f, 1.18f);
        intro.addView(introText);
        addCard(content, intro, 6f);

        addSection(content, getString(R.string.variant_final_dev_profile_section));
        String requested = DataProfile.persistedRequested(this);
        int profileIndex = DataProfile.PRIVATE.equals(requested) ? 1 : 0;
        VariantFinalUIKit.Segment profileSegment = ui.segment(new String[]{
                getString(R.string.variant_final_dev_profile_public),
                getString(R.string.variant_final_dev_profile_private)}, profileIndex,
                index -> switchProfile(index == 1 ? DataProfile.PRIVATE : DataProfile.PUBLIC));
        content.addView(profileSegment, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        anchor("profile", profileSegment);

        DataProfile.Resolution resolution = EngineHolder.activeResolution(this);
        MaterialCardView descCard = ui.card(palette.cardSoft, palette.line, 18f);
        LinearLayout descCol = ui.column();
        descCol.setPadding(dp(16f), dp(14f), dp(16f), dp(14f));
        descCol.addView(ui.body(getString(resolution.isPrivate()
                ? R.string.variant_final_dev_profile_private_desc
                : R.string.variant_final_dev_profile_public_desc), 13f, palette.ink));
        TextView status = ui.body(profileSummary(resolution), 12f, palette.muted);
        LinearLayout.LayoutParams statusLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        statusLp.topMargin = dp(6f);
        descCol.addView(status, statusLp);
        descCard.addView(descCol, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, descCard, 10f);

        if (lastProfileSwitchSummary != null && !lastProfileSwitchSummary.isEmpty()) {
            MaterialCardView resultCard = ui.card(palette.tealSoft, palette.line, 18f);
            LinearLayout resultCol = ui.column();
            resultCol.setPadding(dp(16f), dp(14f), dp(16f), dp(14f));
            resultCol.addView(ui.label(getString(R.string.variant_final_profile_switch_title),
                    11.5f, palette.teal));
            TextView resultText = ui.body(lastProfileSwitchSummary, 13f, palette.ink);
            resultText.setLineSpacing(0f, 1.18f);
            LinearLayout.LayoutParams resultLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            resultLp.topMargin = dp(6f);
            resultCol.addView(resultText, resultLp);
            resultCard.addView(resultCol, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            addCard(content, resultCard, 10f);
            anchor("profile_result", resultCard);
        }

        addDeveloperAutocorrectSection(content);

        addSection(content, getString(R.string.variant_final_dev_diagnostics_section));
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
        upload.setImageResource(R.drawable.variant_final_ic_upload);
        upload.setImageTintList(ColorStateList.valueOf(palette.inverseBg));
        upload.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        shareIcon.addView(upload, new FrameLayout.LayoutParams(dp(21f), dp(21f), Gravity.CENTER));
        shareRow.addView(shareIcon, new LinearLayout.LayoutParams(dp(42f), dp(42f)));
        LinearLayout shareTexts = ui.column();
        LinearLayout.LayoutParams shareTextLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        shareTextLp.leftMargin = dp(12f);
        shareRow.addView(shareTexts, shareTextLp);
        shareTexts.addView(ui.heading(getString(R.string.variant_final_dev_share_title), 15.5f,
                palette.inverseInk));
        shareTexts.addView(ui.body(getString(R.string.variant_final_dev_share_sub), 12f,
                palette.inverseMuted));
        shareRow.addView(iconView(R.drawable.variant_final_ic_chevron, 20, palette.inverseInk));
        share.addView(shareRow, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, share, 0f);
        anchor("share_logs", share);

        return page;
    }

    private int featureTitleRes(String key) {
        if (AutocorrectFeatureSettings.FEATURE_DEEP_SCAN.equals(key)) {
            return R.string.variant_final_dev_autocorrect_feature_deep_scan;
        }
        if (AutocorrectFeatureSettings.FEATURE_KNOWN_WEAK_KEPT.equals(key)) {
            return R.string.variant_final_dev_autocorrect_feature_known_weak_kept;
        }
        if (AutocorrectFeatureSettings.FEATURE_VERB_GUARD.equals(key)) {
            return R.string.variant_final_dev_autocorrect_feature_verb_guard;
        }
        return R.string.variant_final_dev_autocorrect_feature_ru_yo_fold;
    }

    private int featureDescRes(String key) {
        if (AutocorrectFeatureSettings.FEATURE_DEEP_SCAN.equals(key)) {
            return R.string.variant_final_dev_autocorrect_feature_deep_scan_sub;
        }
        if (AutocorrectFeatureSettings.FEATURE_KNOWN_WEAK_KEPT.equals(key)) {
            return R.string.variant_final_dev_autocorrect_feature_known_weak_kept_sub;
        }
        if (AutocorrectFeatureSettings.FEATURE_VERB_GUARD.equals(key)) {
            return R.string.variant_final_dev_autocorrect_feature_verb_guard_sub;
        }
        return R.string.variant_final_dev_autocorrect_feature_ru_yo_fold_sub;
    }

    private int featureProfileIndex(String profile) {
        if (AutocorrectFeatureSettings.PROFILE_LEGACY.equals(profile)) return 0;
        if (AutocorrectFeatureSettings.PROFILE_SAFE.equals(profile)) return 1;
        if (AutocorrectFeatureSettings.PROFILE_BALANCED.equals(profile)) return 2;
        return 3;
    }

    private void addDeveloperAutocorrectSection(LinearLayout parent) {
        if (!BuildConfig.DEBUG || engine == null || !engine.isOpen()) return;
        addSection(parent, getString(R.string.variant_final_dev_autocorrect_section));
        TextView note = ui.body(getString(R.string.variant_final_dev_autocorrect_note),
                12.5f, palette.muted);
        note.setLineSpacing(0f, 1.16f);
        parent.addView(note);
        String current = engine.autocorrectFeatureProfile();
        String[] ids = {
                AutocorrectFeatureSettings.PROFILE_LEGACY,
                AutocorrectFeatureSettings.PROFILE_SAFE,
                AutocorrectFeatureSettings.PROFILE_BALANCED,
                AutocorrectFeatureSettings.PROFILE_CUSTOM
        };
        String[] labels = {
                getString(R.string.variant_final_dev_autocorrect_profile_legacy),
                getString(R.string.variant_final_dev_autocorrect_profile_safe),
                getString(R.string.variant_final_dev_autocorrect_profile_balanced),
                getString(R.string.variant_final_dev_autocorrect_profile_custom)
        };
        VariantFinalUIKit.Segment segment = ui.segment(labels, featureProfileIndex(current),
                index -> {
                    if (index >= 0 && index < 3) {
                        applyDeveloperAutocorrectProfile(ids[index]);
                    } else {
                        toast(getString(R.string.variant_final_dev_autocorrect_custom_hint));
                    }
                });
        parent.addView(segment, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        MaterialCardView card = ui.card();
        LinearLayout list = ui.column();
        list.setPadding(0, dp(4f), 0, dp(4f));
        String[] features = {
                AutocorrectFeatureSettings.FEATURE_DEEP_SCAN,
                AutocorrectFeatureSettings.FEATURE_KNOWN_WEAK_KEPT,
                AutocorrectFeatureSettings.FEATURE_VERB_GUARD,
                AutocorrectFeatureSettings.FEATURE_RU_YO_FOLD
        };
        for (int i = 0; i < features.length; i++) {
            final String key = features[i];
            if (i > 0) ui.addDivider(list, 16f);
            list.addView(ui.switchRow(getString(featureTitleRes(key)),
                    getString(featureDescRes(key)),
                    engine.autocorrectFeatureEnabled(key),
                    on -> toggleDeveloperAutocorrectFeature(key, on)));
        }
        card.addView(list, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(parent, card, 0f);
    }

    private void applyDeveloperAutocorrectProfile(String profile) {
        if (!BuildConfig.DEBUG || engine == null || !engine.isOpen()) return;
        boolean ok = engine.applyAutocorrectProfile(profile);
        if (ok) engine.flushState();
        trace("autocorrect.profile", "id=" + profile + " ok=" + ok
                + " active=" + engine.autocorrectFeatureProfile());
        toast(getString(ok ? R.string.variant_final_dev_autocorrect_profile_applied
                : R.string.variant_final_dev_autocorrect_profile_failed, profile));
        if (!ok) return;
        notifyService();
        saveScroll();
        render();
    }

    private boolean toggleDeveloperAutocorrectFeature(String key, boolean on) {
        if (!BuildConfig.DEBUG || engine == null || !engine.isOpen()) return false;
        boolean ok = engine.setAutocorrectFeature(key, on);
        trace("autocorrect.feature", "feature=" + key + " enabled=" + on + " ok=" + ok);
        if (!ok) {
            toast(getString(R.string.variant_final_dev_autocorrect_feature_failed, key));
            return false;
        }
        engine.flushState();
        notifyService();
        saveScroll();
        render();
        return true;
    }

    private void openShareSheet() {
        if (!BuildConfig.DEBUG) return;
        if (engine == null || !engine.isOpen()) return;
        if (isFinishing() || isDestroyed()) return;
        if (activeSheet != null) {
            try {
                activeSheet.dismiss();
            } catch (Throwable ignored) {
            }
            activeSheet = null;
        }
        try {
            activeSheet = VariantFinalShareSheet.show(this, engine, palette);
            if (activeSheet == null) {
                trace("share.open_failed", "reason=null");
                toast(getString(R.string.variant_final_share_open_failed));
            }
        } catch (Throwable t) {
            activeSheet = null;
            trace("share.open_failed", "reason=exception");
            toast(getString(R.string.variant_final_share_open_failed));
        }
    }

    private String profileLabel(String profile) {
        if (DataProfile.PRIVATE.equals(profile)) {
            return getString(R.string.variant_final_dev_profile_private_label);
        }
        return getString(R.string.variant_final_dev_profile_public_label);
    }

    private String sourceLabel(String source) {
        if (DataProfile.SOURCE_PREF.equals(source)) {
            return getString(R.string.variant_final_dev_source_pref);
        }
        if (DataProfile.SOURCE_DEFAULT.equals(source)) {
            return getString(R.string.variant_final_dev_source_default);
        }
        if (DataProfile.SOURCE_INTENT.equals(source)) {
            return getString(R.string.variant_final_dev_source_intent);
        }
        if (DataProfile.SOURCE_ENV.equals(source)) {
            return getString(R.string.variant_final_dev_source_env);
        }
        if (DataProfile.SOURCE_RELEASE.equals(source)) {
            return getString(R.string.variant_final_dev_source_release);
        }
        return source == null ? "" : source;
    }

    private String profileSummary(DataProfile.Resolution res) {
        if (res == null) return "";
        if (res.fallback) {
            String reason = res.detail == null || res.detail.isEmpty()
                    ? res.reason : res.reason + " " + res.detail;
            return getString(R.string.variant_final_dev_profile_fallback,
                    profileLabel(res.active), profileLabel(res.requested), reason);
        }
        return getString(R.string.variant_final_dev_profile_status,
                profileLabel(res.active), sourceLabel(res.source));
    }

    private String profileSwitchSummary(DataProfile.Resolution res, Engine e) {
        if (res == null || e == null) return "";
        String base = getString(R.string.variant_final_profile_switch_summary,
                profileLabel(res.active), e.userWords().size());
        if (res.fallback) {
            String reason = res.detail == null || res.detail.isEmpty()
                    ? res.reason : res.reason + " " + res.detail;
            base += "\n" + getString(R.string.variant_final_dev_profile_fallback,
                    profileLabel(res.active), profileLabel(res.requested), reason);
        }
        return base;
    }

    private void switchProfile(String requested) {
        if (!BuildConfig.DEBUG) return;
        if (profileSwitching || isFinishing() || isDestroyed()) return;
        DataProfile.Resolution current = EngineHolder.activeResolution(this);
        String persisted = DataProfile.persistedRequested(this);
        if (requested.equals(current.active) && requested.equals(persisted)) {
            toast(getString(R.string.variant_final_dev_profile_same));
            return;
        }
        saveScroll();
        releaseKeyboard();
        engine = null;
        lastProfileSwitchSummary = null;
        lastProfileSwitchResolution = null;
        lastProfileSwitchRequested = requested;
        showProfileSwitchOverlay(requested);
        DataProfile.Resolution target;
        try {
            target = EngineHolder.switchProfile(this, requested);
        } catch (Throwable t) {
            profileSwitching = false;
            dismissBlockingOverlay(false);
            trace("profile.switch_failed", "requested=" + requested + " reason=exception");
            toast(getString(R.string.variant_final_profile_switch_failed,
                    profileLabel(requested)));
            render();
            return;
        }
        BetterKbService.notifyProfileChanged();
        trace("profile.switch", "requested=" + requested + " active=" + target.active
                + " fallback=" + target.fallback);
        EngineHolder.whenReady(this, e -> {
            dismissBlockingOverlay(false);
            profileSwitching = false;
            if (isFinishing() || isDestroyed()) return;
            if (e != null && e.isOpen()) {
                engine = e;
                engineFailed = false;
                syncStoredTheme();
                lastProfileSwitchResolution = target;
                lastProfileSwitchSummary = profileSwitchSummary(target, e);
                trace("profile.ready", "requested=" + requested + " active=" + target.active
                        + " fallback=" + target.fallback + " words="
                        + e.userWords().size());
                render();
            } else {
                engine = null;
                engineFailed = true;
                backStack.clear();
                backStack.add(Screen.HOME);
                savedScroll.clear();
                lastProfileSwitchSummary = null;
                lastProfileSwitchResolution = null;
                trace("profile.failed", "requested=" + requested + " active=" + target.active
                        + " reason=engine_load");
                toast(getString(R.string.variant_final_profile_switch_failed,
                        profileLabel(requested)));
                render();
            }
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
        MaterialButton cancel = ui.button(getString(R.string.variant_final_confirm_cancel),
                VariantFinalUIKit.BUTTON_OUTLINED);
        LinearLayout.LayoutParams cancelLp = new LinearLayout.LayoutParams(0, dp(48f), 1f);
        cancelLp.rightMargin = dp(8f);
        cancel.setOnClickListener(v -> {
            if (dialogRef[0] != null) dialogRef[0].dismiss();
        });
        buttons.addView(cancel, cancelLp);
        MaterialButton ok = ui.button(positive, danger ? VariantFinalUIKit.BUTTON_DANGER
                : VariantFinalUIKit.BUTTON_PRIMARY);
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
        addSearchScreen(out, R.string.variant_final_text_title,
                R.string.variant_final_task_typing_sub, Screen.TEXT,
                R.string.variant_final_search_alias_typing);
        addSearchScreen(out, R.string.variant_final_precision_title,
                R.string.variant_final_precision_entry_sub, Screen.PRECISION,
                R.string.variant_final_search_alias_typing);
        addSearchScreen(out, R.string.variant_final_appearance_title,
                R.string.variant_final_task_appearance_sub, Screen.APPEARANCE,
                R.string.variant_final_search_alias_appearance);
        addSearchScreen(out, R.string.variant_final_sound_title,
                R.string.variant_final_task_sound_sub, Screen.SOUND,
                R.string.variant_final_search_alias_sound);
        addSearchScreen(out, R.string.variant_final_language_title,
                R.string.variant_final_task_language_sub, Screen.LANGUAGE,
                R.string.variant_final_search_alias_language);
        addSearchScreen(out, R.string.variant_final_gestures_title,
                R.string.variant_final_task_gestures_sub, Screen.GESTURES,
                R.string.variant_final_search_alias_gestures);
        addSearchScreen(out, R.string.variant_final_dictionary_title,
                R.string.variant_final_task_dictionary_sub, Screen.DICTIONARY,
                R.string.variant_final_search_alias_dictionary);
        addSearchScreen(out, R.string.variant_final_quick_title,
                R.string.variant_final_task_quick_sub, Screen.QUICK,
                R.string.variant_final_search_alias_quick);
        addSearchScreen(out, R.string.variant_final_help_title,
                R.string.variant_final_task_help_sub, Screen.HELP,
                R.string.variant_final_search_alias_help);
        addSearchScreen(out, R.string.variant_final_about_title,
                R.string.variant_final_task_about_sub, Screen.ABOUT,
                R.string.variant_final_search_alias_about);
        addSearchScreen(out, R.string.variant_final_licenses_title,
                R.string.variant_final_task_about_sub, Screen.LICENSES,
                R.string.variant_final_search_alias_about);
        if (BuildConfig.DEBUG) {
            addSearchScreen(out, R.string.variant_final_dev_title,
                    R.string.variant_final_dev_sub, Screen.DEVELOPER,
                    R.string.variant_final_search_alias_developer);
        }

        String typingSection = getString(R.string.variant_final_text_title);
        String typingAlias = getString(R.string.variant_final_search_alias_typing);
        addSearchSetting(out, getString(R.string.variant_final_preset_strict), typingSection,
                typingAlias, Screen.TEXT, "presets");
        addSearchSetting(out, getString(R.string.variant_final_toggle_auto_correct),
                typingSection, typingAlias, Screen.TEXT,
                "toggle:auto_correct");
        addSearchSetting(out, getString(R.string.variant_final_toggle_autocorrect_after_punctuation),
                typingSection, typingAlias, Screen.TEXT,
                "toggle:autocorrect_after_punctuation");
        addSearchSetting(out, getString(R.string.variant_final_toggle_typo_guard),
                typingSection, typingAlias, Screen.TEXT, "toggle:typo_guard");
        addSearchSetting(out, getString(R.string.variant_final_toggle_backspace_undo_autocorrection),
                typingSection, typingAlias, Screen.TEXT,
                "toggle:backspace_undo_autocorrection");
        addSearchSetting(out, getString(R.string.variant_final_toggle_smart_space), typingSection,
                typingAlias, Screen.TEXT, "toggle:smart_space");
        addSearchSetting(out, getString(R.string.variant_final_toggle_doubleSpaceTapAddsPunctuation),
                typingSection, typingAlias, Screen.TEXT,
                "toggle:doubleSpaceTapAddsPunctuation");
        addSearchSetting(out, getString(R.string.variant_final_toggle_multipleSpaceTapAddsPunctuation),
                typingSection, typingAlias, Screen.TEXT,
                "toggle:multipleSpaceTapAddsPunctuation");
        addSearchSetting(out, getString(R.string.variant_final_toggle_auto_learn), typingSection,
                typingAlias, Screen.TEXT, "toggle:auto_learn");
        addSearchSetting(out, getString(R.string.variant_final_toggle_next_word_predictions),
                typingSection, typingAlias, Screen.TEXT,
                "toggle:next_word_predictions");
        addSearchSetting(out, getString(R.string.variant_final_toggle_emoji_suggestions),
                typingSection, typingAlias, Screen.TEXT,
                "toggle:emoji_suggestions");
        addSearchSetting(out, getString(R.string.variant_final_toggle_autoCapsBox), typingSection,
                typingAlias, Screen.TEXT, "toggle:autoCapsBox");
        addSearchSetting(out, getString(R.string.variant_final_toggle_context_model), typingSection,
                typingAlias, Screen.TEXT, "toggle:context_model");
        addSearchSetting(out, getString(R.string.variant_final_toggle_auto_yo), typingSection,
                typingAlias, Screen.TEXT, "toggle:auto_yo");
        addSearchSetting(out, getString(R.string.variant_final_toggle_incognito), typingSection,
                typingAlias, Screen.TEXT, "toggle:incognito");
        addSearchSetting(out, getString(R.string.variant_final_precision_entry), typingSection,
                typingAlias, Screen.PRECISION,
                "screen:precision");
        addSearchSetting(out, getString(R.string.variant_final_tuner_title), typingSection,
                typingAlias, Screen.PRECISION, "screen:tuner");

        String lookSection = getString(R.string.variant_final_appearance_title);
        String lookAlias = getString(R.string.variant_final_search_alias_appearance);
        addSearchSetting(out, getString(R.string.variant_final_theme_section), lookSection,
                lookAlias, Screen.APPEARANCE, "control:theme");
        addSearchSetting(out, getString(R.string.variant_final_size_title), lookSection,
                lookAlias, Screen.APPEARANCE, "control:size");
        addSearchSetting(out, getString(R.string.variant_final_text_size_title), lookSection,
                lookAlias, Screen.APPEARANCE, "control:text_size");
        addSearchSetting(out, getString(R.string.variant_final_font_title), lookSection,
                lookAlias, Screen.APPEARANCE, "control:font");
        addSearchSetting(out, getString(R.string.variant_final_keys_transparent), lookSection,
                lookAlias, Screen.APPEARANCE, "toggle:transparent_keys");
        addSearchSetting(out, getString(R.string.variant_final_keys_boxed), lookSection,
                lookAlias, Screen.APPEARANCE, "toggle:boxed_keys");
        addSearchSetting(out, getString(R.string.variant_final_keys_hints), lookSection,
                lookAlias, Screen.APPEARANCE, "toggle:key_hints");
        addSearchSetting(out, getString(R.string.variant_final_space_label), lookSection,
                lookAlias, Screen.APPEARANCE, "control:space_label");
        addSearchSetting(out, getString(R.string.variant_final_keys_icon_style), lookSection,
                lookAlias, Screen.APPEARANCE, "control:icon_style");

        String soundSection = getString(R.string.variant_final_sound_title);
        String soundAlias = getString(R.string.variant_final_search_alias_sound);
        addSearchSetting(out, getString(R.string.variant_final_sound_enabled), soundSection,
                soundAlias, Screen.SOUND, "toggle:sound");
        addSearchSetting(out, getString(R.string.variant_final_sound_volume), soundSection,
                soundAlias, Screen.SOUND, "slider:volume");
        addSearchSetting(out, getString(R.string.variant_final_vibrate_enabled), soundSection,
                soundAlias, Screen.SOUND, "toggle:vibrate");
        addSearchSetting(out, getString(R.string.variant_final_haptic_ticks), soundSection,
                soundAlias, Screen.SOUND, "toggle:haptic_ticks");
        addSearchSetting(out, getString(R.string.variant_final_sound_test_title), soundSection,
                soundAlias, Screen.SOUND, "sound:test");

        String langSection = getString(R.string.variant_final_language_title);
        String langAlias = getString(R.string.variant_final_search_alias_language);
        addSearchSetting(out, getString(R.string.variant_final_lang_ru), langSection,
                langAlias, Screen.LANGUAGE, "lang:list");
        addSearchSetting(out, getString(R.string.variant_final_lang_en), langSection,
                langAlias, Screen.LANGUAGE, "lang:list");
        addSearchSetting(out, getString(R.string.variant_final_phonetic), langSection,
                langAlias, Screen.LANGUAGE, "toggle:phonetic");
        addSearchSetting(out, getString(R.string.variant_final_one_handed), langSection,
                langAlias, Screen.LANGUAGE, "control:one_handed");

        String gesturesSection = getString(R.string.variant_final_gestures_title);
        String gesturesAlias = getString(R.string.variant_final_search_alias_gestures);
        addSearchSetting(out, getString(R.string.variant_final_gesture_swipe_typing),
                gesturesSection, gesturesAlias, Screen.GESTURES,
                "toggle:swipe_typing");
        addSearchSetting(out, getString(R.string.variant_final_gesture_swipe_left),
                gesturesSection, gesturesAlias, Screen.GESTURES,
                "toggle:swipeLeft");
        addSearchSetting(out, getString(R.string.variant_final_gesture_swipe_right),
                gesturesSection, gesturesAlias, Screen.GESTURES,
                "toggle:swipeRightToAddSpace");
        addSearchSetting(out, getString(R.string.variant_final_gesture_hold_delete),
                gesturesSection, gesturesAlias, Screen.GESTURES,
                "toggle:holdSwipeDelete");
        addSearchSetting(out, getString(R.string.variant_final_gesture_slide_modifiers),
                gesturesSection, gesturesAlias, Screen.GESTURES,
                "toggle:slide_modifiers");

        String dictSection = getString(R.string.variant_final_dictionary_title);
        String dictAlias = getString(R.string.variant_final_search_alias_dictionary);
        addSearchSetting(out, getString(R.string.variant_final_dict_search_hint), dictSection,
                dictAlias, Screen.DICTIONARY, null);
        addSearchSetting(out, getString(R.string.variant_final_dict_open_full), dictSection,
                dictAlias, Screen.DICTIONARY, null);
        if (BuildConfig.DEBUG) {
            addSearchSetting(out, getString(R.string.variant_final_dev_share_title),
                    getString(R.string.variant_final_dev_title),
                    getString(R.string.variant_final_search_alias_developer),
                    Screen.DEVELOPER, "share_logs");
            addSearchSetting(out, getString(R.string.variant_final_dev_profile_section),
                    getString(R.string.variant_final_dev_title),
                    getString(R.string.variant_final_search_alias_developer),
                    Screen.DEVELOPER, "profile");
        }
        addSearchSetting(out, getString(R.string.variant_final_dev_record_gestures),
                getString(R.string.variant_final_precision_title),
                getString(R.string.variant_final_search_alias_typing),
                Screen.PRECISION, "toggle:record_gestures");
        return out;
    }

    private List<SearchEntry> findSearchResults(String query) {
        String q = query == null ? "" : query.trim();
        if (q.isEmpty()) return Collections.emptyList();
        List<SearchEntry> out = new ArrayList<>();
        for (SearchEntry entry : allSearchEntries()) {
            if (VariantFinalSearch.matches(entry.haystack, q)) out.add(entry);
        }
        return out;
    }
}
