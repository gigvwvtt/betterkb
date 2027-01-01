package ru.betterkb.mobile.settings.variant;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioManager;
import android.os.Build;
import android.os.Bundle;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;
import android.provider.Settings;
import android.text.Editable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextWatcher;
import android.text.style.ForegroundColorSpan;
import android.text.style.StrikethroughSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.Window;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.slider.Slider;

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

/** Debug-only native "Muse+" settings redesign (variant B). */
public class SettingsVariantBActivity extends AppCompatActivity {
    private enum Screen {
        HOME, TUNING, APPEARANCE, PREVIEW, SOUND, LANGUAGE, GESTURES,
        DICTIONARY, QUICK, HELP, ABOUT, DEVELOPER
    }

    private static final String UI_PREFS = "betterkb_ui";
    private static final String VARIANT_PREFS = "betterkb_variant_b";
    private static final String TAG = "betterkb.variantb";
    private static final String STATE_STACK = "variant_b_stack";
    private static final String STATE_ADVANCED = "variant_b_advanced";
    private static final String STATE_HOME_TEXT = "variant_b_home_text";
    private static final String STATE_DICT_TAB = "variant_b_dict_tab";
    private static final String STATE_DICT_INPUT = "variant_b_dict_input";

    private SharedPreferences prefs;
    private SharedPreferences variantPrefs;
    private Engine engine;
    private FrameLayout root;
    private ScrollView scrollView;
    private LinearLayout content;
    private KeyboardView keyboardView;
    private TextView appearanceText;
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
    private String dictInputText = "";
    private int dictTab = 0;
    private LinearLayout homeTasksContainer;
    private LinearLayout homeResultsContainer;
    private List<String> quickOrder = new ArrayList<>();
    private Set<String> quickEnabled = new HashSet<>();
    private boolean quickStateReady = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences(UI_PREFS, Context.MODE_PRIVATE);
        variantPrefs = getSharedPreferences(VARIANT_PREFS, Context.MODE_PRIVATE);
        if (savedInstanceState != null) {
            ArrayList<String> names = savedInstanceState.getStringArrayList(STATE_STACK);
            if (names != null && !names.isEmpty()) {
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
            dictInputText = savedInstanceState.getString(STATE_DICT_INPUT, "");
        }
        if (backStack.isEmpty()) backStack.add(Screen.HOME);

        root = new FrameLayout(this);
        root.setBackgroundColor(VariantBUIKit.PAPER);
        setContentView(root);
        EdgeToEdge.applyWithIme(this, root);
        applySystemBarStyle(false);

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (backStack.size() > 1) {
                    goBack();
                } else {
                    finish();
                }
            }
        });
        bindEngine();
    }

    private void bindEngine() {
        Engine ready = EngineHolder.peek();
        if (ready != null && ready.isOpen()) {
            engine = ready;
            render();
            return;
        }
        render();
        EngineHolder.prewarm(this);
        EngineHolder.whenReady(this, e -> {
            if (isFinishing() || isDestroyed()) return;
            if (e != null && e.isOpen()) {
                engine = e;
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
        engine = null;
        super.onDestroy();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        ArrayList<String> names = new ArrayList<>();
        for (Screen screen : backStack) names.add(screen.name());
        outState.putStringArrayList(STATE_STACK, names);
        outState.putBoolean(STATE_ADVANCED, tuningAdvanced);
        outState.putString(STATE_HOME_TEXT, homeTestText);
        outState.putInt(STATE_DICT_TAB, dictTab);
        outState.putString(STATE_DICT_INPUT, dictInputText);
    }

    private Screen currentScreen() {
        return backStack.get(backStack.size() - 1);
    }

    private void releaseKeyboard() {
        if (keyboardView != null) {
            keyboardView.release();
            keyboardView = null;
        }
    }

    private void applySystemBarStyle(boolean dark) {
        Window window = getWindow();
        if (window == null) return;
        int bg = dark ? VariantBUIKit.INK : VariantBUIKit.PAPER;
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            window.setStatusBarColor(bg);
            window.setNavigationBarColor(bg);
        }
        int flags = window.getDecorView().getSystemUiVisibility();
        int light = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            light |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        }
        if (dark) flags &= ~light;
        else flags |= light;
        window.getDecorView().setSystemUiVisibility(flags);
    }

    private void saveScroll() {
        if (scrollView != null) savedScroll.put(currentScreen().name(), scrollView.getScrollY());
    }

    private void navigate(Screen screen, String anchor) {
        saveScroll();
        pendingAnchor = anchor;
        if (screen == Screen.QUICK && currentScreen() != Screen.QUICK) quickStateReady = false;
        if (currentScreen() == screen) {
            render();
            return;
        }
        backStack.add(screen);
        render();
    }

    private void goBack() {
        if (backStack.size() <= 1) {
            finish();
            return;
        }
        saveScroll();
        backStack.remove(backStack.size() - 1);
        pendingAnchor = null;
        render();
    }

    private void render() {
        if (engine == null || !engine.isOpen()) {
            showLoading();
            return;
        }
        Screen screen = currentScreen();
        int restore = 0;
        if (!screen.name().equals(renderedScreen) || scrollView == null) {
            Integer saved = savedScroll.get(screen.name());
            if (saved != null) restore = saved;
        } else {
            restore = scrollView.getScrollY();
        }
        releaseKeyboard();
        root.removeAllViews();
        anchors.clear();
        scrollView = null;
        content = null;
        appearanceText = null;
        boolean darkShell = screen == Screen.PREVIEW;
        root.setBackgroundColor(darkShell ? VariantBUIKit.INK : VariantBUIKit.PAPER);
        applySystemBarStyle(darkShell);
        LinearLayout page = buildScreen(screen);
        root.addView(page, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        renderedScreen = screen.name();
        hasRendered = true;
        final int target = restore;
        final String anchorKey = pendingAnchor;
        pendingAnchor = null;
        if (scrollView != null) {
            final ScrollView targetScroll = scrollView;
            targetScroll.post(() -> {
                if (scrollView != targetScroll) return;
                int y = target;
                if (anchorKey != null) {
                    View anchorView = anchors.get(anchorKey);
                    if (anchorView != null) {
                        y = Math.max(0, offsetInContent(anchorView) - dp(12));
                    }
                }
                targetScroll.scrollTo(0, Math.max(0, y));
            });
        }
    }

    private void showLoading() {
        root.removeAllViews();
        scrollView = null;
        content = null;
        renderedScreen = null;
        releaseKeyboard();
        FrameLayout loading = new FrameLayout(this);
        loading.setBackgroundColor(VariantBUIKit.PAPER);
        TextView text = VariantBUIKit.body(this, getString(R.string.variant_b_loading),
                15f, VariantBUIKit.TEXT_MUTED);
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

    private int dp(float value) {
        return VariantBUIKit.dp(this, value);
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

    private boolean flag(String key) {
        return engine != null && Boolean.TRUE.equals(engine.settings().get(key));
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

    private String wordsPill(int count) {
        return getString(R.string.variant_b_pill_words_count, count, pluralWords(count));
    }

    private LinearLayout newPage(int bg) {
        LinearLayout page = VariantBUIKit.column(this);
        page.setBackgroundColor(bg);
        page.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return page;
    }

    private ScrollView addScrollContent(LinearLayout page, int bg, float topPad, float bottomPad) {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(bg);
        scroll.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        LinearLayout inner = VariantBUIKit.column(this);
        inner.setPadding(dp(16f), dp(topPad), dp(16f), dp(bottomPad));
        scroll.addView(inner, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        page.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        this.scrollView = scroll;
        this.content = inner;
        return scroll;
    }

    private LinearLayout standardPage(int titleRes, int subRes, View rightAction, boolean dark, int bg) {
        LinearLayout page = newPage(bg);
        page.addView(screenHeader(getString(titleRes), getString(subRes), rightAction, dark));
        addScrollContent(page, bg, 4f, 28f);
        return page;
    }

    private LinearLayout screenHeader(String title, String subtitle, View rightAction, boolean dark) {
        int bg = dark ? VariantBUIKit.INK : VariantBUIKit.PAPER;
        LinearLayout header = VariantBUIKit.row(this);
        header.setGravity(Gravity.TOP);
        header.setBackgroundColor(bg);
        header.setPadding(dp(16f), dp(10f), dp(16f), dp(6f));
        FrameLayout back = VariantBUIKit.roundIconButton(this,
                R.drawable.variant_b_ic_back,
                dark ? VariantBUIKit.INK_SOFT : VariantBUIKit.CARD,
                dark ? VariantBUIKit.INK_LINE : VariantBUIKit.LINE,
                dark ? VariantBUIKit.WHITE : VariantBUIKit.INK,
                getString(R.string.variant_b_back), v -> goBack());
        header.addView(back);
        LinearLayout texts = VariantBUIKit.column(this);
        LinearLayout.LayoutParams textLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        textLp.leftMargin = dp(12f);
        textLp.rightMargin = dp(8f);
        header.addView(texts, textLp);
        texts.addView(VariantBUIKit.heading(this, title, 24f,
                dark ? VariantBUIKit.WHITE : VariantBUIKit.INK));
        if (subtitle != null && !subtitle.isEmpty()) {
            TextView sub = VariantBUIKit.body(this, subtitle, 13.5f,
                    dark ? VariantBUIKit.INK_MUTED : VariantBUIKit.TEXT_MUTED);
            LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            subLp.topMargin = dp(2f);
            texts.addView(sub, subLp);
        }
        if (rightAction != null) {
            LinearLayout.LayoutParams actionLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            actionLp.topMargin = dp(4f);
            header.addView(rightAction, actionLp);
        }
        return header;
    }

    private void addSection(LinearLayout parent, int titleRes) {
        addSection(parent, getString(titleRes));
    }

    private void addSection(LinearLayout parent, String title) {
        TextView view = VariantBUIKit.label(this, title, 12f, VariantBUIKit.TEXT_MUTED);
        view.setLetterSpacing(0.09f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(22f);
        lp.bottomMargin = dp(8f);
        parent.addView(view, lp);
    }

    private void addCard(LinearLayout parent, View card, float topMarginDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(topMarginDp);
        parent.addView(card, lp);
    }

    private void anchor(String key, View view) {
        if (key != null) anchors.put(key, view);
    }

    private void logSetting(String key, String value) {
        trace("setting.change", "key=" + key + " value=" + value);
    }

    private void notifyService() {
        BetterKbService.notifySettingsChanged();
    }

    // ---------------------------------------------------------------------
    // HOME
    // ---------------------------------------------------------------------

    private LinearLayout buildHome() {
        LinearLayout page = newPage(VariantBUIKit.PAPER);
        ScrollView scroll = addScrollContent(page, VariantBUIKit.PAPER, 6f, 28f);
        scroll.setPadding(0, 0, 0, 0);

        LinearLayout header = VariantBUIKit.row(this);
        header.setPadding(dp(16f), dp(8f), dp(16f), 0);
        FrameLayout logo = new FrameLayout(this);
        logo.setBackground(VariantBUIKit.rounded(VariantBUIKit.INK, 15f, this));
        logo.setLayoutParams(new LinearLayout.LayoutParams(dp(46f), dp(46f)));
        TextView logoText = VariantBUIKit.heading(this,
                getString(R.string.variant_b_home_logo), 18f, 0xFFFFC9B8);
        logo.addView(logoText, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        header.addView(logo);
        LinearLayout titleCol = VariantBUIKit.column(this);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        titleLp.leftMargin = dp(12f);
        header.addView(titleCol, titleLp);
        titleCol.addView(VariantBUIKit.heading(this,
                getString(R.string.variant_b_home_title), 28f, VariantBUIKit.INK));
        TextView subtitle = VariantBUIKit.body(this,
                getString(R.string.variant_b_app_subtitle), 13.5f, VariantBUIKit.TEXT_MUTED);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = dp(1f);
        titleCol.addView(subtitle, subLp);
        FrameLayout helpButton = VariantBUIKit.roundIconButton(this,
                R.drawable.variant_b_ic_help, VariantBUIKit.CARD, VariantBUIKit.LINE,
                VariantBUIKit.INK, getString(R.string.variant_b_help_short),
                v -> navigate(Screen.HELP, null));
        header.addView(helpButton);
        content.addView(header);

        // Search field.
        LinearLayout searchWrap = VariantBUIKit.row(this);
        searchWrap.setBackground(VariantBUIKit.roundedStroke(VariantBUIKit.CARD,
                VariantBUIKit.LINE, 1f, 26f, this));
        searchWrap.setPadding(dp(14f), 0, dp(12f), 0);
        searchWrap.setMinimumHeight(dp(52f));
        ImageView searchIcon = VariantBUIKit.icon(this, R.drawable.variant_b_ic_search,
                VariantBUIKit.TEXT_MUTED, 21);
        searchIcon.setLayoutParams(new LinearLayout.LayoutParams(dp(21f), dp(21f)));
        searchWrap.addView(searchIcon);
        final EditText search = new EditText(this);
        search.setBackground(null);
        search.setHint(R.string.variant_b_search_hint);
        search.setHintTextColor(VariantBUIKit.TEXT_FAINT);
        search.setTextColor(VariantBUIKit.INK);
        search.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
        search.setTypeface(VariantBUIKit.medium(this));
        search.setSingleLine(true);
        search.setInputType(android.text.InputType.TYPE_CLASS_TEXT);
        search.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        search.setPadding(dp(10f), dp(12f), dp(4f), dp(12f));
        search.setMinimumHeight(dp(48f));
        search.setContentDescription(getString(R.string.variant_b_search_hint));
        search.setText(homeSearchQuery);
        if (homeSearchQuery != null && !homeSearchQuery.isEmpty()) {
            search.setSelection(search.getText().length());
        }
        searchWrap.addView(search, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams searchLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        searchLp.topMargin = dp(14f);
        content.addView(searchWrap, searchLp);

        // Hero checklist card.
        MaterialCardView hero = VariantBUIKit.card(this, VariantBUIKit.INK, 0, 28f);
        LinearLayout heroCol = VariantBUIKit.column(this);
        heroCol.setPadding(dp(18f), dp(18f), dp(18f), dp(18f));
        boolean enabled = isBetterKbEnabled();
        boolean current = isBetterKbCurrent();
        LinearLayout heroTop = VariantBUIKit.row(this);
        TextView kicker = VariantBUIKit.label(this,
                getString(enabled ? R.string.variant_b_home_steps_done_label
                        : R.string.variant_b_home_steps_wait_label),
                11f, VariantBUIKit.CORAL);
        kicker.setLetterSpacing(0.1f);
        heroTop.addView(kicker, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView heroBadge = VariantBUIKit.text(this, enabled ? "✓" : "!",
                18f, VariantBUIKit.WHITE, VariantBUIKit.bold(this));
        heroBadge.setGravity(Gravity.CENTER);
        heroBadge.setBackground(VariantBUIKit.circle(
                enabled ? VariantBUIKit.TEAL : VariantBUIKit.CORAL, 0, 0, this));
        heroTop.addView(heroBadge, new LinearLayout.LayoutParams(dp(38f), dp(38f)));
        heroCol.addView(heroTop);
        TextView heroTitle = VariantBUIKit.heading(this, getString(
                enabled ? (current ? R.string.variant_b_home_hero_done_title
                        : R.string.variant_b_home_hero_choose_title)
                        : R.string.variant_b_home_hero_off_title),
                27f, VariantBUIKit.WHITE);
        LinearLayout.LayoutParams heroTitleLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        heroTitleLp.topMargin = dp(10f);
        heroCol.addView(heroTitle, heroTitleLp);
        TextView heroBody = VariantBUIKit.body(this, getString(
                enabled ? (current ? R.string.variant_b_home_hero_done_body
                        : R.string.variant_b_home_hero_choose_body)
                        : R.string.variant_b_home_hero_off_body),
                14f, 0xFFD8CEC1);
        heroBody.setLineSpacing(0f, 1.18f);
        LinearLayout.LayoutParams heroBodyLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        heroBodyLp.topMargin = dp(6f);
        heroCol.addView(heroBody, heroBodyLp);

        final TextView step3Badge = addHeroStep(heroCol, "1", getString(R.string.variant_b_step_enable),
                getString(R.string.variant_b_step_enable_sub), enabled, v -> openImeSettings());
        addHeroStep(heroCol, "2", getString(R.string.variant_b_step_pick),
                getString(R.string.variant_b_step_pick_sub), current, v -> showPicker());
        final EditText[] testFieldRef = new EditText[1];
        final TextView[] step3Ref = new TextView[1];
        // Step 3 card is built after the field reference is available.
        final boolean testDone = homeTestText != null && !homeTestText.trim().isEmpty();
        TextView badge3 = addHeroStep(heroCol, "3", getString(R.string.variant_b_step_check),
                getString(R.string.variant_b_step_check_sub), testDone, v -> {
                    EditText field = testFieldRef[0];
                    if (field != null) {
                        field.requestFocus();
                        InputMethodManager imm = (InputMethodManager) getSystemService(
                                Context.INPUT_METHOD_SERVICE);
                        if (imm != null) imm.showSoftInput(field, InputMethodManager.SHOW_IMPLICIT);
                    }
                });
        step3Ref[0] = badge3;

        final EditText testField = new EditText(this);
        testField.setBackground(VariantBUIKit.roundedStroke(VariantBUIKit.CARD,
                VariantBUIKit.LINE, 1f, 16f, this));
        testField.setHint(R.string.variant_b_home_check_hint);
        testField.setHintTextColor(VariantBUIKit.TEXT_FAINT);
        testField.setTextColor(VariantBUIKit.INK);
        testField.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
        testField.setTypeface(VariantBUIKit.medium(this));
        testField.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | android.text.InputType.TYPE_TEXT_FLAG_AUTO_CORRECT);
        testField.setMinLines(2);
        testField.setMaxLines(4);
        testField.setGravity(Gravity.TOP | Gravity.START);
        testField.setPadding(dp(16f), dp(13f), dp(16f), dp(13f));
        testField.setMinimumHeight(dp(58f));
        testField.setContentDescription(getString(R.string.variant_b_home_check_hint));
        testField.setText(homeTestText);
        testField.setSelection(testField.getText().length());
        testFieldRef[0] = testField;
        LinearLayout.LayoutParams fieldLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        fieldLp.topMargin = dp(10f);
        heroCol.addView(testField, fieldLp);
        final Runnable updateTestState = () -> {
            boolean done = homeTestText != null && !homeTestText.trim().isEmpty();
            styleHeroBadge(step3Ref[0], done, "3");
        };
        testField.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                homeTestText = s == null ? "" : s.toString();
                updateTestState.run();
            }
        });
        testField.setOnFocusChangeListener((v, hasFocus) -> {
            if (hasFocus) {
                scroll.postDelayed(() -> scroll.smoothScrollTo(0,
                        Math.max(0, offsetInContent(hero) - dp(8f))), 260L);
            }
        });
        TextView heroNote = VariantBUIKit.body(this,
                getString(R.string.variant_b_home_keyboard_note), 12f, VariantBUIKit.INK_MUTED);
        LinearLayout.LayoutParams noteLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        noteLp.topMargin = dp(10f);
        heroCol.addView(heroNote, noteLp);
        hero.addView(heroCol, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, hero, 14f);

        // Search results and task list containers.
        homeResultsContainer = VariantBUIKit.column(this);
        homeResultsContainer.setVisibility(View.GONE);
        content.addView(homeResultsContainer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        homeTasksContainer = VariantBUIKit.column(this);
        content.addView(homeTasksContainer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        addSection(homeTasksContainer, R.string.variant_b_home_section);
        addTaskRow(homeTasksContainer, "Aa", VariantBUIKit.CORAL_SOFT, VariantBUIKit.CORAL_DARK,
                R.string.variant_b_task_typing_title, R.string.variant_b_task_typing_sub,
                typingPill(), Screen.TUNING, null);
        addTaskRow(homeTasksContainer, "Т", VariantBUIKit.LILAC_SOFT, 0xFF4E3D8F,
                R.string.variant_b_task_appearance_title, R.string.variant_b_task_appearance_sub,
                appearancePill(), Screen.APPEARANCE, null);
        addTaskRow(homeTasksContainer, "♪", VariantBUIKit.BLUE_SOFT, 0xFF2E4B8F,
                R.string.variant_b_task_sound_title, R.string.variant_b_task_sound_sub,
                soundPill(), Screen.SOUND, null);
        addTaskRow(homeTasksContainer, "Я", VariantBUIKit.GREEN_SOFT, 0xFF25623B,
                R.string.variant_b_task_language_title, R.string.variant_b_task_language_sub,
                languagePill(), Screen.LANGUAGE, null);
        String gesturePill = flag("swipe_typing")
                ? getString(R.string.variant_b_pill_on) : getString(R.string.variant_b_pill_off);
        addTaskRow(homeTasksContainer, "↔", VariantBUIKit.SAND_SOFT, 0xFF7A5410,
                R.string.variant_b_task_gestures_title, R.string.variant_b_task_gestures_sub,
                gesturePill, Screen.GESTURES, null);
        addTaskRow(homeTasksContainer, "С", VariantBUIKit.TEAL_SOFT, VariantBUIKit.TEAL,
                R.string.variant_b_task_dictionary_title, R.string.variant_b_task_dictionary_sub,
                wordsPill(engine.userWords().size()), Screen.DICTIONARY, null);
        addTaskRow(homeTasksContainer, "≡", VariantBUIKit.CORAL_SOFT, VariantBUIKit.CORAL_DARK,
                R.string.variant_b_task_quick_title, R.string.variant_b_task_quick_sub,
                getString(R.string.variant_b_pill_actions,
                        QuickActionsPrefs.load(this).size(), QuickActionsPrefs.ACTIONS.length),
                Screen.QUICK, null);
        addTaskRow(homeTasksContainer, "?", VariantBUIKit.PAPER_DEEP, VariantBUIKit.TEXT_MUTED,
                R.string.variant_b_task_help_title, R.string.variant_b_task_help_sub,
                null, Screen.HELP, null);
        addTaskRow(homeTasksContainer, "i", VariantBUIKit.PAPER_DEEP, VariantBUIKit.TEXT_MUTED,
                R.string.variant_b_task_about_title, R.string.variant_b_task_about_sub,
                null, Screen.ABOUT, null);

        // Developer dashed quiet entry.
        LinearLayout devEntry = VariantBUIKit.row(this);
        devEntry.setBackground(VariantBUIKit.rippleWrap(
                VariantBUIKit.dashed(VariantBUIKit.CARD_SOFT, 0xFFC9BCA8, 1f, 5f, 4f, 18f, this),
                VariantBUIKit.withAlpha(VariantBUIKit.INK, 0x1A)));
        devEntry.setPadding(dp(14f), dp(12f), dp(12f), dp(12f));
        devEntry.setMinimumHeight(dp(64f));
        devEntry.setClickable(true);
        devEntry.setFocusable(true);
        devEntry.setContentDescription(getString(R.string.variant_b_dev_title));
        LinearLayout devTexts = VariantBUIKit.column(this);
        devTexts.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        devTexts.addView(VariantBUIKit.heading(this,
                getString(R.string.variant_b_dev_title), 15f, VariantBUIKit.INK));
        devTexts.addView(VariantBUIKit.body(this,
                getString(R.string.variant_b_dev_sub), 12.5f, VariantBUIKit.TEXT_MUTED));
        devEntry.addView(devTexts);
        TextView debugBadge = VariantBUIKit.pill(this,
                getString(R.string.variant_b_dev_badge), VariantBUIKit.AMBER_SOFT, 0xFF7A5410);
        LinearLayout.LayoutParams badgeLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        badgeLp.rightMargin = dp(8f);
        devEntry.addView(debugBadge, badgeLp);
        ImageView devChev = VariantBUIKit.icon(this, R.drawable.variant_b_ic_chevron,
                VariantBUIKit.TEXT_FAINT, 20);
        devChev.setLayoutParams(new LinearLayout.LayoutParams(dp(20f), dp(20f)));
        devEntry.addView(devChev);
        devEntry.setOnClickListener(v -> navigate(Screen.DEVELOPER, null));
        addCard(homeTasksContainer, devEntry, 16f);

        final Runnable updateSearch = () -> {
            String q = homeSearchQuery == null ? "" : homeSearchQuery.trim();
            if (q.isEmpty()) {
                homeResultsContainer.setVisibility(View.GONE);
                homeTasksContainer.setVisibility(View.VISIBLE);
            } else {
                homeTasksContainer.setVisibility(View.GONE);
                homeResultsContainer.setVisibility(View.VISIBLE);
                populateHomeResults(homeResultsContainer, q);
            }
        };
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                homeSearchQuery = s == null ? "" : s.toString();
                updateSearch.run();
            }
        });
        search.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                List<SearchEntry> results = findSearchResults(homeSearchQuery);
                if (!results.isEmpty()) openSearchEntry(results.get(0));
                hideKeyboard(search);
                return true;
            }
            return false;
        });
        updateSearch.run();
        return page;
    }

    private TextView addHeroStep(LinearLayout parent, String number, String title, String sub,
            boolean done, View.OnClickListener listener) {
        MaterialCardView card = VariantBUIKit.clickableCard(this, 0xFF2D2925, 0xFF4A423B,
                18f, listener);
        LinearLayout row = VariantBUIKit.row(this);
        row.setPadding(dp(14f), dp(12f), dp(12f), dp(12f));
        TextView badge = VariantBUIKit.text(this, done ? "✓" : number, 15f,
                VariantBUIKit.WHITE, VariantBUIKit.bold(this));
        badge.setGravity(Gravity.CENTER);
        styleHeroBadge(badge, done, number);
        row.addView(badge, new LinearLayout.LayoutParams(dp(34f), dp(34f)));
        LinearLayout texts = VariantBUIKit.column(this);
        LinearLayout.LayoutParams textLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        textLp.leftMargin = dp(12f);
        row.addView(texts, textLp);
        texts.addView(VariantBUIKit.heading(this, title, 15.5f, VariantBUIKit.WHITE));
        TextView subView = VariantBUIKit.body(this, sub, 12.5f, VariantBUIKit.INK_MUTED);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = dp(2f);
        texts.addView(subView, subLp);
        card.addView(row, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(8f);
        parent.addView(card, lp);
        return badge;
    }

    private void styleHeroBadge(TextView badge, boolean done, String number) {
        if (badge == null) return;
        badge.setText(done ? "✓" : number);
        badge.setBackground(VariantBUIKit.circle(
                done ? VariantBUIKit.TEAL : 0xFF474039, 0, 0, this));
        badge.setTextColor(done ? VariantBUIKit.WHITE : 0xFFD8CEC1);
    }

    private String typingPill() {
        String preset = combinedPresetId();
        if (preset == null) return getString(R.string.variant_b_pill_preset_custom);
        return presetName(preset);
    }

    private String appearancePill() {
        String saved = prefs.getString("theme", "");
        if (ThemeResolver.isSystem(saved)) return getString(R.string.variant_b_pill_system);
        String key = engine.theme().key;
        return shortThemeName(key, engine.theme());
    }

    private String soundPill() {
        boolean sound = prefs.getBoolean("sound", true);
        boolean vibrate = prefs.getBoolean("vibrate", true);
        int volume = Math.max(0, Math.min(100, prefs.getInt("sound_volume", 60)));
        if (!sound && !vibrate) return getString(R.string.variant_b_pill_sound_off);
        if (!sound) return getString(R.string.variant_b_pill_vibrate_only);
        if (vibrate) return getString(R.string.variant_b_pill_sound_on, volume);
        return getString(R.string.variant_b_pill_volume, volume);
    }

    private String languagePill() {
        String code = engine.lang() == null ? "ru" : engine.lang().toLowerCase(Locale.ROOT);
        return "en".equals(code) ? "EN" : "RU";
    }

    private MaterialCardView taskCard(String glyph, int tileBg, int tileFg, int titleRes,
            int subRes, String pillText, View.OnClickListener listener) {
        MaterialCardView card = VariantBUIKit.clickableCard(this, VariantBUIKit.CARD,
                VariantBUIKit.LINE, 20f, listener);
        LinearLayout row = VariantBUIKit.row(this);
        row.setPadding(dp(12f), dp(12f), dp(12f), dp(12f));
        row.setMinimumHeight(dp(72f));
        TextView tile = VariantBUIKit.heading(this, glyph, 17f, tileFg);
        tile.setGravity(Gravity.CENTER);
        tile.setBackground(VariantBUIKit.rounded(tileBg, 14f, this));
        row.addView(tile, new LinearLayout.LayoutParams(dp(46f), dp(46f)));
        LinearLayout texts = VariantBUIKit.column(this);
        LinearLayout.LayoutParams textLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        textLp.leftMargin = dp(12f);
        row.addView(texts, textLp);
        texts.addView(VariantBUIKit.heading(this, getString(titleRes), 16f, VariantBUIKit.INK));
        TextView sub = VariantBUIKit.body(this, getString(subRes), 12.5f, VariantBUIKit.TEXT_MUTED);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = dp(2f);
        texts.addView(sub, subLp);
        if (pillText != null && !pillText.isEmpty()) {
            TextView pill = VariantBUIKit.pill(this, pillText,
                    VariantBUIKit.PAPER_DEEP, VariantBUIKit.INK);
            pill.setMaxWidth(dp(118f));
            LinearLayout.LayoutParams pillLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            pillLp.leftMargin = dp(6f);
            row.addView(pill, pillLp);
        }
        ImageView chev = VariantBUIKit.icon(this, R.drawable.variant_b_ic_chevron,
                VariantBUIKit.TEXT_FAINT, 20);
        chev.setLayoutParams(new LinearLayout.LayoutParams(dp(20f), dp(20f)));
        LinearLayout.LayoutParams chevLp = new LinearLayout.LayoutParams(dp(20f), dp(20f));
        chevLp.leftMargin = dp(4f);
        row.addView(chev, chevLp);
        card.addView(row, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        card.setContentDescription(getString(titleRes) + ", " + getString(subRes));
        return card;
    }

    private void addTaskRow(LinearLayout parent, String glyph, int tileBg, int tileFg,
            int titleRes, int subRes, String pillText, Screen target, String anchor) {
        MaterialCardView card = taskCard(glyph, tileBg, tileFg, titleRes, subRes, pillText,
                v -> navigate(target, anchor));
        addCard(parent, card, 10f);
    }

    private void populateHomeResults(LinearLayout container, String query) {
        container.removeAllViews();
        addSection(container, R.string.variant_b_search_results);
        List<SearchEntry> results = findSearchResults(query);
        if (results.isEmpty()) {
            MaterialCardView empty = VariantBUIKit.card(this, VariantBUIKit.CARD,
                    VariantBUIKit.LINE, 20f);
            LinearLayout col = VariantBUIKit.column(this);
            col.setPadding(dp(18f), dp(20f), dp(18f), dp(20f));
            col.addView(VariantBUIKit.heading(this,
                    getString(R.string.variant_b_search_empty_title), 17f, VariantBUIKit.INK));
            TextView body = VariantBUIKit.body(this,
                    getString(R.string.variant_b_search_empty_body), 13.5f, VariantBUIKit.TEXT_MUTED);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = dp(4f);
            col.addView(body, lp);
            empty.addView(col, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            addCard(container, empty, 4f);
            return;
        }
        int count = 0;
        for (SearchEntry entry : results) {
            if (count++ >= 24) break;
            MaterialCardView card = VariantBUIKit.clickableCard(this, VariantBUIKit.CARD,
                    VariantBUIKit.LINE, 18f, v -> openSearchEntry(entry));
            LinearLayout row = VariantBUIKit.row(this);
            row.setPadding(dp(14f), dp(12f), dp(12f), dp(12f));
            row.setMinimumHeight(dp(60f));
            LinearLayout texts = VariantBUIKit.column(this);
            texts.setLayoutParams(new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            texts.addView(VariantBUIKit.heading(this, entry.title, 14.5f, VariantBUIKit.INK));
            TextView sub = VariantBUIKit.body(this, entry.subtitle, 12f, VariantBUIKit.TEXT_MUTED);
            LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            subLp.topMargin = dp(2f);
            texts.addView(sub, subLp);
            row.addView(texts);
            ImageView chev = VariantBUIKit.icon(this, R.drawable.variant_b_ic_chevron,
                    VariantBUIKit.TEXT_FAINT, 20);
            row.addView(chev, new LinearLayout.LayoutParams(dp(20f), dp(20f)));
            card.addView(row, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            addCard(container, card, 8f);
        }
    }

    private void openSearchEntry(SearchEntry entry) {
        hideKeyboard(null);
        if (entry.screen == Screen.TUNING && entry.anchor != null) {
            if (entry.anchor.equals("toggle:context_model")
                    || entry.anchor.equals("toggle:auto_yo")
                    || entry.anchor.equals("toggle:incognito")
                    || entry.anchor.equals("screen:tuning_advanced")
                    || entry.anchor.startsWith("param") || entry.anchor.equals("tuner")) {
                tuningAdvanced = true;
            } else if (entry.anchor.startsWith("toggle:")) {
                tuningAdvanced = false;
            }
        }
        navigate(entry.screen, entry.anchor);
    }

    private void hideKeyboard(View view) {
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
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
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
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
        String alias = getString(aliasRes);
        out.add(new SearchEntry(title, sub, title + " " + sub + " " + alias, screen, null));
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
        addSearchSetting(out, getString(R.string.variant_b_toggle_auto_correct), typingSection,
                typingAlias + " автокоррекция", Screen.TUNING, "toggle:auto_correct");
        addSearchSetting(out, getString(R.string.variant_b_toggle_autocorrect_after_punctuation),
                typingSection, typingAlias + " знак пунктуация", Screen.TUNING,
                "toggle:autocorrect_after_punctuation");
        addSearchSetting(out, getString(R.string.variant_b_toggle_smart_space), typingSection,
                typingAlias + " пробел знак", Screen.TUNING, "toggle:smart_space");
        addSearchSetting(out, getString(R.string.variant_b_toggle_doubleSpaceTapAddsPunctuation),
                typingSection, typingAlias + " точка пробел", Screen.TUNING,
                "toggle:doubleSpaceTapAddsPunctuation");
        addSearchSetting(out, getString(R.string.variant_b_toggle_auto_learn), typingSection,
                typingAlias + " обучение слова", Screen.TUNING, "toggle:auto_learn");
        addSearchSetting(out, getString(R.string.variant_b_toggle_next_word_predictions),
                typingSection, typingAlias + " следующее слово подсказки", Screen.TUNING,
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
        addSearchSetting(out, getString(R.string.variant_b_search_tuning_advanced),
                typingSection, typingAlias, Screen.TUNING, "screen:tuning_advanced");

        String lookSection = getString(R.string.variant_b_task_appearance_title);
        String lookAlias = getString(R.string.variant_b_search_alias_appearance);
        addSearchSetting(out, getString(R.string.variant_b_keys_transparent), lookSection,
                lookAlias, Screen.APPEARANCE, "toggle:transparent_keys");
        addSearchSetting(out, getString(R.string.variant_b_keys_boxed), lookSection,
                lookAlias, Screen.APPEARANCE, "toggle:boxed_keys");
        addSearchSetting(out, getString(R.string.variant_b_keys_hints), lookSection,
                lookAlias + " подсказки цифры", Screen.APPEARANCE, "toggle:key_hints");
        addSearchSetting(out, getString(R.string.variant_b_size_title), lookSection,
                lookAlias, Screen.APPEARANCE, "control:size");
        addSearchSetting(out, getString(R.string.variant_b_font_title), lookSection,
                lookAlias, Screen.APPEARANCE, "control:font");
        addSearchSetting(out, getString(R.string.variant_b_text_size_title), lookSection,
                lookAlias, Screen.APPEARANCE, "control:text_size");

        String soundSection = getString(R.string.variant_b_task_sound_title);
        String soundAlias = getString(R.string.variant_b_search_alias_sound);
        addSearchSetting(out, getString(R.string.variant_b_sound_enabled), soundSection,
                soundAlias, Screen.SOUND, "toggle:sound");
        addSearchSetting(out, getString(R.string.variant_b_sound_volume), soundSection,
                soundAlias, Screen.SOUND, "slider:volume");
        addSearchSetting(out, getString(R.string.variant_b_vibrate_enabled), soundSection,
                soundAlias + " вибрация", Screen.SOUND, "toggle:vibrate");
        addSearchSetting(out, getString(R.string.variant_b_haptic_ticks), soundSection,
                soundAlias + " тики", Screen.SOUND, "toggle:haptic_ticks");

        String langSection = getString(R.string.variant_b_task_language_title);
        String langAlias = getString(R.string.variant_b_search_alias_language);
        addSearchSetting(out, getString(R.string.variant_b_lang_ru), langSection,
                langAlias + " русский ru", Screen.LANGUAGE, "lang:ru");
        addSearchSetting(out, getString(R.string.variant_b_lang_en), langSection,
                langAlias + " english en", Screen.LANGUAGE, "lang:en");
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

        addSearchSetting(out, getString(R.string.variant_b_dict_add), getString(
                R.string.variant_b_task_dictionary_title),
                getString(R.string.variant_b_search_alias_dictionary), Screen.DICTIONARY,
                "dict:add");
        addSearchSetting(out, getString(R.string.variant_b_dict_block), getString(
                R.string.variant_b_task_dictionary_title),
                getString(R.string.variant_b_search_alias_dictionary) + " блокировка", Screen.DICTIONARY,
                "dict:full");
        addSearchSetting(out, getString(R.string.variant_b_dict_open_full), getString(
                R.string.variant_b_task_dictionary_title),
                getString(R.string.variant_b_search_alias_dictionary) + " экспорт импорт",
                Screen.DICTIONARY, "dict:full");
        addSearchSetting(out, getString(R.string.variant_b_dev_share_title), getString(
                R.string.variant_b_dev_title),
                getString(R.string.variant_b_search_alias_developer) + " telegram логи",
                Screen.DEVELOPER, "share_logs");
        addSearchSetting(out, getString(R.string.variant_b_dev_profile_title), getString(
                R.string.variant_b_dev_title),
                getString(R.string.variant_b_search_alias_developer) + " профиль public private",
                Screen.DEVELOPER, "profile");
        addSearchSetting(out, getString(R.string.variant_b_dev_record_gestures), getString(
                R.string.variant_b_dev_title),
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

    // ---------------------------------------------------------------------
    // TUNING
    // ---------------------------------------------------------------------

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
        MaterialButton modeButton = VariantBUIKit.button(this,
                getString(tuningAdvanced ? R.string.variant_b_mode_simple
                        : R.string.variant_b_mode_advanced),
                VariantBUIKit.INK, VariantBUIKit.CARD, 0);
        modeButton.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        modeButton.setPadding(dp(12f), dp(10f), dp(12f), dp(10f));
        modeButton.setMinimumHeight(dp(44f));
        modeButton.setOnClickListener(v -> {
            tuningAdvanced = !tuningAdvanced;
            trace("mode", "advanced=" + tuningAdvanced);
            render();
        });
        LinearLayout page = standardPage(R.string.variant_b_screen_tuning_title,
                R.string.variant_b_screen_tuning_sub, modeButton, false, VariantBUIKit.PAPER);
        addCard(content, buildTuningExampleCard(), 6f);

        addSection(content, R.string.variant_b_preset_section);
        final String currentPreset = combinedPresetId();
        String[] presetIds = {TuningSettings.PRESET_STRICT, TuningSettings.PRESET_BALANCED,
                TuningSettings.PRESET_RELAXED};
        for (String id : presetIds) {
            boolean selected = id.equals(currentPreset);
            addCard(content, buildPresetCard(id, selected), 10f);
        }
        if (currentPreset == null) {
            TextView custom = VariantBUIKit.body(this,
                    getString(R.string.variant_b_preset_custom_note), 12.5f,
                    VariantBUIKit.CORAL_DARK);
            custom.setPadding(dp(4f), dp(8f), dp(4f), 0);
            content.addView(custom);
        }

        if (!tuningAdvanced) {
            addSection(content, R.string.variant_b_tuning_toggles_title);
            addEngineToggle(content, "auto_correct", R.string.variant_b_toggle_auto_correct,
                    R.string.variant_b_toggle_auto_correct_sub, true, true);
            addEngineToggle(content, "autocorrect_after_punctuation",
                    R.string.variant_b_toggle_autocorrect_after_punctuation,
                    R.string.variant_b_toggle_autocorrect_after_punctuation_sub, true, true);
            addEngineToggle(content, "smart_space", R.string.variant_b_toggle_smart_space,
                    R.string.variant_b_toggle_smart_space_sub, true, true);
            addEngineToggle(content, "doubleSpaceTapAddsPunctuation",
                    R.string.variant_b_toggle_doubleSpaceTapAddsPunctuation,
                    R.string.variant_b_toggle_doubleSpaceTapAddsPunctuation_sub, true, true);
            addEngineToggle(content, "multipleSpaceTapAddsPunctuation",
                    R.string.variant_b_toggle_multipleSpaceTapAddsPunctuation,
                    R.string.variant_b_toggle_multipleSpaceTapAddsPunctuation_sub, true, true);
            addEngineToggle(content, "backspace_undo_autocorrection",
                    R.string.variant_b_toggle_backspace_undo_autocorrection,
                    R.string.variant_b_toggle_backspace_undo_autocorrection_sub, true, true);
            addEngineToggle(content, "auto_learn", R.string.variant_b_toggle_auto_learn,
                    R.string.variant_b_toggle_auto_learn_sub, true, true);
            addEngineToggle(content, "typo_guard", R.string.variant_b_toggle_typo_guard,
                    R.string.variant_b_toggle_typo_guard_sub, true, true);
            addEngineToggle(content, "next_word_predictions",
                    R.string.variant_b_toggle_next_word_predictions,
                    R.string.variant_b_toggle_next_word_predictions_sub, true, true);
            addEngineToggle(content, "emoji_suggestions",
                    R.string.variant_b_toggle_emoji_suggestions,
                    R.string.variant_b_toggle_emoji_suggestions_sub, true, true);
            addEngineToggle(content, "autoCapsBox", R.string.variant_b_toggle_autoCapsBox,
                    R.string.variant_b_toggle_autoCapsBox_sub, true, true);
        } else {
            addSection(content, R.string.variant_b_tuning_advanced_title);
            addAdvancedAnchor(content);
            TextView note = VariantBUIKit.body(this,
                    getString(R.string.variant_b_tuning_advanced_note), 12.5f,
                    VariantBUIKit.TEXT_MUTED);
            note.setLineSpacing(0f, 1.18f);
            content.addView(note);

            addSection(content, R.string.variant_b_tuning_primary_title);
            TextView primarySub = VariantBUIKit.body(this, getString(
                    R.string.variant_b_tuning_primary_sub,
                    "en".equals(tuningLang()) ? "English" : "Русский"), 12f,
                    VariantBUIKit.TEXT_MUTED);
            LinearLayout.LayoutParams primarySubLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            primarySubLp.bottomMargin = dp(4f);
            content.addView(primarySub, primarySubLp);
            String lang = tuningLang();
            addPrimaryParamCard(content, "calibration.confidence_known." + lang + ".medium",
                    R.string.variant_b_tuning_primary_confidence_known);
            addPrimaryParamCard(content, "calibration.confidence_oov." + lang + ".medium",
                    R.string.variant_b_tuning_primary_confidence_oov);
            addPrimaryParamCard(content, "calibration.evidence_known." + lang + ".medium",
                    R.string.variant_b_tuning_primary_evidence_known);
            addPrimaryParamCard(content, "calibration.margin_known." + lang + ".medium",
                    R.string.variant_b_tuning_primary_margin_known);
            addPrimaryParamCard(content, "calibration.elongation_confidence_relief",
                    R.string.variant_b_tuning_primary_relief_elongation);
            addPrimaryParamCard(content, "calibration.user_confidence_relief",
                    R.string.variant_b_tuning_primary_relief_user);

            addSection(content, R.string.variant_b_tuning_all_params_title);
            List<TuningParam> catalog = engine.tuningCatalog();
            TextView paramsNote = VariantBUIKit.body(this, getString(
                    R.string.variant_b_param_group_count, catalog.size()) + " · "
                    + getString(R.string.variant_b_param_changed_count, countModifiedParams(catalog)),
                    12f, VariantBUIKit.TEXT_MUTED);
            LinearLayout.LayoutParams paramsNoteLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            paramsNoteLp.bottomMargin = dp(4f);
            content.addView(paramsNote, paramsNoteLp);
            addParamGroup(content, "lengths", R.string.variant_b_param_group_lengths,
                    R.string.variant_b_param_group_lengths_sub, catalog);
            addParamGroup(content, "confidence_oov", R.string.variant_b_param_group_confidence_oov,
                    R.string.variant_b_param_group_confidence_oov_sub, catalog);
            addParamGroup(content, "confidence_known", R.string.variant_b_param_group_confidence_known,
                    0, catalog);
            addParamGroup(content, "evidence_oov", R.string.variant_b_param_group_evidence_oov,
                    0, catalog);
            addParamGroup(content, "evidence_known", R.string.variant_b_param_group_evidence_known,
                    0, catalog);
            addParamGroup(content, "margin_oov", R.string.variant_b_param_group_margin_oov,
                    0, catalog);
            addParamGroup(content, "margin_known", R.string.variant_b_param_group_margin_known,
                    0, catalog);
            addParamGroup(content, "reliefs", R.string.variant_b_param_group_reliefs,
                    R.string.variant_b_param_group_reliefs_sub, catalog);

            addSection(content, R.string.variant_b_tuning_rare_title);
            addEngineToggle(content, "context_model", R.string.variant_b_toggle_context_model,
                    R.string.variant_b_toggle_context_model_sub, true, true);
            addEngineToggle(content, "auto_yo", R.string.variant_b_toggle_auto_yo,
                    R.string.variant_b_toggle_auto_yo_sub, true, true);
            addEngineToggle(content, "incognito", R.string.variant_b_toggle_incognito,
                    R.string.variant_b_toggle_incognito_sub, true, true);

            addSection(content, R.string.variant_b_tuner_title);
            addTunerCard(content);
        }
        addResetTuningCard(content);
        return page;
    }

    private void addAdvancedAnchor(LinearLayout parent) {
        View marker = new View(this);
        marker.setLayoutParams(new LinearLayout.LayoutParams(1, 1));
        anchor("screen:tuning_advanced", marker);
        parent.addView(marker);
    }

    private MaterialCardView buildPresetCard(String id, boolean selected) {
        MaterialCardView card = VariantBUIKit.clickableCard(this,
                selected ? 0xFFFFF1EC : VariantBUIKit.CARD,
                selected ? VariantBUIKit.CORAL : VariantBUIKit.LINE, 20f,
                v -> applyPreset(id));
        if (selected) card.setStrokeWidth(dp(2f));
        card.setRippleColor(ColorStateList.valueOf(
                VariantBUIKit.withAlpha(VariantBUIKit.CORAL, 0x22)));
        LinearLayout col = VariantBUIKit.column(this);
        col.setPadding(dp(16f), dp(14f), dp(16f), dp(14f));
        LinearLayout titleRow = VariantBUIKit.row(this);
        titleRow.addView(VariantBUIKit.heading(this, presetName(id), 18f, VariantBUIKit.INK),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (selected) {
            TextView chosen = VariantBUIKit.text(this, "● " +
                    getString(R.string.variant_b_preset_selected), 12f,
                    VariantBUIKit.CORAL_DARK, VariantBUIKit.bold(this));
            titleRow.addView(chosen);
        }
        col.addView(titleRow);
        TextView desc = VariantBUIKit.body(this, getString(presetDescRes(id)), 13.5f,
                VariantBUIKit.TEXT_MUTED);
        desc.setLineSpacing(0f, 1.14f);
        LinearLayout.LayoutParams descLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        descLp.topMargin = dp(4f);
        col.addView(desc, descLp);
        ChipGroup group = new ChipGroup(this);
        group.setChipSpacingHorizontal(dp(6f));
        group.setChipSpacingVertical(dp(4f));
        LinearLayout.LayoutParams chipLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        chipLp.topMargin = dp(10f);
        for (int tagRes : presetTags(id)) {
            Chip chip = new Chip(this);
            chip.setText(getString(tagRes));
            chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
            chip.setTypeface(VariantBUIKit.bold(this));
            chip.setTextColor(VariantBUIKit.INK);
            chip.setChipBackgroundColor(ColorStateList.valueOf(
                    selected ? VariantBUIKit.CARD : VariantBUIKit.CARD_SOFT));
            chip.setChipStrokeColor(ColorStateList.valueOf(VariantBUIKit.LINE));
            chip.setChipStrokeWidth(dp(1f));
            chip.setCheckable(false);
            chip.setClickable(false);
            chip.setFocusable(false);
            chip.setEnsureMinTouchTargetSize(false);
            group.addView(chip);
        }
        col.addView(group, chipLp);
        card.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        card.setContentDescription(presetName(id) + ", " + getString(presetDescRes(id))
                + (selected ? ", " + getString(R.string.variant_b_preset_selected) : ""));
        return card;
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
        root.post(this::render);
    }

    private void addResetTuningCard(LinearLayout parent) {
        MaterialCardView card = VariantBUIKit.clickableCard(this, VariantBUIKit.CARD,
                VariantBUIKit.LINE, 18f, v -> showResetTuningDialog());
        LinearLayout col = VariantBUIKit.column(this);
        col.setPadding(dp(16f), dp(12f), dp(16f), dp(12f));
        col.addView(VariantBUIKit.heading(this, getString(R.string.variant_b_reset_tuning),
                14.5f, VariantBUIKit.WARN));
        TextView sub = VariantBUIKit.body(this, getString(R.string.variant_b_reset_tuning_sub),
                12f, VariantBUIKit.TEXT_MUTED);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = dp(2f);
        col.addView(sub, subLp);
        card.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(parent, card, 18f);
    }

    private void showResetTuningDialog() {
        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.variant_b_reset_confirm_title)
                .setMessage(R.string.variant_b_reset_confirm_message)
                .setPositiveButton(R.string.variant_b_reset_confirm_ok,
                        (d, w) -> resetTuningBackend())
                .setNegativeButton(R.string.action_cancel, null)
                .create();
        dialog.show();
        if (dialog.getButton(AlertDialog.BUTTON_POSITIVE) != null) {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(VariantBUIKit.WARN);
        }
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
        root.post(this::render);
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

    private void addEngineToggle(LinearLayout parent, String key, int titleRes, int subRes,
            boolean rerenderScreen, boolean anchorCard) {
        boolean checked = "incognito".equals(key) ? engine.incognito() : flag(key);
        MaterialCardView card = VariantBUIKit.toggleRow(this, getString(titleRes),
                getString(subRes), checked, on -> {
                    boolean ok = "incognito".equals(key) ? engine.setIncognito(on)
                            : engine.setSetting(key, on);
                    if (!ok) {
                        trace("toggle.failed", "key=" + key);
                        if (!"incognito".equals(key)) {
                            toast(getString(R.string.variant_b_toggle_failed, getString(titleRes)));
                        }
                        return false;
                    }
                    engine.flushState();
                    logSetting(key, String.valueOf(on));
                    notifyService();
                    if ("incognito".equals(key)) {
                        toast(getString(on ? R.string.variant_b_incognito_on
                                : R.string.variant_b_incognito_off));
                    }
                    if (rerenderScreen) root.post(this::render);
                    return true;
                });
        if (anchorCard) anchor("toggle:" + key, card);
        addCard(parent, card, 10f);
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
        switch (subgroup) {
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

    private String langLabel(String lang) {
        return "en".equalsIgnoreCase(lang)
                ? getString(R.string.variant_b_param_lang_en)
                : getString(R.string.variant_b_param_lang_ru);
    }

    private String bucketLabel(String bucket) {
        if ("short".equals(bucket)) return getString(R.string.variant_b_param_bucket_short);
        if ("medium".equals(bucket)) return getString(R.string.variant_b_param_bucket_medium);
        if ("long".equals(bucket)) return getString(R.string.variant_b_param_bucket_long);
        return getString(R.string.variant_b_param_bucket_extra_long);
    }

    private String paramSubtitle(TuningParam param) {
        if ("lengths".equals(param.subgroup) || "reliefs".equals(param.subgroup)) {
            return param.key;
        }
        return langLabel(param.lang) + " · " + bucketLabel(param.bucket) + " · " + param.key;
    }

    private MaterialCardView buildTuningExampleCard() {
        String lang = tuningLang();
        String bucket = bucketForLength(VariantBTuningModel.WORD_BEFORE.length());
        double confidence = tuningValueOr(
                "calibration.confidence_known." + lang + "." + bucket, 0.42);
        double evidence = tuningValueOr(
                "calibration.evidence_known." + lang + "." + bucket, 0.60);
        double margin = tuningValueOr(
                "calibration.margin_known." + lang + "." + bucket, 0.01);
        VariantBTuningModel.Example ex = VariantBTuningModel.evaluate(
                flag("auto_correct"), flag("autocorrect_after_punctuation"),
                flag("smart_space"), flag("next_word_predictions"), flag("context_model"),
                flag("emoji_suggestions"), flag("swipe_typing"),
                confidence, evidence, margin);

        MaterialCardView card = VariantBUIKit.card(this, VariantBUIKit.INK, 0, 24f);
        LinearLayout col = VariantBUIKit.column(this);
        col.setPadding(dp(18f), dp(16f), dp(18f), dp(16f));

        LinearLayout top = VariantBUIKit.row(this);
        TextView label = VariantBUIKit.label(this,
                getString(R.string.variant_b_example_label), 10.5f, VariantBUIKit.CORAL);
        label.setLetterSpacing(0.07f);
        label.setLineSpacing(0f, 1.1f);
        top.addView(label, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        int badgeRes;
        if (ex.corrected()) badgeRes = R.string.variant_b_example_badge_fixed;
        else if (ex.status == VariantBTuningModel.Status.OFF) {
            badgeRes = R.string.variant_b_example_badge_off;
        } else {
            badgeRes = R.string.variant_b_example_badge_left;
        }
        TextView badge = VariantBUIKit.pill(this, getString(badgeRes),
                ex.corrected() ? VariantBUIKit.TEAL : 0xFF3D3732,
                ex.corrected() ? VariantBUIKit.WHITE : 0xFFD8CEC1);
        badge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f);
        LinearLayout.LayoutParams badgeLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        badgeLp.leftMargin = dp(8f);
        top.addView(badge, badgeLp);
        col.addView(top);

        LinearLayout words = VariantBUIKit.row(this);
        LinearLayout.LayoutParams wordsLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wordsLp.topMargin = dp(12f);
        TextView before = VariantBUIKit.heading(this, ex.beforeWord, 19f, 0xFFD8CEC1);
        if (ex.corrected()) {
            SpannableString struck = new SpannableString(ex.beforeWord);
            struck.setSpan(new StrikethroughSpan(), 0, struck.length(), 0);
            before.setText(struck);
        }
        before.setGravity(Gravity.CENTER);
        before.setPadding(dp(13f), dp(8f), dp(13f), dp(8f));
        before.setBackground(VariantBUIKit.rounded(0xFF332E2A, 14f, this));
        words.addView(before);
        TextView arrow = VariantBUIKit.heading(this, "→", 19f, VariantBUIKit.CORAL);
        LinearLayout.LayoutParams arrowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        arrowLp.leftMargin = dp(8f);
        arrowLp.rightMargin = dp(8f);
        words.addView(arrow, arrowLp);
        TextView after = VariantBUIKit.heading(this, ex.afterWord, 19f,
                ex.corrected() ? VariantBUIKit.INK : 0xFFD8CEC1);
        after.setGravity(Gravity.CENTER);
        after.setPadding(dp(13f), dp(8f), dp(13f), dp(8f));
        after.setBackground(VariantBUIKit.rounded(
                ex.corrected() ? VariantBUIKit.CARD : 0xFF332E2A, 14f, this));
        words.addView(after);
        col.addView(words, wordsLp);

        int captionRes;
        int captionColor;
        if (ex.status == VariantBTuningModel.Status.OFF) {
            captionRes = R.string.variant_b_example_caption_off;
            captionColor = 0xFFB9AFA2;
        } else if (ex.status == VariantBTuningModel.Status.LEFT_STRICT) {
            captionRes = R.string.variant_b_example_caption_left;
            captionColor = 0xFFB9AFA2;
        } else if (ex.status == VariantBTuningModel.Status.FIXED_PUNCT) {
            captionRes = R.string.variant_b_example_caption_punct;
            captionColor = 0xFF7FD8CA;
        } else if (ex.status == VariantBTuningModel.Status.FIXED) {
            captionRes = R.string.variant_b_example_caption_fixed;
            captionColor = 0xFF7FD8CA;
        } else {
            captionRes = R.string.variant_b_example_caption_left;
            captionColor = 0xFFB9AFA2;
        }
        String caption = getString(captionRes);
        if (caption.contains("%1$s") || caption.contains("%2$s")) {
            caption = getString(captionRes, ex.beforeWord, ex.afterWord);
        }
        TextView captionView = VariantBUIKit.body(this, caption, 12.5f, captionColor);
        LinearLayout.LayoutParams capLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        capLp.topMargin = dp(8f);
        col.addView(captionView, capLp);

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
        TextView statusView = VariantBUIKit.body(this,
                (ex.corrected() ? "✓ " : "• ") + getString(statusRes), 13f, 0xFFE8E0D4);
        LinearLayout.LayoutParams statusLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        statusLp.topMargin = dp(10f);
        col.addView(statusView, statusLp);

        TextView illustrative = VariantBUIKit.body(this,
                getString(R.string.variant_b_example_illustrative), 11f, 0xFF9C9286);
        LinearLayout.LayoutParams illLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        illLp.topMargin = dp(4f);
        col.addView(illustrative, illLp);

        TextView metrics = VariantBUIKit.text(this, getString(R.string.variant_b_example_metrics,
                formatNumber(confidence, false), formatNumber(evidence, false),
                formatNumber(margin, false)), 12f, 0xFFD8CEC1, VariantBUIKit.medium(this));
        metrics.setPadding(dp(12f), dp(10f), dp(12f), dp(10f));
        metrics.setBackground(VariantBUIKit.rounded(0xFF2A2522, 14f, this));
        LinearLayout.LayoutParams metricsLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        metricsLp.topMargin = dp(12f);
        col.addView(metrics, metricsLp);

        TextView evidenceLabel = VariantBUIKit.label(this,
                getString(R.string.variant_b_example_evidence), 10.5f, 0xFFB9AFA2);
        evidenceLabel.setLetterSpacing(0.08f);
        LinearLayout.LayoutParams evLabelLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        evLabelLp.topMargin = dp(12f);
        col.addView(evidenceLabel, evLabelLp);

        LinearLayout chips = VariantBUIKit.row(this);
        LinearLayout.LayoutParams chipsLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        chipsLp.topMargin = dp(6f);
        addEvidenceChip(chips, R.string.variant_b_evidence_dictionary, ex.evidenceDictionary);
        addEvidenceChip(chips, R.string.variant_b_evidence_frequency, ex.evidenceFrequency);
        addEvidenceChip(chips, R.string.variant_b_evidence_context, ex.evidenceContext);
        col.addView(chips, chipsLp);

        TextView evidenceNote = VariantBUIKit.body(this, getString(
                R.string.variant_b_evidence_note,
                "en".equals(lang) ? "English" : "Русский", bucket), 11f, 0xFF9C9286);
        LinearLayout.LayoutParams evNoteLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        evNoteLp.topMargin = dp(6f);
        col.addView(evidenceNote, evNoteLp);

        LinearLayout candidates = VariantBUIKit.row(this);
        LinearLayout.LayoutParams candLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        candLp.topMargin = dp(12f);
        TextView candLabel = VariantBUIKit.body(this,
                getString(R.string.variant_b_example_candidates_title), 12.5f, 0xFFB9AFA2);
        candidates.addView(candLabel);
        addExampleChip(candidates, getString(R.string.variant_b_example_candidate_coffee),
                VariantBUIKit.INK_SOFT, 0xFFF4EFE6);
        addExampleChip(candidates, getString(R.string.variant_b_example_candidate_tea),
                VariantBUIKit.INK_SOFT, 0xFFF4EFE6);
        if (ex.emojiSuggestions) {
            addExampleChip(candidates, getString(R.string.variant_b_example_candidate_emoji),
                    0xFF4A2A21, 0xFFFFB59F);
        }
        col.addView(candidates, candLp);

        String nextLine = ex.nextSuggestions
                ? getString(R.string.variant_b_example_next_prefix) + " "
                    + getString(R.string.variant_b_example_next_value)
                : getString(R.string.variant_b_example_next_disabled);
        TextView nextView = VariantBUIKit.body(this, nextLine, 12.5f,
                ex.nextSuggestions ? 0xFFD8CEC1 : 0xFF9C9286);
        LinearLayout.LayoutParams nextLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nextLp.topMargin = dp(10f);
        col.addView(nextView, nextLp);

        LinearLayout swipeRow = VariantBUIKit.row(this);
        LinearLayout.LayoutParams swipeLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        swipeLp.topMargin = dp(10f);
        if (ex.swipeActive) {
            VariantBSwipeTrace trace = new VariantBSwipeTrace(this);
            swipeRow.addView(trace, new LinearLayout.LayoutParams(dp(62f), dp(28f)));
        }
        LinearLayout swipeTexts = VariantBUIKit.column(this);
        LinearLayout.LayoutParams swipeTextLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        swipeTextLp.leftMargin = ex.swipeActive ? dp(8f) : 0;
        swipeRow.addView(swipeTexts, swipeTextLp);
        swipeTexts.addView(VariantBUIKit.heading(this,
                getString(R.string.variant_b_example_swipe_title), 12.5f, 0xFFF4EFE6));
        swipeTexts.addView(VariantBUIKit.body(this, getString(ex.swipeActive
                ? R.string.variant_b_example_swipe_on : R.string.variant_b_example_swipe_off),
                11.5f, ex.swipeActive ? 0xFFD8CEC1 : 0xFF9C9286));
        col.addView(swipeRow, swipeLp);

        card.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return card;
    }

    private void addEvidenceChip(LinearLayout parent, int labelRes, boolean on) {
        String text = (on ? "✓ " : "× ") + getString(labelRes);
        TextView chip = VariantBUIKit.text(this, text, 11.5f,
                on ? 0xFFA8E8DC : 0xFFB9AFA2, VariantBUIKit.bold(this));
        chip.setPadding(dp(10f), dp(6f), dp(10f), dp(6f));
        chip.setBackground(VariantBUIKit.rounded(on ? 0xFF1F4B45 : 0xFF332E2A, 999f, this));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = dp(6f);
        parent.addView(chip, lp);
    }

    private void addExampleChip(LinearLayout parent, String text, int bg, int fg) {
        TextView chip = VariantBUIKit.text(this, text, 12f, fg, VariantBUIKit.bold(this));
        chip.setPadding(dp(11f), dp(6f), dp(11f), dp(6f));
        chip.setBackground(VariantBUIKit.rounded(bg, 999f, this));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = dp(6f);
        parent.addView(chip, lp);
    }

    private int seekMax(TuningParam param) {
        double span = param.maxValue - param.minValue;
        double step = param.step > 0 ? param.step : 1.0;
        return Math.max(1, (int) Math.round(span / step));
    }

    private int progressFor(TuningParam param, double value) {
        double step = param.step > 0 ? param.step : 1.0;
        int max = seekMax(param);
        int progress = (int) Math.round((value - param.minValue) / step);
        return Math.max(0, Math.min(max, progress));
    }

    private double valueForProgress(TuningParam param, int progress) {
        double step = param.step > 0 ? param.step : 1.0;
        double value = param.minValue + progress * step;
        return VariantBTuningModel.snapToStep(value, param.minValue, param.maxValue, step);
    }

    private SeekBar buildParamSeek(TuningParam param, double current) {
        SeekBar seek = new SeekBar(this);
        seek.setMax(seekMax(param));
        seek.setProgress(progressFor(param, current));
        seek.setProgressTintList(ColorStateList.valueOf(VariantBUIKit.CORAL));
        seek.setProgressBackgroundTintList(ColorStateList.valueOf(VariantBUIKit.LINE));
        seek.setThumbTintList(ColorStateList.valueOf(VariantBUIKit.CORAL));
        seek.setMinimumHeight(dp(48f));
        seek.setContentDescription(paramTitle(param));
        return seek;
    }

    private void addPrimaryParamCard(LinearLayout parent, String key, int titleRes) {
        TuningParam param = engine.tuningParam(key);
        if (param == null) return;
        double current = tuningValueOr(key, param.defaultValue);
        MaterialCardView card = VariantBUIKit.card(this, VariantBUIKit.CARD,
                VariantBUIKit.LINE, 20f);
        LinearLayout col = VariantBUIKit.column(this);
        col.setPadding(dp(16f), dp(14f), dp(16f), dp(14f));
        LinearLayout titleRow = VariantBUIKit.row(this);
        titleRow.addView(VariantBUIKit.heading(this, getString(titleRes), 15.5f,
                VariantBUIKit.INK), new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final TextView valuePill = VariantBUIKit.pill(this,
                formatParamValue(param, current), VariantBUIKit.INK, VariantBUIKit.CARD);
        LinearLayout.LayoutParams pillLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pillLp.leftMargin = dp(8f);
        titleRow.addView(valuePill, pillLp);
        col.addView(titleRow);

        TextView meta = VariantBUIKit.body(this,
                getString(R.string.variant_b_param_range,
                        formatNumber(param.minValue, param.isInt()),
                        formatNumber(param.maxValue, param.isInt()),
                        formatNumber(param.step, param.isInt()))
                + " · " + getString(R.string.variant_b_param_default_short,
                        formatParamValue(param, param.defaultValue)),
                11.5f, VariantBUIKit.TEXT_MUTED);
        LinearLayout.LayoutParams metaLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        metaLp.topMargin = dp(4f);
        col.addView(meta, metaLp);

        final SeekBar seek = buildParamSeek(param, current);
        LinearLayout.LayoutParams seekLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        seekLp.topMargin = dp(2f);
        col.addView(seek, seekLp);

        TextView what = buildWhatChanges(param);
        if (what != null) {
            LinearLayout.LayoutParams whatLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            whatLp.topMargin = dp(4f);
            col.addView(what, whatLp);
        }

        final java.util.concurrent.atomic.AtomicReference<Double> pending =
                new java.util.concurrent.atomic.AtomicReference<>(current);
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (!fromUser) return;
                double value = valueForProgress(param, progress);
                pending.set(value);
                valuePill.setText(formatParamValue(param, value));
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {
                double value = valueForProgress(param, seekBar.getProgress());
                if (VariantBTuningModel.differs(value,
                        tuningValueOr(param.key, param.defaultValue), param.step)) {
                    applyPrimaryParam(param.key, value);
                }
            }
        });

        boolean modified = VariantBTuningModel.differs(current, param.defaultValue, param.step);
        if (modified) {
            LinearLayout bottom = VariantBUIKit.row(this);
            LinearLayout.LayoutParams bottomLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            bottomLp.topMargin = dp(2f);
            bottom.addView(VariantBUIKit.pill(this,
                    getString(R.string.variant_b_param_modified),
                    VariantBUIKit.CORAL_SOFT, VariantBUIKit.CORAL_DARK));
            TextView reset = VariantBUIKit.text(this,
                    getString(R.string.variant_b_param_reset_action), 12.5f,
                    VariantBUIKit.CORAL_DARK, VariantBUIKit.bold(this));
            reset.setPadding(dp(10f), dp(8f), dp(10f), dp(8f));
            reset.setClickable(true);
            reset.setFocusable(true);
            reset.setContentDescription(getString(R.string.variant_b_param_sheet_reset));
            LinearLayout.LayoutParams resetLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            resetLp.leftMargin = dp(6f);
            reset.setOnClickListener(v -> applyPrimaryParam(param.key, param.defaultValue));
            bottom.addView(reset, resetLp);
            col.addView(bottom, bottomLp);
        }
        card.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(parent, card, 10f);
    }

    private void applyPrimaryParam(String key, double value) {
        if (applyTuningParamDirect(key, value)) {
            trace("tuning.primary", "key=" + key + " value=" + formatLogValue(value));
        }
        root.post(this::render);
    }

    private boolean applyTuningParamDirect(String key, double value) {
        boolean ok = engine.setTuningValue(key, value);
        if (!ok) {
            trace("tuning.set.failed", "key=" + key + " value=" + formatLogValue(value));
            toast(getString(R.string.variant_b_param_sheet_failed, key));
            return false;
        }
        engine.flushState();
        trace("tuning.set", "key=" + key + " value=" + formatLogValue(value));
        notifyService();
        return ok;
    }

    private void addParamGroup(LinearLayout parent, String subgroup, int titleRes,
            int subRes, List<TuningParam> catalog) {
        List<TuningParam> params = new ArrayList<>();
        for (TuningParam p : catalog) {
            if (subgroup.equals(p.subgroup)) params.add(p);
        }
        if (params.isEmpty()) return;
        int modified = 0;
        for (TuningParam p : params) {
            double current = tuningValueOr(p.key, p.defaultValue);
            if (VariantBTuningModel.differs(current, p.defaultValue, p.step)) modified++;
        }
        final boolean open = paramGroupOpen.containsKey(subgroup)
                ? Boolean.TRUE.equals(paramGroupOpen.get(subgroup))
                : ("lengths".equals(subgroup) || "reliefs".equals(subgroup));
        MaterialCardView card = VariantBUIKit.card(this, VariantBUIKit.CARD,
                VariantBUIKit.LINE, 20f);
        LinearLayout col = VariantBUIKit.column(this);
        col.setPadding(dp(14f), dp(8f), dp(14f), dp(8f));
        LinearLayout header = VariantBUIKit.row(this);
        header.setMinimumHeight(dp(52f));
        header.setClickable(true);
        header.setFocusable(true);
        header.setContentDescription(getString(titleRes));
        LinearLayout texts = VariantBUIKit.column(this);
        texts.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        texts.addView(VariantBUIKit.heading(this, getString(titleRes), 15f, VariantBUIKit.INK));
        String subText = getString(R.string.variant_b_param_group_count, params.size());
        int descRes = subRes != 0 ? subRes : groupDescriptionFor(param(subgroup, params));
        if (descRes != 0) subText = getString(descRes) + " · " + subText;
        texts.addView(VariantBUIKit.body(this, subText, 11.5f, VariantBUIKit.TEXT_MUTED));
        header.addView(texts);
        if (modified > 0) {
            TextView mod = VariantBUIKit.pill(this,
                    getString(R.string.variant_b_param_changed_count, modified),
                    VariantBUIKit.CORAL_SOFT, VariantBUIKit.CORAL_DARK);
            LinearLayout.LayoutParams modLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            modLp.leftMargin = dp(6f);
            header.addView(mod, modLp);
        }
        TextView toggle = VariantBUIKit.text(this, open ? "▾" : "▸", 18f,
                VariantBUIKit.TEXT_MUTED, VariantBUIKit.bold(this));
        LinearLayout.LayoutParams toggleLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        toggleLp.leftMargin = dp(8f);
        header.addView(toggle, toggleLp);
        header.setOnClickListener(v -> {
            paramGroupOpen.put(subgroup, !open);
            render();
        });
        col.addView(header);
        if (open) {
            View divider = new View(this);
            divider.setBackgroundColor(VariantBUIKit.LINE);
            col.addView(divider, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(1f)));
            for (TuningParam p : params) {
                col.addView(buildParamRow(p));
            }
        }
        card.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(parent, card, 10f);
    }

    private View buildParamRow(TuningParam p) {
        double current = tuningValueOr(p.key, p.defaultValue);
        boolean modified = VariantBTuningModel.differs(current, p.defaultValue, p.step);
        LinearLayout row = VariantBUIKit.row(this);
        row.setPadding(0, dp(8f), 0, dp(8f));
        row.setMinimumHeight(dp(56f));
        row.setClickable(true);
        row.setFocusable(true);
        row.setBackground(VariantBUIKit.rippleWrap(new android.graphics.drawable.ColorDrawable(
                Color.TRANSPARENT), VariantBUIKit.withAlpha(VariantBUIKit.INK, 0x14)));
        LinearLayout texts = VariantBUIKit.column(this);
        texts.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        texts.addView(VariantBUIKit.heading(this, paramTitle(p), 13.5f, VariantBUIKit.INK));
        String sub = paramSubtitle(p);
        if (modified) sub = getString(R.string.variant_b_param_modified) + " · " + sub;
        TextView subView = VariantBUIKit.body(this, sub, 11f,
                modified ? VariantBUIKit.CORAL_DARK : VariantBUIKit.TEXT_MUTED);
        subView.setSingleLine(true);
        subView.setEllipsize(android.text.TextUtils.TruncateAt.END);
        texts.addView(subView);
        row.addView(texts);
        TextView value = VariantBUIKit.pill(this, formatParamValue(p, current),
                modified ? VariantBUIKit.CORAL_SOFT : VariantBUIKit.PAPER_DEEP,
                modified ? VariantBUIKit.CORAL_DARK : VariantBUIKit.INK);
        LinearLayout.LayoutParams valueLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        valueLp.leftMargin = dp(8f);
        row.addView(value, valueLp);
        row.setContentDescription(paramTitle(p) + ", " + formatParamValue(p, current));
        row.setOnClickListener(v -> showParamEditor(p));
        return row;
    }

    private void showParamEditor(TuningParam param) {
        double initial = tuningValueOr(param.key, param.defaultValue);
        BottomSheetDialog dialog = new BottomSheetDialog(this);
        LinearLayout content = VariantBUIKit.column(this);
        content.setPadding(dp(20f), dp(8f), dp(20f), dp(24f));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(VariantBUIKit.CARD);
        float corner = dp(28f);
        bg.setCornerRadii(new float[]{corner, corner, corner, corner, 0f, 0f, 0f, 0f});
        content.setBackground(bg);

        View handle = new View(this);
        LinearLayout.LayoutParams handleLp = new LinearLayout.LayoutParams(dp(38f), dp(5f));
        handleLp.gravity = Gravity.CENTER_HORIZONTAL;
        handleLp.bottomMargin = dp(16f);
        handle.setLayoutParams(handleLp);
        handle.setBackground(VariantBUIKit.rounded(0xFFD8CFC0, 999f, this));
        content.addView(handle);

        content.addView(VariantBUIKit.label(this,
                getString(R.string.variant_b_param_sheet_title), 11f, VariantBUIKit.CORAL));
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        titleLp.bottomMargin = dp(2f);
        TextView titleView = VariantBUIKit.heading(this, paramTitle(param), 21f, VariantBUIKit.INK);
        content.addView(titleView, titleLp);
        TextView sub = VariantBUIKit.body(this, paramSubtitle(param), 12f,
                VariantBUIKit.TEXT_MUTED);
        content.addView(sub);

        final TextView valueView = VariantBUIKit.heading(this,
                formatParamValue(param, initial), 30f, VariantBUIKit.INK);
        LinearLayout.LayoutParams valueLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        valueLp.topMargin = dp(14f);
        content.addView(valueView, valueLp);

        final SeekBar seek = buildParamSeek(param, initial);
        LinearLayout.LayoutParams seekLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        seekLp.topMargin = dp(6f);
        content.addView(seek, seekLp);

        TextView meta = VariantBUIKit.body(this,
                getString(R.string.variant_b_param_sheet_range,
                        formatNumber(param.minValue, param.isInt()),
                        formatNumber(param.maxValue, param.isInt()),
                        formatNumber(param.step, param.isInt()))
                + "\n" + getString(R.string.variant_b_param_sheet_default,
                        formatParamValue(param, param.defaultValue))
                + "\n" + getString(R.string.variant_b_param_sheet_key, param.key),
                12f, VariantBUIKit.TEXT_MUTED);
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
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (!fromUser) return;
                double value = valueForProgress(param, progress);
                pending[0] = value;
                valueView.setText(formatParamValue(param, value));
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {
                double value = valueForProgress(param, seekBar.getProgress());
                pending[0] = value;
                if (VariantBTuningModel.differs(value, lastApplied[0], param.step)) {
                    if (applyTuningParamDirect(param.key, value)) {
                        lastApplied[0] = value;
                        changed[0] = true;
                    } else {
                        int back = progressFor(param, lastApplied[0]);
                        seek.setProgress(back);
                        pending[0] = lastApplied[0];
                        valueView.setText(formatParamValue(param, lastApplied[0]));
                    }
                }
            }
        });

        MaterialButton resetButton = VariantBUIKit.button(this,
                getString(R.string.variant_b_param_sheet_reset),
                VariantBUIKit.CARD, VariantBUIKit.INK, VariantBUIKit.LINE_STRONG);
        LinearLayout.LayoutParams resetLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(48f));
        resetLp.topMargin = dp(14f);
        resetButton.setOnClickListener(v -> {
            double def = param.defaultValue;
            if (applyTuningParamDirect(param.key, def)) {
                lastApplied[0] = def;
                pending[0] = def;
                changed[0] = true;
                seek.setProgress(progressFor(param, def));
                valueView.setText(formatParamValue(param, def));
            }
        });
        content.addView(resetButton, resetLp);

        MaterialButton doneButton = VariantBUIKit.button(this,
                getString(R.string.variant_b_param_sheet_done),
                VariantBUIKit.CORAL, VariantBUIKit.WHITE, 0);
        LinearLayout.LayoutParams doneLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(48f));
        doneLp.topMargin = dp(10f);
        doneButton.setOnClickListener(v -> {
            if (VariantBTuningModel.differs(pending[0], lastApplied[0], param.step)) {
                if (applyTuningParamDirect(param.key, pending[0])) {
                    lastApplied[0] = pending[0];
                    changed[0] = true;
                }
            }
            dialog.dismiss();
        });
        content.addView(doneButton, doneLp);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.addView(content);
        dialog.setContentView(scroll);
        dialog.setOnDismissListener(d -> {
            if (changed[0]) root.post(this::render);
        });
        dialog.show();
    }

    private TuningParam param(String subgroup, List<TuningParam> params) {
        for (TuningParam p : params) {
            if (subgroup.equals(p.subgroup)) return p;
        }
        return params.isEmpty() ? null : params.get(0);
    }

    private int groupDescriptionFor(TuningParam param) {
        if (param == null) return 0;
        String subgroup = param.subgroup;
        if ("lengths".equals(subgroup)) return R.string.variant_b_param_group_lengths_sub;
        if ("confidence_oov".equals(subgroup)) {
            return R.string.variant_b_param_group_confidence_oov_sub;
        }
        if ("confidence_known".equals(subgroup)) {
            return R.string.variant_b_param_group_confidence_known_sub;
        }
        if ("evidence_oov".equals(subgroup)) {
            return R.string.variant_b_param_group_evidence_oov_sub;
        }
        if ("evidence_known".equals(subgroup)) {
            return R.string.variant_b_param_group_evidence_known_sub;
        }
        if ("margin_oov".equals(subgroup)) return R.string.variant_b_param_group_margin_oov_sub;
        if ("margin_known".equals(subgroup)) return R.string.variant_b_param_group_margin_known_sub;
        if ("reliefs".equals(subgroup)) return R.string.variant_b_param_group_reliefs_sub;
        return 0;
    }

    private String groupDescriptionText(TuningParam param) {
        int res = groupDescriptionFor(param);
        return res == 0 ? "" : getString(res);
    }

    private TextView buildWhatChanges(TuningParam param) {
        String desc = groupDescriptionText(param);
        if (desc == null || desc.isEmpty()) return null;
        String prefix = getString(R.string.variant_b_param_what);
        SpannableString text = new SpannableString(prefix + " " + desc);
        text.setSpan(new ForegroundColorSpan(VariantBUIKit.CORAL_DARK), 0, prefix.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        TextView view = VariantBUIKit.body(this, text, 12f, VariantBUIKit.INK);
        view.setLineSpacing(0f, 1.16f);
        view.setPadding(dp(11f), dp(9f), dp(11f), dp(9f));
        view.setBackground(VariantBUIKit.rounded(VariantBUIKit.CARD_SOFT, 12f, this));
        return view;
    }

    private void addTunerCard(LinearLayout parent) {
        TunerStatus status = engine.tunerStatus();
        if (status == null) status = TunerStatus.defaults();
        MaterialCardView toggleCard = VariantBUIKit.toggleRow(this,
                getString(R.string.variant_b_tuner_enable),
                getString(R.string.variant_b_tuner_enable_sub), status.enabled, on -> {
                    if (!engine.setTunerEnabled(on)) return false;
                    engine.flushState();
                    trace("tuner.enable", "on=" + on);
                    root.post(this::render);
                    return true;
                });
        addCard(parent, toggleCard, 0f);

        MaterialCardView info = VariantBUIKit.card(this, VariantBUIKit.CARD_SOFT,
                VariantBUIKit.LINE, 18f);
        LinearLayout col = VariantBUIKit.column(this);
        col.setPadding(dp(14f), dp(12f), dp(14f), dp(12f));
        col.addView(VariantBUIKit.body(this, getString(R.string.variant_b_tuner_status,
                status.enabled ? getString(R.string.variant_b_tuner_enabled_on)
                        : getString(R.string.variant_b_tuner_enabled_off),
                status.windowSignals, status.totalSignals), 12.5f, VariantBUIKit.INK));
        TextView counts = VariantBUIKit.body(this, getString(R.string.variant_b_tuner_counts,
                status.acceptedCorrections, status.manualPicks, status.undos, status.reverts,
                status.backspacesAfterCommit), 11.5f, VariantBUIKit.TEXT_MUTED);
        LinearLayout.LayoutParams countsLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        countsLp.topMargin = dp(4f);
        col.addView(counts, countsLp);
        String delta = String.format(Locale.ROOT, "%+.3f", status.lastDeltaMilli / 1000.0);
        TextView applies = VariantBUIKit.body(this, getString(R.string.variant_b_tuner_applies,
                status.applies, delta), 11.5f, VariantBUIKit.TEXT_MUTED);
        LinearLayout.LayoutParams appliesLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        appliesLp.topMargin = dp(4f);
        col.addView(applies, appliesLp);
        if (engine.incognito()) {
            TextView warn = VariantBUIKit.body(this,
                    getString(R.string.variant_b_tuner_incognito), 11.5f, VariantBUIKit.CORAL_DARK);
            LinearLayout.LayoutParams warnLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            warnLp.topMargin = dp(4f);
            col.addView(warn, warnLp);
        }
        TextView hint = VariantBUIKit.body(this,
                getString(R.string.variant_b_tuner_apply_hint), 11.5f, VariantBUIKit.TEXT_MUTED);
        LinearLayout.LayoutParams hintLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hintLp.topMargin = dp(6f);
        col.addView(hint, hintLp);

        LinearLayout buttons = VariantBUIKit.row(this);
        LinearLayout.LayoutParams buttonsLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        buttonsLp.topMargin = dp(10f);
        MaterialButton apply = VariantBUIKit.button(this,
                getString(R.string.variant_b_tuner_apply),
                VariantBUIKit.INK, VariantBUIKit.CARD, 0);
        LinearLayout.LayoutParams applyLp = new LinearLayout.LayoutParams(0, dp(48f), 1f);
        applyLp.rightMargin = dp(8f);
        apply.setOnClickListener(v -> applyTunerAction());
        buttons.addView(apply, applyLp);
        MaterialButton reset = VariantBUIKit.button(this,
                getString(R.string.variant_b_tuner_reset),
                VariantBUIKit.CARD, VariantBUIKit.INK, VariantBUIKit.LINE_STRONG);
        reset.setOnClickListener(v -> resetTunerAction());
        buttons.addView(reset, new LinearLayout.LayoutParams(0, dp(48f), 1f));
        col.addView(buttons, buttonsLp);
        info.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(parent, info, 10f);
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
        if (ok) {
            TunerStatus after = engine.tunerStatus();
            long delta = after == null ? 0L : after.lastDeltaMilli;
            if (delta == 0L) toast(getString(R.string.variant_b_tuner_no_change));
            else toast(getString(R.string.variant_b_tuner_applied,
                    String.format(Locale.ROOT, "%+.3f", delta / 1000.0)));
        } else {
            toast(getString(R.string.variant_b_tuner_apply_need, have));
        }
        notifyService();
        root.post(this::render);
    }

    private void resetTunerAction() {
        boolean ok = engine.resetTuner();
        engine.flushState();
        trace("tuner.reset", "ok=" + ok);
        toast(getString(R.string.variant_b_tuner_reset_done));
        root.post(this::render);
    }

    // ---------------------------------------------------------------------
    // APPEARANCE
    // ---------------------------------------------------------------------

    private String shortThemeName(String key, Engine.Theme theme) {
        if (ThemeResolver.isSystem(key)) return getString(R.string.variant_b_theme_short_system);
        String k = key == null ? "" : key;
        if ("fresh".equals(k)) return getString(R.string.variant_b_theme_short_fresh);
        if ("graphite".equals(k)) return getString(R.string.variant_b_theme_short_graphite);
        if ("amoled".equals(k)) return getString(R.string.variant_b_theme_short_amoled);
        return theme == null ? k : theme.name;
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

    private String selectedThemeKey() {
        String saved = prefs.getString("theme", "");
        if (ThemeResolver.isSystem(saved)) return ThemeResolver.SYSTEM_KEY;
        return engine.theme().key;
    }

    private LinearLayout buildAppearance() {
        MaterialButton previewButton = VariantBUIKit.button(this,
                getString(R.string.variant_b_open_preview), VariantBUIKit.INK,
                VariantBUIKit.CARD, 0);
        previewButton.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        previewButton.setPadding(dp(13f), dp(10f), dp(13f), dp(10f));
        previewButton.setMinimumHeight(dp(44f));
        previewButton.setOnClickListener(v -> navigate(Screen.PREVIEW, null));
        LinearLayout page = standardPage(R.string.variant_b_screen_appearance_title,
                R.string.variant_b_screen_appearance_sub, previewButton, false,
                VariantBUIKit.PAPER);

        // Live keyboard preview.
        MaterialCardView liveCard = VariantBUIKit.card(this, VariantBUIKit.CARD,
                VariantBUIKit.LINE, 22f);
        LinearLayout liveCol = VariantBUIKit.column(this);
        liveCol.setPadding(dp(12f), dp(12f), dp(12f), dp(12f));
        appearanceText = VariantBUIKit.body(this, "", 16f, VariantBUIKit.INK);
        appearanceText.setSingleLine(true);
        appearanceText.setEllipsize(android.text.TextUtils.TruncateAt.END);
        appearanceText.setGravity(Gravity.CENTER_VERTICAL);
        appearanceText.setMinimumHeight(dp(38f));
        appearanceText.setPadding(dp(6f), 0, dp(6f), 0);
        liveCol.addView(appearanceText, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        FrameLayout keyboardFrame = new FrameLayout(this);
        keyboardFrame.setBackground(VariantBUIKit.rounded(
                themeSurfaceColor(engine.theme()), 18f, this));
        keyboardFrame.setClipToOutline(true);
        keyboardView = new KeyboardView(this);
        keyboardView.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        keyboardView.setListener(new KeyboardView.Listener() {
            @Override public void onTextChanged(String text) {
                updateAppearanceText(text);
            }
        });
        keyboardFrame.addView(keyboardView);
        LinearLayout.LayoutParams frameLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        frameLp.topMargin = dp(6f);
        liveCol.addView(keyboardFrame, frameLp);
        liveCard.addView(liveCol, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, liveCard, 6f);
        keyboardView.start();
        updateAppearanceText(engine.text());

        TextView swipeHint = VariantBUIKit.body(this,
                getString(R.string.variant_b_appearance_swipe_hint), 11.5f,
                VariantBUIKit.TEXT_MUTED);
        swipeHint.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams swipeLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        swipeLp.topMargin = dp(6f);
        content.addView(swipeHint, swipeLp);

        // Theme cards.
        List<Engine.Theme> themes = new ArrayList<>(engine.themes());
        if (themes.isEmpty()) themes.add(engine.theme());
        String selectedKey = selectedThemeKey();
        int selectedIndex = 0;
        for (int i = 0; i < themes.size(); i++) {
            if (themes.get(i).key.equals(selectedKey)) {
                selectedIndex = i;
                break;
            }
        }
        LinearLayout themeHeader = VariantBUIKit.row(this);
        LinearLayout.LayoutParams themeHeaderLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        themeHeaderLp.topMargin = dp(16f);
        themeHeaderLp.bottomMargin = dp(8f);
        themeHeader.addView(VariantBUIKit.label(this,
                getString(R.string.variant_b_theme_title), 12f, VariantBUIKit.TEXT_MUTED),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        themeHeader.addView(VariantBUIKit.body(this, getString(R.string.variant_b_theme_counter,
                selectedIndex + 1, themes.size()), 12f, VariantBUIKit.TEXT_MUTED));
        content.addView(themeHeader, themeHeaderLp);

        HorizontalScrollView themeScroll = new HorizontalScrollView(this);
        themeScroll.setHorizontalScrollBarEnabled(false);
        themeScroll.setClipToPadding(false);
        LinearLayout themeRow = VariantBUIKit.row(this);
        themeRow.setPadding(0, dp(2f), dp(4f), dp(4f));
        for (Engine.Theme theme : themes) {
            boolean system = ThemeResolver.isSystem(theme.key);
            Engine.Theme display = system ? engine.theme() : theme;
            boolean selected = theme.key.equals(selectedKey);
            MaterialCardView card = buildThemeCard(theme, display, selected, system);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    dp(158f), ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = dp(10f);
            themeRow.addView(card, lp);
        }
        themeScroll.addView(themeRow);
        content.addView(themeScroll);
        anchor("control:theme", themeScroll);

        // Keyboard size card.
        String savedSize = KeyboardSize.normalize(prefs.getString("keyboard_size", "M"));
        int sizeIndex = KeyboardSize.index(savedSize);
        MaterialCardView sizeCard = VariantBUIKit.card(this, VariantBUIKit.CARD,
                VariantBUIKit.LINE, 20f);
        LinearLayout sizeCol = VariantBUIKit.column(this);
        sizeCol.setPadding(dp(16f), dp(14f), dp(16f), dp(14f));
        LinearLayout sizeTitleRow = VariantBUIKit.row(this);
        sizeTitleRow.addView(VariantBUIKit.heading(this,
                getString(R.string.variant_b_size_title), 13.5f, VariantBUIKit.INK),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final TextView sizePill = VariantBUIKit.pill(this, savedSize,
                VariantBUIKit.PAPER_DEEP, VariantBUIKit.INK);
        sizeTitleRow.addView(sizePill);
        sizeCol.addView(sizeTitleRow);
        final Slider sizeSlider = new Slider(this);
        sizeSlider.setValueFrom(0f);
        sizeSlider.setValueTo((float) (KeyboardSize.KEYS.length - 1));
        sizeSlider.setStepSize(1f);
        sizeSlider.setValue((float) sizeIndex);
        VariantBUIKit.styleSlider(sizeSlider, this);
        sizeSlider.setTickVisible(true);
        sizeSlider.setTickActiveRadius(dp(2f));
        sizeSlider.setTickInactiveRadius(dp(2f));
        sizeSlider.setLabelFormatter(v -> KeyboardSize.KEYS[Math.max(0, Math.min(
                KeyboardSize.KEYS.length - 1, Math.round(v)))]);
        sizeCol.addView(sizeSlider);
        final TextView[] sizeTicks = new TextView[KeyboardSize.KEYS.length];
        LinearLayout tickRow = VariantBUIKit.row(this);
        for (int i = 0; i < KeyboardSize.KEYS.length; i++) {
            TextView tick = VariantBUIKit.text(this, KeyboardSize.KEYS[i], 9f,
                    i == sizeIndex ? VariantBUIKit.CORAL : VariantBUIKit.TEXT_FAINT,
                    i == sizeIndex ? VariantBUIKit.bold(this) : VariantBUIKit.medium(this));
            tick.setGravity(Gravity.CENTER);
            tick.setLayoutParams(new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            sizeTicks[i] = tick;
            tickRow.addView(tick);
        }
        sizeCol.addView(tickRow);
        final TextView sizeCaption = VariantBUIKit.body(this, sizeCaption(sizeIndex), 12.5f,
                VariantBUIKit.TEXT_MUTED);
        LinearLayout.LayoutParams sizeCapLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sizeCapLp.topMargin = dp(4f);
        sizeCol.addView(sizeCaption, sizeCapLp);
        sizeSlider.addOnChangeListener((slider, value, fromUser) -> {
            if (!fromUser) return;
            int idx = Math.max(0, Math.min(KeyboardSize.KEYS.length - 1, Math.round(value)));
            String key = KeyboardSize.KEYS[idx];
            sizePill.setText(key);
            sizeCaption.setText(sizeCaption(idx));
            for (int i = 0; i < sizeTicks.length; i++) {
                sizeTicks[i].setTextColor(i == idx ? VariantBUIKit.CORAL
                        : VariantBUIKit.TEXT_FAINT);
                sizeTicks[i].setTypeface(i == idx ? VariantBUIKit.bold(this)
                        : VariantBUIKit.medium(this));
            }
            if (keyboardView != null) {
                keyboardView.setKeyboardSize(key);
                keyboardView.requestLayout();
            }
            notifyService();
        });
        sizeSlider.addOnSliderTouchListener(new Slider.OnSliderTouchListener() {
            @Override public void onStartTrackingTouch(Slider slider) {}
            @Override public void onStopTrackingTouch(Slider slider) {
                if (keyboardView != null) {
                    trace("keyboard.size", "value=" + keyboardView.keyboardSize());
                }
            }
        });
        sizeCard.addView(sizeCol, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, sizeCard, 12f);
        anchor("control:size", sizeCard);

        // Text size segmented card.
        String savedTextSize = KeyboardTextSize.normalize(
                prefs.getString(KeyboardTextSize.PREFS_KEY, KeyboardTextSize.DEFAULT));
        int textSizeIndex = 0;
        String[] textSizeLabels = {
                getString(R.string.variant_b_text_size_adaptive),
                getString(R.string.variant_b_text_size_small),
                getString(R.string.variant_b_text_size_large),
                getString(R.string.variant_b_text_size_xlarge)};
        for (int i = 0; i < KeyboardTextSize.KEYS.length; i++) {
            if (KeyboardTextSize.KEYS[i].equals(savedTextSize)) textSizeIndex = i;
        }
        final MaterialCardView textSizeCard = VariantBUIKit.card(this, VariantBUIKit.CARD,
                VariantBUIKit.LINE, 20f);
        LinearLayout textSizeCol = VariantBUIKit.column(this);
        textSizeCol.setPadding(dp(16f), dp(14f), dp(16f), dp(16f));
        textSizeCol.addView(VariantBUIKit.heading(this,
                getString(R.string.variant_b_text_size_title), 13f, VariantBUIKit.INK));
        VariantBUIKit.Segmented textSizeSeg = new VariantBUIKit.Segmented(this,
                textSizeLabels, textSizeIndex, index -> {
                    String key = KeyboardTextSize.KEYS[Math.max(0,
                            Math.min(KeyboardTextSize.KEYS.length - 1, index))];
                    if (keyboardView != null) keyboardView.setKeyTextSize(key);
                    notifyService();
                    trace("key.text_size", "value=" + key);
                });
        LinearLayout.LayoutParams textSegLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        textSegLp.topMargin = dp(8f);
        textSizeCol.addView(textSizeSeg, textSegLp);
        textSizeCard.addView(textSizeCol, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, textSizeCard, 12f);
        anchor("control:text_size", textSizeCard);

        // Font sample cards.
        final MaterialCardView fontCard = VariantBUIKit.card(this, VariantBUIKit.CARD,
                VariantBUIKit.LINE, 20f);
        LinearLayout fontCol = VariantBUIKit.column(this);
        fontCol.setPadding(dp(16f), dp(14f), dp(16f), dp(14f));
        fontCol.addView(VariantBUIKit.heading(this,
                getString(R.string.variant_b_font_title), 13f, VariantBUIKit.INK));
        HorizontalScrollView fontScroll = new HorizontalScrollView(this);
        fontScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout fontRow = VariantBUIKit.row(this);
        fontRow.setPadding(0, dp(8f), dp(4f), 0);
        String currentFont = KeyboardFonts.normalize(
                prefs.getString(KeyboardFonts.PREFS_KEY, KeyboardFonts.DEFAULT_FILE));
        for (KeyboardFonts.Entry entry : KeyboardFonts.selectable()) {
            boolean selected = entry.file.equals(currentFont);
            Typeface sampleTypeface = VariantBUIKit.assetTypeface(this,
                    "data/fonts/" + entry.file, VariantBUIKit.medium(this));
            MaterialCardView sampleCard = VariantBUIKit.clickableCard(this,
                    selected ? VariantBUIKit.CORAL_SOFT : VariantBUIKit.CARD_SOFT,
                    selected ? VariantBUIKit.CORAL : VariantBUIKit.LINE, 15f,
                    v -> applyFont(entry.file));
            if (selected) sampleCard.setStrokeWidth(dp(2f));
            LinearLayout sampleCol = VariantBUIKit.column(this);
            sampleCol.setPadding(dp(10f), dp(10f), dp(10f), dp(8f));
            TextView sample = VariantBUIKit.text(this,
                    getString(R.string.variant_b_font_sample), 17f, VariantBUIKit.INK,
                    sampleTypeface);
            sample.setSingleLine(true);
            sampleCol.addView(sample);
            TextView name = VariantBUIKit.body(this, entry.name, 9.5f,
                    VariantBUIKit.TEXT_MUTED);
            name.setSingleLine(true);
            name.setEllipsize(android.text.TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams nameLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            nameLp.topMargin = dp(4f);
            sampleCol.addView(name, nameLp);
            sampleCard.addView(sampleCol, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            sampleCard.setContentDescription(entry.name);
            LinearLayout.LayoutParams sampleLp = new LinearLayout.LayoutParams(
                    dp(104f), ViewGroup.LayoutParams.WRAP_CONTENT);
            sampleLp.rightMargin = dp(8f);
            fontRow.addView(sampleCard, sampleLp);
        }
        fontScroll.addView(fontRow);
        fontCol.addView(fontScroll);
        fontCard.addView(fontCol, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, fontCard, 12f);
        anchor("control:font", fontCard);

        // Key appearance.
        addSection(content, R.string.variant_b_keys_title);
        MaterialCardView transparent = VariantBUIKit.toggleRow(this,
                getString(R.string.variant_b_keys_transparent),
                getString(R.string.variant_b_keys_transparent_sub),
                prefs.getBoolean(KeySurfaceStyle.PREFS_KEY, false), on -> {
                    if (keyboardView != null) keyboardView.setTransparentKeys(on);
                    else prefs.edit().putBoolean(KeySurfaceStyle.PREFS_KEY, on).apply();
                    notifyService();
                    trace("key.transparent", "on=" + on);
                    return true;
                });
        anchor("toggle:transparent_keys", transparent);
        addCard(content, transparent, 0f);
        MaterialCardView boxed = VariantBUIKit.toggleRow(this,
                getString(R.string.variant_b_keys_boxed),
                getString(R.string.variant_b_keys_boxed_sub),
                prefs.getBoolean("boxed_keys", false), on -> {
                    prefs.edit().putBoolean("boxed_keys", on).apply();
                    if (keyboardView != null) keyboardView.reloadFromState();
                    notifyService();
                    trace("key.boxed", "on=" + on);
                    return true;
                });
        anchor("toggle:boxed_keys", boxed);
        addCard(content, boxed, 10f);
        MaterialCardView hints = VariantBUIKit.toggleRow(this,
                getString(R.string.variant_b_keys_hints),
                getString(R.string.variant_b_keys_hints_sub),
                KeyHints.normalize(prefs.getBoolean(KeyHints.PREFS_KEY, KeyHints.DEFAULT)),
                on -> {
                    if (keyboardView != null) keyboardView.setKeyHintsEnabled(on);
                    else prefs.edit().putBoolean(KeyHints.PREFS_KEY, on).apply();
                    notifyService();
                    trace("key.hints", "on=" + on);
                    return true;
                });
        anchor("toggle:key_hints", hints);
        addCard(content, hints, 10f);

        String iconStyle = IconStyle.normalize(prefs.getString(
                IconStyle.PREFS_KEY, IconStyle.OUTLINE));
        MaterialCardView iconCard = VariantBUIKit.card(this, VariantBUIKit.CARD,
                VariantBUIKit.LINE, 18f);
        LinearLayout iconCol = VariantBUIKit.column(this);
        iconCol.setPadding(dp(16f), dp(12f), dp(16f), dp(14f));
        iconCol.addView(VariantBUIKit.heading(this,
                getString(R.string.variant_b_keys_icon_style), 15.5f, VariantBUIKit.INK));
        VariantBUIKit.Segmented iconSeg = new VariantBUIKit.Segmented(this,
                new String[]{getString(R.string.variant_b_keys_icon_outline),
                        getString(R.string.variant_b_keys_icon_filled)},
                IconStyle.FILLED.equals(iconStyle) ? 1 : 0, index -> {
                    String style = index == 1 ? IconStyle.FILLED : IconStyle.OUTLINE;
                    prefs.edit().putString(IconStyle.PREFS_KEY, style).apply();
                    if (keyboardView != null) keyboardView.reloadAppearance();
                    notifyService();
                    trace("key.icon_style", "value=" + style);
                });
        LinearLayout.LayoutParams iconSegLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        iconSegLp.topMargin = dp(8f);
        iconCol.addView(iconSeg, iconSegLp);
        iconCard.addView(iconCol, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, iconCard, 10f);
        anchor("control:icon_style", iconCard);
        return page;
    }

    private void updateAppearanceText(String text) {
        if (appearanceText == null) return;
        String shown = text == null ? "" : text;
        boolean empty = shown.isEmpty();
        appearanceText.setText(empty ? getString(R.string.variant_b_appearance_live_hint) : shown);
        appearanceText.setTextColor(empty ? VariantBUIKit.TEXT_MUTED : VariantBUIKit.INK);
    }

    private String sizeCaption(int index) {
        if (index <= 2) return getString(R.string.variant_b_size_small);
        if (index <= 5) return getString(R.string.variant_b_size_normal);
        return getString(R.string.variant_b_size_large);
    }

    private MaterialCardView buildThemeCard(Engine.Theme theme, Engine.Theme display,
            boolean selected, boolean system) {
        MaterialCardView card = VariantBUIKit.clickableCard(this, VariantBUIKit.CARD,
                selected ? VariantBUIKit.CORAL : VariantBUIKit.LINE, 20f,
                v -> selectTheme(theme.key));
        if (selected) card.setStrokeWidth(dp(2f));
        card.setRippleColor(ColorStateList.valueOf(
                VariantBUIKit.withAlpha(VariantBUIKit.CORAL, 0x22)));
        LinearLayout col = VariantBUIKit.column(this);
        col.setPadding(dp(10f), dp(10f), dp(10f), dp(10f));
        VariantBMiniKeyboard mini = new VariantBMiniKeyboard(this, display, false);
        col.addView(mini, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(84f)));
        TextView name = VariantBUIKit.heading(this, displayThemeName(theme), 13.5f,
                VariantBUIKit.INK);
        name.setMaxLines(2);
        name.setLineSpacing(0f, 1.02f);
        LinearLayout.LayoutParams nameLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nameLp.topMargin = dp(9f);
        col.addView(name, nameLp);
        TextView caption = VariantBUIKit.body(this, themeCaption(theme), 10.5f,
                VariantBUIKit.TEXT_MUTED);
        caption.setLineSpacing(0f, 1.1f);
        LinearLayout.LayoutParams capLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        capLp.topMargin = dp(3f);
        col.addView(caption, capLp);
        if (selected) {
            TextView now = VariantBUIKit.text(this, "● " +
                    getString(R.string.variant_b_theme_selected), 10.5f,
                    VariantBUIKit.CORAL_DARK, VariantBUIKit.bold(this));
            LinearLayout.LayoutParams nowLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            nowLp.topMargin = dp(6f);
            col.addView(now, nowLp);
        } else {
            View spacer = new View(this);
            col.addView(spacer, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(18f)));
        }
        card.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        card.setContentDescription(displayThemeName(theme) + ", " + themeCaption(theme)
                + (selected ? ", " + getString(R.string.variant_b_theme_selected) : ""));
        return card;
    }

    private void selectTheme(String key) {
        if (keyboardView == null || !keyboardView.isReady()) {
            render();
            return;
        }
        if (!keyboardView.setTheme(key)) {
            toast(getString(R.string.variant_b_toggle_failed, getString(R.string.variant_b_theme_title)));
            return;
        }
        engine.flushState();
        trace("theme.change", "key=" + key + " resolved=" + engine.theme().key);
        notifyService();
        render();
    }

    private void applyFont(String file) {
        String normalized = KeyboardFonts.normalize(file);
        prefs.edit().putString(KeyboardFonts.PREFS_KEY, normalized).apply();
        if (keyboardView != null) keyboardView.reloadAppearance();
        notifyService();
        trace("key.font", "file=" + normalized);
        render();
    }

    // ---------------------------------------------------------------------
    // FULLSCREEN KEYBOARD PREVIEW
    // ---------------------------------------------------------------------

    private LinearLayout buildPreview() {
        TextView configure = VariantBUIKit.text(this,
                getString(R.string.variant_b_preview_configure), 14f,
                VariantBUIKit.CORAL, VariantBUIKit.bold(this));
        configure.setGravity(Gravity.CENTER);
        configure.setMinimumHeight(dp(48f));
        configure.setMinimumWidth(dp(48f));
        configure.setPadding(dp(10f), dp(12f), dp(6f), dp(12f));
        configure.setClickable(true);
        configure.setFocusable(true);
        configure.setOnClickListener(v -> goBack());
        LinearLayout page = newPage(VariantBUIKit.INK);
        String sub = displayThemeName(engine.theme()) + " · " + themeCaption(engine.theme());
        page.addView(screenHeader(getString(R.string.variant_b_screen_preview_title), sub,
                configure, true));
        addScrollContent(page, VariantBUIKit.INK, 6f, 20f);

        Engine.Theme theme = engine.theme();
        int actionBg = ThemeRoles.resolvedFill(theme.actionBg, VariantBUIKit.CARD,
                theme.actionBg == 0 ? VariantBUIKit.TEAL : theme.actionBg);
        int actionFg = ThemeRoles.readable(actionBg, theme.actionFg, VariantBUIKit.INK);

        MaterialCardView chatCard = VariantBUIKit.card(this, VariantBUIKit.CARD, 0, 24f);
        LinearLayout chatCol = VariantBUIKit.column(this);
        chatCol.setPadding(dp(16f), dp(16f), dp(16f), dp(16f));
        LinearLayout incomingRow = VariantBUIKit.row(this);
        MaterialCardView incoming = VariantBUIKit.card(this, 0xFFF1E8DB, 0, 18f);
        LinearLayout incomingCol = VariantBUIKit.column(this);
        incomingCol.setPadding(dp(14f), dp(10f), dp(14f), dp(8f));
        incomingCol.addView(VariantBUIKit.body(this,
                getString(R.string.variant_b_preview_incoming), 15f, VariantBUIKit.INK));
        TextView time = VariantBUIKit.body(this,
                getString(R.string.variant_b_preview_time), 10.5f, VariantBUIKit.TEXT_MUTED);
        time.setGravity(Gravity.END);
        LinearLayout.LayoutParams timeLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        timeLp.topMargin = dp(2f);
        incomingCol.addView(time, timeLp);
        incoming.addView(incomingCol);
        incomingRow.addView(incoming);
        chatCol.addView(incomingRow);

        final TextView[] bubbleText = new TextView[1];
        final MaterialCardView[] bubbleCard = new MaterialCardView[1];
        LinearLayout outgoingRow = VariantBUIKit.row(this);
        outgoingRow.setGravity(Gravity.END);
        MaterialCardView outgoing = VariantBUIKit.card(this, actionBg, 0, 18f);
        LinearLayout outgoingCol = VariantBUIKit.column(this);
        outgoingCol.setPadding(dp(16f), dp(10f), dp(16f), dp(10f));
        TextView bubble = VariantBUIKit.body(this, "", 15.5f, actionFg);
        outgoingCol.addView(bubble);
        outgoing.addView(outgoingCol);
        outgoingRow.addView(outgoing);
        LinearLayout.LayoutParams outgoingLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        outgoingLp.topMargin = dp(10f);
        chatCol.addView(outgoingRow, outgoingLp);
        bubbleText[0] = bubble;
        bubbleCard[0] = outgoing;
        chatCard.addView(chatCol, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, chatCard, 4f);

        FrameLayout keyboardFrame = new FrameLayout(this);
        keyboardFrame.setBackground(VariantBUIKit.rounded(themeSurfaceColor(theme), 24f, this));
        keyboardFrame.setClipToOutline(true);
        keyboardView = new KeyboardView(this);
        keyboardView.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        final int bubbleBg = actionBg;
        final int bubbleFg = actionFg;
        keyboardView.setListener(new KeyboardView.Listener() {
            @Override public void onTextChanged(String text) {
                updatePreviewBubble(bubbleText[0], bubbleCard[0], text, bubbleBg, bubbleFg);
            }
        });
        keyboardFrame.addView(keyboardView);
        LinearLayout.LayoutParams kbLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        kbLp.topMargin = dp(14f);
        content.addView(keyboardFrame, kbLp);
        keyboardView.start();
        updatePreviewBubble(bubbleText[0], bubbleCard[0], engine.text(), bubbleBg, bubbleFg);

        LinearLayout controls = VariantBUIKit.row(this);
        LinearLayout.LayoutParams controlsLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        controlsLp.topMargin = dp(14f);
        MaterialButton prev = VariantBUIKit.button(this,
                getString(R.string.variant_b_preview_prev_theme),
                VariantBUIKit.INK_SOFT, VariantBUIKit.CARD, VariantBUIKit.INK_LINE);
        prev.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        prev.setPadding(dp(12f), dp(10f), dp(12f), dp(10f));
        prev.setOnClickListener(v -> stepPreviewTheme(-1));
        controls.addView(prev, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(46f)));
        List<Engine.Theme> themes = new ArrayList<>(engine.themes());
        if (themes.isEmpty()) themes.add(engine.theme());
        String currentKey = selectedThemeKey();
        int idx = 0;
        for (int i = 0; i < themes.size(); i++) {
            if (themes.get(i).key.equals(currentKey)) idx = i;
        }
        TextView counter = VariantBUIKit.heading(this,
                getString(R.string.variant_b_theme_counter, idx + 1, themes.size()),
                15f, VariantBUIKit.WHITE);
        counter.setGravity(Gravity.CENTER);
        controls.addView(counter, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        MaterialButton next = VariantBUIKit.button(this,
                getString(R.string.variant_b_preview_next_theme),
                VariantBUIKit.INK_SOFT, VariantBUIKit.CARD, VariantBUIKit.INK_LINE);
        next.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        next.setPadding(dp(12f), dp(10f), dp(12f), dp(10f));
        next.setOnClickListener(v -> stepPreviewTheme(1));
        controls.addView(next, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(46f)));
        content.addView(controls, controlsLp);

        TextView hint = VariantBUIKit.body(this,
                getString(R.string.variant_b_preview_hint), 12.5f, VariantBUIKit.INK_MUTED);
        hint.setGravity(Gravity.CENTER);
        hint.setLineSpacing(0f, 1.18f);
        LinearLayout.LayoutParams hintLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hintLp.topMargin = dp(12f);
        content.addView(hint, hintLp);
        return page;
    }

    private void updatePreviewBubble(TextView bubble, MaterialCardView card, String text,
            int actionBg, int actionFg) {
        if (bubble == null || card == null) return;
        String shown = text == null ? "" : text;
        boolean empty = shown.isEmpty();
        bubble.setText(empty ? getString(R.string.variant_b_preview_empty) : shown);
        bubble.setTextColor(empty ? VariantBUIKit.TEXT_MUTED : actionFg);
        card.setCardBackgroundColor(empty ? 0xFFEDE5D9 : actionBg);
    }

    private void stepPreviewTheme(int delta) {
        List<Engine.Theme> themes = new ArrayList<>(engine.themes());
        if (themes.isEmpty()) themes.add(engine.theme());
        String currentKey = selectedThemeKey();
        int idx = 0;
        for (int i = 0; i < themes.size(); i++) {
            if (themes.get(i).key.equals(currentKey)) {
                idx = i;
                break;
            }
        }
        Engine.Theme target = themes.get(((idx + delta) % themes.size()
                + themes.size()) % themes.size());
        if (keyboardView != null && keyboardView.isReady()) {
            if (keyboardView.setTheme(target.key)) {
                engine.flushState();
                trace("theme.change", "key=" + target.key
                        + " resolved=" + engine.theme().key);
                notifyService();
            }
        }
        render();
    }

    // ---------------------------------------------------------------------
    // SOUND
    // ---------------------------------------------------------------------

    private LinearLayout buildSound() {
        LinearLayout page = standardPage(R.string.variant_b_screen_sound_title,
                R.string.variant_b_screen_sound_sub, null, false, VariantBUIKit.PAPER);
        final Slider[] volumeRef = new Slider[1];
        final MaterialCardView[] durationCardRef = new MaterialCardView[1];

        addSection(content, R.string.variant_b_sound_section);
        boolean soundOn = prefs.getBoolean("sound", true);
        MaterialCardView soundToggle = VariantBUIKit.toggleRow(this,
                getString(R.string.variant_b_sound_enabled),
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
                });
        anchor("toggle:sound", soundToggle);
        addCard(content, soundToggle, 0f);

        int volume = Math.max(0, Math.min(100, prefs.getInt("sound_volume", 60)));
        MaterialCardView volumeCard = VariantBUIKit.card(this, VariantBUIKit.CARD,
                VariantBUIKit.LINE, 20f);
        LinearLayout volumeCol = VariantBUIKit.column(this);
        volumeCol.setPadding(dp(16f), dp(12f), dp(16f), dp(10f));
        LinearLayout volumeHead = VariantBUIKit.row(this);
        volumeHead.addView(VariantBUIKit.heading(this,
                getString(R.string.variant_b_sound_volume), 15.5f, VariantBUIKit.INK),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final TextView volumePill = VariantBUIKit.pill(this,
                getString(R.string.variant_b_sound_volume_value, volume),
                VariantBUIKit.PAPER_DEEP, VariantBUIKit.INK);
        volumeHead.addView(volumePill);
        volumeCol.addView(volumeHead);
        final Slider volumeSlider = new Slider(this);
        volumeSlider.setValueFrom(0f);
        volumeSlider.setValueTo(100f);
        volumeSlider.setStepSize(5f);
        volumeSlider.setValue((float) volume);
        VariantBUIKit.styleSlider(volumeSlider, this);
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
            @Override public void onStartTrackingTouch(Slider slider) {}
            @Override public void onStopTrackingTouch(Slider slider) {
                trace("sound.volume", "value=" + prefs.getInt("sound_volume", 60));
            }
        });
        volumeRef[0] = volumeSlider;
        volumeCol.addView(volumeSlider);
        volumeCard.addView(volumeCol, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, volumeCard, 10f);
        anchor("slider:volume", volumeCard);

        addSection(content, R.string.variant_b_vibration_section);
        boolean vibrateOn = prefs.getBoolean("vibrate", true);
        MaterialCardView vibrateToggle = VariantBUIKit.toggleRow(this,
                getString(R.string.variant_b_vibrate_enabled),
                getString(R.string.variant_b_vibrate_enabled_sub), vibrateOn, on -> {
                    prefs.edit().putBoolean("vibrate", on).apply();
                    logSetting("vibrate", String.valueOf(on));
                    notifyService();
                    return true;
                });
        anchor("toggle:vibrate", vibrateToggle);
        addCard(content, vibrateToggle, 0f);

        boolean ticksOn = flag("flag_haptic_ticks");
        MaterialCardView ticksToggle = VariantBUIKit.toggleRow(this,
                getString(R.string.variant_b_haptic_ticks),
                getString(R.string.variant_b_haptic_ticks_sub), ticksOn, on -> {
                    if (!engine.setSetting("flag_haptic_ticks", on)) return false;
                    engine.flushState();
                    logSetting("haptic_ticks", String.valueOf(on));
                    notifyService();
                    if (durationCardRef[0] != null) {
                        durationCardRef[0].setVisibility(on ? View.VISIBLE : View.GONE);
                    }
                    return true;
                });
        anchor("toggle:haptic_ticks", ticksToggle);
        addCard(content, ticksToggle, 10f);

        int duration = HapticSettings.clampDuration(prefs.getInt(
                HapticSettings.DURATION_KEY, HapticSettings.DEFAULT_DURATION_MS));
        MaterialCardView durationCard = VariantBUIKit.card(this, VariantBUIKit.CARD,
                VariantBUIKit.LINE, 20f);
        durationCard.setVisibility(ticksOn ? View.VISIBLE : View.GONE);
        LinearLayout durationCol = VariantBUIKit.column(this);
        durationCol.setPadding(dp(16f), dp(12f), dp(16f), dp(10f));
        LinearLayout durationHead = VariantBUIKit.row(this);
        durationHead.addView(VariantBUIKit.heading(this,
                getString(R.string.variant_b_haptic_duration), 15.5f, VariantBUIKit.INK),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final TextView durationPill = VariantBUIKit.pill(this,
                getString(R.string.variant_b_haptic_duration_value, duration),
                VariantBUIKit.PAPER_DEEP, VariantBUIKit.INK);
        durationHead.addView(durationPill);
        durationCol.addView(durationHead);
        final Slider durationSlider = new Slider(this);
        durationSlider.setValueFrom(HapticSettings.MIN_DURATION_MS);
        durationSlider.setValueTo(HapticSettings.MAX_DURATION_MS);
        durationSlider.setStepSize(1f);
        durationSlider.setValue(duration);
        VariantBUIKit.styleSlider(durationSlider, this);
        durationSlider.setContentDescription(getString(R.string.variant_b_haptic_duration));
        durationSlider.addOnChangeListener((slider, value, fromUser) -> {
            if (!fromUser) return;
            int v = HapticSettings.clampDuration(Math.round(value));
            durationPill.setText(getString(R.string.variant_b_haptic_duration_value, v));
            prefs.edit().putInt(HapticSettings.DURATION_KEY, v).apply();
            notifyService();
        });
        durationSlider.addOnSliderTouchListener(new Slider.OnSliderTouchListener() {
            @Override public void onStartTrackingTouch(Slider slider) {}
            @Override public void onStopTrackingTouch(Slider slider) {
                trace("haptic.duration", "value=" + prefs.getInt(
                        HapticSettings.DURATION_KEY, HapticSettings.DEFAULT_DURATION_MS));
            }
        });
        durationCol.addView(durationSlider);
        durationCard.addView(durationCol, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, durationCard, 10f);
        durationCardRef[0] = durationCard;
        anchor("slider:haptic_duration", durationCard);

        addSection(content, R.string.variant_b_sound_test_section);
        MaterialCardView testCard = VariantBUIKit.card(this, VariantBUIKit.INK, 0, 22f);
        LinearLayout testCol = VariantBUIKit.column(this);
        testCol.setPadding(dp(18f), dp(16f), dp(18f), dp(16f));
        testCol.addView(VariantBUIKit.heading(this,
                getString(R.string.variant_b_sound_test_title), 18f, VariantBUIKit.WHITE));
        TextView testSub = VariantBUIKit.body(this,
                getString(R.string.variant_b_sound_test_sub), 12.5f, 0xFFD8CEC1);
        LinearLayout.LayoutParams testSubLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        testSubLp.topMargin = dp(4f);
        testCol.addView(testSub, testSubLp);
        MaterialButton testButton = VariantBUIKit.button(this,
                getString(R.string.variant_b_sound_test_button),
                VariantBUIKit.CORAL, VariantBUIKit.WHITE, 0);
        LinearLayout.LayoutParams testBtnLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(48f));
        testBtnLp.topMargin = dp(12f);
        testButton.setOnClickListener(v -> runFeedbackTest());
        testCol.addView(testButton, testBtnLp);
        testCard.addView(testCol, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, testCard, 0f);
        return page;
    }

    private void runFeedbackTest() {
        boolean soundOn = prefs.getBoolean("sound", true);
        boolean vibrateOn = prefs.getBoolean("vibrate", true);
        if (!soundOn && !vibrateOn) {
            toast(getString(R.string.variant_b_sound_test_off));
            return;
        }
        int volume = Math.max(0, Math.min(100, prefs.getInt("sound_volume", 60)));
        int ms = flag("flag_haptic_ticks")
                ? HapticSettings.clampDuration(prefs.getInt(HapticSettings.DURATION_KEY,
                        HapticSettings.DEFAULT_DURATION_MS))
                : 15;
        if (soundOn) {
            AudioManager audio = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            if (audio != null) {
                try {
                    audio.playSoundEffect(AudioManager.FX_KEYPRESS_STANDARD, volume / 100f);
                } catch (Exception ex) {
                    trace("sound.test.failed", "reason=audio");
                }
            }
        }
        if (vibrateOn) {
            vibrateNow(ms);
        }
        trace("sound.test", "sound=" + soundOn + " vibrate=" + vibrateOn + " ms=" + ms
                + " volume=" + volume);
        toast(getString(R.string.variant_b_sound_test_done));
    }

    private void vibrateNow(int ms) {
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
            } else {
                trace("sound.test.vibrate", "reason=no_vibrator");
            }
        } catch (Exception ex) {
            trace("sound.test.vibrate", "reason=exception");
        }
    }

    // ---------------------------------------------------------------------
    // LANGUAGE / LAYOUT
    // ---------------------------------------------------------------------

    private LinearLayout buildLanguage() {
        LinearLayout page = standardPage(R.string.variant_b_screen_language_title,
                R.string.variant_b_screen_language_sub, null, false, VariantBUIKit.PAPER);
        addSection(content, R.string.variant_b_lang_section);
        String lang = engine.lang() == null ? "ru" : engine.lang().toLowerCase(Locale.ROOT);
        boolean ru = !"en".equals(lang);
        MaterialCardView ruCard = buildLanguageCard("ru", R.string.variant_b_lang_ru,
                R.string.variant_b_lang_ru_sub, ru);
        anchor("lang:ru", ruCard);
        addCard(content, ruCard, 0f);
        MaterialCardView enCard = buildLanguageCard("en", R.string.variant_b_lang_en,
                R.string.variant_b_lang_en_sub, !ru);
        anchor("lang:en", enCard);
        addCard(content, enCard, 10f);

        MaterialCardView phoneticCard = VariantBUIKit.toggleRow(this,
                getString(R.string.variant_b_phonetic),
                getString(R.string.variant_b_phonetic_sub), engine.phonetic(), on -> {
                    if (!engine.setPhonetic(on)) return false;
                    engine.flushState();
                    logSetting("phonetic", String.valueOf(on));
                    notifyService();
                    return true;
                });
        anchor("toggle:phonetic", phoneticCard);
        addCard(content, phoneticCard, 10f);

        addSection(content, R.string.variant_b_layout_section);
        MaterialCardView infoCard = VariantBUIKit.card(this, VariantBUIKit.CARD_SOFT,
                VariantBUIKit.LINE, 18f);
        LinearLayout infoCol = VariantBUIKit.column(this);
        infoCol.setPadding(dp(14f), dp(12f), dp(14f), dp(12f));
        infoCol.addView(VariantBUIKit.body(this, getString(R.string.variant_b_layout_current,
                engine.layoutKey(), ru ? getString(R.string.variant_b_lang_ru)
                        : getString(R.string.variant_b_lang_en)), 13f, VariantBUIKit.INK));
        TextView layoutHint = VariantBUIKit.body(this,
                getString(R.string.variant_b_layout_hint), 11.5f, VariantBUIKit.TEXT_MUTED);
        LinearLayout.LayoutParams hintLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hintLp.topMargin = dp(3f);
        infoCol.addView(layoutHint, hintLp);
        infoCard.addView(infoCol, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, infoCard, 0f);

        String side = prefs.getString("one_handed_side", "off");
        int sideIndex = "left".equals(side) ? 1 : ("right".equals(side) ? 2 : 0);
        MaterialCardView sideCard = VariantBUIKit.card(this, VariantBUIKit.CARD,
                VariantBUIKit.LINE, 18f);
        LinearLayout sideCol = VariantBUIKit.column(this);
        sideCol.setPadding(dp(16f), dp(12f), dp(16f), dp(14f));
        sideCol.addView(VariantBUIKit.heading(this,
                getString(R.string.variant_b_one_handed), 15.5f, VariantBUIKit.INK));
        sideCol.addView(VariantBUIKit.body(this,
                getString(R.string.variant_b_one_handed_sub), 12.5f, VariantBUIKit.TEXT_MUTED));
        VariantBUIKit.Segmented sideSeg = new VariantBUIKit.Segmented(this,
                new String[]{getString(R.string.variant_b_one_handed_full),
                        getString(R.string.variant_b_one_handed_left),
                        getString(R.string.variant_b_one_handed_right)},
                sideIndex, index -> {
                    String value = index == 1 ? "left" : (index == 2 ? "right" : "off");
                    prefs.edit().putString("one_handed_side", value).apply();
                    notifyService();
                    trace("one_handed", "value=" + value);
                });
        LinearLayout.LayoutParams sideSegLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sideSegLp.topMargin = dp(8f);
        sideCol.addView(sideSeg, sideSegLp);
        sideCard.addView(sideCol, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, sideCard, 10f);
        anchor("control:one_handed", sideCard);

        String spaceLabel = prefs.getString("space_label", "layout");
        int spaceIndex = "app".equals(spaceLabel) ? 1 : ("off".equals(spaceLabel) ? 2 : 0);
        MaterialCardView spaceCard = VariantBUIKit.card(this, VariantBUIKit.CARD,
                VariantBUIKit.LINE, 18f);
        LinearLayout spaceCol = VariantBUIKit.column(this);
        spaceCol.setPadding(dp(16f), dp(12f), dp(16f), dp(14f));
        spaceCol.addView(VariantBUIKit.heading(this,
                getString(R.string.variant_b_space_label), 15.5f, VariantBUIKit.INK));
        spaceCol.addView(VariantBUIKit.body(this,
                getString(R.string.variant_b_space_label_sub), 12.5f, VariantBUIKit.TEXT_MUTED));
        VariantBUIKit.Segmented spaceSeg = new VariantBUIKit.Segmented(this,
                new String[]{getString(R.string.variant_b_space_label_layout),
                        getString(R.string.variant_b_space_label_app),
                        getString(R.string.variant_b_space_label_off)},
                spaceIndex, index -> {
                    String value = index == 1 ? "app" : (index == 2 ? "off" : "layout");
                    prefs.edit().putString("space_label", value).apply();
                    notifyService();
                    trace("space_label", "value=" + value);
                });
        LinearLayout.LayoutParams spaceSegLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        spaceSegLp.topMargin = dp(8f);
        spaceCol.addView(spaceSeg, spaceSegLp);
        spaceCard.addView(spaceCol, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, spaceCard, 10f);
        anchor("control:space_label", spaceCard);
        return page;
    }

    private MaterialCardView buildLanguageCard(String code, int titleRes, int subRes,
            boolean selected) {
        MaterialCardView card = VariantBUIKit.clickableCard(this,
                selected ? 0xFFFFF1EC : VariantBUIKit.CARD,
                selected ? VariantBUIKit.CORAL : VariantBUIKit.LINE, 20f,
                v -> selectLanguage(code));
        if (selected) card.setStrokeWidth(dp(2f));
        LinearLayout row = VariantBUIKit.row(this);
        row.setPadding(dp(14f), dp(14f), dp(14f), dp(14f));
        TextView badge = VariantBUIKit.heading(this, "en".equals(code) ? "EN" : "RU",
                16f, selected ? VariantBUIKit.CORAL_DARK : VariantBUIKit.TEXT_MUTED);
        badge.setGravity(Gravity.CENTER);
        badge.setBackground(VariantBUIKit.rounded(
                selected ? VariantBUIKit.CARD : VariantBUIKit.PAPER_DEEP, 14f, this));
        row.addView(badge, new LinearLayout.LayoutParams(dp(46f), dp(46f)));
        LinearLayout texts = VariantBUIKit.column(this);
        LinearLayout.LayoutParams textLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        textLp.leftMargin = dp(12f);
        row.addView(texts, textLp);
        texts.addView(VariantBUIKit.heading(this, getString(titleRes), 17f, VariantBUIKit.INK));
        TextView sub = VariantBUIKit.body(this, getString(subRes), 12.5f,
                VariantBUIKit.TEXT_MUTED);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = dp(2f);
        texts.addView(sub, subLp);
        if (selected) {
            ImageView check = VariantBUIKit.icon(this, R.drawable.variant_b_ic_check,
                    VariantBUIKit.CORAL, 22);
            row.addView(check, new LinearLayout.LayoutParams(dp(22f), dp(22f)));
        }
        card.addView(row, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        card.setContentDescription(getString(titleRes) + ", " + getString(subRes));
        return card;
    }

    private void selectLanguage(String code) {
        if (!engine.setLanguage(code)) return;
        prefs.edit().putString("language", code).apply();
        engine.flushState();
        logSetting("language", code);
        notifyService();
        toast(getString(R.string.variant_b_language_changed,
                "en".equals(code) ? getString(R.string.variant_b_lang_en)
                        : getString(R.string.variant_b_lang_ru)));
        render();
    }

    // ---------------------------------------------------------------------
    // GESTURES
    // ---------------------------------------------------------------------

    private LinearLayout buildGestures() {
        LinearLayout page = standardPage(R.string.variant_b_screen_gestures_title,
                R.string.variant_b_screen_gestures_sub, null, false, VariantBUIKit.PAPER);
        MaterialCardView schema = VariantBUIKit.card(this, VariantBUIKit.INK, 0, 20f);
        LinearLayout schemaCol = VariantBUIKit.column(this);
        schemaCol.setPadding(dp(16f), dp(14f), dp(16f), dp(14f));
        String[] lines = {
                getString(R.string.variant_b_gesture_diagram_swipe),
                getString(R.string.variant_b_gesture_diagram_space),
                getString(R.string.variant_b_gesture_diagram_swipe_typing),
                getString(R.string.variant_b_gesture_diagram_hold)};
        for (int i = 0; i < lines.length; i++) {
            TextView line = VariantBUIKit.body(this, lines[i], 13f,
                    i == 0 ? 0xFFFFB59F : 0xFFE8E0D4);
            if (i > 0) {
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.topMargin = dp(6f);
                schemaCol.addView(line, lp);
            } else {
                schemaCol.addView(line);
            }
        }
        schema.addView(schemaCol, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, schema, 6f);

        addSection(content, R.string.variant_b_task_gestures_title);
        addEngineToggle(content, "swipe_typing", R.string.variant_b_gesture_swipe_typing,
                R.string.variant_b_gesture_swipe_typing_sub, false, true);
        addEngineToggle(content, "swipeLeft", R.string.variant_b_gesture_swipe_left,
                R.string.variant_b_gesture_swipe_left_sub, false, true);
        addEngineToggle(content, "swipeRightToAddSpace", R.string.variant_b_gesture_swipe_right,
                R.string.variant_b_gesture_swipe_right_sub, false, true);
        addEngineToggle(content, "holdSwipeDelete", R.string.variant_b_gesture_hold_delete,
                R.string.variant_b_gesture_hold_delete_sub, false, true);
        addEngineToggle(content, "slide_modifiers", R.string.variant_b_gesture_slide_modifiers,
                R.string.variant_b_gesture_slide_modifiers_sub, false, true);
        TextView note = VariantBUIKit.body(this,
                getString(R.string.variant_b_gesture_disabled_note), 12f, VariantBUIKit.TEXT_MUTED);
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
        LinearLayout page = standardPage(R.string.variant_b_screen_dictionary_title,
                R.string.variant_b_screen_dictionary_sub, null, false, VariantBUIKit.PAPER);

        int userCount = engine.userWords().size();
        int blockedCount = engine.blockedWords().size();
        int learnedCount = engine.learnedWords().size();
        addSection(content, R.string.variant_b_task_dictionary_title);
        int tab = Math.max(0, Math.min(2, dictTab));
        VariantBUIKit.Segmented tabs = new VariantBUIKit.Segmented(this,
                new String[]{
                        getString(R.string.variant_b_dict_tab_user, userCount),
                        getString(R.string.variant_b_dict_tab_blocked, blockedCount),
                        getString(R.string.variant_b_dict_tab_learned, learnedCount)},
                tab, index -> {
                    dictTab = index;
                    render();
                });
        content.addView(tabs, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        MaterialCardView inputCard = VariantBUIKit.card(this, VariantBUIKit.CARD,
                VariantBUIKit.LINE, 20f);
        LinearLayout inputCol = VariantBUIKit.column(this);
        inputCol.setPadding(dp(14f), dp(12f), dp(14f), dp(14f));
        final EditText input = new EditText(this);
        input.setBackground(VariantBUIKit.roundedStroke(VariantBUIKit.CARD_SOFT,
                VariantBUIKit.LINE, 1f, 16f, this));
        input.setHint(R.string.variant_b_dict_input_hint);
        input.setHintTextColor(VariantBUIKit.TEXT_FAINT);
        input.setTextColor(VariantBUIKit.INK);
        input.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
        input.setTypeface(VariantBUIKit.medium(this));
        input.setSingleLine(true);
        input.setImeOptions(EditorInfo.IME_ACTION_DONE);
        input.setPadding(dp(14f), dp(13f), dp(14f), dp(13f));
        input.setMinimumHeight(dp(52f));
        input.setText(dictInputText);
        input.setSelection(input.getText().length());
        input.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                dictInputText = s == null ? "" : s.toString();
            }
        });
        inputCol.addView(input, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        input.setOnFocusChangeListener((v, hasFocus) -> {
            if (hasFocus && scrollView != null) {
                scrollView.postDelayed(() -> {
                    if (scrollView != null) {
                        scrollView.smoothScrollTo(0,
                                Math.max(0, offsetInContent(inputCard) - dp(8f)));
                    }
                }, 260L);
            }
        });
        LinearLayout buttons = VariantBUIKit.row(this);
        LinearLayout.LayoutParams btnLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        btnLp.topMargin = dp(10f);
        MaterialButton add = VariantBUIKit.button(this,
                getString(R.string.variant_b_dict_add), VariantBUIKit.CORAL,
                VariantBUIKit.WHITE, 0);
        add.setOnClickListener(v -> {
            String word = input.getText() == null ? "" : input.getText().toString().trim();
            if (word.isEmpty()) {
                toast(getString(R.string.variant_b_dict_empty_input));
                return;
            }
            if (!engine.addWord(word)) {
                toast(getString(R.string.variant_b_dict_failed, word));
                return;
            }
            engine.flushState();
            input.setText("");
            dictInputText = "";
            trace("dictionary.add", "ok=true");
            notifyService();
            toast(getString(R.string.variant_b_dict_added, word));
            root.post(this::render);
        });
        LinearLayout.LayoutParams addLp = new LinearLayout.LayoutParams(0, dp(48f), 1f);
        addLp.rightMargin = dp(8f);
        buttons.addView(add, addLp);
        MaterialButton block = VariantBUIKit.button(this,
                getString(R.string.variant_b_dict_block), VariantBUIKit.CARD,
                VariantBUIKit.INK, VariantBUIKit.LINE_STRONG);
        block.setOnClickListener(v -> {
            String word = input.getText() == null ? "" : input.getText().toString().trim();
            if (word.isEmpty()) {
                toast(getString(R.string.variant_b_dict_empty_input));
                return;
            }
            if (!engine.blockWord(word)) {
                toast(getString(R.string.variant_b_dict_failed, word));
                return;
            }
            engine.flushState();
            input.setText("");
            dictInputText = "";
            trace("dictionary.block", "ok=true");
            notifyService();
            toast(getString(R.string.variant_b_dict_blocked, word));
            root.post(this::render);
        });
        buttons.addView(block, new LinearLayout.LayoutParams(0, dp(48f), 1f));
        inputCol.addView(buttons, btnLp);
        inputCard.addView(inputCol, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, inputCard, 12f);
        anchor("dict:add", inputCard);

        MaterialCardView fullCard = VariantBUIKit.clickableCard(this, VariantBUIKit.CARD,
                VariantBUIKit.LINE, 18f, v -> {
                    trace("dictionary.open_full", "");
                    UiDialogs.showDictionary(this, null);
                });
        LinearLayout fullRow = VariantBUIKit.row(this);
        fullRow.setPadding(dp(14f), dp(12f), dp(12f), dp(12f));
        LinearLayout fullTexts = VariantBUIKit.column(this);
        fullTexts.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        fullTexts.addView(VariantBUIKit.heading(this,
                getString(R.string.variant_b_dict_open_full), 14.5f, VariantBUIKit.INK));
        fullTexts.addView(VariantBUIKit.body(this,
                getString(R.string.variant_b_dict_open_full_sub), 12f, VariantBUIKit.TEXT_MUTED));
        fullRow.addView(fullTexts);
        ImageView fullChev = VariantBUIKit.icon(this, R.drawable.variant_b_ic_chevron,
                VariantBUIKit.TEXT_FAINT, 20);
        fullRow.addView(fullChev, new LinearLayout.LayoutParams(dp(20f), dp(20f)));
        fullCard.addView(fullRow, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, fullCard, 10f);
        anchor("dict:full", fullCard);

        if (tab == 0) {
            addDictionaryList(engine.userWords(), R.string.variant_b_dict_empty_user,
                    R.string.variant_b_dict_remove, word -> {
                        if (engine.removeWord(word)) {
                            engine.flushState();
                            trace("dictionary.remove", "ok=true");
                            notifyService();
                            toast(getString(R.string.variant_b_dict_removed, word));
                            root.post(this::render);
                        }
                    });
        } else if (tab == 1) {
            addDictionaryList(engine.blockedWords(), R.string.variant_b_dict_empty_blocked,
                    R.string.variant_b_dict_unblock, word -> {
                        if (engine.unblockWord(word)) {
                            engine.flushState();
                            trace("dictionary.unblock", "ok=true");
                            notifyService();
                            toast(getString(R.string.variant_b_dict_unblocked, word));
                            root.post(this::render);
                        }
                    });
        } else {
            if (learnedCount > 0) {
                MaterialButton clear = VariantBUIKit.button(this,
                        getString(R.string.variant_b_dict_clear_learned),
                        VariantBUIKit.CARD, VariantBUIKit.INK, VariantBUIKit.LINE_STRONG);
                clear.setOnClickListener(v -> {
                    if (engine.clearLearnedWords()) {
                        engine.flushState();
                        trace("dictionary.clear_learned", "ok=true");
                        notifyService();
                        toast(getString(R.string.variant_b_dict_clear_done));
                        root.post(this::render);
                    }
                });
                LinearLayout.LayoutParams clearLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, dp(48f));
                clearLp.topMargin = dp(12f);
                content.addView(clear, clearLp);
            }
            addDictionaryList(engine.learnedWords(), R.string.variant_b_dict_empty_learned,
                    R.string.variant_b_dict_delete, word -> {
                        if (engine.removeLearnedWord(word)) {
                            engine.flushState();
                            trace("dictionary.remove_learned", "ok=true");
                            notifyService();
                            toast(getString(R.string.variant_b_dict_removed, word));
                            root.post(this::render);
                        }
                    });
        }
        return page;
    }

    private void addDictionaryList(List<String> words, int emptyRes, int actionRes,
            java.util.function.Consumer<String> action) {
        if (words == null || words.isEmpty()) {
            MaterialCardView empty = VariantBUIKit.card(this, VariantBUIKit.CARD_SOFT,
                    VariantBUIKit.LINE, 18f);
            LinearLayout col = VariantBUIKit.column(this);
            col.setPadding(dp(16f), dp(18f), dp(16f), dp(18f));
            TextView text = VariantBUIKit.body(this, getString(emptyRes), 13f,
                    VariantBUIKit.TEXT_MUTED);
            text.setGravity(Gravity.CENTER);
            col.addView(text);
            empty.addView(col, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            addCard(content, empty, 12f);
            return;
        }
        MaterialCardView card = VariantBUIKit.card(this, VariantBUIKit.CARD,
                VariantBUIKit.LINE, 18f);
        LinearLayout col = VariantBUIKit.column(this);
        col.setPadding(dp(6f), dp(4f), dp(6f), dp(4f));
        for (int i = 0; i < words.size(); i++) {
            final String word = words.get(i);
            LinearLayout row = VariantBUIKit.row(this);
            row.setPadding(dp(10f), 0, dp(4f), 0);
            row.setMinimumHeight(dp(52f));
            row.addView(VariantBUIKit.heading(this, word, 15f, VariantBUIKit.INK),
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView actionView = VariantBUIKit.text(this, getString(actionRes), 12.5f,
                    VariantBUIKit.TEAL, VariantBUIKit.bold(this));
            actionView.setGravity(Gravity.CENTER);
            actionView.setMinimumHeight(dp(48f));
            actionView.setPadding(dp(12f), dp(8f), dp(12f), dp(8f));
            actionView.setClickable(true);
            actionView.setFocusable(true);
            actionView.setContentDescription(getString(actionRes) + " " + word);
            actionView.setOnClickListener(v -> action.accept(word));
            row.addView(actionView, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, dp(48f)));
            col.addView(row);
            if (i < words.size() - 1) {
                View div = new View(this);
                div.setBackgroundColor(VariantBUIKit.LINE);
                LinearLayout.LayoutParams divLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, dp(1f));
                divLp.leftMargin = dp(10f);
                divLp.rightMargin = dp(10f);
                col.addView(div, divLp);
            }
        }
        card.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, card, 12f);
    }

    // ---------------------------------------------------------------------
    // QUICK ACTIONS
    // ---------------------------------------------------------------------

    private void ensureQuickState() {
        if (quickStateReady) return;
        List<String> saved = QuickActionsPrefs.load(this);
        quickOrder = new ArrayList<>(saved);
        for (String action : QuickActionsPrefs.ACTIONS) {
            if (!quickOrder.contains(action)) quickOrder.add(action);
        }
        quickEnabled = new HashSet<>(saved);
        quickStateReady = true;
    }

    private void persistQuick(TextView countView) {
        List<String> out = new ArrayList<>();
        for (String action : quickOrder) {
            if (quickEnabled.contains(action)) out.add(action);
        }
        QuickActionsPrefs.save(this, out);
        notifyService();
        trace("quick_actions.change", "enabled=" + out.size());
        if (countView != null) updateQuickCount(countView);
    }

    private void updateQuickCount(TextView countView) {
        int enabled = 0;
        for (String action : quickOrder) if (quickEnabled.contains(action)) enabled++;
        countView.setText(getString(R.string.variant_b_quick_visible, enabled,
                quickOrder.size()));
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

    private LinearLayout buildQuick() {
        LinearLayout page = standardPage(R.string.variant_b_screen_quick_title,
                R.string.variant_b_screen_quick_sub, null, false, VariantBUIKit.PAPER);
        ensureQuickState();
        TextView note = VariantBUIKit.body(this, getString(R.string.variant_b_quick_note),
                13f, VariantBUIKit.TEXT_MUTED);
        content.addView(note);
        final TextView countView = VariantBUIKit.heading(this, "", 15f, VariantBUIKit.INK);
        LinearLayout.LayoutParams countLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        countLp.topMargin = dp(10f);
        countLp.bottomMargin = dp(4f);
        content.addView(countView, countLp);
        updateQuickCount(countView);

        for (int i = 0; i < quickOrder.size(); i++) {
            final int index = i;
            final String action = quickOrder.get(i);
            MaterialCardView card = VariantBUIKit.card(this, VariantBUIKit.CARD,
                    VariantBUIKit.LINE, 18f);
            LinearLayout row = VariantBUIKit.row(this);
            row.setPadding(dp(8f), dp(8f), dp(6f), dp(8f));
            row.setMinimumHeight(dp(68f));
            TextView handle = VariantBUIKit.text(this, "⋮⋮", 15f, VariantBUIKit.TEXT_FAINT,
                    VariantBUIKit.bold(this));
            row.addView(handle, new LinearLayout.LayoutParams(dp(16f),
                    ViewGroup.LayoutParams.WRAP_CONTENT));
            LinearLayout texts = VariantBUIKit.column(this);
            LinearLayout.LayoutParams textLp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            textLp.leftMargin = dp(4f);
            row.addView(texts, textLp);
            texts.addView(VariantBUIKit.heading(this, getString(quickLabelRes(action)),
                    14.5f, VariantBUIKit.INK));
            TextView sub = VariantBUIKit.body(this, getString(quickSubRes(action)),
                    11f, VariantBUIKit.TEXT_MUTED);
            sub.setMaxLines(2);
            sub.setEllipsize(android.text.TextUtils.TruncateAt.END);
            texts.addView(sub);

            FrameLayout up = VariantBUIKit.roundIconButton(this, R.drawable.variant_b_ic_up,
                    VariantBUIKit.CARD, VariantBUIKit.LINE, VariantBUIKit.INK,
                    getString(R.string.variant_b_quick_up), v -> {
                        int at = quickOrder.indexOf(action);
                        if (at > 0) {
                            Collections.swap(quickOrder, at, at - 1);
                            persistQuick(countView);
                            render();
                        }
                    });
            up.setEnabled(index > 0);
            up.setAlpha(index > 0 ? 1f : 0.3f);
            row.addView(up);
            FrameLayout down = VariantBUIKit.roundIconButton(this, R.drawable.variant_b_ic_down,
                    VariantBUIKit.CARD, VariantBUIKit.LINE, VariantBUIKit.INK,
                    getString(R.string.variant_b_quick_down), v -> {
                        int at = quickOrder.indexOf(action);
                        if (at >= 0 && at < quickOrder.size() - 1) {
                            Collections.swap(quickOrder, at, at + 1);
                            persistQuick(countView);
                            render();
                        }
                    });
            down.setEnabled(index < quickOrder.size() - 1);
            down.setAlpha(index < quickOrder.size() - 1 ? 1f : 0.3f);
            row.addView(down);

            MaterialSwitch sw = VariantBUIKit.switchView(this);
            sw.setChecked(quickEnabled.contains(action));
            sw.setContentDescription(getString(R.string.variant_b_quick_show,
                    getString(quickLabelRes(action))));
            sw.setOnCheckedChangeListener((button, checked) -> {
                if (checked) quickEnabled.add(action);
                else quickEnabled.remove(action);
                persistQuick(countView);
            });
            row.addView(sw, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            card.addView(row, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            addCard(content, card, 10f);
        }
        return page;
    }

    // ---------------------------------------------------------------------
    // HELP
    // ---------------------------------------------------------------------

    private LinearLayout buildHelp() {
        LinearLayout page = standardPage(R.string.variant_b_screen_help_title,
                R.string.variant_b_screen_help_sub, null, false, VariantBUIKit.PAPER);
        int[] questions = {R.string.variant_b_help_q1, R.string.variant_b_help_q2,
                R.string.variant_b_help_q3, R.string.variant_b_help_q4,
                R.string.variant_b_help_q5, R.string.variant_b_help_q6,
                R.string.variant_b_help_q7};
        int[] answers = {R.string.variant_b_help_a1, R.string.variant_b_help_a2,
                R.string.variant_b_help_a3, R.string.variant_b_help_a4,
                R.string.variant_b_help_a5, R.string.variant_b_help_a6,
                R.string.variant_b_help_a7};
        addSection(content, R.string.variant_b_task_help_title);
        for (int i = 0; i < questions.length; i++) {
            final String key = "q" + i;
            final String question = getString(questions[i]);
            final MaterialCardView card = VariantBUIKit.card(this, VariantBUIKit.CARD,
                    VariantBUIKit.LINE, 18f);
            card.setClickable(true);
            card.setFocusable(true);
            card.setRippleColor(ColorStateList.valueOf(
                    VariantBUIKit.withAlpha(VariantBUIKit.INK, 0x14)));
            LinearLayout col = VariantBUIKit.column(this);
            col.setPadding(dp(14f), dp(10f), dp(14f), dp(10f));
            LinearLayout head = VariantBUIKit.row(this);
            head.setMinimumHeight(dp(40f));
            head.addView(VariantBUIKit.heading(this, question, 14.5f, VariantBUIKit.INK),
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            final TextView indicator = VariantBUIKit.text(this,
                    Boolean.TRUE.equals(helpOpen.get(key)) ? "▾" : "▸", 17f,
                    VariantBUIKit.TEXT_MUTED, VariantBUIKit.bold(this));
            head.addView(indicator, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            col.addView(head);
            final TextView answer = VariantBUIKit.body(this, getString(answers[i]), 13f,
                    VariantBUIKit.TEXT_MUTED);
            answer.setLineSpacing(0f, 1.18f);
            LinearLayout.LayoutParams answerLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            answerLp.topMargin = dp(6f);
            answer.setVisibility(Boolean.TRUE.equals(helpOpen.get(key))
                    ? View.VISIBLE : View.GONE);
            col.addView(answer, answerLp);
            card.addView(col, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            card.setContentDescription(question);
            card.setOnClickListener(v -> {
                boolean nowOpen = !Boolean.TRUE.equals(helpOpen.get(key));
                helpOpen.put(key, nowOpen);
                answer.setVisibility(nowOpen ? View.VISIBLE : View.GONE);
                indicator.setText(nowOpen ? "▾" : "▸");
            });
            addCard(content, card, 8f);
        }
        addSection(content, R.string.variant_b_help_links_title);
        addNavLink(content, R.string.variant_b_help_link_typing, Screen.TUNING, null);
        addNavLink(content, R.string.variant_b_help_link_appearance, Screen.APPEARANCE, null);
        addNavLink(content, R.string.variant_b_help_link_about, Screen.ABOUT, null);
        return page;
    }

    private void addNavLink(LinearLayout parent, int titleRes, Screen target, String anchorKey) {
        MaterialCardView card = VariantBUIKit.clickableCard(this, VariantBUIKit.CARD,
                VariantBUIKit.LINE, 18f, v -> navigate(target, anchorKey));
        LinearLayout row = VariantBUIKit.row(this);
        row.setPadding(dp(14f), dp(12f), dp(12f), dp(12f));
        row.setMinimumHeight(dp(54f));
        row.addView(VariantBUIKit.heading(this, getString(titleRes), 14.5f,
                VariantBUIKit.INK), new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        ImageView chev = VariantBUIKit.icon(this, R.drawable.variant_b_ic_chevron,
                VariantBUIKit.TEXT_FAINT, 20);
        row.addView(chev, new LinearLayout.LayoutParams(dp(20f), dp(20f)));
        card.addView(row, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(parent, card, 8f);
    }

    // ---------------------------------------------------------------------
    // ABOUT
    // ---------------------------------------------------------------------

    private LinearLayout buildAbout() {
        LinearLayout page = standardPage(R.string.variant_b_screen_about_title,
                R.string.variant_b_screen_about_sub, null, false, VariantBUIKit.PAPER);
        MaterialCardView intro = VariantBUIKit.card(this, VariantBUIKit.INK, 0, 24f);
        LinearLayout introCol = VariantBUIKit.column(this);
        introCol.setPadding(dp(18f), dp(18f), dp(18f), dp(18f));
        LinearLayout brandRow = VariantBUIKit.row(this);
        FrameLayout logo = new FrameLayout(this);
        logo.setBackground(VariantBUIKit.rounded(VariantBUIKit.CORAL, 14f, this));
        logo.addView(VariantBUIKit.heading(this,
                getString(R.string.variant_b_home_logo), 17f, VariantBUIKit.WHITE),
                new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        brandRow.addView(logo, new LinearLayout.LayoutParams(dp(44f), dp(44f)));
        TextView brand = VariantBUIKit.heading(this, "betterkb", 22f, VariantBUIKit.WHITE);
        LinearLayout.LayoutParams brandLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        brandLp.leftMargin = dp(10f);
        brandRow.addView(brand, brandLp);
        introCol.addView(brandRow);
        TextView introText = VariantBUIKit.body(this,
                getString(R.string.variant_b_about_intro), 14f, 0xFFD8CEC1);
        introText.setLineSpacing(0f, 1.18f);
        LinearLayout.LayoutParams introTextLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        introTextLp.topMargin = dp(12f);
        introCol.addView(introText, introTextLp);
        intro.addView(introCol, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, intro, 6f);

        addSection(content, R.string.variant_b_about_feature_local);
        MaterialCardView facts = VariantBUIKit.card(this, VariantBUIKit.CARD,
                VariantBUIKit.LINE, 20f);
        LinearLayout factsCol = VariantBUIKit.column(this);
        factsCol.setPadding(dp(16f), dp(6f), dp(16f), dp(6f));
        String langLabel = "en".equalsIgnoreCase(engine.lang())
                ? getString(R.string.variant_b_lang_en) : getString(R.string.variant_b_lang_ru);
        String[] factKeys = {
                getString(R.string.variant_b_about_fact_version, BuildConfig.VERSION_NAME),
                getString(R.string.variant_b_about_fact_language, langLabel),
                getString(R.string.variant_b_about_fact_themes, engine.themes().size()),
                getString(R.string.variant_b_about_fact_licenses,
                        LicenseCatalog.allDocuments().size())};
        for (int i = 0; i < factKeys.length; i++) {
            TextView row = VariantBUIKit.body(this, factKeys[i], 13.5f, VariantBUIKit.INK);
            row.setPadding(0, dp(11f), 0, dp(11f));
            factsCol.addView(row);
            if (i < factKeys.length - 1) {
                View div = new View(this);
                div.setBackgroundColor(VariantBUIKit.LINE);
                factsCol.addView(div, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, dp(1f)));
            }
        }
        facts.addView(factsCol, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, facts, 0f);

        addSection(content, R.string.variant_b_screen_about_sub);
        addFeatureCard(content, R.string.variant_b_about_feature_local,
                R.string.variant_b_about_feature_local_sub);
        addFeatureCard(content, R.string.variant_b_about_feature_open,
                R.string.variant_b_about_feature_open_sub);
        addFeatureCard(content, R.string.variant_b_about_feature_offline,
                R.string.variant_b_about_feature_offline_sub);

        MaterialButton licenses = VariantBUIKit.button(this,
                getString(R.string.variant_b_about_open_licenses),
                VariantBUIKit.INK, VariantBUIKit.CARD, 0);
        licenses.setOnClickListener(v -> {
            trace("about.licenses.open", "");
            startActivity(new Intent(this, LicenseActivity.class));
        });
        LinearLayout.LayoutParams licLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(50f));
        licLp.topMargin = dp(18f);
        content.addView(licenses, licLp);
        MaterialButton help = VariantBUIKit.button(this,
                getString(R.string.variant_b_about_open_help),
                VariantBUIKit.CARD, VariantBUIKit.INK, VariantBUIKit.LINE_STRONG);
        help.setOnClickListener(v -> navigate(Screen.HELP, null));
        LinearLayout.LayoutParams helpLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(50f));
        helpLp.topMargin = dp(10f);
        content.addView(help, helpLp);
        return page;
    }

    private void addFeatureCard(LinearLayout parent, int titleRes, int subRes) {
        MaterialCardView card = VariantBUIKit.card(this, VariantBUIKit.CARD,
                VariantBUIKit.LINE, 18f);
        LinearLayout col = VariantBUIKit.column(this);
        col.setPadding(dp(16f), dp(12f), dp(16f), dp(12f));
        col.addView(VariantBUIKit.heading(this, getString(titleRes), 14.5f, VariantBUIKit.INK));
        TextView sub = VariantBUIKit.body(this, getString(subRes), 12.5f,
                VariantBUIKit.TEXT_MUTED);
        sub.setLineSpacing(0f, 1.16f);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = dp(3f);
        col.addView(sub, subLp);
        card.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(parent, card, 8f);
    }

    // ---------------------------------------------------------------------
    // DEVELOPER
    // ---------------------------------------------------------------------

    private LinearLayout buildDeveloper() {
        View badge = VariantBUIKit.pill(this, getString(R.string.variant_b_dev_badge),
                VariantBUIKit.AMBER_SOFT, 0xFF7A5410);
        LinearLayout page = standardPage(R.string.variant_b_screen_developer_title,
                R.string.variant_b_screen_developer_sub, badge, false, VariantBUIKit.PAPER);

        LinearLayout intro = VariantBUIKit.column(this);
        intro.setPadding(dp(16f), dp(14f), dp(16f), dp(14f));
        intro.setBackground(VariantBUIKit.dashed(VariantBUIKit.AMBER_SOFT,
                0xFFD7A94A, 1f, 5f, 4f, 18f, this));
        TextView introText = VariantBUIKit.body(this,
                getString(R.string.variant_b_dev_intro), 13.5f, VariantBUIKit.INK);
        introText.setLineSpacing(0f, 1.18f);
        intro.addView(introText);
        addCard(content, intro, 6f);

        addSection(content, R.string.variant_b_dev_profile_section);
        String requested = DataProfile.persistedRequested(this);
        int profileIndex = DataProfile.PRIVATE.equals(requested) ? 1 : 0;
        VariantBUIKit.Segmented profileSeg = new VariantBUIKit.Segmented(this,
                new String[]{getString(R.string.variant_b_dev_profile_public),
                        getString(R.string.variant_b_dev_profile_private)},
                profileIndex, index -> switchProfile(index == 1
                        ? DataProfile.PRIVATE : DataProfile.PUBLIC));
        content.addView(profileSeg, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        anchor("profile", profileSeg);

        DataProfile.Resolution resolution = EngineHolder.activeResolution(this);
        String activeLabel = profileLabel(resolution.active);
        MaterialCardView descCard = VariantBUIKit.card(this, VariantBUIKit.CARD,
                VariantBUIKit.LINE, 18f);
        LinearLayout descCol = VariantBUIKit.column(this);
        descCol.setPadding(dp(16f), dp(12f), dp(16f), dp(12f));
        descCol.addView(VariantBUIKit.body(this, getString(
                resolution.isPrivate() ? R.string.variant_b_dev_profile_private_desc
                        : R.string.variant_b_dev_profile_public_desc), 13f, VariantBUIKit.INK));
        descCol.addView(VariantBUIKit.body(this, profileSummary(resolution), 12f,
                VariantBUIKit.TEXT_MUTED));
        descCard.addView(descCol, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, descCard, 10f);

        addSection(content, R.string.variant_b_dev_diagnostics_section);
        MaterialCardView share = VariantBUIKit.clickableCard(this, VariantBUIKit.INK, 0, 20f,
                v -> VariantBShareSheet.show(this, engine));
        share.setRippleColor(ColorStateList.valueOf(
                VariantBUIKit.withAlpha(VariantBUIKit.CORAL, 0x44)));
        LinearLayout shareRow = VariantBUIKit.row(this);
        shareRow.setPadding(dp(14f), dp(14f), dp(12f), dp(14f));
        shareRow.setMinimumHeight(dp(68f));
        TextView shareIcon = VariantBUIKit.heading(this, "↗", 20f, VariantBUIKit.WHITE);
        shareIcon.setGravity(Gravity.CENTER);
        shareIcon.setBackground(VariantBUIKit.circle(VariantBUIKit.CORAL, 0, 0, this));
        shareRow.addView(shareIcon, new LinearLayout.LayoutParams(dp(44f), dp(44f)));
        LinearLayout shareTexts = VariantBUIKit.column(this);
        LinearLayout.LayoutParams shareTextLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        shareTextLp.leftMargin = dp(12f);
        shareRow.addView(shareTexts, shareTextLp);
        shareTexts.addView(VariantBUIKit.heading(this,
                getString(R.string.variant_b_dev_share_title), 15.5f, VariantBUIKit.WHITE));
        TextView shareSub = VariantBUIKit.body(this,
                getString(R.string.variant_b_dev_share_sub), 12f, VariantBUIKit.INK_MUTED);
        shareSub.setLineSpacing(0f, 1.14f);
        shareTexts.addView(shareSub);
        ImageView shareChev = VariantBUIKit.icon(this, R.drawable.variant_b_ic_chevron,
                VariantBUIKit.WHITE, 20);
        shareRow.addView(shareChev, new LinearLayout.LayoutParams(dp(20f), dp(20f)));
        share.addView(shareRow, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, share, 0f);
        anchor("share_logs", share);

        addSection(content, R.string.variant_b_dev_gestures_title);
        addEngineToggle(content, "record_gestures", R.string.variant_b_dev_record_gestures,
                R.string.variant_b_dev_record_gestures_sub, false, true);
        return page;
    }

    private String profileLabel(String profile) {
        if (DataProfile.PRIVATE.equals(profile)) {
            return getString(R.string.variant_b_dev_profile_private_label);
        }
        return getString(R.string.variant_b_dev_profile_public_label);
    }

    private String sourceLabel(String source) {
        if (DataProfile.SOURCE_PREF.equals(source)) return getString(R.string.variant_b_dev_source_pref);
        if (DataProfile.SOURCE_DEFAULT.equals(source)) return getString(R.string.variant_b_dev_source_default);
        if (DataProfile.SOURCE_INTENT.equals(source)) return getString(R.string.variant_b_dev_source_intent);
        if (DataProfile.SOURCE_ENV.equals(source)) return getString(R.string.variant_b_dev_source_env);
        if (DataProfile.SOURCE_RELEASE.equals(source)) return getString(R.string.variant_b_dev_source_release);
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
            if (e != null && e.isOpen()) engine = e;
            render();
        });
    }
}
