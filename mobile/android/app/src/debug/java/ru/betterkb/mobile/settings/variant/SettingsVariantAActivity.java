package ru.betterkb.mobile.settings.variant;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.media.AudioManager;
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
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.Window;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.AppCompatImageButton;
import androidx.appcompat.widget.AppCompatImageView;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.slider.Slider;
import com.google.android.material.textfield.TextInputLayout;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import ru.betterkb.mobile.BetterKbService;
import ru.betterkb.mobile.BuildConfig;
import ru.betterkb.mobile.LicenseTextActivity;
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
import ru.betterkb.mobile.ui.KeyHints;
import ru.betterkb.mobile.ui.KeySurfaceStyle;
import ru.betterkb.mobile.ui.KeyboardFonts;
import ru.betterkb.mobile.ui.KeyboardSize;
import ru.betterkb.mobile.ui.KeyboardTextSize;
import ru.betterkb.mobile.ui.KeyboardView;

/**
 * Debug-only native Settings redesign variant A ("DeepSeek+").
 *
 * <p>All data comes from the real engine state (theme catalog, keyboard layout,
 * tuning catalog / presets / numeric calibration, sound prefs, dictionary,
 * quick actions, data profile and debug log archive). Nothing here is shipped
 * in release builds.
 */
public class SettingsVariantAActivity extends AppCompatActivity {
    private static final String TAG = "betterkb.variant.a";
    private static final String PREFS = "betterkb_ui";
    private static final String PREF_DICT_TAB = "variant_a_dict_tab";
    private static final String PREF_TEST_TYPED = "variant_a_test_typed";
    private static final String STATE_SCREEN = "variant_a_screen";
    private static final String STATE_STACK = "variant_a_stack";
    private static final String[] SIZE_KEYS = {"S", "M", "L", "XL"};
    private static final int[] SIZE_LABEL_RES = {
            R.string.variant_a_app_size_compact,
            R.string.variant_a_app_size_normal,
            R.string.variant_a_app_size_tall,
            R.string.variant_a_app_size_xl
    };
    private static final int[] SIZE_SHORT_RES = {
            R.string.variant_a_app_size_short_compact,
            R.string.variant_a_app_size_short_normal,
            R.string.variant_a_app_size_short_tall,
            R.string.variant_a_app_size_short_xl
    };

    private static final int GROUP_CORRECTIONS = 0;
    private static final int GROUP_HINTS = 1;
    private static final int GROUP_WORDS = 2;
    private static final int GROUP_GESTURES = 3;

    private static final class ToggleDef {
        final String key;
        final int titleRes;
        final int descRes;
        final int group;

        ToggleDef(String key, int titleRes, int descRes, int group) {
            this.key = key;
            this.titleRes = titleRes;
            this.descRes = descRes;
            this.group = group;
        }
    }

    private static final ToggleDef[] TOGGLES = {
            new ToggleDef("auto_correct", R.string.variant_a_toggle_auto_correct_title,
                    R.string.variant_a_toggle_auto_correct_desc, GROUP_CORRECTIONS),
            new ToggleDef("autocorrect_after_punctuation",
                    R.string.variant_a_toggle_autocorrect_after_punctuation_title,
                    R.string.variant_a_toggle_autocorrect_after_punctuation_desc,
                    GROUP_CORRECTIONS),
            new ToggleDef("smart_space", R.string.variant_a_toggle_smart_space_title,
                    R.string.variant_a_toggle_smart_space_desc, GROUP_CORRECTIONS),
            new ToggleDef("doubleSpaceTapAddsPunctuation",
                    R.string.variant_a_toggle_doubleSpaceTapAddsPunctuation_title,
                    R.string.variant_a_toggle_doubleSpaceTapAddsPunctuation_desc,
                    GROUP_CORRECTIONS),
            new ToggleDef("multipleSpaceTapAddsPunctuation",
                    R.string.variant_a_toggle_multipleSpaceTapAddsPunctuation_title,
                    R.string.variant_a_toggle_multipleSpaceTapAddsPunctuation_desc,
                    GROUP_CORRECTIONS),
            new ToggleDef("backspace_undo_autocorrection",
                    R.string.variant_a_toggle_backspace_undo_autocorrection_title,
                    R.string.variant_a_toggle_backspace_undo_autocorrection_desc,
                    GROUP_CORRECTIONS),
            new ToggleDef("autoCapsBox", R.string.variant_a_toggle_autoCapsBox_title,
                    R.string.variant_a_toggle_autoCapsBox_desc, GROUP_CORRECTIONS),
            new ToggleDef("next_word_predictions",
                    R.string.variant_a_toggle_next_word_predictions_title,
                    R.string.variant_a_toggle_next_word_predictions_desc, GROUP_HINTS),
            new ToggleDef("context_model", R.string.variant_a_toggle_context_model_title,
                    R.string.variant_a_toggle_context_model_desc, GROUP_HINTS),
            new ToggleDef("emoji_suggestions", R.string.variant_a_toggle_emoji_suggestions_title,
                    R.string.variant_a_toggle_emoji_suggestions_desc, GROUP_HINTS),
            new ToggleDef("auto_learn", R.string.variant_a_toggle_auto_learn_title,
                    R.string.variant_a_toggle_auto_learn_desc, GROUP_WORDS),
            new ToggleDef("typo_guard", R.string.variant_a_toggle_typo_guard_title,
                    R.string.variant_a_toggle_typo_guard_desc, GROUP_WORDS),
            new ToggleDef("auto_yo", R.string.variant_a_toggle_auto_yo_title,
                    R.string.variant_a_toggle_auto_yo_desc, GROUP_WORDS),
            new ToggleDef("incognito", R.string.variant_a_toggle_incognito_title,
                    R.string.variant_a_toggle_incognito_desc, GROUP_WORDS),
            new ToggleDef("swipe_typing", R.string.variant_a_toggle_swipe_typing_title,
                    R.string.variant_a_toggle_swipe_typing_desc, GROUP_GESTURES),
            new ToggleDef("swipeLeft", R.string.variant_a_toggle_swipeLeft_title,
                    R.string.variant_a_toggle_swipeLeft_desc, GROUP_GESTURES),
            new ToggleDef("swipeRightToAddSpace",
                    R.string.variant_a_toggle_swipeRightToAddSpace_title,
                    R.string.variant_a_toggle_swipeRightToAddSpace_desc, GROUP_GESTURES),
            new ToggleDef("holdSwipeDelete", R.string.variant_a_toggle_holdSwipeDelete_title,
                    R.string.variant_a_toggle_holdSwipeDelete_desc, GROUP_GESTURES),
            new ToggleDef("slide_modifiers", R.string.variant_a_toggle_slide_modifiers_title,
                    R.string.variant_a_toggle_slide_modifiers_desc, GROUP_GESTURES),
            new ToggleDef("record_gestures", R.string.variant_a_toggle_record_gestures_title,
                    R.string.variant_a_toggle_record_gestures_desc, GROUP_GESTURES)
    };

    private static final class SearchItem {
        final String title;
        final String sub;
        final String screen;
        final int iconRes;
        final String keywords;
        String anchor;
        boolean share;

        SearchItem(String title, String sub, String screen, int iconRes, String keywords) {
            this.title = title;
            this.sub = sub;
            this.screen = screen;
            this.iconRes = iconRes;
            this.keywords = keywords == null ? "" : keywords;
        }

        SearchItem anchor(String value) {
            anchor = value;
            return this;
        }

        SearchItem share(boolean value) {
            share = value;
            return this;
        }
    }

    private static final class StepRefs {
        final LinearLayout row;
        final TextView dot;
        final TextView sub;
        final TextView trailing;

        StepRefs(LinearLayout row, TextView dot, TextView sub, TextView trailing) {
            this.row = row;
            this.dot = dot;
            this.sub = sub;
            this.trailing = trailing;
        }
    }

    private SharedPreferences prefs;
    private FrameLayout host;
    private LinearLayout rootView;
    private Engine engine;
    private boolean engineBound;
    private boolean resumedOnce;
    private String currentScreen = "home";
    private final List<String> backStack = new ArrayList<>();
    private ScrollView activeScroll;
    private final Map<String, Integer> scrollMemory = new HashMap<>();
    private final Map<String, View> anchors = new HashMap<>();
    private String pendingAnchor;
    private boolean pendingShare;
    private SearchItem firstSearchMatch;
    private KeyboardView activeKeyboard;
    private String typingDetailLang;
    private String typingDetailBucket;

    // Appearance screen references, valid only while that screen is attached.
    private KeyboardView appearanceKeyboard;
    private TextView appearanceTyped;
    private LinearLayout appearanceStage;
    private TextView appearanceThemeChip;
    private LinearLayout appearanceThemeStrip;
    private TextView appearanceSizePill;
    private TextView[] appearanceSizeEnds;
    private VariantAUi.SwitchRow appearanceBoxedRow;
    private String appearanceTypedText = "";

    // Live values on the default typing summary card.
    private TextView typingSummaryAuto;
    private TextView typingSummarySwipe;
    private TextView typingSummaryContext;
    private TextView typingSummaryIncognito;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        setContentView(R.layout.variant_a_activity);
        rootView = findViewById(R.id.variant_a_root);
        EdgeToEdge.applyWithIme(this, rootView);
        host = new FrameLayout(this);
        rootView.addView(host, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        if (savedInstanceState != null) {
            String saved = savedInstanceState.getString(STATE_SCREEN, "home");
            currentScreen = saved == null || saved.isEmpty() ? "home" : saved;
            ArrayList<String> stack = savedInstanceState.getStringArrayList(STATE_STACK);
            if (stack != null) {
                backStack.clear();
                backStack.addAll(stack);
            }
        }
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                goBack();
            }
        });
        showLoading();
        if (savedInstanceState == null) DataProfile.applyDebugIntent(this, getIntent());
        EngineHolder.prewarm(this);
        EngineHolder.whenReady(this, e -> {
            if (isFinishing() || isDestroyed()) return;
            if (e != null && e.isOpen()) {
                engine = e;
                engineBound = true;
                renderScreen(currentScreen, false);
            } else {
                showEngineError();
            }
        });
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(STATE_SCREEN, currentScreen);
        outState.putStringArrayList(STATE_STACK, new ArrayList<>(backStack));
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (resumedOnce && engineBound && engine != null && engine.isOpen()
                && "home".equals(currentScreen)) {
            renderScreen("home", true);
        }
        resumedOnce = true;
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (engine != null && engine.isOpen()) engine.flushState();
        BetterKbService.notifySettingsChanged();
    }

    @Override
    protected void onDestroy() {
        releaseActiveKeyboard();
        engine = null;
        super.onDestroy();
    }

    private void applySystemBars() {
        Window window = getWindow();
        if (window == null) return;
        int lightFlags = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
        boolean dark = VariantAUi.DARK;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            WindowInsetsController controller = window.getInsetsController();
            if (controller != null) {
                controller.setSystemBarsAppearance(dark ? 0 : lightFlags, lightFlags);
            }
        } else {
            int flags = window.getDecorView().getSystemUiVisibility();
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                flags = dark ? (flags & ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR)
                        : (flags | View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                flags = dark ? (flags & ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR)
                        : (flags | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
            }
            window.getDecorView().setSystemUiVisibility(flags);
        }
    }

    private Engine.Theme shellTheme() {
        if (engine != null && engine.isOpen() && engine.theme() != null) {
            return engine.theme();
        }
        String saved = prefs != null ? prefs.getString("theme", "") : "";
        boolean night = ThemeResolver.isNightMode(getResources().getConfiguration().uiMode);
        String resolved = ThemeResolver.resolveRequestedKey(saved, night);
        String lower = resolved == null ? "" : resolved.toLowerCase(Locale.ROOT);
        boolean dark = lower.contains("graphite") || lower.contains("amoled")
                || lower.contains("dark") || lower.contains("dracula");
        if (dark) {
            Engine.Theme fallback = fallbackDarkTheme();
            if (lower.contains("amoled")) {
                fallback.bg1 = 0xFF000000;
                fallback.bg2 = 0xFF000000;
                fallback.bg3 = 0xFF000000;
            }
            return fallback;
        }
        return new Engine.Theme();
    }

    private void applyThemePalette() {
        if (engine != null && engine.isOpen() && engine.theme() != null && prefs != null
                && ThemeResolver.isSystem(prefs.getString("theme", ""))) {
            String target = ThemeResolver.resolveSystemKey(ThemeResolver.isNightMode(
                    getResources().getConfiguration().uiMode));
            if (target != null && !target.equals(engine.theme().key)
                    && engine.setTheme(target)) {
                engine.flushState();
                logEvent("ev=variant.a.theme.system_resolved key=" + target,
                        "variant.a.theme.system_resolved");
            }
        }
        VariantAUi.applyTheme(this, shellTheme());
        if (rootView != null) rootView.setBackgroundColor(VariantAUi.PAPER);
        applySystemBars();
    }

    private void showLoading() {
        if (rootView != null) {
            VariantAUi.applyTheme(this, shellTheme());
            rootView.setBackgroundColor(VariantAUi.PAPER);
            applySystemBars();
        }
        if (host == null) return;
        host.removeAllViews();
        TextView loading = VariantAUi.text(this,
                getString(R.string.variant_a_loading), 14f, VariantAUi.MUTED,
                VariantAUi.WEIGHT_MEDIUM);
        loading.setGravity(Gravity.CENTER);
        host.addView(loading, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private void showEngineError() {
        if (host == null) return;
        VariantAUi.applyTheme(this, shellTheme());
        if (rootView != null) rootView.setBackgroundColor(VariantAUi.PAPER);
        applySystemBars();
        host.removeAllViews();
        LinearLayout box = VariantAUi.vertical(this);
        box.setGravity(Gravity.CENTER);
        box.setPadding(VariantAUi.dp(this, 28), VariantAUi.dp(this, 28),
                VariantAUi.dp(this, 28), VariantAUi.dp(this, 28));
        TextView title = VariantAUi.text(this,
                getString(R.string.variant_a_error_title), 20f, VariantAUi.INK,
                VariantAUi.WEIGHT_BOLD);
        title.setGravity(Gravity.CENTER);
        box.addView(title);
        TextView sub = VariantAUi.text(this,
                getString(R.string.variant_a_error_desc), 13f, VariantAUi.MUTED,
                VariantAUi.WEIGHT_REGULAR);
        sub.setGravity(Gravity.CENTER);
        sub.setLineSpacing(0f, 1.25f);
        box.addView(sub, VariantAUi.lpMatchWrap(this, 8));
        VariantATactileButton retry = VariantAUi.inkButton(this,
                getString(R.string.variant_a_error_retry));
        retry.setOnClickListener(v -> recreate());
        LinearLayout.LayoutParams retryLp = VariantAUi.lpMatchWrap(this, 16);
        retryLp.leftMargin = VariantAUi.dp(this, 36);
        retryLp.rightMargin = VariantAUi.dp(this, 36);
        box.addView(retry, retryLp);
        host.addView(box, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private void logEvent(String line, String metric) {
        if (DebugLog.isEnabled()) DebugLog.i(TAG, line);
        if (metric != null && !metric.isEmpty()) DebugMetrics.increment(metric);
    }

    private void navigate(String screen) {
        if (screen == null) return;
        if (currentScreen != null && !currentScreen.equals(screen)) {
            backStack.add(currentScreen);
        }
        logEvent("ev=variant.a.nav screen=" + screen, "variant.a.nav." + screen);
        renderScreen(screen, false);
    }

    private void goBack() {
        if (!backStack.isEmpty()) {
            String prev = backStack.remove(backStack.size() - 1);
            renderScreen(prev, false);
        } else {
            finish();
        }
    }

    private void renderScreen(String screen, boolean preserveScroll) {
        if (screen == null || screen.isEmpty()) screen = "home";
        if (engine == null || !engine.isOpen()) {
            currentScreen = screen;
            showLoading();
            return;
        }
        int oldScroll = -1;
        if (activeScroll != null) {
            if (screen.equals(currentScreen)) {
                oldScroll = activeScroll.getScrollY();
            } else {
                scrollMemory.put(currentScreen, activeScroll.getScrollY());
            }
        }
        releaseActiveKeyboard();
        activeScroll = null;
        anchors.clear();
        typingSummaryAuto = null;
        typingSummarySwipe = null;
        typingSummaryContext = null;
        typingSummaryIncognito = null;
        applyThemePalette();
        host.removeAllViews();
        currentScreen = screen;

        View built;
        switch (screen) {
            case "appearance":
                built = buildAppearance();
                break;
            case "preview":
                built = buildPreview();
                break;
            case "typing":
                built = buildTyping();
                break;
            case "typing_advanced":
                built = buildTypingAdvanced();
                break;
            case "sound":
                built = buildSound();
                break;
            case "language":
                built = buildLanguage();
                break;
            case "dictionary":
                built = buildDictionary();
                break;
            case "quickactions":
                built = buildQuickActions();
                break;
            case "developer":
                built = buildDeveloper();
                break;
            case "help":
                built = buildHelp();
                break;
            case "about":
                built = buildAbout();
                break;
            case "search":
                built = buildSearch();
                break;
            case "home":
            default:
                built = buildHome();
                break;
        }
        host.addView(built, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        if (activeScroll != null) {
            final ScrollView scroll = activeScroll;
            int target = oldScroll >= 0 ? oldScroll
                    : (scrollMemory.containsKey(screen) ? scrollMemory.get(screen) : 0);
            if (target > 0) {
                scroll.post(() -> scroll.scrollTo(0, target));
            }
            if (pendingAnchor != null) {
                final String anchor = pendingAnchor;
                pendingAnchor = null;
                scroll.post(() -> scrollToAnchor(scroll, anchor));
            }
        } else {
            pendingAnchor = null;
        }
        if (pendingShare && "developer".equals(screen)) {
            pendingShare = false;
            final Engine captured = engine;
            host.post(() -> {
                if (engine == captured && !isFinishing() && !isDestroyed()) {
                    VariantAShareSheet.show(SettingsVariantAActivity.this, captured);
                }
            });
        }
    }

    private void releaseActiveKeyboard() {
        if (activeKeyboard != null) {
            activeKeyboard.release();
        }
        activeKeyboard = null;
        appearanceKeyboard = null;
        appearanceTyped = null;
        appearanceStage = null;
        appearanceThemeChip = null;
        appearanceThemeStrip = null;
        appearanceSizePill = null;
        appearanceBoxedRow = null;
        appearanceSizeEnds = null;
        appearanceTypedText = "";
    }

    private int relativeTop(View target, View ancestor) {
        int top = 0;
        View cur = target;
        while (cur != null && cur != ancestor) {
            top += cur.getTop();
            android.view.ViewParent parent = cur.getParent();
            cur = parent instanceof View ? (View) parent : null;
        }
        return top;
    }

    private void scrollToAnchor(ScrollView scroll, String anchor) {
        View target = anchors.get(anchor);
        if (target == null) return;
        int top = relativeTop(target, scroll);
        scroll.smoothScrollTo(0, Math.max(0, top - VariantAUi.dp(this, 92)));
        target.animate().alpha(0.55f).setDuration(120)
                .withEndAction(() -> target.animate().alpha(1f).setDuration(260).start())
                .start();
    }

    private void focusHomeTestInput(ScrollView scroll, EditText input) {
        if (scroll == null || input == null) return;
        input.setFocusableInTouchMode(true);
        input.requestFocus();
        if (input.getText() != null) {
            input.setSelection(0, input.getText().length());
        }
        logEvent("ev=variant.a.onboard.test_focus", "variant.a.onboard.test_focus");
        input.postDelayed(() -> {
            if (input.getWindowToken() == null) return;
            InputMethodManager manager = imm();
            if (manager != null) manager.showSoftInput(input, InputMethodManager.SHOW_IMPLICIT);
        }, 40);
        scroll.postDelayed(() -> {
            if (scroll.getChildCount() == 0) return;
            int top = relativeTop(input, scroll) - VariantAUi.dp(this, 20);
            scroll.smoothScrollTo(0, Math.max(0, top));
            input.requestRectangleOnScreen(new Rect(0, 0, input.getWidth(),
                    input.getHeight()), true);
        }, 320);
    }

    private LinearLayout screenRoot() {
        LinearLayout root = VariantAUi.vertical(this);
        root.setBackgroundColor(VariantAUi.PAPER);
        return root;
    }

    private LinearLayout addScrollContent(LinearLayout root, int topPadDp, int bottomPadDp) {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        LinearLayout content = VariantAUi.vertical(this);
        content.setPadding(VariantAUi.dp(this, 16), VariantAUi.dp(this, topPadDp),
                VariantAUi.dp(this, 16), VariantAUi.dp(this, bottomPadDp));
        scroll.addView(content, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        activeScroll = scroll;
        return content;
    }

    private LinearLayout addTopbar(LinearLayout root, String eyebrow, String title, int accent,
                                   View right) {
        LinearLayout bar = VariantAUi.horizontal(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(VariantAUi.dp(this, 10), VariantAUi.dp(this, 6),
                VariantAUi.dp(this, 14), VariantAUi.dp(this, 6));
        bar.setMinimumHeight(VariantAUi.dp(this, 64));
        bar.addView(VariantAUi.roundIconButton(this, R.drawable.variant_a_ic_back,
                VariantAUi.INK, getString(R.string.variant_a_back), v -> goBack()));
        LinearLayout titles = VariantAUi.vertical(this);
        LinearLayout.LayoutParams titlesLp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        titlesLp.leftMargin = VariantAUi.dp(this, 10);
        titlesLp.rightMargin = VariantAUi.dp(this, 8);
        bar.addView(titles, titlesLp);
        titles.addView(VariantAUi.eyebrow(this, eyebrow, accent));
        TextView titleView = VariantAUi.text(this, title, 22f, VariantAUi.INK,
                VariantAUi.WEIGHT_BOLD);
        titleView.setSingleLine(true);
        titleView.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        titleLp.topMargin = VariantAUi.dp(this, 2);
        titles.addView(titleView, titleLp);
        if (right != null) bar.addView(right);
        root.addView(bar);
        return bar;
    }

    private AudioManager audioManager() {
        return (AudioManager) getSystemService(Context.AUDIO_SERVICE);
    }

    private InputMethodManager imm() {
        return (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
    }

    private boolean isKeyboardEnabled() {
        InputMethodManager manager = imm();
        if (manager == null) return false;
        try {
            List<InputMethodInfo> list = manager.getEnabledInputMethodList();
            if (list == null) return false;
            for (InputMethodInfo info : list) {
                if (info != null && getPackageName().equals(info.getPackageName())) return true;
            }
        } catch (RuntimeException ex) {
            if (DebugLog.isEnabled()) {
                DebugLog.w(TAG, "ev=variant.a.onboard.enabled_check result=error");
            }
        }
        return false;
    }

    private boolean isKeyboardSelected() {
        try {
            String current = Settings.Secure.getString(getContentResolver(),
                    Settings.Secure.DEFAULT_INPUT_METHOD);
            return current != null && current.startsWith(getPackageName() + "/");
        } catch (RuntimeException ex) {
            return false;
        }
    }

    private void openEnableKeyboard() {
        logEvent("ev=variant.a.onboard.enable result=open", "variant.a.onboard.enable");
        try {
            startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS));
        } catch (RuntimeException ex) {
            if (DebugLog.isEnabled()) {
                DebugLog.w(TAG, "ev=variant.a.onboard.enable result=fallback_picker");
            }
            showPicker();
        }
    }

    private void showPicker() {
        logEvent("ev=variant.a.onboard.pick result=open", "variant.a.onboard.pick");
        InputMethodManager manager = imm();
        if (manager != null) {
            try {
                manager.showInputMethodPicker();
            } catch (RuntimeException ex) {
                if (DebugLog.isEnabled()) {
                    DebugLog.w(TAG, "ev=variant.a.onboard.pick result=error");
                }
            }
        }
    }

    private void hideKeyboard(View view) {
        if (view == null) return;
        InputMethodManager manager = imm();
        if (manager != null) {
            manager.hideSoftInputFromWindow(view.getWindowToken(), 0);
        }
    }

    private String str(int res, Object... args) {
        return args == null || args.length == 0 ? getString(res) : getString(res, args);
    }

    private static String pluralRu(int n, String one, String few, String many) {
        int mod100 = Math.abs(n) % 100;
        int mod10 = mod100 % 10;
        if (mod100 > 10 && mod100 < 20) return many;
        if (mod10 > 1 && mod10 < 5) return few;
        if (mod10 == 1) return one;
        return many;
    }

    private static void styleStepIndicator(TextView dot, boolean done, String number) {
        dot.setText(done ? "✓" : number);
        Context c = dot.getContext();
        dot.setBackground(VariantAUi.ovalFill(c, done ? VariantAUi.TEAL : 0x26FFF8EC,
                0, 0f));
        dot.setTextColor(done ? VariantAUi.CREAM : 0xFFD6D0C2);
        dot.setTypeface(VariantAUi.typeface(c, VariantAUi.WEIGHT_BOLD));
        dot.setTextSize(12.5f);
        dot.setGravity(Gravity.CENTER);
        dot.setIncludeFontPadding(false);
    }

    private StepRefs addHeroStep(LinearLayout parent, String number, String title, String sub,
                                 boolean done, String actionLabel, View.OnClickListener click,
                                 boolean isLast) {
        LinearLayout row = VariantAUi.horizontal(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(VariantAUi.dp(this, 54));
        row.setPadding(VariantAUi.dp(this, 10), VariantAUi.dp(this, 8),
                VariantAUi.dp(this, 10), VariantAUi.dp(this, 8));
        Drawable bg = VariantAUi.roundedStroke(this, 0x14FFF8EC, 0x26FFF8EC, 1f, 14f);
        if (click != null) {
            row.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33FFF8EC),
                    bg, null));
            row.setClickable(true);
            row.setFocusable(true);
            row.setOnClickListener(click);
        } else {
            row.setBackground(bg);
        }
        TextView dot = new TextView(this);
        LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(
                VariantAUi.dp(this, 28), VariantAUi.dp(this, 28));
        dotLp.rightMargin = VariantAUi.dp(this, 10);
        row.addView(dot, dotLp);
        styleStepIndicator(dot, done, number);
        LinearLayout copy = VariantAUi.vertical(this);
        copy.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        copy.addView(VariantAUi.text(this, title, 14f, VariantAUi.CREAM,
                VariantAUi.WEIGHT_BOLD));
        TextView subView = VariantAUi.text(this, sub, 11f, 0xFFB9B3A4,
                VariantAUi.WEIGHT_REGULAR);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = VariantAUi.dp(this, 2);
        copy.addView(subView, subLp);
        row.addView(copy);
        TextView trailing = VariantAUi.text(this, "", 10f, 0xFFFFB27A,
                VariantAUi.WEIGHT_BOLD);
        trailing.setTypeface(VariantAUi.mono(), Typeface.BOLD);
        trailing.setLetterSpacing(0.04f);
        trailing.setPadding(VariantAUi.dp(this, 8), 0, 0, 0);
        row.addView(trailing);
        StepRefs refs = new StepRefs(row, dot, subView, trailing);
        updateStepTrailing(refs, done, actionLabel);
        LinearLayout.LayoutParams rowLp = VariantAUi.lpMatchWrap(this, 6);
        parent.addView(row, rowLp);
        return refs;
    }

    private void updateStepTrailing(StepRefs refs, boolean done, String actionLabel) {
        if (done) {
            refs.trailing.setText(R.string.variant_a_home_step_done);
            refs.trailing.setTextColor(0xFF7EE2B8);
            refs.trailing.setVisibility(View.VISIBLE);
        } else if (actionLabel != null && !actionLabel.isEmpty()) {
            refs.trailing.setText(actionLabel);
            refs.trailing.setTextColor(0xFFFFB27A);
            refs.trailing.setVisibility(View.VISIBLE);
        } else {
            refs.trailing.setVisibility(View.GONE);
        }
    }

    private FrameLayout buildHeroArt() {
        FrameLayout art = new FrameLayout(this);
        TextView dash = VariantAUi.text(this, "—", 10f, VariantAUi.CREAM,
                VariantAUi.WEIGHT_BOLD);
        dash.setGravity(Gravity.CENTER);
        dash.setBackground(VariantAUi.roundedDashed(this, 0x14FFF8EC, 0x66FFF8EC,
                1.2f, 3f, 2f, 5f));
        dash.setRotation(10f);
        FrameLayout.LayoutParams dashLp = new FrameLayout.LayoutParams(
                VariantAUi.dp(this, 28), VariantAUi.dp(this, 22));
        dashLp.leftMargin = VariantAUi.dp(this, 18);
        dashLp.topMargin = VariantAUi.dp(this, 0);
        art.addView(dash, dashLp);

        TextView keyP = VariantAUi.text(this, "п", 24f, VariantAUi.INK_FIXED_DARK,
                VariantAUi.WEIGHT_BOLD);
        keyP.setGravity(Gravity.CENTER);
        keyP.setBackground(VariantAUi.shadowFace(this, VariantAUi.CREAM, 0xFF594F3F,
                true, 10f, 0, 0f));
        keyP.setRotation(7f);
        FrameLayout.LayoutParams pLp = new FrameLayout.LayoutParams(
                VariantAUi.dp(this, 46), VariantAUi.dp(this, 40));
        pLp.leftMargin = VariantAUi.dp(this, 42);
        pLp.topMargin = VariantAUi.dp(this, 10);
        art.addView(keyP, pLp);

        TextView keyE = VariantAUi.text(this, "е", 22f, VariantAUi.CREAM,
                VariantAUi.WEIGHT_BOLD);
        keyE.setGravity(Gravity.CENTER);
        keyE.setBackground(VariantAUi.shadowFace(this, VariantAUi.TEAL, 0xFF083F37,
                true, 10f, 0, 0f));
        keyE.setRotation(-9f);
        FrameLayout.LayoutParams eLp = new FrameLayout.LayoutParams(
                VariantAUi.dp(this, 38), VariantAUi.dp(this, 36));
        eLp.leftMargin = VariantAUi.dp(this, 8);
        eLp.topMargin = VariantAUi.dp(this, 36);
        art.addView(keyE, eLp);

        TextView keyEnter = VariantAUi.text(this, "↵", 21f, VariantAUi.CREAM,
                VariantAUi.WEIGHT_BOLD);
        keyEnter.setGravity(Gravity.CENTER);
        keyEnter.setBackground(VariantAUi.shadowFace(this, VariantAUi.ORANGE, 0xFF7A2A10,
                true, 10f, 0, 0f));
        keyEnter.setRotation(6f);
        FrameLayout.LayoutParams enterLp = new FrameLayout.LayoutParams(
                VariantAUi.dp(this, 44), VariantAUi.dp(this, 36));
        enterLp.leftMargin = VariantAUi.dp(this, 48);
        enterLp.topMargin = VariantAUi.dp(this, 50);
        art.addView(keyEnter, enterLp);

        art.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return art;
    }

    private View buildHome() {
        LinearLayout root = screenRoot();
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        LinearLayout content = VariantAUi.vertical(this);
        content.setPadding(VariantAUi.dp(this, 16), VariantAUi.dp(this, 10),
                VariantAUi.dp(this, 16), VariantAUi.dp(this, 30));
        scroll.addView(content, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        activeScroll = scroll;

        // Brand header.
        LinearLayout head = VariantAUi.horizontal(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView brandKey = VariantAUi.text(this, "b", 25f, VariantAUi.CREAM,
                VariantAUi.WEIGHT_BOLD);
        brandKey.setGravity(Gravity.CENTER);
        brandKey.setBackground(VariantAUi.shadowFace(this, VariantAUi.STRONG, 0xFFA69D8A,
                true, 11f, 0, 0f));
        LinearLayout.LayoutParams brandKeyLp = new LinearLayout.LayoutParams(
                VariantAUi.dp(this, 40), VariantAUi.dp(this, 42));
        head.addView(brandKey, brandKeyLp);
        LinearLayout brandCopy = VariantAUi.vertical(this);
        LinearLayout.LayoutParams brandCopyLp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        brandCopyLp.leftMargin = VariantAUi.dp(this, 10);
        head.addView(brandCopy, brandCopyLp);
        brandCopy.addView(VariantAUi.text(this, getString(R.string.app_name), 18f,
                VariantAUi.INK, VariantAUi.WEIGHT_BOLD));
        TextView brandSub = VariantAUi.eyebrow(this,
                getString(R.string.variant_a_home_subtitle), VariantAUi.MUTED);
        LinearLayout.LayoutParams brandSubLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        brandSubLp.topMargin = VariantAUi.dp(this, 4);
        brandCopy.addView(brandSub, brandSubLp);
        content.addView(head, VariantAUi.lpMatchWrap(this, 0));

        // Single native search field, wired to the fullscreen search screen.
        VariantAUi.InputBox searchBox = VariantAUi.input(this,
                getString(R.string.variant_a_home_search_hint),
                InputType.TYPE_CLASS_TEXT, EditorInfo.IME_ACTION_SEARCH,
                VariantAUi.TEAL, R.drawable.variant_a_ic_search, true);
        searchBox.box.setFocusable(false);
        searchBox.box.setClickable(true);
        searchBox.box.setContentDescription(getString(R.string.variant_a_home_search_cd));
        searchBox.edit.setFocusable(false);
        searchBox.edit.setClickable(true);
        searchBox.edit.setCursorVisible(false);
        searchBox.edit.setContentDescription(getString(R.string.variant_a_home_search_cd));
        View.OnClickListener openSearchClick = v -> openSearch();
        searchBox.box.setOnClickListener(openSearchClick);
        searchBox.edit.setOnClickListener(openSearchClick);
        LinearLayout.LayoutParams searchLp = VariantAUi.lpMatchWrap(this, 12);
        searchLp.bottomMargin = VariantAUi.dp(this, 12);
        content.addView(searchBox.box, searchLp);

        // Hero with real onboarding checklist.
        boolean enabled = isKeyboardEnabled();
        boolean selected = isKeyboardSelected();
        boolean testDone = prefs.getBoolean(PREF_TEST_TYPED, false);
        LinearLayout hero = VariantAUi.vertical(this);
        hero.setBackground(VariantAUi.shadowCardBackground(this, VariantAUi.STRONG,
                0xFF6E6656, 26f, 4f, 0, 0f));
        hero.setPadding(VariantAUi.dp(this, 17), VariantAUi.dp(this, 17),
                VariantAUi.dp(this, 17), VariantAUi.dp(this, 20));
        LinearLayout.LayoutParams heroLp = VariantAUi.lpMatchWrap(this, 0);
        content.addView(hero, heroLp);

        LinearLayout heroTop = VariantAUi.horizontal(this);
        LinearLayout heroCopy = VariantAUi.vertical(this);
        heroCopy.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout statusRow = VariantAUi.horizontal(this);
        statusRow.setGravity(Gravity.CENTER_VERTICAL);
        View statusDot = new View(this);
        statusDot.setBackground(VariantAUi.ovalFill(this,
                selected ? 0xFF4ADE80 : (enabled ? 0xFFFFB27A : 0xFF8B867A), 0, 0f));
        LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(
                VariantAUi.dp(this, 7), VariantAUi.dp(this, 7));
        dotLp.rightMargin = VariantAUi.dp(this, 6);
        statusRow.addView(statusDot, dotLp);
        statusRow.addView(VariantAUi.eyebrow(this, getString(selected
                ? R.string.variant_a_home_status_ready
                : enabled ? R.string.variant_a_home_status_enabled
                : R.string.variant_a_home_status_disabled), 0xFFD6D0C2));
        heroCopy.addView(statusRow);

        String first = getString(selected ? R.string.variant_a_home_title_ready_a
                : enabled ? R.string.variant_a_home_title_enabled_a
                : R.string.variant_a_home_title_disabled_a);
        String second = getString(selected ? R.string.variant_a_home_title_ready_b
                : enabled ? R.string.variant_a_home_title_enabled_b
                : R.string.variant_a_home_title_disabled_b);
        SpannableString titleSpan = new SpannableString(first + " " + second);
        titleSpan.setSpan(new ForegroundColorSpan(0xFFFFB27A), first.length() + 1,
                titleSpan.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        TextView heroTitle = VariantAUi.text(this, titleSpan, 31f, VariantAUi.CREAM,
                VariantAUi.WEIGHT_BOLD);
        heroTitle.setLineSpacing(0f, 0.94f);
        LinearLayout.LayoutParams heroTitleLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        heroTitleLp.topMargin = VariantAUi.dp(this, 8);
        heroCopy.addView(heroTitle, heroTitleLp);

        String subText = selected
                ? str(R.string.variant_a_home_sub_ready, "RU / EN")
                : getString(enabled ? R.string.variant_a_home_sub_enabled
                : R.string.variant_a_home_sub_disabled);
        TextView heroSub = VariantAUi.text(this, subText, 12f, 0xFFC8C2B4,
                VariantAUi.WEIGHT_REGULAR);
        heroSub.setLineSpacing(0f, 1.2f);
        LinearLayout.LayoutParams heroSubLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        heroSubLp.topMargin = VariantAUi.dp(this, 8);
        heroCopy.addView(heroSub, heroSubLp);
        heroTop.addView(heroCopy);

        FrameLayout art = buildHeroArt();
        LinearLayout.LayoutParams artLp = new LinearLayout.LayoutParams(
                VariantAUi.dp(this, 96), VariantAUi.dp(this, 86));
        heroTop.addView(art, artLp);
        hero.addView(heroTop, VariantAUi.lpMatchWrap(this, 0));

        LinearLayout steps = VariantAUi.vertical(this);
        LinearLayout.LayoutParams stepsLp = VariantAUi.lpMatchWrap(this, 6);
        hero.addView(steps, stepsLp);

        final StepRefs step1 = addHeroStep(steps, "1",
                getString(R.string.variant_a_home_step1_title),
                getString(R.string.variant_a_home_step1_sub), enabled,
                getString(R.string.variant_a_home_step1_action),
                v -> openEnableKeyboard(), false);
        final StepRefs step2 = addHeroStep(steps, "2",
                getString(R.string.variant_a_home_step2_title),
                getString(R.string.variant_a_home_step2_sub), selected,
                getString(R.string.variant_a_home_step2_action),
                v -> showPicker(), false);
        final EditText[] testInputRef = {null};
        final StepRefs step3 = addHeroStep(steps, "3",
                getString(R.string.variant_a_home_step3_title),
                getString(testDone ? R.string.variant_a_home_step3_done
                        : R.string.variant_a_home_step3_sub), testDone,
                getString(R.string.variant_a_home_step3_action),
                v -> focusHomeTestInput(scroll, testInputRef[0]), true);

        VariantAUi.InputBox testBox = VariantAUi.input(this,
                getString(R.string.variant_a_home_test_hint),
                InputType.TYPE_CLASS_TEXT
                        | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                        | InputType.TYPE_TEXT_FLAG_AUTO_CORRECT,
                EditorInfo.IME_ACTION_DONE, VariantAUi.TEAL, 0, false);
        EditText testInput = testBox.edit;
        testInputRef[0] = testInput;
        testInput.setTextSize(16f);
        testInput.setTypeface(VariantAUi.typeface(this, VariantAUi.WEIGHT_MEDIUM));
        testInput.setMinHeight(VariantAUi.dp(this, 48));
        testInput.setMaxLines(3);
        testInput.setShowSoftInputOnFocus(true);
        final boolean[] testLogged = {false};
        testInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                boolean hasText = s != null && !s.toString().trim().isEmpty();
                boolean doneNow = hasText || prefs.getBoolean(PREF_TEST_TYPED, false);
                if (hasText && !prefs.getBoolean(PREF_TEST_TYPED, false)) {
                    prefs.edit().putBoolean(PREF_TEST_TYPED, true).apply();
                }
                styleStepIndicator(step3.dot, doneNow, "3");
                step3.sub.setText(getString(doneNow
                        ? R.string.variant_a_home_step3_done
                        : R.string.variant_a_home_step3_sub));
                updateStepTrailing(step3, doneNow, null);
                if (hasText && !testLogged[0]) {
                    testLogged[0] = true;
                    logEvent("ev=variant.a.onboard.test has_text=true",
                            "variant.a.onboard.test");
                }
            }
        });
        LinearLayout.LayoutParams testLp = VariantAUi.lpMatchWrap(this, 8);
        steps.addView(testBox.box, testLp);
        TextView testNote = VariantAUi.text(this,
                getString(R.string.variant_a_home_test_note), 11f, 0xFFB9B3A4,
                VariantAUi.WEIGHT_REGULAR);
        testNote.setLineSpacing(0f, 1.2f);
        LinearLayout.LayoutParams noteLp = VariantAUi.lpMatchWrap(this, 8);
        steps.addView(testNote, noteLp);

        // Section header.
        LinearLayout sectionHead = VariantAUi.sectionHeader(this,
                getString(R.string.variant_a_home_section_what),
                getString(R.string.variant_a_home_section_count));
        LinearLayout.LayoutParams sectionLp = VariantAUi.lpMatchWrap(this, 18);
        sectionLp.bottomMargin = VariantAUi.dp(this, 10);
        content.addView(sectionHead, sectionLp);

        // Look tile.
        Engine.Theme currentTheme = engine.theme();
        int sizeIdx = sizeIndexFor(KeyboardSize.normalize(prefs.getString("keyboard_size", "M")));
        boolean transparent = prefs.getBoolean(KeySurfaceStyle.PREFS_KEY, false);
        String lookSummary = str(R.string.variant_a_home_look_summary,
                currentThemeDisplayName(), getString(SIZE_SHORT_RES[sizeIdx]),
                transparent ? getString(R.string.variant_a_home_look_transparent) : "");
        LinearLayout lookTile = VariantAUi.horizontal(this);
        lookTile.setGravity(Gravity.CENTER_VERTICAL);
        lookTile.setBackground(VariantAUi.shadowCardBackground(this, VariantAUi.TEAL_SOFT,
                0xFFB5D6CD, 22f, 3f, 0x440E7A6A, 1.2f));
        lookTile.setPadding(VariantAUi.dp(this, 14), VariantAUi.dp(this, 14),
                VariantAUi.dp(this, 12), VariantAUi.dp(this, 17));
        lookTile.setClickable(true);
        lookTile.setFocusable(true);
        lookTile.setOnClickListener(v -> navigate("appearance"));
        LinearLayout lookCopy = VariantAUi.vertical(this);
        lookCopy.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView lookTag = VariantAUi.badge(this,
                getString(R.string.variant_a_home_tile_look_tag), VariantAUi.TEAL_SOFT,
                VariantAUi.TEAL, 9f);
        lookTag.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        lookCopy.addView(lookTag);
        TextView lookTitle = VariantAUi.text(this,
                getString(R.string.variant_a_home_tile_look_title), 19f,
                VariantAUi.INK, VariantAUi.WEIGHT_BOLD);
        lookTitle.setMaxLines(2);
        lookCopy.addView(lookTitle, VariantAUi.lpMatchWrap(this, 8));
        lookCopy.addView(VariantAUi.text(this, lookSummary, 12f, VariantAUi.INK2,
                VariantAUi.WEIGHT_REGULAR), VariantAUi.lpMatchWrap(this, 6));
        LinearLayout lookGo = VariantAUi.horizontal(this);
        lookGo.setGravity(Gravity.CENTER_VERTICAL);
        lookGo.addView(VariantAUi.text(this,
                getString(R.string.variant_a_home_tile_look_go), 11.5f,
                VariantAUi.INK, VariantAUi.WEIGHT_BOLD));
        AppCompatImageView lookArrow = VariantAUi.icon(this,
                R.drawable.variant_a_ic_arrow, VariantAUi.INK, 15);
        LinearLayout.LayoutParams lookArrowLp = new LinearLayout.LayoutParams(
                VariantAUi.dp(this, 15), VariantAUi.dp(this, 15));
        lookArrowLp.leftMargin = VariantAUi.dp(this, 5);
        lookGo.addView(lookArrow, lookArrowLp);
        lookCopy.addView(lookGo, VariantAUi.lpMatchWrap(this, 12));
        lookTile.addView(lookCopy);
        FrameLayout miniFrame = new FrameLayout(this);
        miniFrame.setBackground(VariantAUi.shadowCardBackground(this, VariantAUi.PAPER3,
                0xFFCBD9D4, 14f, 2f, 0, 0f));
        LinearLayout.LayoutParams miniFrameLp = new LinearLayout.LayoutParams(
                VariantAUi.dp(this, 106), VariantAUi.dp(this, 78));
        miniFrameLp.leftMargin = VariantAUi.dp(this, 6);
        VariantAMiniKeyboardView mini = new VariantAMiniKeyboardView(this);
        mini.setLayout(engine.layout());
        mini.setTheme(currentTheme);
        mini.setDrawLabels(false);
        FrameLayout.LayoutParams miniLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        miniLp.setMargins(VariantAUi.dp(this, 6), VariantAUi.dp(this, 6),
                VariantAUi.dp(this, 6), VariantAUi.dp(this, 8));
        miniFrame.addView(mini, miniLp);
        lookTile.addView(miniFrame, miniFrameLp);
        content.addView(lookTile, VariantAUi.lpMatchWrap(this, 0));

        // Typing + sound tiles.
        LinearLayout tileRow = VariantAUi.horizontal(this);
        LinearLayout.LayoutParams tileRowLp = VariantAUi.lpMatchWrap(this, 10);
        content.addView(tileRow, tileRowLp);
        String profileId = tuningProfile();
        String profileLabel = profileName(profileId);
        LinearLayout typingTile = VariantAUi.vertical(this);
        typingTile.setBackground(VariantAUi.shadowCardBackground(this, VariantAUi.ORANGE_SOFT,
                0xFFDFC3B5, 20f, 3f, 0x55D94C20, 1.2f));
        typingTile.setPadding(VariantAUi.dp(this, 12), VariantAUi.dp(this, 12),
                VariantAUi.dp(this, 12), VariantAUi.dp(this, 15));
        typingTile.setMinimumHeight(VariantAUi.dp(this, 196));
        typingTile.setClickable(true);
        typingTile.setFocusable(true);
        typingTile.setOnClickListener(v -> navigate("typing"));
        typingTile.addView(VariantAUi.badge(this,
                getString(R.string.variant_a_home_tile_typing_tag), VariantAUi.ORANGE_SOFT,
                VariantAUi.ORANGE_DEEP, 9f));
        TextView typingTitle = VariantAUi.text(this,
                getString(R.string.variant_a_home_tile_typing_title), 17f,
                VariantAUi.INK, VariantAUi.WEIGHT_BOLD);
        typingTitle.setMaxLines(2);
        typingTile.addView(typingTitle, VariantAUi.lpMatchWrap(this, 8));
        LinearLayout sample = VariantAUi.horizontal(this);
        sample.setGravity(Gravity.CENTER_VERTICAL);
        sample.setBackground(VariantAUi.roundedStroke(this, VariantAUi.PAPER3,
                VariantAUi.LINE, 1f, 12f));
        sample.setPadding(VariantAUi.dp(this, 8), VariantAUi.dp(this, 7),
                VariantAUi.dp(this, 8), VariantAUi.dp(this, 7));
        TextView sampleText = VariantAUi.text(this,
                getString(R.string.variant_a_typing_home_sample), 11.5f,
                VariantAUi.INK2, VariantAUi.WEIGHT_MEDIUM);
        sampleText.setLineSpacing(0f, 1.15f);
        sampleText.setMaxLines(2);
        sample.addView(sampleText);
        typingTile.addView(sample, VariantAUi.lpMatchWrap(this, 10));
        typingTile.addView(VariantAUi.text(this, profileLabel, 11.5f,
                VariantAUi.INK2, VariantAUi.WEIGHT_MEDIUM), VariantAUi.lpMatchWrap(this, 8));
        typingTile.addView(VariantAUi.text(this,
                getString(R.string.variant_a_home_tile_typing_go) + " →", 11.5f,
                VariantAUi.INK, VariantAUi.WEIGHT_BOLD), VariantAUi.lpMatchWrap(this, 10));
        LinearLayout.LayoutParams leftTileLp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        leftTileLp.rightMargin = VariantAUi.dp(this, 5);
        tileRow.addView(typingTile, leftTileLp);

        boolean soundOn = prefs.getBoolean("sound", true);
        int volume = Math.max(0, Math.min(100, prefs.getInt("sound_volume", 60)));
        boolean vibrateOn = prefs.getBoolean("vibrate", true);
        boolean hapticOn = Boolean.TRUE.equals(engine.settings().get("flag_haptic_ticks"));
        int hapticDuration = HapticSettings.clampDuration(prefs.getInt(
                HapticSettings.DURATION_KEY, HapticSettings.DEFAULT_DURATION_MS));
        LinearLayout soundTile = VariantAUi.vertical(this);
        soundTile.setBackground(VariantAUi.shadowCardBackground(this, VariantAUi.BLUE_SOFT,
                0xFFBEC8E5, 20f, 3f, 0x552C56C9, 1.2f));
        soundTile.setPadding(VariantAUi.dp(this, 12), VariantAUi.dp(this, 12),
                VariantAUi.dp(this, 12), VariantAUi.dp(this, 15));
        soundTile.setMinimumHeight(VariantAUi.dp(this, 196));
        soundTile.setClickable(true);
        soundTile.setFocusable(true);
        soundTile.setOnClickListener(v -> navigate("sound"));
        soundTile.addView(VariantAUi.badge(this,
                getString(R.string.variant_a_home_tile_sound_tag), VariantAUi.BLUE_SOFT,
                VariantAUi.BLUE, 9f));
        TextView soundTitle = VariantAUi.text(this,
                getString(R.string.variant_a_home_tile_sound_title), 17f,
                VariantAUi.INK, VariantAUi.WEIGHT_BOLD);
        soundTitle.setMaxLines(2);
        soundTile.addView(soundTitle, VariantAUi.lpMatchWrap(this, 8));
        LinearLayout eq = VariantAUi.horizontal(this);
        eq.setGravity(Gravity.BOTTOM);
        eq.setMinimumHeight(VariantAUi.dp(this, 34));
        float[] barBase = {0.5f, 0.72f, 0.95f, 0.62f, 0.82f, 1f, 0.56f, 0.78f, 0.9f,
                0.66f, 0.8f, 0.52f};
        for (float base : barBase) {
            View bar = new View(this);
            int h = Math.max(8, Math.round(base * (soundOn ? Math.max(18, volume) / 100f
                    : 0.22f) * 32f));
            LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(
                    VariantAUi.dp(this, 4), VariantAUi.dp(this, h));
            barLp.rightMargin = VariantAUi.dp(this, 2);
            bar.setBackground(VariantAUi.rounded(this,
                    soundOn ? VariantAUi.BLUE : VariantAUi.withAlpha(VariantAUi.BLUE, 0x55), 2f));
            eq.addView(bar, barLp);
        }
        soundTile.addView(eq, VariantAUi.lpMatchWrap(this, 10));
        String soundSummary;
        if (soundOn) {
            String vib = vibrateOn
                    ? (hapticOn ? str(R.string.variant_a_home_sound_haptic, hapticDuration)
                    : getString(R.string.variant_a_home_sound_vib_on))
                    : getString(R.string.variant_a_home_sound_no_vib);
            soundSummary = str(R.string.variant_a_home_sound_full, volume, vib);
        } else {
            String vib = vibrateOn
                    ? getString(R.string.variant_a_home_sound_vib_on)
                    : getString(R.string.variant_a_home_sound_no_vib);
            soundSummary = str(R.string.variant_a_home_sound_no_sound, vib);
        }
        soundTile.addView(VariantAUi.text(this, soundSummary, 11f, VariantAUi.INK2,
                VariantAUi.WEIGHT_MEDIUM), VariantAUi.lpMatchWrap(this, 8));
        soundTile.addView(VariantAUi.text(this,
                getString(R.string.variant_a_home_tile_sound_go) + " →", 11.5f,
                VariantAUi.INK, VariantAUi.WEIGHT_BOLD), VariantAUi.lpMatchWrap(this, 10));
        LinearLayout.LayoutParams rightTileLp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        rightTileLp.leftMargin = VariantAUi.dp(this, 5);
        tileRow.addView(soundTile, rightTileLp);

        // Menu group.
        LinearLayout menu = VariantAUi.vertical(this);
        menu.setBackground(VariantAUi.roundedStroke(this, VariantAUi.PAPER3,
                VariantAUi.LINE, 1f, 20f));
        menu.setPadding(VariantAUi.dp(this, 4), VariantAUi.dp(this, 2),
                VariantAUi.dp(this, 4), VariantAUi.dp(this, 2));
        LinearLayout.LayoutParams menuLp = VariantAUi.lpMatchWrap(this, 12);
        content.addView(menu, menuLp);
        int dictCount = engine.userWords().size();
        int blockedCount = engine.blockedWords().size();
        addMenuRow(menu, R.drawable.variant_a_ic_globe, VariantAUi.PINK_SOFT,
                VariantAUi.PINK, getString(R.string.variant_a_home_lang_title),
                homeLanguageSummary(), true, v -> navigate("language"));
        addMenuRow(menu, R.drawable.variant_a_ic_book, VariantAUi.OLIVE_SOFT,
                VariantAUi.OLIVE, getString(R.string.variant_a_home_dict_title),
                str(R.string.variant_a_home_dict_summary, dictCount, blockedCount),
                true, v -> navigate("dictionary"));
        addMenuRow(menu, R.drawable.variant_a_ic_bolt, VariantAUi.BROWN_SOFT,
                VariantAUi.BROWN, getString(R.string.variant_a_home_quick_title),
                quickActionsSummary(), false, v -> navigate("quickactions"));

        // Quiet links.
        LinearLayout links = VariantAUi.horizontal(this);
        links.setGravity(Gravity.CENTER);
        TextView helpLink = quietLink(getString(R.string.variant_a_home_help),
                v -> navigate("help"));
        links.addView(helpLink);
        TextView dot = VariantAUi.text(this, "·", 13f, VariantAUi.MUTED,
                VariantAUi.WEIGHT_MEDIUM);
        dot.setPadding(VariantAUi.dp(this, 2), 0, VariantAUi.dp(this, 2), 0);
        links.addView(dot);
        links.addView(quietLink(getString(R.string.variant_a_home_about),
                v -> navigate("about")));
        content.addView(links, VariantAUi.lpMatchWrap(this, 8));

        // Developer link.
        LinearLayout dev = VariantAUi.horizontal(this);
        dev.setGravity(Gravity.CENTER_VERTICAL);
        dev.setMinimumHeight(VariantAUi.dp(this, 56));
        dev.setPadding(VariantAUi.dp(this, 12), VariantAUi.dp(this, 10),
                VariantAUi.dp(this, 12), VariantAUi.dp(this, 10));
        dev.setBackground(VariantAUi.ripple(this, VariantAUi.PAPER3,
                VariantAUi.LINE_STRONG, 1.2f, 18f, 0x1A171712));
        dev.setClickable(true);
        dev.setFocusable(true);
        dev.setOnClickListener(v -> navigate("developer"));
        AppCompatImageView devIcon = VariantAUi.icon(this,
                R.drawable.variant_a_ic_terminal, VariantAUi.MUTED, 20);
        LinearLayout.LayoutParams devIconLp = new LinearLayout.LayoutParams(
                VariantAUi.dp(this, 20), VariantAUi.dp(this, 20));
        devIconLp.rightMargin = VariantAUi.dp(this, 10);
        dev.addView(devIcon, devIconLp);
        LinearLayout devCopy = VariantAUi.vertical(this);
        devCopy.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        devCopy.addView(VariantAUi.text(this, getString(R.string.variant_a_home_dev),
                14f, VariantAUi.INK, VariantAUi.WEIGHT_BOLD));
        devCopy.addView(VariantAUi.text(this,
                getString(R.string.variant_a_home_dev_sub), 11f, VariantAUi.MUTED,
                VariantAUi.WEIGHT_REGULAR), VariantAUi.lpMatchWrap(this, 2));
        dev.addView(devCopy);
        TextView devBadge = VariantAUi.badge(this,
                getString(R.string.variant_a_home_dev_badge), VariantAUi.STRONG,
                VariantAUi.CREAM, 9f);
        dev.addView(devBadge);
        content.addView(dev, VariantAUi.lpMatchWrap(this, 14));

        return root;
    }

    private TextView quietLink(String text, View.OnClickListener click) {
        TextView tv = VariantAUi.text(this, text, 13f, VariantAUi.INK2,
                VariantAUi.WEIGHT_MEDIUM);
        tv.setMinHeight(VariantAUi.dp(this, 48));
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(VariantAUi.dp(this, 8), VariantAUi.dp(this, 10),
                VariantAUi.dp(this, 8), VariantAUi.dp(this, 10));
        tv.setClickable(true);
        tv.setFocusable(true);
        tv.setBackground(VariantAUi.ripple(this, Color.TRANSPARENT, 0, 0f, 12f,
                0x1A171712));
        tv.setOnClickListener(click);
        return tv;
    }

    private LinearLayout addMenuRow(LinearLayout parent, int iconRes, int iconBg, int accent,
                                    String title, String sub, boolean divider,
                                    View.OnClickListener click) {
        LinearLayout row = VariantAUi.horizontal(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(VariantAUi.dp(this, 64));
        row.setPadding(VariantAUi.dp(this, 10), VariantAUi.dp(this, 10),
                VariantAUi.dp(this, 10), VariantAUi.dp(this, 10));
        row.setClickable(true);
        row.setFocusable(true);
        row.setBackground(VariantAUi.ripple(this, Color.TRANSPARENT, 0, 0f, 14f,
                0x1A171712));
        row.setOnClickListener(click);
        FrameLayout iconBox = new FrameLayout(this);
        iconBox.setBackground(VariantAUi.rounded(this, iconBg, 12f));
        AppCompatImageView icon = VariantAUi.icon(this, iconRes, accent, 20);
        FrameLayout.LayoutParams innerLp = new FrameLayout.LayoutParams(
                VariantAUi.dp(this, 20), VariantAUi.dp(this, 20));
        innerLp.gravity = Gravity.CENTER;
        iconBox.addView(icon, innerLp);
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(
                VariantAUi.dp(this, 40), VariantAUi.dp(this, 40));
        iconLp.rightMargin = VariantAUi.dp(this, 12);
        row.addView(iconBox, iconLp);
        LinearLayout copy = VariantAUi.vertical(this);
        copy.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        copy.addView(VariantAUi.text(this, title, 15f, VariantAUi.INK,
                VariantAUi.WEIGHT_BOLD));
        TextView subView = VariantAUi.text(this, sub, 11.5f, VariantAUi.MUTED,
                VariantAUi.WEIGHT_REGULAR);
        subView.setLineSpacing(0f, 1.15f);
        copy.addView(subView, VariantAUi.lpMatchWrap(this, 2));
        row.addView(copy);
        row.addView(VariantAUi.icon(this, R.drawable.variant_a_ic_chev,
                VariantAUi.MUTED, 18));
        parent.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        if (divider) {
            View line = VariantAUi.divider(this, VariantAUi.LINE, 1);
            LinearLayout.LayoutParams lineLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, VariantAUi.dp(this, 1));
            lineLp.leftMargin = VariantAUi.dp(this, 62);
            parent.addView(line, lineLp);
        }
        return row;
    }

    private String homeLanguageSummary() {
        boolean ru = !"en".equals(engine.lang());
        String first = getString(ru ? R.string.variant_a_home_lang_ru
                : R.string.variant_a_home_lang_en);
        String second = getString(ru ? R.string.variant_a_home_lang_en
                : R.string.variant_a_home_lang_ru);
        String phon = getString(engine.phonetic() ? R.string.variant_a_home_phonetic_on
                : R.string.variant_a_home_phonetic_off);
        return str(R.string.variant_a_home_lang_summary, first, second, phon);
    }

    private String quickActionsSummary() {
        int n = QuickActionsPrefs.load(this).size();
        if (n <= 0) return getString(R.string.variant_a_home_quick_zero);
        int mod100 = n % 100;
        int mod10 = mod100 % 10;
        int res;
        if (mod100 > 10 && mod100 < 20) res = R.string.variant_a_home_quick_many;
        else if (mod10 == 1) res = R.string.variant_a_home_quick_one;
        else if (mod10 >= 2 && mod10 <= 4) res = R.string.variant_a_home_quick_few;
        else res = R.string.variant_a_home_quick_many;
        return str(res, n);
    }

    private int sizeIndexFor(String key) {
        String k = KeyboardSize.normalize(key);
        if ("XXS".equals(k) || "XS".equals(k) || "S".equals(k)) return 0;
        if ("M".equals(k) || "M+".equals(k)) return 1;
        if ("L".equals(k)) return 2;
        return 3;
    }

    private String currentThemeDisplayName() {
        String saved = prefs.getString("theme", "");
        if (ThemeResolver.isSystem(saved)) return getString(R.string.variant_a_app_system_name);
        Engine.Theme t = engine != null && engine.theme() != null
                ? engine.theme() : new Engine.Theme();
        return themeName(t);
    }

    private String themeName(Engine.Theme theme) {
        if (theme == null) return "";
        if (ThemeResolver.isSystem(theme.key)) {
            return getString(R.string.variant_a_app_system_name);
        }
        if (theme.name != null && !theme.name.isEmpty()) return theme.name;
        return theme.key == null ? "" : theme.key;
    }

    private String themeCaption(Engine.Theme theme) {
        if (theme == null) return "";
        String key = theme.key == null ? "" : theme.key.toLowerCase(Locale.ROOT);
        if ("system".equals(key)) return getString(R.string.variant_a_app_system_caption);
        if ("fresh".equals(key)) return getString(R.string.variant_a_theme_cap_fresh);
        if ("graphite".equals(key)) return getString(R.string.variant_a_theme_cap_graphite);
        if ("amoled".equals(key) || key.contains("amoled")) {
            return getString(R.string.variant_a_theme_cap_amoled);
        }
        if (key.startsWith("catppuccin")) return getString(R.string.variant_a_theme_cap_catppuccin);
        if (key.startsWith("nord")) return getString(R.string.variant_a_theme_cap_nord);
        if (key.startsWith("dracula")) return getString(R.string.variant_a_theme_cap_dracula);
        if (key.startsWith("gruvbox")) return getString(R.string.variant_a_theme_cap_gruvbox);
        if (key.startsWith("solarized")) return getString(R.string.variant_a_theme_cap_solarized);
        if (key.startsWith("rose_pine")) return getString(R.string.variant_a_theme_cap_rose_pine);
        boolean dark = ThemeRoles.isDarkSurface(theme.bg1, theme.dark, theme.companionIsDark);
        return getString(dark ? R.string.variant_a_theme_cap_dark
                : R.string.variant_a_theme_cap_light);
    }

    private Engine.Theme findTheme(String key) {
        if (engine == null || key == null) return null;
        for (Engine.Theme t : engine.themes()) {
            if (t != null && key.equals(t.key)) return t;
        }
        return null;
    }

    private Engine.Theme fallbackDarkTheme() {
        Engine.Theme t = new Engine.Theme();
        t.key = "graphite";
        t.name = "Graphite";
        t.dark = true;
        t.bg1 = 0xFF111827;
        t.bg2 = 0xFF111827;
        t.bg3 = 0xFF111827;
        t.keyBg = 0xFF202B3D;
        t.keyFg = 0xFFE5EDF8;
        t.buttonBg = 0xFF2C3A50;
        t.buttonFg = 0xFFE5EDF8;
        t.actionBg = 0xFF60A5FA;
        t.actionFg = 0xFF111827;
        t.spaceBg = 0xFF2C3A50;
        t.spaceFg = 0xFFE5EDF8;
        t.suggestionFg = 0xFF9FB0C7;
        return t;
    }

    private static boolean isThemeDark(Engine.Theme t) {
        return t != null && ThemeRoles.isDarkSurface(t.bg1, t.dark, t.companionIsDark);
    }

    private static int themeSurface(Engine.Theme t) {
        if (t == null) return VariantAUi.PAPER;
        return ThemeRoles.surfaceColor(t.bg1, t.bg2, isThemeDark(t));
    }

    private View buildAppearance() {
        LinearLayout root = screenRoot();
        addTopbar(root, getString(R.string.variant_a_app_eyebrow),
                getString(R.string.variant_a_app_title), VariantAUi.TEAL, null);

        LinearLayout dock = VariantAUi.vertical(this);
        dock.setPadding(VariantAUi.dp(this, 16), 0, VariantAUi.dp(this, 16), 0);

        LinearLayout dockTop = VariantAUi.horizontal(this);
        dockTop.setGravity(Gravity.CENTER_VERTICAL);
        View liveDot = new View(this);
        liveDot.setBackground(VariantAUi.ovalFill(this, VariantAUi.TEAL, 0, 0f));
        LinearLayout.LayoutParams liveDotLp = new LinearLayout.LayoutParams(
                VariantAUi.dp(this, 7), VariantAUi.dp(this, 7));
        liveDotLp.rightMargin = VariantAUi.dp(this, 5);
        dockTop.addView(liveDot, liveDotLp);
        dockTop.addView(VariantAUi.eyebrow(this,
                getString(R.string.variant_a_app_live), VariantAUi.INK2));
        appearanceThemeChip = VariantAUi.text(this, currentThemeDisplayName(), 11.5f,
                VariantAUi.TEAL_DEEP, VariantAUi.WEIGHT_BOLD);
        appearanceThemeChip.setPadding(VariantAUi.dp(this, 9), VariantAUi.dp(this, 4),
                VariantAUi.dp(this, 9), VariantAUi.dp(this, 4));
        appearanceThemeChip.setMaxWidth(VariantAUi.dp(this, 84));
        appearanceThemeChip.setSingleLine(true);
        appearanceThemeChip.setEllipsize(android.text.TextUtils.TruncateAt.END);
        appearanceThemeChip.setBackground(VariantAUi.rounded(this, VariantAUi.TEAL_SOFT, 99f));
        LinearLayout.LayoutParams chipLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        chipLp.leftMargin = VariantAUi.dp(this, 8);
        dockTop.addView(appearanceThemeChip, chipLp);
        View spacer = new View(this);
        spacer.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
        dockTop.addView(spacer);
        VariantATactileButton expand = new VariantATactileButton(this);
        expand.setText(R.string.variant_a_app_fullscreen);
        expand.applySmallStyle(VariantAUi.PAPER3, VariantAUi.INK, 0, false,
                VariantAUi.LINE_STRONG, 1.2f, 14f);
        expand.setTextSize(11f);
        expand.setPadding(VariantAUi.dp(this, 8), VariantAUi.dp(this, 8),
                VariantAUi.dp(this, 8), VariantAUi.dp(this, 8));
        Drawable expandIcon = getDrawable(R.drawable.variant_a_ic_expand);
        if (expandIcon != null) {
            expandIcon = expandIcon.mutate();
            expandIcon.setTint(VariantAUi.INK);
            expand.setCompoundDrawablesWithIntrinsicBounds(expandIcon, null, null, null);
            expand.setCompoundDrawablePadding(VariantAUi.dp(this, 5));
        }
        expand.setContentDescription(getString(R.string.variant_a_app_fullscreen));
        expand.setOnClickListener(v -> navigate("preview"));
        dockTop.addView(expand);
        dock.addView(dockTop);

        appearanceStage = VariantAUi.vertical(this);
        appearanceStage.setClipToOutline(true);
        appearanceStage.setOutlineProvider(ViewOutlineProvider.BACKGROUND);
        appearanceTyped = VariantAUi.text(this, "", 17f, VariantAUi.INK,
                VariantAUi.WEIGHT_MEDIUM);
        appearanceTyped.setGravity(Gravity.CENTER_VERTICAL);
        appearanceTyped.setSingleLine(true);
        appearanceTyped.setEllipsize(android.text.TextUtils.TruncateAt.END);
        appearanceTyped.setPadding(VariantAUi.dp(this, 12), 0,
                VariantAUi.dp(this, 12), 0);
        LinearLayout.LayoutParams typedLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, VariantAUi.dp(this, 44));
        typedLp.setMargins(VariantAUi.dp(this, 10), VariantAUi.dp(this, 10),
                VariantAUi.dp(this, 10), VariantAUi.dp(this, 8));
        appearanceStage.addView(appearanceTyped, typedLp);
        int screenWidth = getResources().getDisplayMetrics().widthPixels;
        int stageWidth = Math.max(VariantAUi.dp(this, 240),
                screenWidth - VariantAUi.dp(this, 32));
        int keyboardSlotPx = Math.round(VariantAUi.dpF(this, 30f)
                + 416f * (stageWidth / 1000f) * KeyboardSize.factor("XL")
                + VariantAUi.dpF(this, 5f));
        FrameLayout keyboardSlot = new FrameLayout(this);
        appearanceKeyboard = new KeyboardView(this);
        appearanceKeyboard.setListener(new KeyboardView.Listener() {
            @Override
            public void onTextChanged(String text) {
                appearanceTypedText = text == null ? "" : text;
                renderAppearanceTyped();
            }

            @Override
            public void onThemeChanged(Engine.Theme theme) {
                applyAppearanceChrome(theme);
                renderThemeCards();
                renderAppearanceTyped();
            }
        });
        keyboardSlot.addView(appearanceKeyboard, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP));
        appearanceStage.addView(keyboardSlot, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, keyboardSlotPx));
        LinearLayout.LayoutParams stageLp = VariantAUi.lpMatchWrap(this, 10);
        dock.addView(appearanceStage, stageLp);
        root.addView(dock, VariantAUi.lpMatchWrap(this, 0));

        LinearLayout content = addScrollContent(root, 6, 34);

        // Theme cards.
        content.addView(VariantAUi.sectionHeader(this,
                getString(R.string.variant_a_app_theme_title),
                getString(R.string.variant_a_app_theme_hint)),
                VariantAUi.lpMatchWrap(this, 10));
        android.widget.HorizontalScrollView themeScroll = new android.widget.HorizontalScrollView(this);
        themeScroll.setHorizontalScrollBarEnabled(false);
        themeScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        appearanceThemeStrip = VariantAUi.horizontal(this);
        appearanceThemeStrip.setPadding(0, VariantAUi.dp(this, 8), VariantAUi.dp(this, 16),
                VariantAUi.dp(this, 8));
        themeScroll.addView(appearanceThemeStrip, new android.widget.HorizontalScrollView.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        content.addView(themeScroll, VariantAUi.lpMatchWrap(this, 0));
        anchors.put("themes", themeScroll);

        // Size block.
        LinearLayout sizeHead = VariantAUi.horizontal(this);
        sizeHead.setGravity(Gravity.CENTER_VERTICAL);
        TextView sizeTitle = VariantAUi.text(this,
                getString(R.string.variant_a_app_size_title), 16f, VariantAUi.INK,
                VariantAUi.WEIGHT_BOLD);
        sizeTitle.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        sizeHead.addView(sizeTitle);
        appearanceSizePill = VariantAUi.text(this, "", 10.5f, VariantAUi.INK,
                VariantAUi.WEIGHT_BOLD);
        appearanceSizePill.setTypeface(VariantAUi.mono(), Typeface.BOLD);
        appearanceSizePill.setPadding(VariantAUi.dp(this, 8), VariantAUi.dp(this, 4),
                VariantAUi.dp(this, 8), VariantAUi.dp(this, 4));
        appearanceSizePill.setBackground(VariantAUi.roundedStroke(this, VariantAUi.PAPER3,
                VariantAUi.INK, 1.2f, 99f));
        sizeHead.addView(appearanceSizePill);
        content.addView(sizeHead, VariantAUi.lpMatchWrap(this, 14));
        anchors.put("size", sizeHead);
        int currentSizeIndex = sizeIndexFor(prefs.getString("keyboard_size", "M"));
        Slider sizeSlider = VariantAUi.slider(this, 0f, 3f, 1f, (float) currentSizeIndex,
                VariantAUi.TEAL);
        sizeSlider.setContentDescription(getString(R.string.variant_a_app_size_title));
        appearanceSizeEnds = new TextView[4];
        LinearLayout sizeEnds = VariantAUi.horizontal(this);
        for (int i = 0; i < 4; i++) {
            TextView end = VariantAUi.text(this, getString(SIZE_LABEL_RES[i]), 10f,
                    VariantAUi.MUTED, VariantAUi.WEIGHT_MEDIUM);
            end.setGravity(i == 0 ? Gravity.START : (i == 3 ? Gravity.END : Gravity.CENTER));
            end.setLayoutParams(new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            appearanceSizeEnds[i] = end;
            sizeEnds.addView(end);
        }
        updateAppearanceSizeLabels(currentSizeIndex);
        sizeSlider.addOnChangeListener((slider, value, fromUser) -> {
            if (!fromUser) return;
            int idx = Math.max(0, Math.min(3, Math.round(value)));
            applyAppearanceSize(idx);
        });
        content.addView(sizeSlider, VariantAUi.lpMatchWrap(this, -6));
        content.addView(sizeEnds, VariantAUi.lpMatchWrap(this, -8));

        // Key toggles.
        content.addView(VariantAUi.sectionHeader(this,
                getString(R.string.variant_a_app_keys_title),
                getString(R.string.variant_a_app_keys_hint)),
                VariantAUi.lpMatchWrap(this, 16));
        LinearLayout keysPanel = VariantAUi.vertical(this);
        keysPanel.setBackground(VariantAUi.roundedStroke(this, VariantAUi.PAPER2,
                VariantAUi.LINE, 1f, 22f));
        keysPanel.setPadding(VariantAUi.dp(this, 10), VariantAUi.dp(this, 4),
                VariantAUi.dp(this, 10), VariantAUi.dp(this, 4));
        content.addView(keysPanel, VariantAUi.lpMatchWrap(this, 8));

        boolean transparent = prefs.getBoolean(KeySurfaceStyle.PREFS_KEY, false);
        boolean boxed = prefs.getBoolean("boxed_keys", false);
        boolean hints = KeyHints.normalize(prefs.getBoolean(KeyHints.PREFS_KEY, KeyHints.DEFAULT));
        VariantAUi.SwitchRow transparentRow = VariantAUi.switchRow(this,
                getString(R.string.variant_a_app_transparent_title),
                getString(R.string.variant_a_app_transparent_sub), transparent,
                VariantAUi.TEAL, checked -> {
                    if (appearanceKeyboard != null) {
                        appearanceKeyboard.setTransparentKeys(checked);
                    }
                    if (appearanceBoxedRow != null) {
                        appearanceBoxedRow.setEnabledState(!checked);
                        appearanceBoxedRow.setSubText(getString(checked
                                ? R.string.variant_a_app_boxed_disabled
                                : R.string.variant_a_app_boxed_sub));
                    }
                    BetterKbService.notifySettingsChanged();
                    logEvent("ev=variant.a.appearance.transparent value=" + checked,
                            "variant.a.appearance.transparent");
                });
        keysPanel.addView(transparentRow.row);
        keysPanel.addView(VariantAUi.horizontalLine(this, 0));
        appearanceBoxedRow = VariantAUi.switchRow(this,
                getString(R.string.variant_a_app_boxed_title),
                getString(transparent ? R.string.variant_a_app_boxed_disabled
                        : R.string.variant_a_app_boxed_sub), boxed, VariantAUi.TEAL, checked -> {
                    prefs.edit().putBoolean("boxed_keys", checked).apply();
                    if (appearanceKeyboard != null) {
                        appearanceKeyboard.reloadFromState();
                        appearanceKeyboard.invalidate();
                    }
                    BetterKbService.notifySettingsChanged();
                    logEvent("ev=variant.a.appearance.boxed value=" + checked,
                            "variant.a.appearance.boxed");
                });
        appearanceBoxedRow.setEnabledState(!transparent);
        keysPanel.addView(appearanceBoxedRow.row);
        keysPanel.addView(VariantAUi.horizontalLine(this, 0));
        VariantAUi.SwitchRow hintsRow = VariantAUi.switchRow(this,
                getString(R.string.variant_a_app_hints_title),
                getString(R.string.variant_a_app_hints_sub), hints, VariantAUi.TEAL, checked -> {
                    if (appearanceKeyboard != null) {
                        appearanceKeyboard.setKeyHintsEnabled(checked);
                    }
                    BetterKbService.notifySettingsChanged();
                    logEvent("ev=variant.a.appearance.hints value=" + checked,
                            "variant.a.appearance.hints");
                });
        keysPanel.addView(hintsRow.row);
        anchors.put("transparent", transparentRow.row);
        anchors.put("hints", hintsRow.row);

        // Letters section.
        content.addView(VariantAUi.sectionHeader(this,
                getString(R.string.variant_a_app_letters_title),
                getString(R.string.variant_a_app_letters_hint)),
                VariantAUi.lpMatchWrap(this, 16));
        final String[] textSizeLabels = {
                getString(R.string.variant_a_app_text_adaptive),
                getString(R.string.variant_a_app_text_small),
                getString(R.string.variant_a_app_text_large),
                getString(R.string.variant_a_app_text_xlarge)
        };
        String currentTextSize = KeyboardTextSize.normalize(
                prefs.getString(KeyboardTextSize.PREFS_KEY, KeyboardTextSize.DEFAULT));
        final String[] selectedTextSize = {currentTextSize};
        final List<LinearLayout> textTiles = new ArrayList<>();
        final List<TextView> textTileAa = new ArrayList<>();
        final List<TextView> textTileLabel = new ArrayList<>();
        LinearLayout textGrid = VariantAUi.horizontal(this);
        float[] aaSizes = {16f, 12.5f, 19f, 22.5f};
        Runnable styleTextTiles = () -> {
            for (int i = 0; i < textTiles.size(); i++) {
                boolean on = KeyboardTextSize.KEYS[i].equals(selectedTextSize[0]);
                LinearLayout tile = textTiles.get(i);
                tile.setBackground(VariantAUi.roundedStroke(this,
                        on ? VariantAUi.TEAL_SOFT : VariantAUi.PAPER3,
                        on ? VariantAUi.TEAL : VariantAUi.LINE, on ? 1.8f : 1f, 16f));
                textTileAa.get(i).setTextColor(on ? VariantAUi.TEAL_DEEP : VariantAUi.INK);
                textTileLabel.get(i).setTextColor(on ? VariantAUi.TEAL_DEEP : VariantAUi.MUTED);
            }
        };
        for (int i = 0; i < KeyboardTextSize.KEYS.length; i++) {
            final String key = KeyboardTextSize.KEYS[i];
            final int index = i;
            LinearLayout tile = VariantAUi.vertical(this);
            tile.setGravity(Gravity.CENTER_HORIZONTAL);
            tile.setMinimumHeight(VariantAUi.dp(this, 76));
            tile.setPadding(VariantAUi.dp(this, 4), VariantAUi.dp(this, 8),
                    VariantAUi.dp(this, 4), VariantAUi.dp(this, 8));
            tile.setClickable(true);
            tile.setFocusable(true);
            tile.setOnClickListener(v -> {
                selectedTextSize[0] = key;
                styleTextTiles.run();
                if (appearanceKeyboard != null) {
                    appearanceKeyboard.setKeyTextSize(key);
                }
                BetterKbService.notifySettingsChanged();
                logEvent("ev=variant.a.appearance.text_size key=" + key,
                        "variant.a.appearance.text_size");
            });
            TextView aa = VariantAUi.text(this, "Aa", aaSizes[index], VariantAUi.INK2,
                    VariantAUi.WEIGHT_BOLD);
            aa.setGravity(Gravity.CENTER);
            tile.addView(aa);
            TextView label = VariantAUi.text(this, textSizeLabels[index], 10.5f,
                    VariantAUi.MUTED, VariantAUi.WEIGHT_MEDIUM);
            label.setGravity(Gravity.CENTER);
            label.setMaxLines(2);
            tile.addView(label, VariantAUi.lpMatchWrap(this, 2));
            LinearLayout.LayoutParams tileLp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            tileLp.rightMargin = i < 3 ? VariantAUi.dp(this, 6) : 0;
            textGrid.addView(tile, tileLp);
            textTiles.add(tile);
            textTileAa.add(aa);
            textTileLabel.add(label);
        }
        styleTextTiles.run();
        content.addView(textGrid, VariantAUi.lpMatchWrap(this, 8));

        // Font chips.
        String currentFont = KeyboardFonts.normalize(
                prefs.getString(KeyboardFonts.PREFS_KEY, KeyboardFonts.DEFAULT_FILE));
        final String[] selectedFont = {currentFont};
        final List<LinearLayout> fontCards = new ArrayList<>();
        final List<String> fontCardFiles = new ArrayList<>();
        final List<TextView> fontCardAa = new ArrayList<>();
        final List<TextView> fontCardName = new ArrayList<>();
        final List<TextView> fontCardNote = new ArrayList<>();
        Runnable styleFontCards = () -> {
            for (int i = 0; i < fontCards.size(); i++) {
                boolean on = fontCardFiles.get(i).equals(selectedFont[0]);
                fontCards.get(i).setBackground(VariantAUi.roundedStroke(this,
                        on ? VariantAUi.TEAL_SOFT : VariantAUi.PAPER3,
                        on ? VariantAUi.TEAL : VariantAUi.LINE, on ? 1.8f : 1f, 16f));
                fontCardAa.get(i).setTextColor(on ? VariantAUi.TEAL_DEEP : VariantAUi.INK);
                fontCardName.get(i).setTextColor(on ? VariantAUi.TEAL_DEEP : VariantAUi.INK);
                fontCardNote.get(i).setTextColor(on ? VariantAUi.TEAL_DEEP : VariantAUi.MUTED);
            }
        };
        android.widget.HorizontalScrollView fontScroll = new android.widget.HorizontalScrollView(this);
        fontScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout fontStrip = VariantAUi.horizontal(this);
        fontStrip.setPadding(0, VariantAUi.dp(this, 4), VariantAUi.dp(this, 12),
                VariantAUi.dp(this, 4));
        for (KeyboardFonts.Entry entry : KeyboardFonts.selectable()) {
            LinearLayout card = VariantAUi.horizontal(this);
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setPadding(VariantAUi.dp(this, 10), VariantAUi.dp(this, 8),
                    VariantAUi.dp(this, 12), VariantAUi.dp(this, 8));
            card.setMinimumHeight(VariantAUi.dp(this, 56));
            card.setClickable(true);
            card.setFocusable(true);
            Typeface previewFace = loadPreviewFont(entry.file);
            TextView aa = VariantAUi.text(this, "Aa", 20f, VariantAUi.INK,
                    VariantAUi.WEIGHT_BOLD);
            aa.setTypeface(previewFace);
            LinearLayout.LayoutParams aaLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            aaLp.rightMargin = VariantAUi.dp(this, 8);
            card.addView(aa, aaLp);
            LinearLayout copy = VariantAUi.vertical(this);
            TextView name = VariantAUi.text(this, entry.name, 12f, VariantAUi.INK,
                    VariantAUi.WEIGHT_BOLD);
            TextView note = VariantAUi.text(this, fontNote(entry.file), 10f,
                    VariantAUi.MUTED, VariantAUi.WEIGHT_REGULAR);
            copy.addView(name);
            copy.addView(note, VariantAUi.lpMatchWrap(this, 2));
            card.addView(copy);
            card.setOnClickListener(v -> {
                selectedFont[0] = entry.file;
                styleFontCards.run();
                prefs.edit().putString(KeyboardFonts.PREFS_KEY, entry.file).apply();
                if (appearanceKeyboard != null) {
                    appearanceKeyboard.reloadAppearance();
                }
                BetterKbService.notifySettingsChanged();
                logEvent("ev=variant.a.appearance.font file=" + entry.file,
                        "variant.a.appearance.font");
            });
            LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cardLp.rightMargin = VariantAUi.dp(this, 8);
            fontStrip.addView(card, cardLp);
            fontCards.add(card);
            fontCardFiles.add(entry.file);
            fontCardAa.add(aa);
            fontCardName.add(name);
            fontCardNote.add(note);
        }
        styleFontCards.run();
        fontScroll.addView(fontStrip, new android.widget.HorizontalScrollView.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        content.addView(fontScroll, VariantAUi.lpMatchWrap(this, 8));
        anchors.put("fonts", fontScroll);

        // Space label is visual, so it lives with the other keyboard appearance controls.
        content.addView(VariantAUi.sectionHeader(this,
                getString(R.string.variant_a_app_space_title),
                getString(R.string.variant_a_app_space_hint)),
                VariantAUi.lpMatchWrap(this, 16));
        String[] spaceLabels = {
                getString(R.string.variant_a_app_space_layout),
                getString(R.string.variant_a_app_space_app),
                getString(R.string.variant_a_app_space_off)
        };
        String currentSpace = normalizeSpaceLabel(prefs.getString("space_label", "layout"));
        int spaceIdx = "app".equals(currentSpace) ? 1 : ("off".equals(currentSpace) ? 2 : 0);
        VariantAUi.Segmented spaceSeg = new VariantAUi.Segmented(this, spaceLabels,
                spaceIdx, VariantAUi.TEAL, idx -> {
                    String next = idx == 0 ? "layout" : (idx == 1 ? "app" : "off");
                    prefs.edit().putString("space_label", next).apply();
                    if (appearanceKeyboard != null) {
                        appearanceKeyboard.setSpaceLabelMode(next);
                    }
                    BetterKbService.notifySettingsChanged();
                    logEvent("ev=variant.a.appearance.space_label value=" + next,
                            "variant.a.appearance.space_label");
                });
        content.addView(spaceSeg, VariantAUi.lpMatchWrap(this, 8));
        anchors.put("space_label", spaceSeg);

        // Tip line.
        LinearLayout tip = VariantAUi.horizontal(this);
        tip.setGravity(Gravity.TOP);
        AppCompatImageView tipIcon = VariantAUi.icon(this, R.drawable.variant_a_ic_info,
                VariantAUi.MUTED, 16);
        LinearLayout.LayoutParams tipIconLp = new LinearLayout.LayoutParams(
                VariantAUi.dp(this, 16), VariantAUi.dp(this, 16));
        tipIconLp.rightMargin = VariantAUi.dp(this, 6);
        tipIconLp.topMargin = VariantAUi.dp(this, 1);
        tip.addView(tipIcon, tipIconLp);
        TextView tipText = VariantAUi.text(this, getString(R.string.variant_a_app_tip),
                12f, VariantAUi.MUTED, VariantAUi.WEIGHT_REGULAR);
        tipText.setLineSpacing(0f, 1.25f);
        tip.addView(tipText);
        content.addView(tip, VariantAUi.lpMatchWrap(this, 14));

        // Start keyboard preview after all views exist.
        appearanceTypedText = engine.text() == null ? "" : engine.text();
        appearanceKeyboard.start();
        activeKeyboard = appearanceKeyboard;
        renderThemeCards();
        applyAppearanceChrome(engine.theme());
        renderAppearanceTyped();
        return root;
    }

    private Typeface loadPreviewFont(String file) {
        try {
            return Typeface.createFromAsset(getAssets(), "data/fonts/" + file);
        } catch (RuntimeException ex) {
            return VariantAUi.typeface(this, VariantAUi.WEIGHT_BOLD);
        }
    }

    private String fontNote(String file) {
        if (file == null) return getString(R.string.variant_a_app_font_soft);
        if (file.startsWith("Roboto")) return getString(R.string.variant_a_app_font_strict);
        if (file.startsWith("Fira")) return getString(R.string.variant_a_app_font_humanist);
        if (file.startsWith("Montserrat")) return getString(R.string.variant_a_app_font_wide);
        if (file.startsWith("Oswald")) return getString(R.string.variant_a_app_font_narrow);
        return getString(R.string.variant_a_app_font_soft);
    }

    private void updateAppearanceSizeLabels(int activeIndex) {
        if (appearanceSizePill != null) {
            appearanceSizePill.setText(getString(SIZE_LABEL_RES[
                    Math.max(0, Math.min(3, activeIndex))]));
        }
        if (appearanceSizeEnds != null) {
            for (int i = 0; i < appearanceSizeEnds.length; i++) {
                appearanceSizeEnds[i].setTextColor(i == activeIndex
                        ? VariantAUi.INK : VariantAUi.MUTED);
                appearanceSizeEnds[i].setTypeface(VariantAUi.typeface(this,
                        i == activeIndex ? VariantAUi.WEIGHT_BOLD
                                : VariantAUi.WEIGHT_MEDIUM));
            }
        }
    }

    private void applyAppearanceSize(int index) {
        int clamped = Math.max(0, Math.min(3, index));
        String key = SIZE_KEYS[clamped];
        updateAppearanceSizeLabels(clamped);
        if (appearanceKeyboard != null) {
            appearanceKeyboard.setKeyboardSize(key);
            appearanceKeyboard.requestLayout();
        }
        BetterKbService.notifySettingsChanged();
        logEvent("ev=variant.a.appearance.size key=" + key,
                "variant.a.appearance.size");
    }

    private static int appearanceInputBg(Engine.Theme theme, int surface, boolean dark) {
        int fallback = ThemeRoles.keycapFallback(surface, theme.keyFg, dark);
        int keyBg = ThemeRoles.resolvedFill(theme.keyBg, surface, fallback);
        return VariantATheme.mix(surface, keyBg, 0.32f);
    }

    private void applyAppearanceChrome(Engine.Theme theme) {
        if (theme == null || appearanceStage == null) return;
        boolean dark = isThemeDark(theme);
        int surface = themeSurface(theme);
        int fg = ThemeRoles.readable(surface, theme.keyFg, ThemeRoles.contrastInk(surface));
        int inputBg = appearanceInputBg(theme, surface, dark);
        appearanceStage.setBackground(VariantAUi.roundedStroke(this, surface,
                VariantAUi.withAlpha(fg, 0x33), 1.5f, 22f));
        if (appearanceTyped != null) {
            appearanceTyped.setBackground(VariantAUi.roundedStroke(this, inputBg,
                    VariantAUi.withAlpha(fg, 0x38), 1.2f, 14f));
        }
        if (appearanceThemeChip != null) {
            appearanceThemeChip.setText(currentThemeDisplayName());
        }
        renderAppearanceTyped();
    }

    private void renderAppearanceTyped() {
        if (appearanceTyped == null) return;
        Engine.Theme theme = engine != null && engine.theme() != null
                ? engine.theme() : new Engine.Theme();
        if (appearanceKeyboard != null && appearanceKeyboard.isReady()
                && appearanceKeyboard.engine() != null) {
            theme = appearanceKeyboard.engine().theme();
        }
        boolean dark = isThemeDark(theme);
        int surface = themeSurface(theme);
        int fg = ThemeRoles.readable(surface, theme.keyFg, ThemeRoles.contrastInk(surface));
        int inputBg = appearanceInputBg(theme, surface, dark);
        int textColor = ThemeRoles.readable(inputBg, theme.keyFg, fg);
        boolean empty = appearanceTypedText == null || appearanceTypedText.isEmpty();
        appearanceTyped.setText(empty
                ? getString(R.string.variant_a_app_preview_hint) : appearanceTypedText);
        appearanceTyped.setTextColor(textColor);
    }

    private void renderThemeCards() {
        if (appearanceThemeStrip == null || engine == null) return;
        appearanceThemeStrip.removeAllViews();
        List<Engine.Theme> themes = new ArrayList<>(engine.themes());
        boolean hasSystem = false;
        for (Engine.Theme t : themes) {
            if (t != null && ThemeResolver.isSystem(t.key)) {
                hasSystem = true;
                break;
            }
        }
        if (!hasSystem) {
            Engine.Theme sys = new Engine.Theme();
            sys.key = ThemeResolver.SYSTEM_KEY;
            sys.name = "System";
            themes.add(0, sys);
        }
        String saved = prefs.getString("theme", "");
        String selectedKey = ThemeResolver.isSystem(saved)
                ? ThemeResolver.SYSTEM_KEY : engine.theme().key;
        Engine.Theme lightSystem = findTheme(ThemeResolver.DEFAULT_LIGHT_KEY);
        if (lightSystem == null) lightSystem = findTheme("fresh");
        if (lightSystem == null) lightSystem = new Engine.Theme();
        Engine.Theme darkSystem = findTheme(ThemeResolver.DEFAULT_DARK_KEY);
        if (darkSystem == null) darkSystem = fallbackDarkTheme();
        for (Engine.Theme theme : themes) {
            if (theme == null) continue;
            boolean isSystem = ThemeResolver.isSystem(theme.key);
            boolean selected = isSystem ? ThemeResolver.isSystem(saved)
                    : theme.key != null && theme.key.equals(selectedKey);
            Engine.Theme display = isSystem ? lightSystem : theme;
            String name = isSystem ? getString(R.string.variant_a_app_system_name)
                    : themeName(theme);
            String caption = isSystem ? getString(R.string.variant_a_app_system_caption)
                    : themeCaption(theme);

            LinearLayout card = VariantAUi.vertical(this);
            card.setPadding(VariantAUi.dp(this, 8), VariantAUi.dp(this, 8),
                    VariantAUi.dp(this, 8), VariantAUi.dp(this, 11));
            card.setBackground(VariantAUi.shadowCardBackground(this, VariantAUi.PAPER3,
                    selected ? VariantAUi.SHADOW_STRONG : VariantAUi.SHADOW_SOFT,
                    18f, selected ? 3f : 2f,
                    selected ? VariantAUi.INK : VariantAUi.LINE, selected ? 2f : 1f));
            card.setClickable(true);
            card.setFocusable(true);
            card.setOnClickListener(v -> applyAppearanceTheme(theme));
            card.setContentDescription(str(R.string.variant_a_app_theme_cd, name, caption)
                    + (selected ? ", " + getString(R.string.variant_a_theme_selected) : ""));

            FrameLayout thumb = new FrameLayout(this);
            VariantAMiniKeyboardView mini = new VariantAMiniKeyboardView(this);
            mini.setLayout(engine.layout());
            if (isSystem) {
                mini.setSplitThemes(lightSystem, darkSystem);
            } else {
                mini.setTheme(display);
            }
            mini.setDrawLabels(false);
            thumb.addView(mini, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            if (selected) {
                TextView check = VariantAUi.text(this, "✓", 12f, VariantAUi.CREAM,
                        VariantAUi.WEIGHT_BOLD);
                check.setGravity(Gravity.CENTER);
                check.setBackground(VariantAUi.ovalFill(this, VariantAUi.STRONG, 0, 0f));
                FrameLayout.LayoutParams checkLp = new FrameLayout.LayoutParams(
                        VariantAUi.dp(this, 22), VariantAUi.dp(this, 22));
                checkLp.gravity = Gravity.TOP | Gravity.END;
                checkLp.topMargin = VariantAUi.dp(this, 3);
                checkLp.rightMargin = VariantAUi.dp(this, 3);
                thumb.addView(check, checkLp);
            }
            card.addView(thumb, new LinearLayout.LayoutParams(
                    VariantAUi.dp(this, 132), VariantAUi.dp(this, 72)));
            TextView nameView = VariantAUi.text(this, name, 13f, VariantAUi.INK,
                    VariantAUi.WEIGHT_BOLD);
            nameView.setSingleLine(true);
            nameView.setEllipsize(android.text.TextUtils.TruncateAt.END);
            card.addView(nameView, VariantAUi.lpMatchWrap(this, 8));
            TextView capView = VariantAUi.text(this, caption, 10f, VariantAUi.MUTED,
                    VariantAUi.WEIGHT_REGULAR);
            capView.setSingleLine(true);
            capView.setEllipsize(android.text.TextUtils.TruncateAt.END);
            card.addView(capView, VariantAUi.lpMatchWrap(this, 2));
            LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                    VariantAUi.dp(this, 148), ViewGroup.LayoutParams.WRAP_CONTENT);
            cardLp.rightMargin = VariantAUi.dp(this, 10);
            appearanceThemeStrip.addView(card, cardLp);
        }
    }

    private void applyAppearanceTheme(Engine.Theme theme) {
        if (appearanceKeyboard == null || theme == null) return;
        boolean ok = appearanceKeyboard.setTheme(theme.key);
        if (!ok) {
            logEvent("ev=variant.a.appearance.theme key=" + theme.key + " result=error",
                    "variant.a.appearance.theme.error");
            return;
        }
        BetterKbService.notifySettingsChanged();
        logEvent("ev=variant.a.appearance.theme key=" + theme.key + " result=ok",
                "variant.a.appearance.theme");
        applyThemePalette();
        renderScreen("appearance", true);
    }

    private View buildPreview() {
        Engine.Theme theme = engine.theme();
        int surface = themeSurface(theme);
        boolean dark = isThemeDark(theme);
        int fg = ThemeRoles.readable(surface, theme.keyFg, ThemeRoles.contrastInk(surface));
        int secondary = ThemeRoles.readable(surface, theme.suggestionFg, fg);
        rootView.setBackgroundColor(surface);

        LinearLayout root = VariantAUi.vertical(this);
        int stop2 = ThemeRoles.gradientStop(theme.bg2, surface, surface);
        int stop3 = ThemeRoles.gradientStop(theme.bg3, stop2, stop2);
        boolean gradient = ThemeRoles.metrics(
                ThemeRoles.family(theme.style, theme.extra), false).gradient
                && ThemeRoles.shouldDrawGradient(true, theme.bg1, theme.bg2, theme.bg3);
        if (gradient) {
            root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{surface, stop2, stop3}));
        } else {
            root.setBackgroundColor(surface);
        }

        LinearLayout bar = VariantAUi.horizontal(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(VariantAUi.dp(this, 10), VariantAUi.dp(this, 6),
                VariantAUi.dp(this, 10), VariantAUi.dp(this, 6));
        bar.setMinimumHeight(VariantAUi.dp(this, 64));
        bar.addView(themeIconButton(R.drawable.variant_a_ic_back, fg,
                VariantAUi.withAlpha(fg, 0x14), VariantAUi.withAlpha(fg, 0x33),
                getString(R.string.variant_a_preview_back_cd), v -> goBack()));
        LinearLayout titles = VariantAUi.vertical(this);
        titles.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams titlesLp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        titlesLp.leftMargin = VariantAUi.dp(this, 6);
        titlesLp.rightMargin = VariantAUi.dp(this, 6);
        bar.addView(titles, titlesLp);
        TextView eye = VariantAUi.eyebrow(this,
                getString(R.string.variant_a_preview_eyebrow), secondary);
        eye.setGravity(Gravity.CENTER);
        titles.addView(eye);
        int sizeIdx = sizeIndexFor(prefs.getString("keyboard_size", "M"));
        boolean transparent = prefs.getBoolean(KeySurfaceStyle.PREFS_KEY, false);
        String meta = str(R.string.variant_a_preview_meta,
                ThemeResolver.isSystem(prefs.getString("theme", ""))
                        ? getString(R.string.variant_a_app_system_name) : themeName(theme),
                getString(SIZE_SHORT_RES[sizeIdx]),
                transparent ? getString(R.string.variant_a_home_look_transparent) : "");
        TextView metaView = VariantAUi.text(this, meta, 13.5f, fg, VariantAUi.WEIGHT_BOLD);
        metaView.setSingleLine(true);
        metaView.setEllipsize(android.text.TextUtils.TruncateAt.END);
        metaView.setGravity(Gravity.CENTER);
        titles.addView(metaView, VariantAUi.lpMatchWrap(this, 2));
        bar.addView(themeTextButton(getString(R.string.variant_a_preview_change), fg,
                VariantAUi.withAlpha(fg, 0x14), VariantAUi.withAlpha(fg, 0x33),
                v -> {
                    logEvent("ev=variant.a.preview.change result=appearance",
                            "variant.a.preview.change");
                    if (!backStack.isEmpty()
                            && "appearance".equals(backStack.get(backStack.size() - 1))) {
                        goBack();
                    } else {
                        renderScreen("appearance", false);
                    }
                }));
        root.addView(bar);

        LinearLayout middle = VariantAUi.vertical(this);
        middle.setGravity(Gravity.CENTER);
        middle.setPadding(VariantAUi.dp(this, 20), VariantAUi.dp(this, 8),
                VariantAUi.dp(this, 20), VariantAUi.dp(this, 8));
        middle.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        String clock = new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date());
        TextView clockView = VariantAUi.text(this, clock, 62f, fg, VariantAUi.WEIGHT_MEDIUM);
        clockView.setGravity(Gravity.CENTER);
        clockView.setLetterSpacing(-0.04f);
        middle.addView(clockView);
        TextView bubble = VariantAUi.text(this,
                getString(R.string.variant_a_preview_default_text), 19f, fg,
                VariantAUi.WEIGHT_REGULAR);
        bubble.setLineSpacing(VariantAUi.dpF(this, 2f), 1.12f);
        bubble.setPadding(VariantAUi.dp(this, 18), VariantAUi.dp(this, 16),
                VariantAUi.dp(this, 18), VariantAUi.dp(this, 16));
        int bubbleBg = ThemeRoles.resolvedFill(theme.keyBg, surface,
                ThemeRoles.keycapFallback(surface, theme.keyFg, dark));
        bubble.setBackground(VariantAUi.roundedStroke(this, bubbleBg,
                VariantAUi.withAlpha(fg, 0x38), 1.2f, 22f));
        LinearLayout.LayoutParams bubbleLp = VariantAUi.lpMatchWrap(this, 26);
        middle.addView(bubble, bubbleLp);
        TextView caption = VariantAUi.text(this,
                getString(R.string.variant_a_preview_caption), 12f, secondary,
                VariantAUi.WEIGHT_MEDIUM);
        caption.setGravity(Gravity.CENTER);
        middle.addView(caption, VariantAUi.lpMatchWrap(this, 10));
        root.addView(middle);

        KeyboardView kv = new KeyboardView(this);
        kv.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        kv.setListener(new KeyboardView.Listener() {
            @Override
            public void onTextChanged(String text) {
                String shown = text == null || text.isEmpty()
                        ? getString(R.string.variant_a_preview_empty) : text;
                bubble.setText(shown);
            }
        });
        root.addView(kv);
        kv.start();
        activeKeyboard = kv;
        if (kv.isReady()) {
            if (engine.text() == null || engine.text().isEmpty()) {
                kv.resetText(getString(R.string.variant_a_preview_default_text));
            }
            String shown = engine.text() == null || engine.text().isEmpty()
                    ? getString(R.string.variant_a_preview_default_text) : engine.text();
            bubble.setText(shown);
        }
        return root;
    }

    private AppCompatImageButton themeIconButton(int iconRes, int tint, int fill, int stroke,
                                                 String cd, View.OnClickListener click) {
        AppCompatImageButton b = new AppCompatImageButton(this);
        b.setImageResource(iconRes);
        b.setImageTintList(ColorStateList.valueOf(tint));
        b.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        b.setBackground(VariantAUi.ovalRipple(this, fill, stroke, 1.2f,
                VariantAUi.withAlpha(tint, 0x33)));
        b.setPadding(VariantAUi.dp(this, 12), VariantAUi.dp(this, 12),
                VariantAUi.dp(this, 12), VariantAUi.dp(this, 12));
        b.setContentDescription(cd);
        b.setOnClickListener(click);
        b.setLayoutParams(new LinearLayout.LayoutParams(
                VariantAUi.dp(this, 48), VariantAUi.dp(this, 48)));
        return b;
    }

    private TextView themeTextButton(String label, int fg, int fill, int stroke,
                                     View.OnClickListener click) {
        TextView tv = VariantAUi.text(this, label, 12.5f, fg, VariantAUi.WEIGHT_BOLD);
        tv.setMinHeight(VariantAUi.dp(this, 48));
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(VariantAUi.dp(this, 14), VariantAUi.dp(this, 8),
                VariantAUi.dp(this, 14), VariantAUi.dp(this, 8));
        tv.setBackground(new RippleDrawable(ColorStateList.valueOf(
                VariantAUi.withAlpha(fg, 0x33)),
                VariantAUi.roundedStroke(this, fill, stroke, 1.2f, 14f), null));
        tv.setClickable(true);
        tv.setFocusable(true);
        tv.setOnClickListener(click);
        return tv;
    }

    private void openSearch() {
        hideKeyboard(getCurrentFocus());
        navigate("search");
    }

    private String tuningProfile() {
        if (engine == null) return VariantATuning.PROFILE_CUSTOM;
        return VariantATuning.combinedProfile(engine.tuningPreset(),
                TuningSettings.detectPreset(engine.settings()));
    }

    private String profileName(String id) {
        int res;
        if (VariantATuning.PROFILE_STRICT.equals(id)) res = R.string.variant_a_preset_strict;
        else if (VariantATuning.PROFILE_BALANCED.equals(id)) {
            res = R.string.variant_a_preset_balanced;
        } else if (VariantATuning.PROFILE_RELAXED.equals(id)) {
            res = R.string.variant_a_preset_relaxed;
        } else res = R.string.variant_a_preset_custom;
        return getString(res);
    }

    private String profileDesc(String id) {
        int res;
        if (VariantATuning.PROFILE_STRICT.equals(id)) {
            res = R.string.variant_a_preset_desc_strict;
        } else if (VariantATuning.PROFILE_RELAXED.equals(id)) {
            res = R.string.variant_a_preset_desc_relaxed;
        } else {
            res = R.string.variant_a_preset_desc_balanced;
        }
        return getString(res);
    }

    private View buildTyping() {
        LinearLayout root = screenRoot();
        addTopbar(root, getString(R.string.variant_a_typing_eyebrow),
                getString(R.string.variant_a_typing_title), VariantAUi.ORANGE, null);
        LinearLayout content = addScrollContent(root, 4, 34);
        if (typingDetailLang == null) {
            typingDetailLang = "en".equals(engine.lang()) ? "en" : "ru";
        }
        if (typingDetailBucket == null) typingDetailBucket = "medium";

        String profile = tuningProfile();
        addPresetCards(content, profile);
        content.addView(buildTypingSummaryCard(), VariantAUi.lpMatchWrap(this, 12));
        addToggleGroups(content);
        addPrecisionEntry(content);
        return root;
    }

    private View buildTypingAdvanced() {
        LinearLayout root = screenRoot();
        addTopbar(root, getString(R.string.variant_a_typing_eyebrow),
                getString(R.string.variant_a_typing_precision_title),
                VariantAUi.ORANGE, null);
        LinearLayout content = addScrollContent(root, 4, 34);
        if (typingDetailLang == null) {
            typingDetailLang = "en".equals(engine.lang()) ? "en" : "ru";
        }
        if (typingDetailBucket == null) typingDetailBucket = "medium";
        addPrimaryKnobs(content);
        addLengthsAndReliefs(content);
        addDetailTable(content);
        addTunerSection(content);
        addResetAction(content);
        return root;
    }

    private Double tuningCurrent(String key) {
        if (engine == null) return null;
        TuningParam p = VariantATuning.find(engine.tuningCatalog(), key);
        if (p == null) return null;
        Double value = engine.tuningValue(key);
        return value == null ? p.defaultValue : value;
    }

    private String typingRange(String oovKey, String knownKey) {
        Double oov = tuningCurrent(oovKey);
        Double known = tuningCurrent(knownKey);
        if (oov == null || known == null) {
            return getString(R.string.variant_a_typing_summary_unavailable);
        }
        double low = Math.min(oov, known);
        double high = Math.max(oov, known);
        return str(R.string.variant_a_typing_summary_range,
                VariantATuning.formatRatio(low), VariantATuning.formatRatio(high));
    }

    private TextView addTypingSummaryRow(LinearLayout parent, int labelRes, String value,
                                          boolean topLine) {
        if (topLine) parent.addView(VariantAUi.horizontalLine(this, 8));
        LinearLayout row = VariantAUi.horizontal(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, VariantAUi.dp(this, 8), 0, VariantAUi.dp(this, 8));
        TextView label = VariantAUi.text(this, getString(labelRes), 12f,
                VariantAUi.MUTED, VariantAUi.WEIGHT_MEDIUM);
        label.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(label);
        TextView valueView = VariantAUi.text(this, value, 12f, VariantAUi.INK,
                VariantAUi.WEIGHT_BOLD);
        valueView.setGravity(Gravity.END);
        row.addView(valueView);
        parent.addView(row);
        return valueView;
    }

    private View buildTypingSummaryCard() {
        LinearLayout card = VariantAUi.vertical(this);
        card.setBackground(VariantAUi.roundedStroke(this, VariantAUi.PAPER3,
                VariantAUi.LINE_STRONG, 1f, 22f));
        card.setPadding(VariantAUi.dp(this, 14), VariantAUi.dp(this, 14),
                VariantAUi.dp(this, 14), VariantAUi.dp(this, 14));

        LinearLayout head = VariantAUi.horizontal(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout titleBox = VariantAUi.vertical(this);
        titleBox.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        titleBox.addView(VariantAUi.eyebrow(this,
                getString(R.string.variant_a_typing_summary_eyebrow), VariantAUi.ORANGE_DEEP));
        titleBox.addView(VariantAUi.text(this,
                getString(R.string.variant_a_typing_summary_title), 16f,
                VariantAUi.INK, VariantAUi.WEIGHT_BOLD), VariantAUi.lpMatchWrap(this, 3));
        head.addView(titleBox);
        TextView profilePill = VariantAUi.text(this, profileName(tuningProfile()), 10f,
                VariantAUi.INK, VariantAUi.WEIGHT_BOLD);
        profilePill.setTypeface(VariantAUi.mono(), Typeface.BOLD);
        profilePill.setPadding(VariantAUi.dp(this, 8), VariantAUi.dp(this, 4),
                VariantAUi.dp(this, 8), VariantAUi.dp(this, 4));
        profilePill.setBackground(VariantAUi.roundedStroke(this, VariantAUi.PAPER2,
                VariantAUi.LINE, 1f, 99f));
        head.addView(profilePill);
        card.addView(head);

        card.addView(VariantAUi.horizontalLine(this, 10));
        boolean auto = !Boolean.FALSE.equals(engine.settings().get("auto_correct"));
        boolean swipe = !Boolean.FALSE.equals(engine.settings().get("swipe_typing"));
        boolean context = Boolean.TRUE.equals(engine.settings().get("context_model"));
        boolean incognito = engine.incognito();
        typingSummaryAuto = addTypingSummaryRow(card,
                R.string.variant_a_typing_summary_auto,
                getString(auto ? R.string.variant_a_typing_summary_on
                        : R.string.variant_a_typing_summary_off), false);
        typingSummarySwipe = addTypingSummaryRow(card,
                R.string.variant_a_typing_summary_swipe,
                getString(swipe ? R.string.variant_a_typing_summary_on
                        : R.string.variant_a_typing_summary_off), false);
        typingSummaryContext = addTypingSummaryRow(card,
                R.string.variant_a_typing_summary_context,
                getString(context ? R.string.variant_a_typing_summary_on
                        : R.string.variant_a_typing_summary_off), false);
        typingSummaryIncognito = addTypingSummaryRow(card,
                R.string.variant_a_typing_summary_incognito,
                getString(incognito ? R.string.variant_a_typing_summary_on
                        : R.string.variant_a_typing_summary_off), false);

        card.addView(VariantAUi.horizontalLine(this, 8));
        TextView thresholdsTitle = VariantAUi.text(this,
                getString(R.string.variant_a_typing_summary_thresholds), 11.5f,
                VariantAUi.INK2, VariantAUi.WEIGHT_BOLD);
        card.addView(thresholdsTitle, VariantAUi.lpMatchWrap(this, 10));
        TextView thresholds = VariantAUi.text(this, str(
                R.string.variant_a_typing_summary_values,
                typingRange("calibration.confidence_oov.ru.medium",
                        "calibration.confidence_known.ru.medium"),
                typingRange("calibration.evidence_oov.ru.medium",
                        "calibration.evidence_known.ru.medium"),
                typingRange("calibration.margin_oov.ru.medium",
                        "calibration.margin_known.ru.medium")), 11f,
                VariantAUi.INK2, VariantAUi.WEIGHT_MEDIUM);
        thresholds.setTypeface(VariantAUi.mono(), Typeface.BOLD);
        thresholds.setLineSpacing(0f, 1.25f);
        thresholds.setPadding(VariantAUi.dp(this, 9), VariantAUi.dp(this, 8),
                VariantAUi.dp(this, 9), VariantAUi.dp(this, 8));
        thresholds.setBackground(VariantAUi.roundedStroke(this, VariantAUi.PAPER2,
                VariantAUi.LINE, 1f, 12f));
        card.addView(thresholds, VariantAUi.lpMatchWrap(this, 6));

        TextView note = VariantAUi.text(this,
                getString(R.string.variant_a_typing_summary_note), 11.5f,
                VariantAUi.MUTED, VariantAUi.WEIGHT_REGULAR);
        note.setLineSpacing(0f, 1.25f);
        card.addView(note, VariantAUi.lpMatchWrap(this, 10));
        TextView example = VariantAUi.text(this,
                getString(R.string.variant_a_typing_summary_example), 11f,
                VariantAUi.MUTED, VariantAUi.WEIGHT_REGULAR);
        example.setLineSpacing(0f, 1.25f);
        card.addView(example, VariantAUi.lpMatchWrap(this, 4));
        return card;
    }

    private void updateTypingSummaryLive() {
        if (engine == null) return;
        if (typingSummaryAuto != null) {
            boolean on = !Boolean.FALSE.equals(engine.settings().get("auto_correct"));
            typingSummaryAuto.setText(on ? R.string.variant_a_typing_summary_on
                    : R.string.variant_a_typing_summary_off);
        }
        if (typingSummarySwipe != null) {
            boolean on = !Boolean.FALSE.equals(engine.settings().get("swipe_typing"));
            typingSummarySwipe.setText(on ? R.string.variant_a_typing_summary_on
                    : R.string.variant_a_typing_summary_off);
        }
        if (typingSummaryContext != null) {
            boolean on = Boolean.TRUE.equals(engine.settings().get("context_model"));
            typingSummaryContext.setText(on ? R.string.variant_a_typing_summary_on
                    : R.string.variant_a_typing_summary_off);
        }
        if (typingSummaryIncognito != null) {
            typingSummaryIncognito.setText(engine.incognito()
                    ? R.string.variant_a_typing_summary_on
                    : R.string.variant_a_typing_summary_off);
        }
    }

    private void addPrecisionEntry(LinearLayout content) {
        content.addView(VariantAUi.sectionHeader(this,
                getString(R.string.variant_a_typing_precision_title),
                getString(R.string.variant_a_typing_precision_hint)),
                VariantAUi.lpMatchWrap(this, 20));
        LinearLayout entry = VariantAUi.horizontal(this);
        entry.setGravity(Gravity.CENTER_VERTICAL);
        entry.setMinimumHeight(VariantAUi.dp(this, 64));
        entry.setPadding(VariantAUi.dp(this, 12), VariantAUi.dp(this, 10),
                VariantAUi.dp(this, 10), VariantAUi.dp(this, 10));
        entry.setBackground(VariantAUi.ripple(this, VariantAUi.PAPER2,
                VariantAUi.LINE, 1f, 18f, VariantAUi.withAlpha(VariantAUi.INK, 0x1A)));
        entry.setClickable(true);
        entry.setFocusable(true);
        entry.setOnClickListener(v -> navigate("typing_advanced"));
        entry.setContentDescription(getString(R.string.variant_a_typing_precision_title));
        FrameLayout iconBox = new FrameLayout(this);
        iconBox.setBackground(VariantAUi.rounded(this, VariantAUi.ORANGE_SOFT, 12f));
        AppCompatImageView icon = VariantAUi.icon(this, R.drawable.variant_a_ic_sliders,
                VariantAUi.ORANGE_DEEP, 20);
        FrameLayout.LayoutParams iconInner = new FrameLayout.LayoutParams(
                VariantAUi.dp(this, 20), VariantAUi.dp(this, 20));
        iconInner.gravity = Gravity.CENTER;
        iconBox.addView(icon, iconInner);
        LinearLayout.LayoutParams boxLp = new LinearLayout.LayoutParams(
                VariantAUi.dp(this, 40), VariantAUi.dp(this, 40));
        boxLp.rightMargin = VariantAUi.dp(this, 10);
        entry.addView(iconBox, boxLp);
        LinearLayout copy = VariantAUi.vertical(this);
        copy.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        copy.addView(VariantAUi.text(this,
                getString(R.string.variant_a_typing_precision_title), 15f,
                VariantAUi.INK, VariantAUi.WEIGHT_BOLD));
        TextView sub = VariantAUi.text(this,
                getString(R.string.variant_a_typing_precision_sub), 11.5f,
                VariantAUi.MUTED, VariantAUi.WEIGHT_REGULAR);
        sub.setLineSpacing(0f, 1.2f);
        copy.addView(sub, VariantAUi.lpMatchWrap(this, 2));
        entry.addView(copy);
        entry.addView(VariantAUi.icon(this, R.drawable.variant_a_ic_chev,
                VariantAUi.MUTED, 18));
        content.addView(entry, VariantAUi.lpMatchWrap(this, 8));
        anchors.put("precision_entry", entry);
    }

    private void addPresetCards(LinearLayout content, String profile) {
        content.addView(VariantAUi.sectionHeader(this,
                getString(R.string.variant_a_typing_presets_title),
                getString(R.string.variant_a_typing_presets_hint)),
                VariantAUi.lpMatchWrap(this, 16));
        LinearLayout row = VariantAUi.horizontal(this);
        String[] ids = {VariantATuning.PROFILE_STRICT,
                VariantATuning.PROFILE_BALANCED, VariantATuning.PROFILE_RELAXED};
        int[][] bars = {{82, 26, 48}, {55, 58, 62}, {34, 88, 84}};
        for (int i = 0; i < ids.length; i++) {
            final String id = ids[i];
            boolean selected = id.equals(profile);
            LinearLayout card = VariantAUi.vertical(this);
            card.setPadding(VariantAUi.dp(this, 10), VariantAUi.dp(this, 10),
                    VariantAUi.dp(this, 10), VariantAUi.dp(this, 12));
            card.setMinimumHeight(VariantAUi.dp(this, 172));
            card.setBackground(VariantAUi.shadowCardBackground(this,
                    selected ? VariantAUi.ORANGE_SOFT : VariantAUi.PAPER3,
                    selected ? 0xFFD8C0B4 : 0xFFD8D0C0, 18f, selected ? 3f : 2f,
                    selected ? VariantAUi.INK : VariantAUi.LINE, selected ? 2f : 1f));
            card.setClickable(true);
            card.setFocusable(true);
            card.setOnClickListener(v -> applyTypingPreset(id));
            TextView name = VariantAUi.text(this, profileName(id), 13f, VariantAUi.INK,
                    VariantAUi.WEIGHT_BOLD);
            name.setMaxLines(2);
            card.addView(name);
            TextView desc = VariantAUi.text(this, profileDesc(id), 10.5f,
                    VariantAUi.MUTED, VariantAUi.WEIGHT_REGULAR);
            desc.setLineSpacing(0f, 1.18f);
            card.addView(desc, VariantAUi.lpMatchWrap(this, 5));
            LinearLayout bottom = VariantAUi.horizontal(this);
            bottom.setGravity(Gravity.BOTTOM);
            LinearLayout glyph = VariantAUi.horizontal(this);
            glyph.setGravity(Gravity.BOTTOM);
            glyph.setMinimumHeight(VariantAUi.dp(this, 22));
            glyph.setLayoutParams(new LinearLayout.LayoutParams(0,
                    VariantAUi.dp(this, 22), 1f));
            for (int h : bars[i]) {
                View bar = new View(this);
                LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(
                        VariantAUi.dp(this, 4), VariantAUi.dp(this, Math.max(5, h * 22 / 100)));
                barLp.rightMargin = VariantAUi.dp(this, 2);
                bar.setBackground(VariantAUi.rounded(this,
                        selected ? VariantAUi.ORANGE_DEEP : VariantAUi.MUTED, 2f));
                glyph.addView(bar, barLp);
            }
            bottom.addView(glyph);
            TextView check = VariantAUi.text(this, selected ? "✓" : "", 12f,
                    VariantAUi.CREAM, VariantAUi.WEIGHT_BOLD);
            check.setGravity(Gravity.CENTER);
            check.setBackground(VariantAUi.ovalFill(this,
                    selected ? VariantAUi.INK : Color.TRANSPARENT,
                    selected ? 0 : VariantAUi.LINE_STRONG, selected ? 0f : 1.4f));
            bottom.addView(check, new LinearLayout.LayoutParams(
                    VariantAUi.dp(this, 22), VariantAUi.dp(this, 22)));
            card.addView(bottom, VariantAUi.lpMatchWrap(this, 10));
            LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i < ids.length - 1) cardLp.rightMargin = VariantAUi.dp(this, 6);
            row.addView(card, cardLp);
        }
        content.addView(row, VariantAUi.lpMatchWrap(this, 8));
    }

    private void addPresetPills(LinearLayout content, String profile) {
        LinearLayout pills = VariantAUi.horizontal(this);
        String[] ids = {VariantATuning.PROFILE_STRICT,
                VariantATuning.PROFILE_BALANCED, VariantATuning.PROFILE_RELAXED};
        for (String id : ids) {
            boolean selected = id.equals(profile);
            TextView pill = VariantAUi.text(this, profileName(id), 12f,
                    selected ? VariantAUi.CREAM : VariantAUi.INK2,
                    VariantAUi.WEIGHT_BOLD);
            pill.setGravity(Gravity.CENTER);
            pill.setMinHeight(VariantAUi.dp(this, 48));
            pill.setPadding(VariantAUi.dp(this, 13), VariantAUi.dp(this, 8),
                    VariantAUi.dp(this, 13), VariantAUi.dp(this, 8));
            Drawable bg = selected
                    ? VariantAUi.rounded(this, VariantAUi.STRONG, 99f)
                    : VariantAUi.roundedStroke(this, VariantAUi.PAPER3,
                    VariantAUi.LINE_STRONG, 1.2f, 99f);
            pill.setBackground(new RippleDrawable(ColorStateList.valueOf(selected
                    ? 0x33FFF8EC : 0x1F171712), bg, null));
            pill.setClickable(true);
            pill.setFocusable(true);
            pill.setOnClickListener(v -> applyTypingPreset(id));
            LinearLayout.LayoutParams pillLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            pillLp.rightMargin = VariantAUi.dp(this, 6);
            pills.addView(pill, pillLp);
        }
        LinearLayout.LayoutParams lp = VariantAUi.lpMatchWrap(this, 10);
        content.addView(pills, lp);
    }

    private void applyTypingPreset(String id) {
        TuningSettings.ApplyResult result = engine.applyTuningPreset(id);
        engine.flushState();
        logTuningApply(id, result);
        BetterKbService.notifySettingsChanged();
        if (result.unknown) {
            Toast.makeText(this, str(R.string.variant_a_preset_unknown, id),
                    Toast.LENGTH_SHORT).show();
        } else if (!result.failed.isEmpty()) {
            Toast.makeText(this, str(R.string.variant_a_preset_failed,
                    String.join(", ", result.failed)), Toast.LENGTH_LONG).show();
        } else {
            Toast.makeText(this, str(R.string.variant_a_preset_applied, profileName(id)),
                    Toast.LENGTH_SHORT).show();
        }
        renderScreen("typing", true);
    }

    private void logTuningApply(String presetId, TuningSettings.ApplyResult result) {
        if (presetId != null) {
            logEvent("ev=variant.a.tuning.preset id=" + presetId + " unknown=" + result.unknown
                    + " applied=" + result.applied.size() + " failed=" + result.failed.size(),
                    "variant.a.tuning.preset");
            DebugMetrics.increment(TuningSettings.METRIC_PRESET);
            if (!result.unknown) {
                DebugMetrics.increment(TuningSettings.METRIC_PRESET_PREFIX + presetId);
            }
        } else {
            logEvent("ev=variant.a.tuning.reset applied=" + result.applied.size()
                    + " failed=" + result.failed.size(), "variant.a.tuning.reset");
            DebugMetrics.increment(TuningSettings.METRIC_RESET);
        }
        if (!result.failed.isEmpty()) DebugMetrics.increment(TuningSettings.METRIC_FAILED);
    }

    private void addPrimaryKnobs(LinearLayout content) {
        LinearLayout header = VariantAUi.sectionHeader(this,
                getString(R.string.variant_a_typing_primary_title),
                getString(R.string.variant_a_typing_primary_hint));
        anchors.put("primary_knobs", header);
        content.addView(header, VariantAUi.lpMatchWrap(this, 20));
        TextView note = VariantAUi.text(this,
                getString(R.string.variant_a_typing_primary_note), 11.5f,
                VariantAUi.MUTED, VariantAUi.WEIGHT_REGULAR);
        note.setLineSpacing(0f, 1.25f);
        content.addView(note, VariantAUi.lpMatchWrap(this, 6));
        LinearLayout panel = VariantAUi.vertical(this);
        panel.setBackground(VariantAUi.roundedStroke(this, VariantAUi.PAPER2,
                VariantAUi.LINE, 1f, 22f));
        panel.setPadding(VariantAUi.dp(this, 14), VariantAUi.dp(this, 4),
                VariantAUi.dp(this, 14), VariantAUi.dp(this, 10));
        content.addView(panel, VariantAUi.lpMatchWrap(this, 8));
        if (engine.tuningCatalog().isEmpty()) {
            panel.addView(VariantAUi.text(this,
                    getString(R.string.variant_a_typing_catalog_empty), 12f,
                    VariantAUi.MUTED, VariantAUi.WEIGHT_MEDIUM),
                    VariantAUi.lpMatchWrap(this, 10));
            return;
        }
        addFamilySlider(panel, VariantATuning.FAMILY_CONFIDENCE,
                R.string.variant_a_typing_knob_confidence_title,
                R.string.variant_a_typing_knob_confidence_what,
                R.string.variant_a_typing_knob_confidence_left,
                R.string.variant_a_typing_knob_confidence_right, false);
        panel.addView(VariantAUi.horizontalLine(this, 0));
        addFamilySlider(panel, VariantATuning.FAMILY_EVIDENCE,
                R.string.variant_a_typing_knob_evidence_title,
                R.string.variant_a_typing_knob_evidence_what,
                R.string.variant_a_typing_knob_evidence_left,
                R.string.variant_a_typing_knob_evidence_right, false);
        panel.addView(VariantAUi.horizontalLine(this, 0));
        addFamilySlider(panel, VariantATuning.FAMILY_MARGIN,
                R.string.variant_a_typing_knob_margin_title,
                R.string.variant_a_typing_knob_margin_what,
                R.string.variant_a_typing_knob_margin_left,
                R.string.variant_a_typing_knob_margin_right, true);
    }

    private void addFamilySlider(LinearLayout parent, String family, int titleRes, int whatRes,
                                 int leftRes, int rightRes, boolean last) {
        List<TuningParam> catalog = engine.tuningCatalog();
        List<TuningParam> fam = VariantATuning.family(catalog, family);
        if (fam.isEmpty()) return;
        VariantATuning.FamilySnapshot snap =
                VariantATuning.snapshot(fam, engine.tuningValues());
        String title = getString(titleRes);
        LinearLayout row = VariantAUi.vertical(this);
        row.setPadding(0, VariantAUi.dp(this, 10), 0, VariantAUi.dp(this, 11));
        LinearLayout head = VariantAUi.horizontal(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView titleView = VariantAUi.text(this, title, 15f, VariantAUi.INK,
                VariantAUi.WEIGHT_BOLD);
        titleView.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(titleView);
        final TextView valuePill = VariantAUi.text(this, "", 10.5f, VariantAUi.INK,
                VariantAUi.WEIGHT_BOLD);
        valuePill.setTypeface(VariantAUi.mono(), Typeface.BOLD);
        valuePill.setPadding(VariantAUi.dp(this, 7), VariantAUi.dp(this, 4),
                VariantAUi.dp(this, 7), VariantAUi.dp(this, 4));
        valuePill.setBackground(VariantAUi.roundedStroke(this, VariantAUi.PAPER3,
                VariantAUi.LINE, 1f, 9f));
        if (snap.uniformOffset) {
            valuePill.setText(str(R.string.variant_a_typing_knob_offset,
                    VariantATuning.formatOffset(snap.averageOffset),
                    VariantATuning.formatRatio(snap.averageValue)));
        } else {
            valuePill.setText(str(R.string.variant_a_typing_knob_offset_mixed,
                    VariantATuning.formatRatio(snap.averageValue)));
        }
        head.addView(valuePill);
        row.addView(head);
        float from = (float) snap.minOffset;
        float to = (float) snap.maxOffset;
        if (to <= from) to = from + 0.001f;
        Slider slider = VariantAUi.slider(this, from, to, 0f,
                (float) VariantATuning.clamp(snap.averageOffset, from, to),
                VariantAUi.ORANGE);
        slider.setContentDescription(title);
        row.addView(slider, VariantAUi.lpMatchWrap(this, -4));
        LinearLayout ends = VariantAUi.horizontal(this);
        TextView left = VariantAUi.text(this, getString(leftRes), 10.5f,
                VariantAUi.MUTED, VariantAUi.WEIGHT_MEDIUM);
        left.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        ends.addView(left);
        TextView right = VariantAUi.text(this, getString(rightRes), 10.5f,
                VariantAUi.MUTED, VariantAUi.WEIGHT_MEDIUM);
        right.setGravity(Gravity.END);
        ends.addView(right);
        row.addView(ends, VariantAUi.lpMatchWrap(this, -6));
        TextView what = VariantAUi.text(this, getString(whatRes), 11.5f,
                VariantAUi.MUTED, VariantAUi.WEIGHT_REGULAR);
        what.setLineSpacing(0f, 1.22f);
        row.addView(what, VariantAUi.lpMatchWrap(this, 4));
        double minLimit = Double.POSITIVE_INFINITY;
        double maxLimit = Double.NEGATIVE_INFINITY;
        for (TuningParam p : fam) {
            minLimit = Math.min(minLimit, p.minValue);
            maxLimit = Math.max(maxLimit, p.maxValue);
        }
        TextView bounds = VariantAUi.text(this, str(R.string.variant_a_typing_knob_bounds,
                VariantATuning.formatRatio(minLimit), VariantATuning.formatRatio(maxLimit),
                VariantATuning.formatRatio(snap.defaultMin),
                VariantATuning.formatRatio(snap.defaultMax)), 10.5f, VariantAUi.INK2,
                VariantAUi.WEIGHT_MEDIUM);
        bounds.setTypeface(VariantAUi.mono(), Typeface.BOLD);
        row.addView(bounds, VariantAUi.lpMatchWrap(this, 4));
        if (!snap.uniformOffset) {
            TextView mixed = VariantAUi.text(this,
                    getString(R.string.variant_a_typing_knob_mixed_note), 10.5f,
                    VariantAUi.MUTED, VariantAUi.WEIGHT_REGULAR);
            row.addView(mixed, VariantAUi.lpMatchWrap(this, 2));
        }
        slider.addOnChangeListener((s, value, fromUser) -> {
            if (!fromUser) return;
            double offset = Math.round(value * 1000.0) / 1000.0;
            valuePill.setText(VariantATuning.formatOffset(offset));
        });
        slider.addOnSliderTouchListener(new Slider.OnSliderTouchListener() {
            @Override
            public void onStartTrackingTouch(Slider s) {
            }

            @Override
            public void onStopTrackingTouch(Slider s) {
                double offset = Math.round(s.getValue() * 1000.0) / 1000.0;
                int failed = VariantATuning.applyOffset(fam, offset,
                        (key, value) -> engine.setTuningValue(key, value));
                engine.flushState();
                BetterKbService.notifySettingsChanged();
                logEvent("ev=variant.a.tuning.family family=" + family
                        + " offset=" + VariantATuning.formatOffset(offset)
                        + " failed=" + failed, "variant.a.tuning.family");
                renderScreen("typing_advanced", true);
            }
        });
        parent.addView(row);
    }

    private void addLengthsAndReliefs(LinearLayout content) {
        List<TuningParam> catalog = engine.tuningCatalog();
        LinearLayout lengthsHeader = VariantAUi.sectionHeader(this,
                getString(R.string.variant_a_typing_lengths_title),
                getString(R.string.variant_a_typing_lengths_hint));
        anchors.put("lengths", lengthsHeader);
        content.addView(lengthsHeader, VariantAUi.lpMatchWrap(this, 20));
        LinearLayout lengthsPanel = VariantAUi.vertical(this);
        lengthsPanel.setBackground(VariantAUi.roundedStroke(this, VariantAUi.PAPER2,
                VariantAUi.LINE, 1f, 22f));
        lengthsPanel.setPadding(VariantAUi.dp(this, 14), VariantAUi.dp(this, 4),
                VariantAUi.dp(this, 14), VariantAUi.dp(this, 10));
        content.addView(lengthsPanel, VariantAUi.lpMatchWrap(this, 8));
        TuningParam shortP = VariantATuning.find(catalog, VariantATuning.KEY_SHORT_LEN);
        TuningParam mediumP = VariantATuning.find(catalog, VariantATuning.KEY_MEDIUM_LEN);
        TuningParam longP = VariantATuning.find(catalog, VariantATuning.KEY_LONG_LEN);
        if (shortP != null) {
            addParamSlider(lengthsPanel, shortP,
                    getString(R.string.variant_a_typing_length_short_title),
                    getString(R.string.variant_a_typing_length_short_what), 0, false);
            if (mediumP != null) lengthsPanel.addView(VariantAUi.horizontalLine(this, 0));
        }
        if (mediumP != null) {
            addParamSlider(lengthsPanel, mediumP,
                    getString(R.string.variant_a_typing_length_medium_title),
                    getString(R.string.variant_a_typing_length_medium_what), 0, false);
            if (longP != null) lengthsPanel.addView(VariantAUi.horizontalLine(this, 0));
        }
        if (longP != null) {
            addParamSlider(lengthsPanel, longP,
                    getString(R.string.variant_a_typing_length_long_title),
                    getString(R.string.variant_a_typing_length_long_what), 0, true);
        }

        LinearLayout reliefHeader = VariantAUi.sectionHeader(this,
                getString(R.string.variant_a_typing_reliefs_title),
                getString(R.string.variant_a_typing_reliefs_hint));
        anchors.put("reliefs", reliefHeader);
        content.addView(reliefHeader, VariantAUi.lpMatchWrap(this, 18));
        LinearLayout reliefPanel = VariantAUi.vertical(this);
        reliefPanel.setBackground(VariantAUi.roundedStroke(this, VariantAUi.PAPER2,
                VariantAUi.LINE, 1f, 22f));
        reliefPanel.setPadding(VariantAUi.dp(this, 14), VariantAUi.dp(this, 4),
                VariantAUi.dp(this, 14), VariantAUi.dp(this, 10));
        content.addView(reliefPanel, VariantAUi.lpMatchWrap(this, 8));
        TuningParam elongConf = VariantATuning.find(catalog,
                VariantATuning.KEY_RELIEF_ELONG_CONF);
        TuningParam userConf = VariantATuning.find(catalog,
                VariantATuning.KEY_RELIEF_USER_CONF);
        TuningParam elongMargin = VariantATuning.find(catalog,
                VariantATuning.KEY_RELIEF_ELONG_MARGIN);
        if (elongConf != null) {
            addParamSlider(reliefPanel, elongConf,
                    getString(R.string.variant_a_typing_relief_elong_title),
                    getString(R.string.variant_a_typing_relief_elong_what), 1, false);
            if (userConf != null || elongMargin != null) {
                reliefPanel.addView(VariantAUi.horizontalLine(this, 0));
            }
        }
        if (userConf != null) {
            addParamSlider(reliefPanel, userConf,
                    getString(R.string.variant_a_typing_relief_user_title),
                    getString(R.string.variant_a_typing_relief_user_what), 1, false);
            if (elongMargin != null) reliefPanel.addView(VariantAUi.horizontalLine(this, 0));
        }
        if (elongMargin != null) {
            addParamSlider(reliefPanel, elongMargin,
                    getString(R.string.variant_a_typing_relief_margin_title),
                    getString(R.string.variant_a_typing_relief_margin_what), 1, true);
        }
    }

    private void addParamSlider(LinearLayout parent, TuningParam p, String title, String what,
                                int mode, boolean last) {
        double current = engine.tuningValue(p.key) == null
                ? p.defaultValue : engine.tuningValue(p.key);
        LinearLayout row = VariantAUi.vertical(this);
        row.setPadding(0, VariantAUi.dp(this, 10), 0, VariantAUi.dp(this, 11));
        LinearLayout head = VariantAUi.horizontal(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView titleView = VariantAUi.text(this, title, 14.5f, VariantAUi.INK,
                VariantAUi.WEIGHT_BOLD);
        titleView.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(titleView);
        final TextView pill = VariantAUi.text(this, "", 10.5f, VariantAUi.INK,
                VariantAUi.WEIGHT_BOLD);
        pill.setTypeface(VariantAUi.mono(), Typeface.BOLD);
        pill.setPadding(VariantAUi.dp(this, 7), VariantAUi.dp(this, 4),
                VariantAUi.dp(this, 7), VariantAUi.dp(this, 4));
        pill.setBackground(VariantAUi.roundedStroke(this, VariantAUi.PAPER3,
                VariantAUi.LINE, 1f, 9f));
        if (mode == 0) {
            pill.setText(str(R.string.variant_a_typing_length_value,
                    Math.round(current)));
        } else {
            pill.setText(VariantATuning.formatRatio(current));
        }
        head.addView(pill);
        row.addView(head);
        float step = p.isInt() ? 1f : 0f;
        Slider slider = VariantAUi.slider(this, (float) p.minValue, (float) p.maxValue,
                step, (float) p.clamp(current), VariantAUi.ORANGE);
        slider.setContentDescription(title);
        row.addView(slider, VariantAUi.lpMatchWrap(this, -4));
        TextView meta = VariantAUi.text(this, mode == 0
                ? str(R.string.variant_a_typing_length_bounds,
                Math.round(p.minValue), Math.round(p.maxValue), Math.round(p.defaultValue))
                : mode == 1
                ? str(R.string.variant_a_typing_relief_bounds,
                VariantATuning.formatRatio(p.defaultValue))
                : str(R.string.variant_a_typing_detail_meta,
                VariantATuning.formatRatio(p.defaultValue),
                VariantATuning.formatRatio(p.minValue),
                VariantATuning.formatRatio(p.maxValue),
                VariantATuning.formatStep(p.step)), 10.5f, VariantAUi.MUTED,
                VariantAUi.WEIGHT_MEDIUM);
        meta.setTypeface(VariantAUi.mono(), Typeface.BOLD);
        row.addView(meta, VariantAUi.lpMatchWrap(this, 0));
        if (what != null && !what.isEmpty()) {
            TextView whatView = VariantAUi.text(this, what, 11.5f, VariantAUi.MUTED,
                    VariantAUi.WEIGHT_REGULAR);
            whatView.setLineSpacing(0f, 1.22f);
            row.addView(whatView, VariantAUi.lpMatchWrap(this, 4));
        }
        slider.addOnChangeListener((s, value, fromUser) -> {
            if (!fromUser) return;
            if (mode == 0) {
                pill.setText(str(R.string.variant_a_typing_length_value, Math.round(value)));
            } else {
                double rounded = Math.round(value * 1000.0) / 1000.0;
                pill.setText(VariantATuning.formatRatio(rounded));
            }
        });
        slider.addOnSliderTouchListener(new Slider.OnSliderTouchListener() {
            @Override
            public void onStartTrackingTouch(Slider s) {
            }

            @Override
            public void onStopTrackingTouch(Slider s) {
                double target = p.isInt()
                        ? Math.round(s.getValue())
                        : Math.round(s.getValue() * 1000.0) / 1000.0;
                boolean ok = engine.setTuningValue(p.key, target);
                engine.flushState();
                BetterKbService.notifySettingsChanged();
                logEvent("ev=variant.a.tuning.param key=" + p.key + " value=" + target
                        + " ok=" + ok, "variant.a.tuning.param");
                renderScreen("typing_advanced", true);
            }
        });
        parent.addView(row);
    }

    private static int bucketIndex(String bucket) {
        if ("short".equals(bucket)) return 0;
        if ("medium".equals(bucket)) return 1;
        if ("long".equals(bucket)) return 2;
        return 3;
    }

    private static String bucketKey(int index) {
        if (index == 0) return "short";
        if (index == 1) return "medium";
        if (index == 2) return "long";
        return "extra_long";
    }

    private void addDetailTable(LinearLayout content) {
        LinearLayout header = VariantAUi.sectionHeader(this,
                getString(R.string.variant_a_typing_detail_title),
                getString(R.string.variant_a_typing_detail_hint));
        anchors.put("detail", header);
        content.addView(header, VariantAUi.lpMatchWrap(this, 20));
        LinearLayout panel = VariantAUi.vertical(this);
        panel.setBackground(VariantAUi.roundedStroke(this, VariantAUi.PAPER2,
                VariantAUi.LINE, 1f, 22f));
        panel.setPadding(VariantAUi.dp(this, 14), VariantAUi.dp(this, 12),
                VariantAUi.dp(this, 14), VariantAUi.dp(this, 10));
        content.addView(panel, VariantAUi.lpMatchWrap(this, 8));
        TextView note = VariantAUi.text(this,
                getString(R.string.variant_a_typing_detail_note), 11.5f,
                VariantAUi.MUTED, VariantAUi.WEIGHT_REGULAR);
        note.setLineSpacing(0f, 1.25f);
        panel.addView(note);
        if (engine.tuningCatalog().isEmpty()) {
            panel.addView(VariantAUi.text(this,
                    getString(R.string.variant_a_typing_catalog_empty), 12f,
                    VariantAUi.MUTED, VariantAUi.WEIGHT_MEDIUM),
                    VariantAUi.lpMatchWrap(this, 8));
            return;
        }
        String[] langLabels = {
                getString(R.string.variant_a_typing_detail_lang_ru),
                getString(R.string.variant_a_typing_detail_lang_en)
        };
        VariantAUi.Segmented langSeg = new VariantAUi.Segmented(this, langLabels,
                "en".equals(typingDetailLang) ? 1 : 0, VariantAUi.ORANGE, idx -> {
                    typingDetailLang = idx == 0 ? "ru" : "en";
                    renderScreen("typing_advanced", true);
                });
        panel.addView(langSeg, VariantAUi.lpMatchWrap(this, 10));
        String[] bucketLabels = {
                getString(R.string.variant_a_typing_detail_bucket_short),
                getString(R.string.variant_a_typing_detail_bucket_medium),
                getString(R.string.variant_a_typing_detail_bucket_long),
                getString(R.string.variant_a_typing_detail_bucket_extra)
        };
        VariantAUi.Segmented bucketSeg = new VariantAUi.Segmented(this, bucketLabels,
                bucketIndex(typingDetailBucket), VariantAUi.ORANGE, idx -> {
                    typingDetailBucket = bucketKey(idx);
                    renderScreen("typing_advanced", true);
                });
        panel.addView(bucketSeg, VariantAUi.lpMatchWrap(this, 8));
        String[] subgroups = {"confidence_oov", "confidence_known", "evidence_oov",
                "evidence_known", "margin_oov", "margin_known"};
        int[] labels = {
                R.string.variant_a_typing_detail_confidence_oov,
                R.string.variant_a_typing_detail_confidence_known,
                R.string.variant_a_typing_detail_evidence_oov,
                R.string.variant_a_typing_detail_evidence_known,
                R.string.variant_a_typing_detail_margin_oov,
                R.string.variant_a_typing_detail_margin_known
        };
        List<TuningParam> catalog = engine.tuningCatalog();
        panel.addView(VariantAUi.horizontalLine(this, 10));
        for (int i = 0; i < subgroups.length; i++) {
            String key = "calibration." + subgroups[i] + "." + typingDetailLang + "."
                    + typingDetailBucket;
            TuningParam p = VariantATuning.find(catalog, key);
            if (p == null) continue;
            if (i > 0) panel.addView(VariantAUi.horizontalLine(this, 0));
            addParamSlider(panel, p, getString(labels[i]), null, 2,
                    i == subgroups.length - 1);
        }
    }

    private void addToggleGroups(LinearLayout content) {
        LinearLayout header = VariantAUi.sectionHeader(this,
                getString(R.string.variant_a_typing_toggles_title),
                getString(R.string.variant_a_typing_toggles_hint));
        anchors.put("toggles", header);
        content.addView(header, VariantAUi.lpMatchWrap(this, 20));
        int[] groupTitles = {
                R.string.variant_a_typing_group_corrections,
                R.string.variant_a_typing_group_hints,
                R.string.variant_a_typing_group_words,
                R.string.variant_a_typing_group_gestures
        };
        for (int group = 0; group < groupTitles.length; group++) {
            TextView gt = VariantAUi.eyebrow(this, getString(groupTitles[group]),
                    VariantAUi.ORANGE_DEEP);
            LinearLayout.LayoutParams gtLp = VariantAUi.lpMatchWrap(this,
                    group == 0 ? 10 : 14);
            gtLp.leftMargin = VariantAUi.dp(this, 2);
            content.addView(gt, gtLp);
            LinearLayout panel = VariantAUi.vertical(this);
            panel.setBackground(VariantAUi.roundedStroke(this, VariantAUi.PAPER2,
                    VariantAUi.LINE, 1f, 20f));
            panel.setPadding(VariantAUi.dp(this, 8), VariantAUi.dp(this, 4),
                    VariantAUi.dp(this, 8), VariantAUi.dp(this, 4));
            content.addView(panel, VariantAUi.lpMatchWrap(this, 6));
            boolean first = true;
            for (ToggleDef def : TOGGLES) {
                if (def.group != group) continue;
                boolean checked = "incognito".equals(def.key)
                        ? engine.incognito()
                        : Boolean.TRUE.equals(engine.settings().get(def.key));
                VariantAUi.SwitchRow row = VariantAUi.switchRow(this,
                        getString(def.titleRes), getString(def.descRes), checked,
                        VariantAUi.ORANGE, value -> onToggleChanged(def, value));
                anchors.put("switch_" + def.key, row.row);
                if (!first) panel.addView(VariantAUi.horizontalLine(this, 0));
                panel.addView(row.row);
                first = false;
            }
        }
    }

    private void onToggleChanged(ToggleDef def, boolean value) {
        boolean ok;
        if ("incognito".equals(def.key)) {
            ok = engine.setIncognito(value);
        } else {
            ok = engine.setSetting(def.key, value);
        }
        if (ok) engine.flushState();
        BetterKbService.notifySettingsChanged();
        logEvent("ev=variant.a.tuning.toggle key=" + def.key + " value=" + value
                + " ok=" + ok, "variant.a.tuning.toggle");
        if (ok && TuningSettings.isTuningKey(def.key)) {
            DebugMetrics.increment(TuningSettings.METRIC_CHANGE);
        }
        if (!ok && DebugLog.isEnabled()) {
            DebugLog.w(TAG, "ev=variant.a.tuning.toggle.failed key=" + def.key);
        }
        updateTypingSummaryLive();
    }

    private void addTunerSection(LinearLayout content) {
        TunerStatus status = engine.tunerStatus();
        content.addView(VariantAUi.sectionHeader(this,
                getString(R.string.variant_a_typing_tuner_title),
                getString(R.string.variant_a_typing_tuner_hint)),
                VariantAUi.lpMatchWrap(this, 20));
        LinearLayout panel = VariantAUi.vertical(this);
        panel.setBackground(VariantAUi.roundedStroke(this, VariantAUi.PAPER2,
                VariantAUi.LINE, 1f, 22f));
        panel.setPadding(VariantAUi.dp(this, 12), VariantAUi.dp(this, 10),
                VariantAUi.dp(this, 12), VariantAUi.dp(this, 12));
        content.addView(panel, VariantAUi.lpMatchWrap(this, 8));
        TextView desc = VariantAUi.text(this,
                getString(R.string.variant_a_typing_tuner_desc), 11.5f,
                VariantAUi.MUTED, VariantAUi.WEIGHT_REGULAR);
        desc.setLineSpacing(0f, 1.25f);
        panel.addView(desc);
        VariantAUi.SwitchRow row = VariantAUi.switchRow(this,
                getString(R.string.variant_a_typing_tuner_switch),
                getString(status.enabled ? R.string.variant_a_typing_tuner_on
                        : R.string.variant_a_typing_tuner_off), status.enabled,
                VariantAUi.ORANGE, checked -> {
                    boolean ok = engine.setTunerEnabled(checked);
                    if (ok) engine.flushState();
                    BetterKbService.notifySettingsChanged();
                    logEvent("ev=variant.a.tuner.enable value=" + checked + " ok=" + ok,
                            "variant.a.tuner.enable");
                    renderScreen("typing_advanced", true);
                });
        panel.addView(row.row);
        panel.addView(VariantAUi.horizontalLine(this, 4));
        TextView stats = VariantAUi.text(this, str(R.string.variant_a_typing_tuner_stats,
                (int) Math.min(Integer.MAX_VALUE, status.windowSignals),
                (int) Math.min(Integer.MAX_VALUE, status.totalSignals),
                (int) Math.min(Integer.MAX_VALUE, status.applies)), 11.5f,
                VariantAUi.INK2, VariantAUi.WEIGHT_BOLD);
        stats.setTypeface(VariantAUi.mono(), Typeface.BOLD);
        panel.addView(stats, VariantAUi.lpMatchWrap(this, 10));
        String last = status.applies <= 0
                ? getString(R.string.variant_a_typing_tuner_never)
                : String.valueOf(status.lastDeltaMilli);
        panel.addView(VariantAUi.text(this,
                str(R.string.variant_a_typing_tuner_last, last), 11f,
                VariantAUi.MUTED, VariantAUi.WEIGHT_REGULAR),
                VariantAUi.lpMatchWrap(this, 4));
        if (engine.incognito()) {
            panel.addView(VariantAUi.text(this,
                    getString(R.string.variant_a_typing_tuner_incognito), 11.5f,
                    VariantAUi.DANGER_DEEP, VariantAUi.WEIGHT_BOLD),
                    VariantAUi.lpMatchWrap(this, 6));
        }
        int window = (int) Math.min(Integer.MAX_VALUE, status.windowSignals);
        boolean enough = window >= 24;
        TextView readiness = VariantAUi.text(this, enough
                ? getString(R.string.variant_a_typing_tuner_ready)
                : str(R.string.variant_a_typing_tuner_need, Math.max(0, 24 - window)),
                11.5f, enough ? VariantAUi.OK : VariantAUi.MUTED,
                VariantAUi.WEIGHT_BOLD);
        panel.addView(readiness, VariantAUi.lpMatchWrap(this, 6));
        LinearLayout buttons = VariantAUi.horizontal(this);
        VariantATactileButton apply = VariantAUi.outlineButton(this,
                getString(R.string.variant_a_typing_tuner_apply));
        apply.setEnabled(enough);
        apply.setAlpha(enough ? 1f : 0.42f);
        apply.setTextSize(11.5f);
        apply.setPadding(VariantAUi.dp(this, 8), VariantAUi.dp(this, 8),
                VariantAUi.dp(this, 8), VariantAUi.dp(this, 8));
        LinearLayout.LayoutParams applyLp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        applyLp.rightMargin = VariantAUi.dp(this, 8);
        buttons.addView(apply, applyLp);
        VariantATactileButton reset = VariantAUi.outlineButton(this,
                getString(R.string.variant_a_typing_tuner_reset));
        reset.setTextSize(11.5f);
        reset.setPadding(VariantAUi.dp(this, 8), VariantAUi.dp(this, 8),
                VariantAUi.dp(this, 8), VariantAUi.dp(this, 8));
        reset.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        buttons.addView(reset);
        panel.addView(buttons, VariantAUi.lpMatchWrap(this, 10));
        apply.setOnClickListener(v -> {
            boolean ok = engine.applyTuner();
            if (ok) engine.flushState();
            BetterKbService.notifySettingsChanged();
            logEvent("ev=variant.a.tuner.apply ok=" + ok, "variant.a.tuner.apply");
            Toast.makeText(this, getString(ok
                    ? R.string.variant_a_typing_tuner_applied
                    : R.string.variant_a_typing_tuner_apply_failed),
                    Toast.LENGTH_SHORT).show();
            renderScreen("typing_advanced", true);
        });
        reset.setOnClickListener(v -> {
            boolean ok = engine.resetTuner();
            if (ok) engine.flushState();
            BetterKbService.notifySettingsChanged();
            logEvent("ev=variant.a.tuner.reset ok=" + ok, "variant.a.tuner.reset");
            Toast.makeText(this, R.string.variant_a_typing_tuner_reset_done,
                    Toast.LENGTH_SHORT).show();
            renderScreen("typing_advanced", true);
        });
    }

    private void addResetAction(LinearLayout content) {
        VariantATactileButton reset = new VariantATactileButton(this);
        reset.setText(R.string.variant_a_typing_reset_button);
        reset.applyStyle(0x1ACF2E24, VariantAUi.DANGER_DEEP, 0, false,
                0x33CF2E24, 1f, 16f);
        reset.setLayoutParams(VariantAUi.lpMatchWrap(this, 0));
        reset.setOnClickListener(v -> showResetDialog());
        anchors.put("reset_tuning", reset);
        content.addView(reset, VariantAUi.lpMatchWrap(this, 18));
        TextView foot = VariantAUi.text(this,
                getString(R.string.variant_a_typing_reset_footnote), 11.5f,
                VariantAUi.MUTED, VariantAUi.WEIGHT_REGULAR);
        foot.setGravity(Gravity.CENTER);
        content.addView(foot, VariantAUi.lpMatchWrap(this, 8));
    }

    private void showResetDialog() {
        LinearLayout box = VariantAUi.vertical(this);
        box.setPadding(VariantAUi.dp(this, 22), VariantAUi.dp(this, 18),
                VariantAUi.dp(this, 22), VariantAUi.dp(this, 4));
        box.addView(VariantAUi.eyebrow(this,
                getString(R.string.variant_a_reset_kicker), VariantAUi.ORANGE_DEEP));
        box.addView(VariantAUi.text(this,
                getString(R.string.variant_a_reset_title), 22f, VariantAUi.INK,
                VariantAUi.WEIGHT_BOLD), VariantAUi.lpMatchWrap(this, 6));
        TextView msg = VariantAUi.text(this,
                getString(R.string.variant_a_reset_message), 13f, VariantAUi.INK2,
                VariantAUi.WEIGHT_REGULAR);
        msg.setLineSpacing(0f, 1.25f);
        box.addView(msg, VariantAUi.lpMatchWrap(this, 6));
        box.addView(addResetRow(box, R.drawable.variant_a_ic_reset, VariantAUi.INK2,
                getString(R.string.variant_a_reset_returns)), VariantAUi.lpMatchWrap(this, 8));
        box.addView(addResetRow(box, R.drawable.variant_a_ic_check, VariantAUi.OK,
                getString(R.string.variant_a_reset_keeps)), VariantAUi.lpMatchWrap(this, 8));
        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setView(box)
                .setNegativeButton(R.string.variant_a_reset_cancel, null)
                .setPositiveButton(R.string.variant_a_reset_confirm,
                        (d, which) -> performResetTuning())
                .create();
        dialog.setOnShowListener(d -> {
            styleAlertDialog(dialog);
            android.widget.Button pos = dialog.getButton(
                    android.content.DialogInterface.BUTTON_POSITIVE);
            if (pos != null) pos.setTextColor(VariantAUi.DANGER_DEEP);
            android.widget.Button neg = dialog.getButton(
                    android.content.DialogInterface.BUTTON_NEGATIVE);
            if (neg != null) neg.setTextColor(VariantAUi.INK2);
        });
        dialog.show();
    }

    private View addResetRow(LinearLayout box, int iconRes, int iconTint, String text) {
        LinearLayout row = VariantAUi.horizontal(this);
        row.setGravity(Gravity.TOP);
        row.setPadding(VariantAUi.dp(this, 10), VariantAUi.dp(this, 9),
                VariantAUi.dp(this, 10), VariantAUi.dp(this, 9));
        row.setBackground(VariantAUi.roundedStroke(this, VariantAUi.PAPER2,
                VariantAUi.LINE, 1f, 12f));
        AppCompatImageView icon = VariantAUi.icon(this, iconRes, iconTint, 17);
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(
                VariantAUi.dp(this, 17), VariantAUi.dp(this, 17));
        iconLp.rightMargin = VariantAUi.dp(this, 8);
        iconLp.topMargin = VariantAUi.dp(this, 1);
        row.addView(icon, iconLp);
        TextView tv = VariantAUi.text(this, text, 12.5f, VariantAUi.INK2,
                VariantAUi.WEIGHT_MEDIUM);
        tv.setLineSpacing(0f, 1.25f);
        row.addView(tv);
        LinearLayout.LayoutParams lp = VariantAUi.lpMatchWrap(this, 0);
        row.setLayoutParams(lp);
        return row;
    }

    private void performResetTuning() {
        TuningSettings.ApplyResult result = engine.resetTuning();
        engine.flushState();
        logTuningApply(null, result);
        BetterKbService.notifySettingsChanged();
        if (!result.failed.isEmpty()) {
            Toast.makeText(this, str(R.string.variant_a_reset_failed,
                    String.join(", ", result.failed)), Toast.LENGTH_LONG).show();
        } else {
            Toast.makeText(this, R.string.variant_a_reset_done, Toast.LENGTH_SHORT).show();
        }
        renderScreen("typing_advanced", true);
    }

    private String soundTestNote(boolean sound, int volume, boolean vibrate,
                                 boolean haptic, int duration) {
        if (!sound && !vibrate) return getString(R.string.variant_a_sound_note_off);
        if (!vibrate) return str(R.string.variant_a_sound_note_novib, volume);
        if (!sound) return str(R.string.variant_a_sound_note_muted, duration);
        return str(R.string.variant_a_sound_note, volume, duration);
    }

    private String volumeWord(boolean sound, int volume) {
        if (!sound) return getString(R.string.variant_a_sound_volume_off);
        if (volume <= 0) return getString(R.string.variant_a_sound_volume_0);
        if (volume <= 30) return getString(R.string.variant_a_sound_volume_30);
        if (volume <= 60) return getString(R.string.variant_a_sound_volume_60);
        if (volume <= 85) return getString(R.string.variant_a_sound_volume_85);
        return getString(R.string.variant_a_sound_volume_100);
    }

    private void updateVolumeBars(View[] bars, boolean sound, int volume) {
        if (bars == null) return;
        float[] base = {0.5f, 0.72f, 0.95f, 0.62f, 0.82f, 1f, 0.56f, 0.78f, 0.9f,
                0.66f, 0.8f, 0.52f};
        int lit = sound ? (int) Math.ceil(volume / 100.0 * bars.length) : 0;
        float factor = sound ? Math.max(0.22f, volume / 100f) : 0.22f;
        for (int i = 0; i < bars.length && i < base.length; i++) {
            View bar = bars[i];
            if (bar == null) continue;
            int heightDp = Math.max(8, Math.round(base[i] * factor * 30f));
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) bar.getLayoutParams();
            lp.height = VariantAUi.dp(this, heightDp);
            bar.setLayoutParams(lp);
            bar.setBackground(VariantAUi.rounded(this,
                    i < lit ? VariantAUi.BLUE : VariantAUi.TRACK_OFF, 2f));
        }
    }

    private View buildSound() {
        LinearLayout root = screenRoot();
        addTopbar(root, getString(R.string.variant_a_sound_eyebrow),
                getString(R.string.variant_a_sound_title), VariantAUi.BLUE, null);
        LinearLayout content = addScrollContent(root, 4, 34);

        final boolean sound = prefs.getBoolean("sound", true);
        final int volume = Math.max(0, Math.min(100, prefs.getInt("sound_volume", 60)));
        final boolean vibrate = prefs.getBoolean("vibrate", true);
        final boolean haptic = Boolean.TRUE.equals(engine.settings().get("flag_haptic_ticks"));
        final int duration = HapticSettings.clampDuration(prefs.getInt(
                HapticSettings.DURATION_KEY, HapticSettings.DEFAULT_DURATION_MS));

        LinearLayout hero = VariantAUi.vertical(this);
        hero.setBackground(VariantAUi.shadowCardBackground(this, VariantAUi.BLUE,
                0xFF1B3A9E, 24f, 3f, 0, 0f));
        hero.setPadding(VariantAUi.dp(this, 16), VariantAUi.dp(this, 16),
                VariantAUi.dp(this, 16), VariantAUi.dp(this, 19));
        LinearLayout heroTop = VariantAUi.horizontal(this);
        heroTop.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout copy = VariantAUi.vertical(this);
        copy.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        copy.addView(VariantAUi.eyebrow(this,
                getString(R.string.variant_a_sound_hero_eyebrow), 0xFFC7D4FF));
        copy.addView(VariantAUi.text(this,
                getString(R.string.variant_a_sound_hero_title), 22f, VariantAUi.CREAM,
                VariantAUi.WEIGHT_BOLD), VariantAUi.lpMatchWrap(this, 6));
        TextView desc = VariantAUi.text(this,
                getString(R.string.variant_a_sound_hero_desc), 12f, 0xFFE0E7FF,
                VariantAUi.WEIGHT_REGULAR);
        desc.setLineSpacing(0f, 1.25f);
        copy.addView(desc, VariantAUi.lpMatchWrap(this, 6));
        heroTop.addView(copy);
        TextView spaceKey = VariantAUi.text(this,
                getString(R.string.variant_a_sound_key_space), 14f, VariantAUi.INK_FIXED_DARK,
                VariantAUi.WEIGHT_BOLD);
        spaceKey.setGravity(Gravity.CENTER);
        spaceKey.setBackground(VariantAUi.shadowFace(this, VariantAUi.CREAM,
                0xFF102A78, true, 16f, 0, 0f));
        spaceKey.setClickable(true);
        spaceKey.setFocusable(true);
        LinearLayout.LayoutParams keyLp = new LinearLayout.LayoutParams(
                VariantAUi.dp(this, 88), VariantAUi.dp(this, 64));
        keyLp.leftMargin = VariantAUi.dp(this, 8);
        spaceKey.setOnClickListener(v -> {
            v.animate().scaleX(0.94f).scaleY(0.94f).setDuration(70)
                    .withEndAction(() -> v.animate().scaleX(1f).scaleY(1f)
                            .setDuration(100).start()).start();
            playTestKey();
        });
        heroTop.addView(spaceKey, keyLp);
        hero.addView(heroTop);
        View heroLine = new View(this);
        heroLine.setBackgroundColor(0x33FFFFFF);
        LinearLayout.LayoutParams hl = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, VariantAUi.dp(this, 1));
        hl.topMargin = VariantAUi.dp(this, 12);
        hero.addView(heroLine, hl);
        final TextView noteView = VariantAUi.text(this,
                soundTestNote(sound, volume, vibrate, haptic, duration), 10.5f,
                0xFFE0E7FF, VariantAUi.WEIGHT_BOLD);
        noteView.setTypeface(VariantAUi.mono(), Typeface.BOLD);
        hero.addView(noteView, VariantAUi.lpMatchWrap(this, 10));
        content.addView(hero, VariantAUi.lpMatchWrap(this, 0));

        // Sound panel.
        LinearLayout soundPanel = VariantAUi.vertical(this);
        soundPanel.setBackground(VariantAUi.roundedStroke(this, VariantAUi.PAPER2,
                VariantAUi.LINE, 1f, 22f));
        soundPanel.setPadding(VariantAUi.dp(this, 10), VariantAUi.dp(this, 10),
                VariantAUi.dp(this, 12), VariantAUi.dp(this, 12));
        content.addView(soundPanel, VariantAUi.lpMatchWrap(this, 14));
        VariantAUi.SwitchRow soundRow = VariantAUi.switchRow(this,
                getString(R.string.variant_a_sound_sound_title),
                getString(R.string.variant_a_sound_sound_sub), sound, VariantAUi.BLUE,
                checked -> {
                    prefs.edit().putBoolean("sound", checked).apply();
                    BetterKbService.notifySettingsChanged();
                    logEvent("ev=variant.a.sound.value sound=" + checked,
                            "variant.a.sound.value");
                    renderScreen("sound", true);
                });
        soundPanel.addView(soundRow.row);

        LinearLayout volumeBlock = VariantAUi.vertical(this);
        volumeBlock.setPadding(VariantAUi.dp(this, 4), VariantAUi.dp(this, 4),
                VariantAUi.dp(this, 4), VariantAUi.dp(this, 6));
        volumeBlock.setAlpha(sound ? 1f : 0.55f);
        soundPanel.addView(volumeBlock, VariantAUi.lpMatchWrap(this, 2));
        LinearLayout volumeHead = VariantAUi.horizontal(this);
        volumeHead.setGravity(Gravity.CENTER_VERTICAL);
        TextView volumeTitle = VariantAUi.text(this,
                getString(R.string.variant_a_sound_volume_title), 14.5f,
                VariantAUi.INK, VariantAUi.WEIGHT_BOLD);
        volumeTitle.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        volumeHead.addView(volumeTitle);
        final TextView volumePill = VariantAUi.text(this,
                str(R.string.variant_a_sound_volume_value, volume), 10.5f,
                VariantAUi.INK, VariantAUi.WEIGHT_BOLD);
        volumePill.setTypeface(VariantAUi.mono(), Typeface.BOLD);
        volumePill.setPadding(VariantAUi.dp(this, 7), VariantAUi.dp(this, 4),
                VariantAUi.dp(this, 7), VariantAUi.dp(this, 4));
        volumePill.setBackground(VariantAUi.roundedStroke(this, VariantAUi.PAPER3,
                VariantAUi.LINE, 1f, 9f));
        volumeHead.addView(volumePill);
        volumeBlock.addView(volumeHead, VariantAUi.lpMatchWrap(this, 0));
        final Slider volumeSlider = VariantAUi.slider(this, 0f, 100f, 5f,
                (float) volume, VariantAUi.BLUE);
        volumeSlider.setContentDescription(getString(R.string.variant_a_sound_volume_title));
        volumeSlider.setEnabled(sound);
        volumeBlock.addView(volumeSlider, VariantAUi.lpMatchWrap(this, -4));
        LinearLayout volumeEnds = VariantAUi.horizontal(this);
        TextView quiet = VariantAUi.text(this,
                getString(R.string.variant_a_sound_volume_left), 10.5f,
                VariantAUi.MUTED, VariantAUi.WEIGHT_MEDIUM);
        quiet.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        volumeEnds.addView(quiet);
        TextView loud = VariantAUi.text(this,
                getString(R.string.variant_a_sound_volume_right), 10.5f,
                VariantAUi.MUTED, VariantAUi.WEIGHT_MEDIUM);
        loud.setGravity(Gravity.END);
        volumeEnds.addView(loud);
        volumeBlock.addView(volumeEnds, VariantAUi.lpMatchWrap(this, -6));
        LinearLayout meterRow = VariantAUi.horizontal(this);
        meterRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout barsRow = VariantAUi.horizontal(this);
        barsRow.setGravity(Gravity.BOTTOM);
        barsRow.setLayoutParams(new LinearLayout.LayoutParams(0,
                VariantAUi.dp(this, 32), 1f));
        View[] bars = new View[12];
        for (int i = 0; i < bars.length; i++) {
            View bar = new View(this);
            LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(
                    VariantAUi.dp(this, 5), VariantAUi.dp(this, 10));
            barLp.rightMargin = VariantAUi.dp(this, 2);
            bar.setLayoutParams(barLp);
            barsRow.addView(bar);
            bars[i] = bar;
        }
        updateVolumeBars(bars, sound, volume);
        meterRow.addView(barsRow);
        final TextView volumeDesc = VariantAUi.text(this, volumeWord(sound, volume),
                11.5f, VariantAUi.INK2, VariantAUi.WEIGHT_BOLD);
        volumeDesc.setGravity(Gravity.END);
        LinearLayout.LayoutParams descLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        descLp.leftMargin = VariantAUi.dp(this, 10);
        meterRow.addView(volumeDesc, descLp);
        volumeBlock.addView(meterRow, VariantAUi.lpMatchWrap(this, 8));
        volumeSlider.addOnChangeListener((slider, value, fromUser) -> {
            if (!fromUser) return;
            int vol = Math.max(0, Math.min(100, Math.round(value)));
            volumePill.setText(str(R.string.variant_a_sound_volume_value, vol));
            volumeDesc.setText(volumeWord(sound, vol));
            updateVolumeBars(bars, sound, vol);
            noteView.setText(soundTestNote(sound, vol, vibrate, haptic, duration));
        });
        volumeSlider.addOnSliderTouchListener(new Slider.OnSliderTouchListener() {
            @Override public void onStartTrackingTouch(Slider s) {}
            @Override public void onStopTrackingTouch(Slider s) {
                int vol = Math.max(0, Math.min(100, Math.round(s.getValue())));
                prefs.edit().putInt("sound_volume", vol).apply();
                BetterKbService.notifySettingsChanged();
                logEvent("ev=variant.a.sound.volume value=" + vol,
                        "variant.a.sound.volume");
            }
        });

        // Vibration panel.
        LinearLayout vibPanel = VariantAUi.vertical(this);
        vibPanel.setBackground(VariantAUi.roundedStroke(this, VariantAUi.PAPER2,
                VariantAUi.LINE, 1f, 22f));
        vibPanel.setPadding(VariantAUi.dp(this, 10), VariantAUi.dp(this, 10),
                VariantAUi.dp(this, 12), VariantAUi.dp(this, 12));
        content.addView(vibPanel, VariantAUi.lpMatchWrap(this, 12));
        VariantAUi.SwitchRow vibrateRow = VariantAUi.switchRow(this,
                getString(R.string.variant_a_sound_vibrate_title),
                getString(R.string.variant_a_sound_vibrate_sub), vibrate,
                VariantAUi.BLUE, checked -> {
                    prefs.edit().putBoolean("vibrate", checked).apply();
                    BetterKbService.notifySettingsChanged();
                    logEvent("ev=variant.a.sound.vibrate value=" + checked,
                            "variant.a.sound.vibrate");
                    renderScreen("sound", true);
                });
        vibPanel.addView(vibrateRow.row);
        vibPanel.addView(VariantAUi.horizontalLine(this, 0));
        LinearLayout hapticBlock = VariantAUi.vertical(this);
        hapticBlock.setPadding(VariantAUi.dp(this, 4), VariantAUi.dp(this, 2),
                VariantAUi.dp(this, 4), VariantAUi.dp(this, 6));
        hapticBlock.setAlpha(vibrate ? 1f : 0.45f);
        vibPanel.addView(hapticBlock, VariantAUi.lpMatchWrap(this, 2));
        VariantAUi.SwitchRow hapticRow = VariantAUi.switchRow(this,
                getString(R.string.variant_a_sound_haptic_title),
                getString(R.string.variant_a_sound_haptic_sub), haptic,
                VariantAUi.BLUE, checked -> {
                    engine.setSetting("flag_haptic_ticks", checked);
                    engine.flushState();
                    BetterKbService.notifySettingsChanged();
                    logEvent("ev=variant.a.sound.haptic_ticks value=" + checked,
                            "variant.a.sound.haptic_ticks");
                    renderScreen("sound", true);
                });
        hapticRow.setEnabledState(vibrate);
        hapticBlock.addView(hapticRow.row);
        if (vibrate && haptic) {
            final int[] currentDuration = {duration};
            LinearLayout durBlock = VariantAUi.vertical(this);
            durBlock.setPadding(VariantAUi.dp(this, 0), VariantAUi.dp(this, 4),
                    VariantAUi.dp(this, 0), VariantAUi.dp(this, 2));
            LinearLayout durHead = VariantAUi.horizontal(this);
            durHead.setGravity(Gravity.CENTER_VERTICAL);
            TextView durTitle = VariantAUi.text(this,
                    getString(R.string.variant_a_sound_duration_title), 14f,
                    VariantAUi.INK, VariantAUi.WEIGHT_BOLD);
            durTitle.setLayoutParams(new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            durHead.addView(durTitle);
            final TextView durPill = VariantAUi.text(this,
                    str(R.string.variant_a_sound_duration_value, duration), 10.5f,
                    VariantAUi.INK, VariantAUi.WEIGHT_BOLD);
            durPill.setTypeface(VariantAUi.mono(), Typeface.BOLD);
            durPill.setPadding(VariantAUi.dp(this, 7), VariantAUi.dp(this, 4),
                    VariantAUi.dp(this, 7), VariantAUi.dp(this, 4));
            durPill.setBackground(VariantAUi.roundedStroke(this, VariantAUi.PAPER3,
                    VariantAUi.LINE, 1f, 9f));
            durHead.addView(durPill);
            durBlock.addView(durHead, VariantAUi.lpMatchWrap(this, 0));
            final Slider durSlider = VariantAUi.slider(this, 1f, 80f, 1f,
                    (float) duration, VariantAUi.BLUE);
            durSlider.setContentDescription(getString(
                    R.string.variant_a_sound_duration_title));
            durBlock.addView(durSlider, VariantAUi.lpMatchWrap(this, -4));
            LinearLayout durEnds = VariantAUi.horizontal(this);
            TextView shortEnd = VariantAUi.text(this,
                    getString(R.string.variant_a_sound_duration_left), 10.5f,
                    VariantAUi.MUTED, VariantAUi.WEIGHT_MEDIUM);
            shortEnd.setLayoutParams(new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            durEnds.addView(shortEnd);
            TextView longEnd = VariantAUi.text(this,
                    getString(R.string.variant_a_sound_duration_right), 10.5f,
                    VariantAUi.MUTED, VariantAUi.WEIGHT_MEDIUM);
            longEnd.setGravity(Gravity.END);
            durEnds.addView(longEnd);
            durBlock.addView(durEnds, VariantAUi.lpMatchWrap(this, -6));
            LinearLayout hapticDemo = VariantAUi.horizontal(this);
            hapticDemo.setGravity(Gravity.CENTER_VERTICAL);
            final View[] pulses = new View[3];
            int[] pulseSizes = {10, 14, 18};
            int[] pulseAlphas = {0x66, 0x99, 0xFF};
            for (int i = 0; i < 3; i++) {
                View pulse = new View(this);
                pulse.setBackground(VariantAUi.ovalFill(this,
                        VariantAUi.withAlpha(VariantAUi.BLUE, pulseAlphas[i]), 0, 0f));
                LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                        VariantAUi.dp(this, pulseSizes[i]),
                        VariantAUi.dp(this, pulseSizes[i]));
                plp.rightMargin = VariantAUi.dp(this, 4);
                hapticDemo.addView(pulse, plp);
                pulses[i] = pulse;
            }
            View spacer = new View(this);
            spacer.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
            hapticDemo.addView(spacer);
            VariantATactileButton testHaptic = VariantAUi.inkSmallButton(this,
                    getString(R.string.variant_a_sound_test_haptic));
            testHaptic.setOnClickListener(v -> {
                int ms = currentDuration[0];
                vibrateOnce(ms);
                for (int i = 0; i < pulses.length; i++) {
                    pulses[i].animate().scaleX(1.35f).scaleY(1.35f).setDuration(90)
                            .setStartDelay(i * 55L)
                            .withEndAction(() -> pulses[0].animate().scaleX(1f)
                                    .scaleY(1f).setDuration(140).start())
                            .start();
                }
                logEvent("ev=variant.a.sound.haptic_test duration=" + ms,
                        "variant.a.sound.haptic_test");
            });
            hapticDemo.addView(testHaptic);
            durBlock.addView(hapticDemo, VariantAUi.lpMatchWrap(this, 10));
            durSlider.addOnChangeListener((slider, value, fromUser) -> {
                if (!fromUser) return;
                int ms = Math.max(1, Math.min(80, Math.round(value)));
                currentDuration[0] = ms;
                durPill.setText(str(R.string.variant_a_sound_duration_value, ms));
                noteView.setText(soundTestNote(sound, volume, true, true, ms));
            });
            durSlider.addOnSliderTouchListener(new Slider.OnSliderTouchListener() {
                @Override public void onStartTrackingTouch(Slider s) {}
                @Override public void onStopTrackingTouch(Slider s) {
                    int ms = HapticSettings.clampDuration(Math.round(s.getValue()));
                    prefs.edit().putInt(HapticSettings.DURATION_KEY, ms).apply();
                    BetterKbService.notifySettingsChanged();
                    logEvent("ev=variant.a.sound.duration value=" + ms,
                            "variant.a.sound.duration");
                }
            });
            hapticBlock.addView(durBlock);
        } else if (!vibrate) {
            TextView off = VariantAUi.text(this,
                    getString(R.string.variant_a_sound_vibrate_sub), 11.5f,
                    VariantAUi.MUTED, VariantAUi.WEIGHT_REGULAR);
            off.setVisibility(View.GONE);
        }

        TextView foot = VariantAUi.text(this,
                getString(R.string.variant_a_sound_footnote), 12f, VariantAUi.MUTED,
                VariantAUi.WEIGHT_REGULAR);
        foot.setLineSpacing(0f, 1.3f);
        content.addView(foot, VariantAUi.lpMatchWrap(this, 14));
        return root;
    }

    private void playTestKey() {
        boolean sound = prefs.getBoolean("sound", true);
        boolean vibrate = prefs.getBoolean("vibrate", true);
        int volume = Math.max(0, Math.min(100, prefs.getInt("sound_volume", 60)));
        boolean haptic = Boolean.TRUE.equals(engine.settings().get("flag_haptic_ticks"));
        int duration = HapticSettings.clampDuration(prefs.getInt(
                HapticSettings.DURATION_KEY, HapticSettings.DEFAULT_DURATION_MS));
        if (sound) {
            AudioManager audio = audioManager();
            if (audio != null) {
                try {
                    audio.playSoundEffect(AudioManager.FX_KEYPRESS_SPACEBAR,
                            volume / 100f);
                } catch (RuntimeException ex) {
                    if (DebugLog.isEnabled()) {
                        DebugLog.w(TAG, "ev=variant.a.sound.play result=error");
                    }
                }
            }
        }
        if (vibrate) {
            if (haptic) {
                vibrateOnce(duration);
            } else {
                View root = getCurrentFocus();
                if (root == null) root = rootView;
                if (root != null) {
                    root.performHapticFeedback(
                            android.view.HapticFeedbackConstants.KEYBOARD_TAP);
                }
            }
        }
        logEvent("ev=variant.a.sound.test sound=" + sound + " vibrate=" + vibrate
                + " volume=" + volume + " duration=" + duration, "variant.a.sound.test");
    }

    private void vibrateOnce(int ms) {
        try {
            Vibrator vibrator;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                VibratorManager manager = (VibratorManager) getSystemService(
                        Context.VIBRATOR_MANAGER_SERVICE);
                vibrator = manager == null ? null : manager.getDefaultVibrator();
            } else {
                vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
            }
            if (vibrator == null || !vibrator.hasVibrator()) return;
            int clamped = Math.max(1, Math.min(HapticSettings.MAX_DURATION_MS, ms));
            vibrator.vibrate(VibrationEffect.createOneShot(clamped,
                    VibrationEffect.DEFAULT_AMPLITUDE));
        } catch (RuntimeException ex) {
            if (DebugLog.isEnabled()) {
                DebugLog.w(TAG, "ev=variant.a.sound.vibrate result=error");
            }
        }
    }

    private void applyLanguage(String code) {
        boolean ok = engine.setLanguage(code);
        if (ok) {
            prefs.edit().putString("language", code).apply();
            engine.flushState();
        }
        BetterKbService.notifySettingsChanged();
        logEvent("ev=variant.a.language value=" + code + " ok=" + ok,
                "variant.a.language");
        renderScreen("language", true);
    }

    private LinearLayout buildLanguageCard(String code, boolean selected) {
        boolean ru = "ru".equals(code);
        LinearLayout card = VariantAUi.horizontal(this);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(VariantAUi.dp(this, 12), VariantAUi.dp(this, 12),
                VariantAUi.dp(this, 10), VariantAUi.dp(this, 12));
        card.setMinimumHeight(VariantAUi.dp(this, 96));
        card.setBackground(VariantAUi.shadowCardBackground(this,
                selected ? VariantAUi.PINK_SOFT : VariantAUi.PAPER3,
                selected ? 0xFFD8BFC9 : 0xFFD8D0C0, 18f, selected ? 3f : 2f,
                selected ? VariantAUi.PINK : VariantAUi.LINE, selected ? 1.8f : 1f));
        card.setClickable(true);
        card.setFocusable(true);
        card.setOnClickListener(v -> applyLanguage(code));
        TextView badge = VariantAUi.text(this, getString(ru
                        ? R.string.variant_a_lang_badge_ru
                        : R.string.variant_a_lang_badge_en), 13f,
                VariantAUi.CREAM, VariantAUi.WEIGHT_BOLD);
        badge.setGravity(Gravity.CENTER);
        badge.setBackground(VariantAUi.rounded(this,
                ru ? VariantAUi.PINK : VariantAUi.STRONG, 12f));
        LinearLayout.LayoutParams badgeLp = new LinearLayout.LayoutParams(
                VariantAUi.dp(this, 42), VariantAUi.dp(this, 42));
        badgeLp.rightMargin = VariantAUi.dp(this, 10);
        card.addView(badge, badgeLp);
        LinearLayout copy = VariantAUi.vertical(this);
        copy.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        copy.addView(VariantAUi.text(this, getString(ru
                ? R.string.variant_a_lang_ru_title : R.string.variant_a_lang_en_title),
                15f, VariantAUi.INK, VariantAUi.WEIGHT_BOLD));
        TextView sub = VariantAUi.text(this, getString(ru
                ? R.string.variant_a_lang_ru_sub : R.string.variant_a_lang_en_sub),
                10.5f, VariantAUi.MUTED, VariantAUi.WEIGHT_REGULAR);
        sub.setLineSpacing(0f, 1.15f);
        copy.addView(sub, VariantAUi.lpMatchWrap(this, 3));
        card.addView(copy);
        TextView check = VariantAUi.text(this, selected ? "✓" : "", 12f,
                VariantAUi.CREAM, VariantAUi.WEIGHT_BOLD);
        check.setGravity(Gravity.CENTER);
        check.setBackground(VariantAUi.ovalFill(this,
                selected ? VariantAUi.INK : Color.TRANSPARENT,
                selected ? 0 : VariantAUi.LINE_STRONG, selected ? 0f : 1.4f));
        LinearLayout.LayoutParams checkLp = new LinearLayout.LayoutParams(
                VariantAUi.dp(this, 22), VariantAUi.dp(this, 22));
        checkLp.leftMargin = VariantAUi.dp(this, 4);
        card.addView(check, checkLp);
        return card;
    }

    private VariantAMiniKeyboardView miniPreview(boolean labels) {
        VariantAMiniKeyboardView view = new VariantAMiniKeyboardView(this);
        view.setLayout(engine.layout());
        view.setTheme(engine.theme());
        view.setDrawLabels(labels);
        view.setLang(engine.lang());
        view.setSpaceLabelMode(prefs.getString("space_label", "layout"));
        view.setOneHandedSide(prefs.getString("one_handed_side", "off"));
        return view;
    }

    private View buildLanguage() {
        LinearLayout root = screenRoot();
        addTopbar(root, getString(R.string.variant_a_lang_eyebrow),
                getString(R.string.variant_a_lang_title), VariantAUi.PINK, null);
        LinearLayout content = addScrollContent(root, 4, 34);

        content.addView(VariantAUi.sectionHeader(this,
                getString(R.string.variant_a_lang_primary_title),
                getString(R.string.variant_a_lang_primary_hint)),
                VariantAUi.lpMatchWrap(this, 8));
        LinearLayout langRow = VariantAUi.horizontal(this);
        boolean ru = !"en".equals(engine.lang());
        LinearLayout ruCard = buildLanguageCard("ru", ru);
        LinearLayout.LayoutParams ruLp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        ruLp.rightMargin = VariantAUi.dp(this, 5);
        langRow.addView(ruCard, ruLp);
        LinearLayout enCard = buildLanguageCard("en", !ru);
        LinearLayout.LayoutParams enLp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        enLp.leftMargin = VariantAUi.dp(this, 5);
        langRow.addView(enCard, enLp);
        content.addView(langRow, VariantAUi.lpMatchWrap(this, 8));
        TextView langNote = VariantAUi.text(this,
                getString(R.string.variant_a_lang_note), 12f, VariantAUi.MUTED,
                VariantAUi.WEIGHT_REGULAR);
        langNote.setLineSpacing(0f, 1.25f);
        content.addView(langNote, VariantAUi.lpMatchWrap(this, 8));

        // Phonetic panel.
        LinearLayout phoneticPanel = VariantAUi.vertical(this);
        phoneticPanel.setBackground(VariantAUi.roundedStroke(this, VariantAUi.PAPER2,
                VariantAUi.LINE, 1f, 22f));
        phoneticPanel.setPadding(VariantAUi.dp(this, 10), VariantAUi.dp(this, 10),
                VariantAUi.dp(this, 12), VariantAUi.dp(this, 12));
        content.addView(phoneticPanel, VariantAUi.lpMatchWrap(this, 14));
        boolean phonetic = engine.phonetic();
        VariantAUi.SwitchRow phoneticRow = VariantAUi.switchRow(this,
                getString(R.string.variant_a_lang_phonetic_title),
                getString(R.string.variant_a_lang_phonetic_sub), phonetic,
                VariantAUi.PINK, checked -> {
                    engine.setPhonetic(checked);
                    engine.flushState();
                    BetterKbService.notifySettingsChanged();
                    logEvent("ev=variant.a.language.phonetic value=" + checked,
                            "variant.a.language.phonetic");
                    renderScreen("language", true);
                });
        phoneticPanel.addView(phoneticRow.row);
        LinearLayout pairs = VariantAUi.horizontal(this);
        String[][] pairDefs = {{"A", "Ф"}, {"S", "Ы"}, {"D", "В"}, {"F", "А"}};
        for (int i = 0; i < pairDefs.length; i++) {
            TextView pair = VariantAUi.text(this,
                    pairDefs[i][0] + " → " + pairDefs[i][1], 11.5f,
                    phonetic ? VariantAUi.PINK_DEEP : VariantAUi.INK2,
                    VariantAUi.WEIGHT_BOLD);
            pair.setTypeface(VariantAUi.mono(), Typeface.BOLD);
            pair.setGravity(Gravity.CENTER);
            pair.setPadding(VariantAUi.dp(this, 4), VariantAUi.dp(this, 8),
                    VariantAUi.dp(this, 4), VariantAUi.dp(this, 8));
            pair.setBackground(VariantAUi.roundedStroke(this,
                    phonetic ? VariantAUi.PINK_SOFT : VariantAUi.PAPER3,
                    phonetic ? 0x77AF3A66 : VariantAUi.LINE, 1.2f, 12f));
            LinearLayout.LayoutParams pairLp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i < pairDefs.length - 1) pairLp.rightMargin = VariantAUi.dp(this, 5);
            pairs.addView(pair, pairLp);
        }
        phoneticPanel.addView(pairs, VariantAUi.lpMatchWrap(this, 8));
        TextView phoneticCaption = VariantAUi.text(this, getString(phonetic
                ? R.string.variant_a_lang_phonetic_on
                : R.string.variant_a_lang_phonetic_off), 11.5f, VariantAUi.MUTED,
                VariantAUi.WEIGHT_REGULAR);
        phoneticCaption.setLineSpacing(0f, 1.25f);
        phoneticPanel.addView(phoneticCaption, VariantAUi.lpMatchWrap(this, 8));
        anchors.put("phonetic", phoneticPanel);

        // One-handed preview.
        final VariantAMiniKeyboardView[] previews = new VariantAMiniKeyboardView[1];
        final String[] oneSide = {normalizeOneHand(prefs.getString("one_handed_side", "off"))};
        final Runnable refreshPreviews = () -> {
            for (VariantAMiniKeyboardView preview : previews) {
                if (preview == null) continue;
                preview.setLayout(engine.layout());
                preview.setTheme(engine.theme());
                preview.setLang(engine.lang());
                preview.setSpaceLabelMode(prefs.getString("space_label", "layout"));
                preview.setOneHandedSide(oneSide[0]);
            }
        };

        content.addView(VariantAUi.sectionHeader(this,
                getString(R.string.variant_a_lang_onehand_title),
                getString(R.string.variant_a_lang_onehand_hint)),
                VariantAUi.lpMatchWrap(this, 16));
        String[] handLabels = {
                getString(R.string.variant_a_lang_onehand_full),
                getString(R.string.variant_a_lang_onehand_left),
                getString(R.string.variant_a_lang_onehand_right)
        };
        int handIdx = "left".equals(oneSide[0]) ? 1 : ("right".equals(oneSide[0]) ? 2 : 0);
        VariantAUi.Segmented handSeg = new VariantAUi.Segmented(this, handLabels,
                handIdx, VariantAUi.PINK, idx -> {
                    oneSide[0] = idx == 0 ? "off" : (idx == 1 ? "left" : "right");
                    prefs.edit().putString("one_handed_side", oneSide[0]).apply();
                    BetterKbService.notifySettingsChanged();
                    logEvent("ev=variant.a.language.onehand value=" + oneSide[0],
                            "variant.a.language.onehand");
                    refreshPreviews.run();
                });
        content.addView(handSeg, VariantAUi.lpMatchWrap(this, 8));
        anchors.put("onehand", handSeg);
        LinearLayout handPreviewBox = VariantAUi.vertical(this);
        handPreviewBox.setBackground(VariantAUi.roundedStroke(this, VariantAUi.PAPER3,
                VariantAUi.LINE, 1f, 18f));
        handPreviewBox.setPadding(VariantAUi.dp(this, 8), VariantAUi.dp(this, 8),
                VariantAUi.dp(this, 8), VariantAUi.dp(this, 8));
        VariantAMiniKeyboardView handPreview = miniPreview(true);
        previews[0] = handPreview;
        handPreviewBox.addView(handPreview, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, VariantAUi.dp(this, 138)));
        content.addView(handPreviewBox, VariantAUi.lpMatchWrap(this, 10));
        refreshPreviews.run();
        return root;
    }

    private static String normalizeSpaceLabel(String raw) {
        return "app".equals(raw) || "off".equals(raw) ? raw : "layout";
    }

    private static String normalizeOneHand(String raw) {
        return "left".equals(raw) || "right".equals(raw) ? raw : "off";
    }

    private void addRowDivider(LinearLayout parent, int leftDp, int rightDp) {
        View line = new View(this);
        line.setBackgroundColor(VariantAUi.LINE);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, VariantAUi.dp(this, 1));
        lp.leftMargin = VariantAUi.dp(this, leftDp);
        lp.rightMargin = VariantAUi.dp(this, rightDp);
        parent.addView(line, lp);
    }

    private boolean addDictionaryWord(String raw) {
        String word = VariantADictionary.normalizeWord(raw);
        if (word.isEmpty()) {
            Toast.makeText(this, R.string.variant_a_dict_add_empty, Toast.LENGTH_SHORT).show();
            return false;
        }
        if (word.length() > 40) {
            Toast.makeText(this, R.string.variant_a_dict_add_long, Toast.LENGTH_SHORT).show();
            return false;
        }
        for (String existing : engine.userWords()) {
            if (word.equalsIgnoreCase(existing)) {
                Toast.makeText(this, str(R.string.variant_a_dict_add_exists, word),
                        Toast.LENGTH_SHORT).show();
                return false;
            }
        }
        for (String existing : engine.blockedWords()) {
            if (word.equalsIgnoreCase(existing)) {
                Toast.makeText(this, str(R.string.variant_a_dict_add_exists, word),
                        Toast.LENGTH_SHORT).show();
                return false;
            }
        }
        boolean ok = engine.addWord(word);
        if (ok) {
            engine.flushState();
            BetterKbService.notifySettingsChanged();
        }
        logEvent("ev=variant.a.dict.add ok=" + ok + " len=" + word.length(),
                "variant.a.dict.add");
        Toast.makeText(this, ok ? str(R.string.variant_a_dict_added, word)
                : getString(R.string.variant_a_dict_add_failed), Toast.LENGTH_SHORT).show();
        if (ok) renderScreen("dictionary", true);
        return ok;
    }

    private void submitDictionarySearch(EditText input, String raw) {
        String word = VariantADictionary.normalizeWord(raw);
        if (word.isEmpty()) {
            Toast.makeText(this, R.string.variant_a_dict_add_empty, Toast.LENGTH_SHORT).show();
            return;
        }
        if (word.length() > 40) {
            Toast.makeText(this, R.string.variant_a_dict_add_long, Toast.LENGTH_SHORT).show();
            return;
        }
        VariantADictionary.Lookup lookup = VariantADictionary.lookup(engine.userWords(),
                engine.blockedWords(), engine.learnedWords(), word);
        if (lookup.found()) {
            hideKeyboard(input);
            logEvent("ev=variant.a.dict.search found=true blocked=" + lookup.blocked
                    + " learned=" + lookup.learned, "variant.a.dict.search.found");
            showDictionaryWordDialog(lookup);
            return;
        }
        logEvent("ev=variant.a.dict.search found=false action=add",
                "variant.a.dict.search.add");
        hideKeyboard(input);
        addDictionaryWord(word);
    }

    private void forgetDictionaryWord(String word, boolean user, boolean learned) {
        boolean ok = false;
        if (user) ok |= engine.removeWord(word);
        if (learned) ok |= engine.removeLearnedWord(word);
        if (ok) {
            engine.flushState();
            BetterKbService.notifySettingsChanged();
        }
        logEvent("ev=variant.a.dict.forget ok=" + ok + " user=" + user
                + " learned=" + learned, "variant.a.dict.forget");
        Toast.makeText(this, ok ? str(R.string.variant_a_dict_forgotten, word)
                : getString(R.string.variant_a_dict_action_failed),
                Toast.LENGTH_SHORT).show();
        if (ok) renderScreen("dictionary", true);
    }

    private void styleAlertDialog(AlertDialog dialog) {
        if (dialog == null) return;
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(VariantAUi.rounded(this, VariantAUi.PAPER2, 24f));
        }
    }

    private void showDictionaryWordDialog(VariantADictionary.Lookup lookup) {
        if (lookup == null || !lookup.found()) return;
        LinearLayout box = VariantAUi.vertical(this);
        box.setPadding(VariantAUi.dp(this, 22), VariantAUi.dp(this, 18),
                VariantAUi.dp(this, 22), VariantAUi.dp(this, 4));
        box.addView(VariantAUi.eyebrow(this,
                getString(R.string.variant_a_dict_word_kicker), VariantAUi.OLIVE));
        box.addView(VariantAUi.text(this, lookup.word, 22f, VariantAUi.INK,
                VariantAUi.WEIGHT_BOLD), VariantAUi.lpMatchWrap(this, 6));
        String status;
        if (lookup.blocked) status = getString(R.string.variant_a_dict_status_blocked);
        else if (lookup.user) status = getString(R.string.variant_a_dict_status_user);
        else status = getString(R.string.variant_a_dict_status_learned);
        TextView statusView = VariantAUi.text(this, status, 12.5f, VariantAUi.INK2,
                VariantAUi.WEIGHT_REGULAR);
        statusView.setLineSpacing(0f, 1.25f);
        box.addView(statusView, VariantAUi.lpMatchWrap(this, 6));

        final AlertDialog[] dialogRef = new AlertDialog[1];
        if (lookup.blocked) {
            VariantATactileButton unblock = VariantAUi.outlineButton(this,
                    getString(R.string.variant_a_dict_unblock));
            unblock.setLayoutParams(VariantAUi.lpMatchWrap(this, 0));
            unblock.setOnClickListener(v -> {
                if (dialogRef[0] != null) dialogRef[0].dismiss();
                blockDictionaryWord(lookup.word, false);
            });
            box.addView(unblock, VariantAUi.lpMatchWrap(this, 12));
        }
        if (!lookup.blocked && (lookup.user || lookup.learned)) {
            VariantATactileButton block = VariantAUi.outlineButton(this,
                    getString(R.string.variant_a_dict_block));
            block.setOnClickListener(v -> {
                if (dialogRef[0] != null) dialogRef[0].dismiss();
                blockDictionaryWord(lookup.word, true);
            });
            box.addView(block, VariantAUi.lpMatchWrap(this, 12));
        }
        if (lookup.user || lookup.learned) {
            VariantATactileButton forget = VariantAUi.outlineButton(this,
                    getString(R.string.variant_a_dict_forget));
            forget.setTextColor(VariantAUi.DANGER_DEEP);
            forget.setOnClickListener(v -> {
                if (dialogRef[0] != null) dialogRef[0].dismiss();
                forgetDictionaryWord(lookup.word, lookup.user, lookup.learned);
            });
            box.addView(forget, VariantAUi.lpMatchWrap(this, 8));
        }
        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setView(box)
                .setNegativeButton(R.string.variant_a_close, null)
                .create();
        dialogRef[0] = dialog;
        dialog.setOnShowListener(d -> {
            styleAlertDialog(dialog);
            android.widget.Button neg = dialog.getButton(
                    android.content.DialogInterface.BUTTON_NEGATIVE);
            if (neg != null) neg.setTextColor(VariantAUi.INK2);
        });
        dialog.show();
    }

    private void blockDictionaryWord(String word, boolean block) {
        boolean ok = block ? engine.blockWord(word) : engine.unblockWord(word);
        if (ok) {
            engine.flushState();
            BetterKbService.notifySettingsChanged();
        }
        logEvent("ev=variant.a.dict." + (block ? "block" : "unblock") + " ok=" + ok
                + " len=" + (word == null ? 0 : word.length()),
                "variant.a.dict." + (block ? "block" : "unblock"));
        Toast.makeText(this, ok ? str(block ? R.string.variant_a_dict_blocked
                : R.string.variant_a_dict_unblocked, word)
                : getString(R.string.variant_a_dict_action_failed),
                Toast.LENGTH_SHORT).show();
        if (ok) renderScreen("dictionary", true);
    }

    private File dictionaryDir() {
        File dir = getExternalFilesDir(null);
        return dir != null ? dir : getFilesDir();
    }

    private static boolean writeFile(File file, String content) {
        try (FileOutputStream out = new FileOutputStream(file)) {
            out.write((content == null ? "" : content).getBytes(StandardCharsets.UTF_8));
            return true;
        } catch (Exception ex) {
            return false;
        }
    }

    private static String readSmallFile(File file) {
        if (file == null || !file.isFile()) return "";
        try (FileInputStream in = new FileInputStream(file)) {
            int length = (int) Math.min(file.length(), 4 * 1024 * 1024L);
            byte[] bytes = new byte[Math.max(1, length)];
            int off = 0;
            while (off < bytes.length) {
                int n = in.read(bytes, off, bytes.length - off);
                if (n < 0) break;
                off += n;
            }
            return new String(bytes, 0, off, StandardCharsets.UTF_8);
        } catch (Exception ex) {
            return "";
        }
    }

    private void exportDictionary(boolean json) {
        File dir = dictionaryDir();
        String name = json ? "betterkb-dictionary.json" : "betterkb-dictionary.txt";
        File out = new File(dir, name);
        String content = engine.transferExport(json);
        boolean ok = writeFile(out, content);
        logEvent("ev=variant.a.dict.export format=" + (json ? "json" : "txt")
                + " ok=" + ok, "variant.a.dict.export");
        Toast.makeText(this, ok ? str(R.string.variant_a_dict_saved,
                out.getAbsolutePath()) : getString(R.string.variant_a_dict_export_failed),
                Toast.LENGTH_LONG).show();
    }

    private void importDictionary() {
        File dir = dictionaryDir();
        File json = new File(dir, "betterkb-dictionary.json");
        File txt = new File(dir, "betterkb-dictionary.txt");
        File src = json.isFile() ? json : (txt.isFile() ? txt : null);
        if (src == null) {
            logEvent("ev=variant.a.dict.import ok=false reason=missing",
                    "variant.a.dict.import");
            Toast.makeText(this, str(R.string.variant_a_dict_import_missing,
                    dir.getAbsolutePath()), Toast.LENGTH_LONG).show();
            return;
        }
        String content = readSmallFile(src);
        if (content.isEmpty()) {
            logEvent("ev=variant.a.dict.import ok=false reason=read",
                    "variant.a.dict.import");
            Toast.makeText(this, R.string.variant_a_dict_import_failed,
                    Toast.LENGTH_LONG).show();
            return;
        }
        int n = engine.transferImport(content);
        engine.flushState();
        BetterKbService.notifySettingsChanged();
        logEvent("ev=variant.a.dict.import ok=true count=" + n, "variant.a.dict.import");
        Toast.makeText(this, str(R.string.variant_a_dict_imported, n),
                Toast.LENGTH_SHORT).show();
        renderScreen("dictionary", true);
    }

    private View buildDictionary() {
        LinearLayout root = screenRoot();
        addTopbar(root, getString(R.string.variant_a_dict_eyebrow),
                getString(R.string.variant_a_dict_title), VariantAUi.OLIVE, null);
        LinearLayout content = addScrollContent(root, 4, 34);

        int mineCount = engine.userWords().size();
        int blockedCount = engine.blockedWords().size();
        int onOlive = ThemeRoles.readable(VariantAUi.OLIVE, VariantAUi.CREAM,
                ThemeRoles.contrastInk(VariantAUi.OLIVE));
        LinearLayout summary = VariantAUi.vertical(this);
        summary.setBackground(VariantAUi.shadowCardBackground(this, VariantAUi.OLIVE,
                VariantAUi.SHADOW_STRONG, 24f, 3f, 0, 0f));
        summary.setPadding(VariantAUi.dp(this, 16), VariantAUi.dp(this, 16),
                VariantAUi.dp(this, 16), VariantAUi.dp(this, 18));
        LinearLayout stats = VariantAUi.horizontal(this);
        stats.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout mineStat = VariantAUi.vertical(this);
        mineStat.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        mineStat.addView(VariantAUi.text(this, String.valueOf(mineCount), 32f,
                onOlive, VariantAUi.WEIGHT_BOLD));
        String mineLabel = pluralRu(mineCount,
                getString(R.string.variant_a_dict_mine_one),
                getString(R.string.variant_a_dict_mine_few),
                getString(R.string.variant_a_dict_mine_label));
        mineStat.addView(VariantAUi.text(this, mineLabel, 11.5f,
                VariantAUi.withAlpha(onOlive, 0xCC), VariantAUi.WEIGHT_MEDIUM),
                VariantAUi.lpMatchWrap(this, 2));
        stats.addView(mineStat);
        View sep = new View(this);
        sep.setBackgroundColor(VariantAUi.withAlpha(onOlive, 0x4D));
        LinearLayout.LayoutParams sepLp = new LinearLayout.LayoutParams(
                VariantAUi.dp(this, 1), VariantAUi.dp(this, 46));
        sepLp.leftMargin = VariantAUi.dp(this, 14);
        sepLp.rightMargin = VariantAUi.dp(this, 14);
        stats.addView(sep, sepLp);
        LinearLayout blockStat = VariantAUi.vertical(this);
        blockStat.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        blockStat.addView(VariantAUi.text(this, String.valueOf(blockedCount), 32f,
                onOlive, VariantAUi.WEIGHT_BOLD));
        blockStat.addView(VariantAUi.text(this,
                getString(R.string.variant_a_dict_blocked_label), 11.5f,
                VariantAUi.withAlpha(onOlive, 0xCC), VariantAUi.WEIGHT_MEDIUM),
                VariantAUi.lpMatchWrap(this, 2));
        stats.addView(blockStat);
        summary.addView(stats);
        TextView summaryNote = VariantAUi.text(this,
                getString(R.string.variant_a_dict_summary_note), 12f,
                VariantAUi.withAlpha(onOlive, 0xE6), VariantAUi.WEIGHT_REGULAR);
        summaryNote.setLineSpacing(0f, 1.25f);
        summary.addView(summaryNote, VariantAUi.lpMatchWrap(this, 10));
        content.addView(summary, VariantAUi.lpMatchWrap(this, 0));

        String tab = prefs.getString(PREF_DICT_TAB, "mine");
        if (!"blocked".equals(tab)) tab = "mine";
        final String activeTab = tab;
        String[] tabLabels = {
                getString(R.string.variant_a_dict_tab_mine),
                getString(R.string.variant_a_dict_tab_blocked)
        };
        VariantAUi.Segmented tabs = new VariantAUi.Segmented(this, tabLabels,
                "blocked".equals(tab) ? 1 : 0, VariantAUi.OLIVE, idx -> {
                    String next = idx == 0 ? "mine" : "blocked";
                    prefs.edit().putString(PREF_DICT_TAB, next).apply();
                    logEvent("ev=variant.a.dict.tab tab=" + next, "variant.a.dict.tab");
                    renderScreen("dictionary", true);
                });
        content.addView(tabs, VariantAUi.lpMatchWrap(this, 12));

        LinearLayout searchRow = VariantAUi.horizontal(this);
        searchRow.setGravity(Gravity.CENTER_VERTICAL);
        VariantAUi.InputBox searchBox = VariantAUi.input(this,
                getString(R.string.variant_a_dict_add_hint),
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS,
                EditorInfo.IME_ACTION_DONE, VariantAUi.OLIVE,
                R.drawable.variant_a_ic_search, true);
        final EditText input = searchBox.edit;
        input.setContentDescription(getString(R.string.variant_a_dict_search_cd));
        input.setOnEditorActionListener((v, actionId, event) -> {
            boolean enterKey = event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER
                    && event.getAction() == KeyEvent.ACTION_DOWN;
            if (actionId == EditorInfo.IME_ACTION_DONE
                    || actionId == EditorInfo.IME_ACTION_SEARCH || enterKey) {
                submitDictionarySearch(input, input.getText() == null
                        ? "" : input.getText().toString());
                return true;
            }
            return false;
        });
        LinearLayout.LayoutParams inputLp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        inputLp.rightMargin = VariantAUi.dp(this, 8);
        searchRow.addView(searchBox.box, inputLp);
        VariantATactileButton addButton = VariantAUi.inkSmallButton(this,
                getString(R.string.variant_a_dict_add_button));
        addButton.setMinHeight(VariantAUi.dp(this, 52));
        addButton.setOnClickListener(v -> submitDictionarySearch(input,
                input.getText() == null ? "" : input.getText().toString()));
        searchRow.addView(addButton);
        content.addView(searchRow, VariantAUi.lpMatchWrap(this, 10));

        boolean mineTab = !"blocked".equals(activeTab);
        List<String> words = new ArrayList<>(mineTab ? engine.userWords()
                : engine.blockedWords());
        int total = words.size();
        List<String> shown;
        String listNote;
        if (mineTab) {
            Collections.reverse(words);
            if (total > 12) {
                shown = new ArrayList<>(words.subList(0, 12));
                listNote = str(R.string.variant_a_dict_last, shown.size(), total);
            } else {
                shown = words;
                listNote = str(R.string.variant_a_dict_all, total);
            }
        } else {
            shown = words;
            listNote = getString(R.string.variant_a_dict_blocked_note);
        }
        LinearLayout listPanel = VariantAUi.vertical(this);
        listPanel.setBackground(VariantAUi.roundedStroke(this, VariantAUi.PAPER3,
                VariantAUi.LINE, 1f, 22f));
        content.addView(listPanel, VariantAUi.lpMatchWrap(this, 10));
        TextView listHeader = VariantAUi.eyebrow(this, listNote, VariantAUi.MUTED);
        listHeader.setPadding(VariantAUi.dp(this, 14), VariantAUi.dp(this, 14),
                VariantAUi.dp(this, 14), VariantAUi.dp(this, 8));
        listPanel.addView(listHeader);
        addRowDivider(listPanel, 14, 14);
        if (shown.isEmpty()) {
            TextView empty = VariantAUi.text(this, getString(mineTab
                    ? R.string.variant_a_dict_empty_mine
                    : R.string.variant_a_dict_empty_blocked), 12.5f,
                    VariantAUi.MUTED, VariantAUi.WEIGHT_REGULAR);
            empty.setLineSpacing(0f, 1.25f);
            empty.setPadding(VariantAUi.dp(this, 14), VariantAUi.dp(this, 12),
                    VariantAUi.dp(this, 14), VariantAUi.dp(this, 16));
            listPanel.addView(empty);
        } else {
            for (int i = 0; i < shown.size(); i++) {
                final String word = shown.get(i);
                LinearLayout row = VariantAUi.horizontal(this);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setMinimumHeight(VariantAUi.dp(this, 56));
                row.setPadding(VariantAUi.dp(this, 14), VariantAUi.dp(this, 6),
                        VariantAUi.dp(this, 8), VariantAUi.dp(this, 6));
                TextView label = VariantAUi.text(this, word, 15f, VariantAUi.INK,
                        VariantAUi.WEIGHT_BOLD);
                label.setSingleLine(true);
                label.setEllipsize(android.text.TextUtils.TruncateAt.END);
                label.setLayoutParams(new LinearLayout.LayoutParams(0,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                row.addView(label);
                if (mineTab) {
                    VariantATactileButton block = VariantAUi.outlineButton(this,
                            getString(R.string.variant_a_dict_block));
                    block.setTextSize(11f);
                    block.setMinHeight(VariantAUi.dp(this, 40));
                    block.setMinimumHeight(VariantAUi.dp(this, 40));
                    block.setPadding(VariantAUi.dp(this, 8), VariantAUi.dp(this, 6),
                            VariantAUi.dp(this, 8), VariantAUi.dp(this, 6));
                    block.setOnClickListener(v -> blockDictionaryWord(word, true));
                    row.addView(block);
                    VariantATactileButton forget = VariantAUi.outlineButton(this,
                            getString(R.string.variant_a_dict_forget));
                    forget.setTextColor(VariantAUi.DANGER_DEEP);
                    forget.setTextSize(11f);
                    forget.setMinHeight(VariantAUi.dp(this, 40));
                    forget.setMinimumHeight(VariantAUi.dp(this, 40));
                    forget.setPadding(VariantAUi.dp(this, 8), VariantAUi.dp(this, 6),
                            VariantAUi.dp(this, 8), VariantAUi.dp(this, 6));
                    LinearLayout.LayoutParams forgetLp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT);
                    forgetLp.leftMargin = VariantAUi.dp(this, 6);
                    forget.setOnClickListener(v -> forgetDictionaryWord(word, true, false));
                    row.addView(forget, forgetLp);
                } else {
                    VariantATactileButton unblock = VariantAUi.outlineButton(this,
                            getString(R.string.variant_a_dict_unblock));
                    unblock.setTextSize(11f);
                    unblock.setMinHeight(VariantAUi.dp(this, 40));
                    unblock.setMinimumHeight(VariantAUi.dp(this, 40));
                    unblock.setPadding(VariantAUi.dp(this, 8), VariantAUi.dp(this, 6),
                            VariantAUi.dp(this, 8), VariantAUi.dp(this, 6));
                    unblock.setOnClickListener(v -> blockDictionaryWord(word, false));
                    row.addView(unblock);
                }
                listPanel.addView(row);
                if (i < shown.size() - 1) addRowDivider(listPanel, 14, 14);
            }
        }

        LinearLayout learnedRow = VariantAUi.horizontal(this);
        learnedRow.setGravity(Gravity.CENTER_VERTICAL);
        learnedRow.setMinimumHeight(VariantAUi.dp(this, 56));
        learnedRow.setPadding(VariantAUi.dp(this, 12), VariantAUi.dp(this, 10),
                VariantAUi.dp(this, 12), VariantAUi.dp(this, 10));
        learnedRow.setBackground(VariantAUi.ripple(this, VariantAUi.PAPER2,
                VariantAUi.LINE, 1f, 18f, VariantAUi.withAlpha(VariantAUi.INK, 0x1A)));
        learnedRow.setClickable(true);
        learnedRow.setFocusable(true);
        learnedRow.setOnClickListener(v -> showLearnedWordsDialog());
        TextView learnedTitle = VariantAUi.text(this, str(
                R.string.variant_a_dict_learned, engine.learnedWords().size()),
                14.5f, VariantAUi.INK, VariantAUi.WEIGHT_BOLD);
        learnedTitle.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        learnedRow.addView(learnedTitle);
        learnedRow.addView(VariantAUi.icon(this, R.drawable.variant_a_ic_chev,
                VariantAUi.MUTED, 18));
        content.addView(learnedRow, VariantAUi.lpMatchWrap(this, 10));

        LinearLayout transfer = VariantAUi.vertical(this);
        transfer.setBackground(VariantAUi.roundedStroke(this, VariantAUi.PAPER2,
                VariantAUi.LINE, 1f, 22f));
        transfer.setPadding(VariantAUi.dp(this, 14), VariantAUi.dp(this, 14),
                VariantAUi.dp(this, 14), VariantAUi.dp(this, 14));
        content.addView(transfer, VariantAUi.lpMatchWrap(this, 12));
        transfer.addView(VariantAUi.text(this,
                getString(R.string.variant_a_dict_transfer_title), 15f,
                VariantAUi.INK, VariantAUi.WEIGHT_BOLD));
        TextView transferNote = VariantAUi.text(this,
                getString(R.string.variant_a_dict_transfer_note), 12f,
                VariantAUi.MUTED, VariantAUi.WEIGHT_REGULAR);
        transferNote.setLineSpacing(0f, 1.25f);
        transfer.addView(transferNote, VariantAUi.lpMatchWrap(this, 4));
        LinearLayout transferButtons = VariantAUi.horizontal(this);
        String[] transferLabels = {
                getString(R.string.variant_a_dict_export_json),
                getString(R.string.variant_a_dict_export_txt),
                getString(R.string.variant_a_dict_import)
        };
        VariantATactileButton[] actionButtons = new VariantATactileButton[3];
        for (int i = 0; i < 3; i++) {
            VariantATactileButton b = VariantAUi.outlineButton(this, transferLabels[i]);
            b.setTextSize(11.5f);
            b.setPadding(VariantAUi.dp(this, 4), VariantAUi.dp(this, 8),
                    VariantAUi.dp(this, 4), VariantAUi.dp(this, 8));
            actionButtons[i] = b;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i < 2) lp.rightMargin = VariantAUi.dp(this, 6);
            transferButtons.addView(b, lp);
        }
        actionButtons[0].setOnClickListener(v -> exportDictionary(true));
        actionButtons[1].setOnClickListener(v -> exportDictionary(false));
        actionButtons[2].setOnClickListener(v -> importDictionary());
        transfer.addView(transferButtons, VariantAUi.lpMatchWrap(this, 10));
        TextView pathView = VariantAUi.text(this, str(
                R.string.variant_a_dict_files, dictionaryDir().getAbsolutePath()), 10f,
                VariantAUi.MUTED, VariantAUi.WEIGHT_REGULAR);
        pathView.setTypeface(VariantAUi.mono(), Typeface.BOLD);
        pathView.setLineSpacing(0f, 1.2f);
        transfer.addView(pathView, VariantAUi.lpMatchWrap(this, 8));
        return root;
    }

    private void showLearnedWordsDialog() {
        LinearLayout box = VariantAUi.vertical(this);
        box.setPadding(VariantAUi.dp(this, 18), VariantAUi.dp(this, 12),
                VariantAUi.dp(this, 18), VariantAUi.dp(this, 4));
        final TextView title = VariantAUi.text(this, "", 18f, VariantAUi.INK,
                VariantAUi.WEIGHT_BOLD);
        box.addView(title);
        ScrollView scroll = new ScrollView(this);
        LinearLayout list = VariantAUi.vertical(this);
        scroll.addView(list, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams scrollLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, VariantAUi.dp(this, 320));
        box.addView(scroll, scrollLp);
        final VariantATactileButton clear = VariantAUi.outlineButton(this,
                getString(R.string.variant_a_dict_learned_clear));
        final Runnable[] refresh = new Runnable[1];
        refresh[0] = () -> {
            List<String> words = new ArrayList<>(engine.learnedWords());
            title.setText(str(R.string.variant_a_dict_learned, words.size()));
            list.removeAllViews();
            if (words.isEmpty()) {
                TextView empty = VariantAUi.text(this,
                        getString(R.string.variant_a_dict_learned_empty), 12.5f,
                        VariantAUi.MUTED, VariantAUi.WEIGHT_REGULAR);
                empty.setPadding(0, VariantAUi.dp(this, 10), 0, VariantAUi.dp(this, 10));
                list.addView(empty);
            } else {
                for (String word : words) {
                    LinearLayout row = VariantAUi.horizontal(this);
                    row.setGravity(Gravity.CENTER_VERTICAL);
                    row.setMinimumHeight(VariantAUi.dp(this, 48));
                    TextView label = VariantAUi.text(this, word, 14f,
                            VariantAUi.INK, VariantAUi.WEIGHT_MEDIUM);
                    label.setLayoutParams(new LinearLayout.LayoutParams(0,
                            ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                    row.addView(label);
                    VariantATactileButton del = VariantAUi.outlineButton(this,
                            getString(R.string.variant_a_dict_forget));
                    del.setTextColor(VariantAUi.DANGER_DEEP);
                    del.setTextSize(11.5f);
                    del.setOnClickListener(v -> {
                        engine.removeLearnedWord(word);
                        engine.flushState();
                        BetterKbService.notifySettingsChanged();
                        logEvent("ev=variant.a.dict.learned.remove ok=true",
                                "variant.a.dict.learned");
                        refresh[0].run();
                    });
                    row.addView(del);
                    list.addView(row);
                    addRowDivider(list, 0, 0);
                }
            }
            clear.setEnabled(!words.isEmpty());
            clear.setAlpha(words.isEmpty() ? 0.42f : 1f);
        };
        clear.setOnClickListener(v -> {
            engine.clearLearnedWords();
            engine.flushState();
            BetterKbService.notifySettingsChanged();
            logEvent("ev=variant.a.dict.learned.clear", "variant.a.dict.learned");
            refresh[0].run();
        });
        refresh[0].run();
        box.addView(clear, VariantAUi.lpMatchWrap(this, 10));
        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setView(box)
                .setNegativeButton(R.string.variant_a_close, null)
                .create();
        dialog.setOnShowListener(d -> {
            styleAlertDialog(dialog);
            android.widget.Button neg = dialog.getButton(
                    android.content.DialogInterface.BUTTON_NEGATIVE);
            if (neg != null) neg.setTextColor(VariantAUi.INK2);
        });
        dialog.setOnDismissListener(d -> {
            if ("dictionary".equals(currentScreen) && engine != null && engine.isOpen()) {
                renderScreen("dictionary", true);
            }
        });
        dialog.show();
    }

    private static int quickActionTitleRes(String action) {
        switch (action) {
            case "clipboard": return R.string.variant_a_quick_clipboard_title;
            case "editor": return R.string.variant_a_quick_editor_title;
            case "launcher": return R.string.variant_a_quick_launcher_title;
            case "themes": return R.string.variant_a_quick_themes_title;
            case "settings":
            default: return R.string.variant_a_quick_settings_title;
        }
    }

    private static int quickActionDescRes(String action) {
        switch (action) {
            case "clipboard": return R.string.variant_a_quick_clipboard_desc;
            case "editor": return R.string.variant_a_quick_editor_desc;
            case "launcher": return R.string.variant_a_quick_launcher_desc;
            case "themes": return R.string.variant_a_quick_themes_desc;
            case "settings":
            default: return R.string.variant_a_quick_settings_desc;
        }
    }

    private static int quickActionIcon(String action) {
        switch (action) {
            case "clipboard": return R.drawable.variant_a_ic_copy;
            case "editor": return R.drawable.variant_a_ic_book;
            case "launcher": return R.drawable.variant_a_ic_bolt;
            case "themes": return R.drawable.variant_a_ic_keyboard;
            case "settings":
            default: return R.drawable.variant_a_ic_sliders;
        }
    }

    private void saveQuickState(List<String> order, Set<String> enabled) {
        List<String> out = new ArrayList<>();
        for (String action : order) {
            if (enabled.contains(action)) out.add(action);
        }
        QuickActionsPrefs.save(this, out);
        BetterKbService.notifySettingsChanged();
    }

    private AppCompatImageButton smallRoundButton(int iconRes, String cd, boolean enabled,
                                                   View.OnClickListener click) {
        AppCompatImageButton b = new AppCompatImageButton(this);
        b.setImageResource(iconRes);
        b.setImageTintList(ColorStateList.valueOf(VariantAUi.INK));
        b.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        b.setBackground(VariantAUi.ovalRipple(this, VariantAUi.PAPER3,
                VariantAUi.LINE, 1f, VariantAUi.withAlpha(VariantAUi.INK, 0x1A)));
        b.setPadding(VariantAUi.dp(this, 10), VariantAUi.dp(this, 10),
                VariantAUi.dp(this, 10), VariantAUi.dp(this, 10));
        b.setContentDescription(cd);
        b.setEnabled(enabled);
        b.setAlpha(enabled ? 1f : 0.3f);
        b.setOnClickListener(click);
        b.setLayoutParams(new LinearLayout.LayoutParams(
                VariantAUi.dp(this, 44), VariantAUi.dp(this, 44)));
        return b;
    }

    private View buildQuickActions() {
        LinearLayout root = screenRoot();
        addTopbar(root, getString(R.string.variant_a_quick_eyebrow),
                getString(R.string.variant_a_quick_title), VariantAUi.BROWN, null);
        LinearLayout content = addScrollContent(root, 4, 34);
        TextView lead = VariantAUi.text(this,
                getString(R.string.variant_a_quick_lead), 13f, VariantAUi.INK2,
                VariantAUi.WEIGHT_REGULAR);
        lead.setLineSpacing(0f, 1.25f);
        content.addView(lead);

        List<String> saved = QuickActionsPrefs.load(this);
        List<String> order = new ArrayList<>(saved);
        for (String action : QuickActionsPrefs.ACTIONS) {
            if (!order.contains(action)) order.add(action);
        }
        Set<String> enabled = new LinkedHashSet<>(saved);
        for (int i = 0; i < order.size(); i++) {
            final String action = order.get(i);
            final int index = i;
            final boolean on = enabled.contains(action);
            String title = getString(quickActionTitleRes(action));
            LinearLayout card = VariantAUi.horizontal(this);
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setMinimumHeight(VariantAUi.dp(this, 68));
            card.setPadding(VariantAUi.dp(this, 10), VariantAUi.dp(this, 8),
                    VariantAUi.dp(this, 8), VariantAUi.dp(this, 8));
            card.setBackground(on ? VariantAUi.shadowCardBackground(this,
                    VariantAUi.PAPER3, 0xFFD8D0C0, 18f, 2f, VariantAUi.LINE, 1f)
                    : VariantAUi.roundedDashed(this, VariantAUi.PAPER2,
                    VariantAUi.LINE_STRONG, 1.2f, 4f, 3f, 18f));
            content.addView(card, VariantAUi.lpMatchWrap(this, 8));

            TextView dots = VariantAUi.text(this, "⋮⋮", 15f, VariantAUi.MUTED,
                    VariantAUi.WEIGHT_BOLD);
            dots.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            LinearLayout.LayoutParams dotsLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            dotsLp.rightMargin = VariantAUi.dp(this, 4);
            card.addView(dots, dotsLp);
            FrameLayout iconBox = new FrameLayout(this);
            iconBox.setBackground(VariantAUi.rounded(this, VariantAUi.BROWN_SOFT, 12f));
            AppCompatImageView icon = VariantAUi.icon(this, quickActionIcon(action),
                    on ? VariantAUi.BROWN : VariantAUi.MUTED, 20);
            FrameLayout.LayoutParams iconInner = new FrameLayout.LayoutParams(
                    VariantAUi.dp(this, 20), VariantAUi.dp(this, 20));
            iconInner.gravity = Gravity.CENTER;
            iconBox.addView(icon, iconInner);
            LinearLayout.LayoutParams boxLp = new LinearLayout.LayoutParams(
                    VariantAUi.dp(this, 40), VariantAUi.dp(this, 40));
            boxLp.rightMargin = VariantAUi.dp(this, 8);
            card.addView(iconBox, boxLp);

            LinearLayout copy = VariantAUi.vertical(this);
            copy.setLayoutParams(new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            copy.setAlpha(on ? 1f : 0.55f);
            copy.addView(VariantAUi.text(this, title, 14.5f,
                    on ? VariantAUi.INK : VariantAUi.MUTED, VariantAUi.WEIGHT_BOLD));
            copy.addView(VariantAUi.text(this, getString(quickActionDescRes(action)),
                    11f, VariantAUi.MUTED, VariantAUi.WEIGHT_REGULAR),
                    VariantAUi.lpMatchWrap(this, 2));
            card.addView(copy);

            LinearLayout controls = VariantAUi.horizontal(this);
            controls.setGravity(Gravity.CENTER_VERTICAL);
            AppCompatImageButton up = smallRoundButton(R.drawable.variant_a_ic_up,
                    str(R.string.variant_a_quick_up_cd, title), index > 0, v -> {
                        int at = order.indexOf(action);
                        if (at <= 0) return;
                        Collections.swap(order, at, at - 1);
                        saveQuickState(order, enabled);
                        logEvent("ev=variant.a.quick.move action=" + action + " dir=up",
                                "variant.a.quick.move");
                        renderScreen("quickactions", true);
                    });
            controls.addView(up);
            AppCompatImageButton down = smallRoundButton(R.drawable.variant_a_ic_down,
                    str(R.string.variant_a_quick_down_cd, title), index < order.size() - 1,
                    v -> {
                        int at = order.indexOf(action);
                        if (at < 0 || at >= order.size() - 1) return;
                        Collections.swap(order, at, at + 1);
                        saveQuickState(order, enabled);
                        logEvent("ev=variant.a.quick.move action=" + action + " dir=down",
                                "variant.a.quick.move");
                        renderScreen("quickactions", true);
                    });
            controls.addView(down);
            MaterialSwitch sw = VariantAUi.newSwitch(this, on, VariantAUi.BROWN);
            sw.setContentDescription(str(R.string.variant_a_quick_toggle_cd, title));
            sw.setOnCheckedChangeListener((button, checked) -> {
                if (checked) enabled.add(action);
                else enabled.remove(action);
                saveQuickState(order, enabled);
                logEvent("ev=variant.a.quick.toggle action=" + action + " value=" + checked,
                        "variant.a.quick.toggle");
                Toast.makeText(this, str(checked ? R.string.variant_a_quick_on
                        : R.string.variant_a_quick_off, title), Toast.LENGTH_SHORT).show();
                renderScreen("quickactions", true);
            });
            LinearLayout.LayoutParams swLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            swLp.leftMargin = VariantAUi.dp(this, 4);
            controls.addView(sw, swLp);
            card.addView(controls);
        }
        TextView foot = VariantAUi.text(this, str(R.string.variant_a_quick_footnote,
                enabled.size(), order.size()), 12f, VariantAUi.MUTED,
                VariantAUi.WEIGHT_REGULAR);
        foot.setGravity(Gravity.CENTER);
        foot.setLineSpacing(0f, 1.25f);
        content.addView(foot, VariantAUi.lpMatchWrap(this, 14));
        return root;
    }

    private String activeLabel(String profile) {
        return getString(DataProfile.PRIVATE.equals(profile)
                ? R.string.variant_a_dev_profile_active_private
                : R.string.variant_a_dev_profile_active_public);
    }

    private String sourceLabel(String source) {
        if (DataProfile.SOURCE_PREF.equals(source)) {
            return getString(R.string.variant_a_dev_profile_source_pref);
        }
        if (DataProfile.SOURCE_INTENT.equals(source)) {
            return getString(R.string.variant_a_dev_profile_source_intent);
        }
        if (DataProfile.SOURCE_ENV.equals(source)) {
            return getString(R.string.variant_a_dev_profile_source_env);
        }
        if (DataProfile.SOURCE_RELEASE.equals(source)) {
            return getString(R.string.variant_a_dev_profile_source_release);
        }
        return getString(R.string.variant_a_dev_profile_source_default);
    }

    private String humanReason(DataProfile.Resolution res) {
        if (DataProfile.REASON_PRIVATE_DIR_MISSING.equals(res.reason)) {
            return getString(R.string.variant_a_dev_profile_reason_missing);
        }
        if (DataProfile.REASON_PRIVATE_INCOMPLETE.equals(res.reason)) {
            String missing = res.detail.startsWith("missing=")
                    ? res.detail.substring("missing=".length()).replace(",", ", ")
                    : res.detail;
            return str(R.string.variant_a_dev_profile_reason_incomplete, missing);
        }
        if (DataProfile.REASON_ENGINE_OPEN_FAILED.equals(res.reason)) {
            return getString(R.string.variant_a_dev_profile_reason_open_failed);
        }
        if (DataProfile.REASON_INVALID_REQUESTED.equals(res.reason)) {
            String value = res.detail.startsWith("profile=")
                    ? res.detail.substring("profile=".length()) : res.detail;
            return str(R.string.variant_a_dev_profile_reason_invalid, value);
        }
        return str(R.string.variant_a_dev_profile_reason_generic, res.reason, res.detail);
    }

    private String profileStatusText(DataProfile.Resolution res) {
        String active = activeLabel(res.active);
        String source = sourceLabel(res.source);
        if (!res.fallback) {
            return str(R.string.variant_a_dev_profile_status, active, source);
        }
        return str(R.string.variant_a_dev_profile_status_fallback, active,
                activeLabel(res.requested), humanReason(res));
    }

    private void switchDataProfile(String requested) {
        DataProfile.Resolution current = EngineHolder.activeResolution(this);
        String persisted = DataProfile.persistedRequested(this);
        if (requested.equals(current.active) && requested.equals(persisted)) {
            Toast.makeText(this, R.string.variant_a_dev_profile_same,
                    Toast.LENGTH_SHORT).show();
            return;
        }
        DataProfile.Resolution target = EngineHolder.switchProfile(this, requested);
        logEvent("ev=variant.a.profile.switch requested=" + requested
                + " active=" + target.active + " source=" + target.source
                + " fallback=" + target.fallback + " reason=" + target.reason,
                "variant.a.profile.switch");
        BetterKbService.notifyProfileChanged();
        Toast.makeText(getApplicationContext(), profileStatusText(target),
                Toast.LENGTH_LONG).show();
        recreate();
    }

    private LinearLayout buildProfileCard(String profile, boolean selected,
                                          boolean experimentBadge) {
        LinearLayout card = VariantAUi.horizontal(this);
        card.setGravity(Gravity.TOP);
        card.setPadding(VariantAUi.dp(this, 12), VariantAUi.dp(this, 12),
                VariantAUi.dp(this, 12), VariantAUi.dp(this, 15));
        card.setBackground(VariantAUi.shadowCardBackground(this, VariantAUi.PAPER3,
                selected ? 0xFF6E6656 : 0xFFD8D0C0, 18f, selected ? 3f : 2f,
                selected ? VariantAUi.INK : VariantAUi.LINE, selected ? 2f : 1f));
        card.setClickable(true);
        card.setFocusable(true);
        card.setOnClickListener(v -> switchDataProfile(profile));
        TextView radio = VariantAUi.text(this, selected ? "●" : "", 10f,
                VariantAUi.INK, VariantAUi.WEIGHT_BOLD);
        radio.setGravity(Gravity.CENTER);
        radio.setBackground(VariantAUi.ovalFill(this, Color.TRANSPARENT,
                selected ? VariantAUi.INK : VariantAUi.LINE_STRONG,
                selected ? 2f : 1.5f));
        LinearLayout.LayoutParams radioLp = new LinearLayout.LayoutParams(
                VariantAUi.dp(this, 24), VariantAUi.dp(this, 24));
        radioLp.rightMargin = VariantAUi.dp(this, 10);
        radioLp.topMargin = VariantAUi.dp(this, 1);
        card.addView(radio, radioLp);
        LinearLayout copy = VariantAUi.vertical(this);
        copy.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout titleRow = VariantAUi.horizontal(this);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        boolean priv = DataProfile.PRIVATE.equals(profile);
        titleRow.addView(VariantAUi.text(this, getString(priv
                        ? R.string.variant_a_dev_profile_private_title
                        : R.string.variant_a_dev_profile_public_title), 15.5f,
                VariantAUi.INK, VariantAUi.WEIGHT_BOLD));
        TextView badge = VariantAUi.badge(this, getString(priv
                        ? R.string.variant_a_dev_profile_private_badge
                        : R.string.variant_a_dev_profile_public_badge),
                priv ? 0xFFFBEFCB : VariantAUi.TEAL_SOFT,
                priv ? 0xFF8A5A00 : VariantAUi.TEAL, 9f);
        LinearLayout.LayoutParams badgeLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        badgeLp.leftMargin = VariantAUi.dp(this, 8);
        titleRow.addView(badge, badgeLp);
        copy.addView(titleRow);
        TextView desc = VariantAUi.text(this, getString(priv
                        ? R.string.variant_a_dev_profile_private_desc
                        : R.string.variant_a_dev_profile_public_desc), 12f,
                VariantAUi.MUTED, VariantAUi.WEIGHT_REGULAR);
        desc.setLineSpacing(0f, 1.25f);
        copy.addView(desc, VariantAUi.lpMatchWrap(this, 4));
        card.addView(copy);
        return card;
    }

    private View buildDeveloper() {
        LinearLayout root = screenRoot();
        TextView debugBadge = VariantAUi.badge(this,
                getString(R.string.variant_a_dev_badge), VariantAUi.STRONG,
                VariantAUi.CREAM, 9.5f);
        debugBadge.setPadding(VariantAUi.dp(this, 9), VariantAUi.dp(this, 6),
                VariantAUi.dp(this, 9), VariantAUi.dp(this, 6));
        addTopbar(root, getString(R.string.variant_a_dev_eyebrow),
                getString(R.string.variant_a_dev_title), VariantAUi.INK, debugBadge);
        LinearLayout content = addScrollContent(root, 4, 34);

        LinearLayout devNote = VariantAUi.horizontal(this);
        devNote.setGravity(Gravity.TOP);
        devNote.setPadding(VariantAUi.dp(this, 12), VariantAUi.dp(this, 12),
                VariantAUi.dp(this, 12), VariantAUi.dp(this, 12));
        devNote.setBackground(VariantAUi.roundedDashed(this, VariantAUi.PAPER2,
                VariantAUi.LINE_STRONG, 1.2f, 4f, 3f, 18f));
        AppCompatImageView term = VariantAUi.icon(this,
                R.drawable.variant_a_ic_terminal, VariantAUi.MUTED, 20);
        LinearLayout.LayoutParams termLp = new LinearLayout.LayoutParams(
                VariantAUi.dp(this, 20), VariantAUi.dp(this, 20));
        termLp.rightMargin = VariantAUi.dp(this, 10);
        termLp.topMargin = VariantAUi.dp(this, 1);
        devNote.addView(term, termLp);
        TextView devNoteText = VariantAUi.text(this,
                getString(R.string.variant_a_dev_note), 12.5f, VariantAUi.INK2,
                VariantAUi.WEIGHT_REGULAR);
        devNoteText.setLineSpacing(0f, 1.25f);
        devNote.addView(devNoteText, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        content.addView(devNote, VariantAUi.lpMatchWrap(this, 0));

        content.addView(VariantAUi.sectionHeader(this,
                getString(R.string.variant_a_dev_profile_title),
                getString(R.string.variant_a_dev_profile_hint)),
                VariantAUi.lpMatchWrap(this, 18));
        DataProfile.Resolution current = EngineHolder.activeResolution(this);
        boolean publicSelected = !DataProfile.PRIVATE.equals(current.active);
        LinearLayout publicCard = buildProfileCard(DataProfile.PUBLIC,
                publicSelected, false);
        content.addView(publicCard, VariantAUi.lpMatchWrap(this, 8));
        LinearLayout privateCard = buildProfileCard(DataProfile.PRIVATE,
                !publicSelected, true);
        content.addView(privateCard, VariantAUi.lpMatchWrap(this, 8));
        boolean fallback = current.fallback;
        LinearLayout statusBox = VariantAUi.horizontal(this);
        statusBox.setGravity(Gravity.CENTER_VERTICAL);
        statusBox.setPadding(VariantAUi.dp(this, 11), VariantAUi.dp(this, 10),
                VariantAUi.dp(this, 11), VariantAUi.dp(this, 10));
        statusBox.setBackground(VariantAUi.roundedStroke(this,
                fallback ? VariantAUi.DANGER_SOFT : VariantAUi.TEAL_SOFT,
                fallback ? 0x33CF2E24 : 0x220E7A6A, 1f, 14f));
        View statusDot = new View(this);
        statusDot.setBackground(VariantAUi.ovalFill(this,
                fallback ? VariantAUi.DANGER : VariantAUi.TEAL, 0, 0f));
        LinearLayout.LayoutParams sdLp = new LinearLayout.LayoutParams(
                VariantAUi.dp(this, 8), VariantAUi.dp(this, 8));
        sdLp.rightMargin = VariantAUi.dp(this, 8);
        statusBox.addView(statusDot, sdLp);
        TextView statusText = VariantAUi.text(this, profileStatusText(current), 12f,
                fallback ? VariantAUi.DANGER_DEEP : VariantAUi.OK_DEEP, VariantAUi.WEIGHT_MEDIUM);
        statusText.setLineSpacing(0f, 1.2f);
        statusText.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        statusBox.addView(statusText);
        content.addView(statusBox, VariantAUi.lpMatchWrap(this, 10));
        TextView profileNote = VariantAUi.text(this,
                getString(R.string.variant_a_dev_profile_note), 12f, VariantAUi.MUTED,
                VariantAUi.WEIGHT_REGULAR);
        profileNote.setLineSpacing(0f, 1.25f);
        content.addView(profileNote, VariantAUi.lpMatchWrap(this, 8));

        // Logs card.
        VariantAShareSheet.LogStats stats = VariantAShareSheet.logStats(this);
        int metricsCount = DebugMetrics.size();
        LinearLayout logsCard = VariantAUi.vertical(this);
        logsCard.setBackground(VariantAUi.shadowCardBackground(this, VariantAUi.PAPER3,
                0xFF6E6656, 24f, 4f, VariantAUi.INK, 1.5f));
        logsCard.setPadding(VariantAUi.dp(this, 16), VariantAUi.dp(this, 16),
                VariantAUi.dp(this, 16), VariantAUi.dp(this, 19));
        content.addView(logsCard, VariantAUi.lpMatchWrap(this, 18));
        LinearLayout logsHead = VariantAUi.horizontal(this);
        logsHead.setGravity(Gravity.CENTER_VERTICAL);
        FrameLayout sendIconBox = new FrameLayout(this);
        sendIconBox.setBackground(VariantAUi.rounded(this, VariantAUi.TEAL, 14f));
        AppCompatImageView sendIcon = VariantAUi.icon(this, R.drawable.variant_a_ic_send,
                VariantAUi.CREAM, 22);
        FrameLayout.LayoutParams sendIconInner = new FrameLayout.LayoutParams(
                VariantAUi.dp(this, 22), VariantAUi.dp(this, 22));
        sendIconInner.gravity = Gravity.CENTER;
        sendIconBox.addView(sendIcon, sendIconInner);
        LinearLayout.LayoutParams sendBoxLp = new LinearLayout.LayoutParams(
                VariantAUi.dp(this, 46), VariantAUi.dp(this, 46));
        sendBoxLp.rightMargin = VariantAUi.dp(this, 10);
        logsHead.addView(sendIconBox, sendBoxLp);
        LinearLayout logsTitleBox = VariantAUi.vertical(this);
        logsTitleBox.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        logsTitleBox.addView(VariantAUi.badge(this,
                getString(R.string.variant_a_dev_logs_tag), VariantAUi.STRONG,
                VariantAUi.CREAM, 9f));
        logsTitleBox.addView(VariantAUi.text(this,
                getString(R.string.variant_a_dev_logs_title), 18f, VariantAUi.INK,
                VariantAUi.WEIGHT_BOLD), VariantAUi.lpMatchWrap(this, 5));
        logsHead.addView(logsTitleBox);
        logsCard.addView(logsHead);
        TextView logsDesc = VariantAUi.text(this,
                getString(R.string.variant_a_dev_logs_desc), 12.5f, VariantAUi.INK2,
                VariantAUi.WEIGHT_REGULAR);
        logsDesc.setLineSpacing(0f, 1.25f);
        logsCard.addView(logsDesc, VariantAUi.lpMatchWrap(this, 10));
        LinearLayout metaRow = VariantAUi.horizontal(this);
        addMetaChip(metaRow, getString(R.string.variant_a_dev_logs_zip));
        addMetaChip(metaRow, str(R.string.variant_a_dev_logs_files, stats.files,
                stats.kbLabel()));
        addMetaChip(metaRow, str(R.string.variant_a_dev_logs_metrics, metricsCount));
        logsCard.addView(metaRow, VariantAUi.lpMatchWrap(this, 10));
        VariantATactileButton send = VariantAUi.inkButton(this,
                getString(R.string.variant_a_dev_logs_button));
        Drawable shield = getDrawable(R.drawable.variant_a_ic_shield);
        if (shield != null) {
            shield = shield.mutate();
            shield.setTint(VariantAUi.CREAM);
            send.setCompoundDrawablesWithIntrinsicBounds(shield, null, null, null);
            send.setCompoundDrawablePadding(VariantAUi.dp(this, 7));
        }
        send.setOnClickListener(v -> VariantAShareSheet.show(this, engine));
        logsCard.addView(send, VariantAUi.lpMatchWrap(this, 12));
        TextView logsFoot = VariantAUi.text(this,
                getString(R.string.variant_a_dev_logs_foot), 11.5f, VariantAUi.MUTED,
                VariantAUi.WEIGHT_REGULAR);
        logsFoot.setGravity(Gravity.CENTER);
        logsFoot.setLineSpacing(0f, 1.25f);
        logsCard.addView(logsFoot, VariantAUi.lpMatchWrap(this, 8));

        // Events preview.
        LinearLayout eventsCard = VariantAUi.vertical(this);
        eventsCard.setBackground(VariantAUi.roundedStroke(this, VariantAUi.PAPER2,
                VariantAUi.LINE, 1f, 22f));
        eventsCard.setPadding(VariantAUi.dp(this, 14), VariantAUi.dp(this, 12),
                VariantAUi.dp(this, 14), VariantAUi.dp(this, 14));
        content.addView(eventsCard, VariantAUi.lpMatchWrap(this, 14));
        eventsCard.addView(VariantAUi.sectionHeader(this,
                getString(R.string.variant_a_dev_events_title),
                getString(R.string.variant_a_dev_events_hint)),
                VariantAUi.lpMatchWrap(this, 0));
        LinearLayout logBox = VariantAUi.vertical(this);
        logBox.setBackground(VariantAUi.rounded(this, VariantAUi.STRONG, 14f));
        logBox.setPadding(VariantAUi.dp(this, 10), VariantAUi.dp(this, 10),
                VariantAUi.dp(this, 10), VariantAUi.dp(this, 10));
        int[] samples = {R.string.variant_a_dev_events_sample1,
                R.string.variant_a_dev_events_sample2,
                R.string.variant_a_dev_events_sample3};
        for (int i = 0; i < samples.length; i++) {
            TextView line = VariantAUi.text(this, getString(samples[i]), 10f,
                    0xFFC8C2B4, VariantAUi.WEIGHT_REGULAR);
            line.setTypeface(VariantAUi.mono(), Typeface.BOLD);
            line.setLineSpacing(0f, 1.2f);
            if (i == 0) logBox.addView(line);
            else logBox.addView(line, VariantAUi.lpMatchWrap(this, 3));
        }
        eventsCard.addView(logBox, VariantAUi.lpMatchWrap(this, 8));
        return root;
    }

    private void addMetaChip(LinearLayout row, String text) {
        TextView chip = VariantAUi.text(this, text, 10.5f, VariantAUi.INK2,
                VariantAUi.WEIGHT_MEDIUM);
        chip.setTypeface(VariantAUi.mono(), Typeface.BOLD);
        chip.setPadding(VariantAUi.dp(this, 7), VariantAUi.dp(this, 5),
                VariantAUi.dp(this, 7), VariantAUi.dp(this, 5));
        chip.setBackground(VariantAUi.roundedStroke(this, VariantAUi.PAPER2,
                VariantAUi.LINE, 1f, 9f));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = VariantAUi.dp(this, 6);
        row.addView(chip, lp);
    }

    private View buildHelp() {
        LinearLayout root = screenRoot();
        addTopbar(root, getString(R.string.variant_a_help_eyebrow),
                getString(R.string.variant_a_help_title), VariantAUi.ORANGE, null);
        LinearLayout content = addScrollContent(root, 4, 34);

        LinearLayout intro = VariantAUi.vertical(this);
        intro.setBackground(VariantAUi.roundedStroke(this, VariantAUi.ORANGE_SOFT,
                0x55D94C20, 1.2f, 22f));
        intro.setPadding(VariantAUi.dp(this, 16), VariantAUi.dp(this, 16),
                VariantAUi.dp(this, 16), VariantAUi.dp(this, 16));
        intro.addView(VariantAUi.text(this,
                getString(R.string.variant_a_help_intro_title), 22f, VariantAUi.INK,
                VariantAUi.WEIGHT_BOLD));
        TextView introDesc = VariantAUi.text(this,
                getString(R.string.variant_a_help_intro_desc), 12.5f, VariantAUi.INK2,
                VariantAUi.WEIGHT_REGULAR);
        introDesc.setLineSpacing(0f, 1.25f);
        intro.addView(introDesc, VariantAUi.lpMatchWrap(this, 6));
        VariantATactileButton check = VariantAUi.inkSmallButton(this,
                getString(R.string.variant_a_help_check));
        check.setOnClickListener(v -> showPicker());
        intro.addView(check, VariantAUi.lpMatchWrap(this, 12));
        content.addView(intro, VariantAUi.lpMatchWrap(this, 0));

        addFaq(content, R.string.variant_a_help_q1_title, R.string.variant_a_help_q1_body,
                R.string.variant_a_help_q1_link, this::showPicker, true);
        addFaq(content, R.string.variant_a_help_q2_title, R.string.variant_a_help_q2_body,
                R.string.variant_a_help_q2_link, () -> navigate("appearance"), false);
        addFaq(content, R.string.variant_a_help_q3_title, R.string.variant_a_help_q3_body,
                R.string.variant_a_help_q3_link,
                () -> openTypingAdvanced("primary_knobs"), false);
        addFaq(content, R.string.variant_a_help_q4_title, R.string.variant_a_help_q4_body,
                R.string.variant_a_help_q4_link, () -> navigate("dictionary"), false);
        addFaq(content, R.string.variant_a_help_q5_title, R.string.variant_a_help_q5_body,
                R.string.variant_a_help_q5_link,
                () -> openTypingAdvanced("reset_tuning"), false);
        addFaq(content, R.string.variant_a_help_q6_title, R.string.variant_a_help_q6_body,
                R.string.variant_a_help_q6_link, () -> {
                    pendingShare = true;
                    navigate("developer");
                }, false);
        return root;
    }

    private void openTypingAdvanced(String anchor) {
        pendingAnchor = anchor;
        logEvent("ev=variant.a.help.open_typing anchor=" + anchor,
                "variant.a.help.open_typing");
        navigate("typing_advanced");
    }

    private void addFaq(LinearLayout parent, int titleRes, int bodyRes, int linkRes,
                        Runnable action, boolean open) {
        LinearLayout card = VariantAUi.vertical(this);
        card.setBackground(VariantAUi.roundedStroke(this, VariantAUi.PAPER3,
                VariantAUi.LINE, 1f, 18f));
        card.setClipToOutline(true);
        LinearLayout header = VariantAUi.horizontal(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setMinimumHeight(VariantAUi.dp(this, 56));
        header.setPadding(VariantAUi.dp(this, 14), VariantAUi.dp(this, 10),
                VariantAUi.dp(this, 12), VariantAUi.dp(this, 10));
        header.setBackground(VariantAUi.ripple(this, Color.TRANSPARENT, 0, 0f, 0f,
                0x1A171712));
        header.setClickable(true);
        header.setFocusable(true);
        TextView title = VariantAUi.text(this, getString(titleRes), 14.5f,
                VariantAUi.INK, VariantAUi.WEIGHT_BOLD);
        title.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        header.addView(title);
        AppCompatImageView chevron = VariantAUi.icon(this, R.drawable.variant_a_ic_chev,
                VariantAUi.MUTED, 18);
        chevron.setRotation(open ? 90f : 0f);
        header.addView(chevron);
        card.addView(header, VariantAUi.lpMatchWrap(this, 0));
        LinearLayout body = VariantAUi.vertical(this);
        body.setPadding(VariantAUi.dp(this, 14), 0, VariantAUi.dp(this, 14),
                VariantAUi.dp(this, 12));
        body.setVisibility(open ? View.VISIBLE : View.GONE);
        TextView bodyText = VariantAUi.text(this, getString(bodyRes), 12.5f,
                VariantAUi.INK2, VariantAUi.WEIGHT_REGULAR);
        bodyText.setLineSpacing(0f, 1.25f);
        body.addView(bodyText);
        TextView link = VariantAUi.text(this, getString(linkRes), 12.5f,
                VariantAUi.ORANGE_DEEP, VariantAUi.WEIGHT_BOLD);
        link.setMinHeight(VariantAUi.dp(this, 48));
        link.setGravity(Gravity.CENTER_VERTICAL);
        link.setClickable(true);
        link.setFocusable(true);
        link.setPadding(0, VariantAUi.dp(this, 6), 0, VariantAUi.dp(this, 6));
        link.setOnClickListener(v -> action.run());
        body.addView(link);
        card.addView(body, VariantAUi.lpMatchWrap(this, 0));
        header.setOnClickListener(v -> {
            boolean show = body.getVisibility() != View.VISIBLE;
            body.setVisibility(show ? View.VISIBLE : View.GONE);
            chevron.animate().rotation(show ? 90f : 0f).setDuration(160).start();
        });
        parent.addView(card, VariantAUi.lpMatchWrap(this, 8));
    }

    private View buildAbout() {
        LinearLayout root = screenRoot();
        addTopbar(root, getString(R.string.variant_a_about_eyebrow),
                getString(R.string.variant_a_about_title), VariantAUi.TEAL, null);
        LinearLayout content = addScrollContent(root, 4, 34);

        LinearLayout hero = VariantAUi.horizontal(this);
        hero.setGravity(Gravity.CENTER_VERTICAL);
        hero.setBackground(VariantAUi.shadowCardBackground(this, VariantAUi.STRONG,
                0xFF6E6656, 26f, 4f, 0, 0f));
        hero.setPadding(VariantAUi.dp(this, 16), VariantAUi.dp(this, 16),
                VariantAUi.dp(this, 16), VariantAUi.dp(this, 19));
        TextView logo = VariantAUi.text(this, "b", 44f, VariantAUi.INK_FIXED_DARK,
                VariantAUi.WEIGHT_BOLD);
        logo.setGravity(Gravity.CENTER);
        logo.setBackground(VariantAUi.rounded(this, 0xFFF6B58A, 22f));
        LinearLayout.LayoutParams logoLp = new LinearLayout.LayoutParams(
                VariantAUi.dp(this, 74), VariantAUi.dp(this, 74));
        logoLp.rightMargin = VariantAUi.dp(this, 14);
        hero.addView(logo, logoLp);
        LinearLayout copy = VariantAUi.vertical(this);
        copy.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        copy.addView(VariantAUi.text(this, getString(R.string.app_name), 26f,
                VariantAUi.CREAM, VariantAUi.WEIGHT_BOLD));
        TextView desc = VariantAUi.text(this,
                getString(R.string.variant_a_about_desc), 12.5f, 0xFFD6D0C2,
                VariantAUi.WEIGHT_REGULAR);
        desc.setLineSpacing(0f, 1.25f);
        copy.addView(desc, VariantAUi.lpMatchWrap(this, 4));
        TextView version = VariantAUi.text(this, str(R.string.variant_a_about_version,
                String.valueOf(BuildConfig.VERSION_NAME), BuildConfig.VERSION_CODE), 9.5f,
                0xFFFFB27A, VariantAUi.WEIGHT_BOLD);
        version.setTypeface(VariantAUi.mono(), Typeface.BOLD);
        version.setLetterSpacing(0.05f);
        copy.addView(version, VariantAUi.lpMatchWrap(this, 8));
        hero.addView(copy);
        content.addView(hero, VariantAUi.lpMatchWrap(this, 0));

        LinearLayout facts = VariantAUi.horizontal(this);
        addFactCard(facts, getString(R.string.variant_a_about_fact1_value),
                getString(R.string.variant_a_about_fact1_label), 18f, 0);
        addFactCard(facts, getString(R.string.variant_a_about_fact2_value),
                getString(R.string.variant_a_about_fact2_label), 18f, 1);
        addFactCard(facts, getString(R.string.variant_a_about_fact3_value),
                getString(R.string.variant_a_about_fact3_label), 12.5f, 2);
        content.addView(facts, VariantAUi.lpMatchWrap(this, 10));

        content.addView(VariantAUi.sectionHeader(this,
                getString(R.string.variant_a_about_licenses_title),
                getString(R.string.variant_a_about_licenses_hint)),
                VariantAUi.lpMatchWrap(this, 18));
        LinearLayout licenses = VariantAUi.vertical(this);
        licenses.setBackground(VariantAUi.roundedStroke(this, VariantAUi.PAPER2,
                VariantAUi.LINE, 1f, 22f));
        licenses.setPadding(VariantAUi.dp(this, 4), VariantAUi.dp(this, 4),
                VariantAUi.dp(this, 4), VariantAUi.dp(this, 4));
        content.addView(licenses, VariantAUi.lpMatchWrap(this, 8));
        addAboutRow(licenses, getString(R.string.variant_a_about_license_data_title),
                getString(R.string.variant_a_about_license_data_sub), true,
                () -> showLicensesSheet("data"));
        addAboutRow(licenses, getString(R.string.variant_a_about_license_themes_title),
                getString(R.string.variant_a_about_license_themes_sub), true,
                () -> showLicensesSheet("themes"));
        addAboutRow(licenses, getString(R.string.variant_a_about_license_fonts_title),
                getString(R.string.variant_a_about_license_fonts_sub), true,
                () -> showLicensesSheet("fonts"));
        addAboutRow(licenses, getString(R.string.variant_a_about_license_icons_title),
                getString(R.string.variant_a_about_license_icons_sub), false,
                () -> showLicensesSheet("icons"));
        TextView licensesNote = VariantAUi.text(this,
                getString(R.string.variant_a_about_licenses_note), 12f,
                VariantAUi.MUTED, VariantAUi.WEIGHT_REGULAR);
        licensesNote.setLineSpacing(0f, 1.25f);
        content.addView(licensesNote, VariantAUi.lpMatchWrap(this, 8));

        LinearLayout helpPanel = VariantAUi.vertical(this);
        helpPanel.setBackground(VariantAUi.roundedStroke(this, VariantAUi.PAPER2,
                VariantAUi.LINE, 1f, 22f));
        helpPanel.setPadding(VariantAUi.dp(this, 4), VariantAUi.dp(this, 12),
                VariantAUi.dp(this, 4), VariantAUi.dp(this, 4));
        content.addView(helpPanel, VariantAUi.lpMatchWrap(this, 14));
        TextView helpTitle = VariantAUi.text(this,
                getString(R.string.variant_a_about_help_title), 15f, VariantAUi.INK,
                VariantAUi.WEIGHT_BOLD);
        helpTitle.setPadding(VariantAUi.dp(this, 10), 0, VariantAUi.dp(this, 10),
                VariantAUi.dp(this, 4));
        helpPanel.addView(helpTitle);
        addAboutRow(helpPanel, getString(R.string.variant_a_about_help_faq), null, true,
                () -> navigate("help"));
        addAboutRow(helpPanel, getString(R.string.variant_a_about_help_logs), null, true,
                () -> {
                    pendingShare = true;
                    navigate("developer");
                });
        addAboutRow(helpPanel, getString(R.string.variant_a_about_help_licenses), null,
                false, () -> showLicensesSheet("data"));
        TextView foot = VariantAUi.text(this,
                getString(R.string.variant_a_about_foot), 12f, VariantAUi.MUTED,
                VariantAUi.WEIGHT_REGULAR);
        foot.setGravity(Gravity.CENTER);
        content.addView(foot, VariantAUi.lpMatchWrap(this, 16));
        return root;
    }

    private void addFactCard(LinearLayout row, String value, String label, float valueSize,
                             int index) {
        LinearLayout card = VariantAUi.vertical(this);
        card.setPadding(VariantAUi.dp(this, 10), VariantAUi.dp(this, 10),
                VariantAUi.dp(this, 10), VariantAUi.dp(this, 10));
        card.setMinimumHeight(VariantAUi.dp(this, 76));
        card.setBackground(VariantAUi.roundedStroke(this, VariantAUi.PAPER3,
                VariantAUi.LINE, 1f, 16f));
        card.addView(VariantAUi.text(this, value, valueSize, VariantAUi.INK,
                VariantAUi.WEIGHT_BOLD));
        TextView labelView = VariantAUi.text(this, label, 10.5f, VariantAUi.MUTED,
                VariantAUi.WEIGHT_MEDIUM);
        labelView.setLineSpacing(0f, 1.15f);
        card.addView(labelView, VariantAUi.lpMatchWrap(this, 2));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        if (index == 0) lp.rightMargin = VariantAUi.dp(this, 6);
        else if (index == 1) {
            lp.leftMargin = VariantAUi.dp(this, 3);
            lp.rightMargin = VariantAUi.dp(this, 3);
        } else lp.leftMargin = VariantAUi.dp(this, 6);
        row.addView(card, lp);
    }

    private void addAboutRow(LinearLayout parent, String title, String sub, boolean divider,
                             Runnable action) {
        LinearLayout row = VariantAUi.horizontal(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(VariantAUi.dp(this, 60));
        row.setPadding(VariantAUi.dp(this, 10), VariantAUi.dp(this, 10),
                VariantAUi.dp(this, 10), VariantAUi.dp(this, 10));
        row.setBackground(VariantAUi.ripple(this, Color.TRANSPARENT, 0, 0f, 14f,
                0x1A171712));
        row.setClickable(true);
        row.setFocusable(true);
        row.setOnClickListener(v -> action.run());
        LinearLayout copy = VariantAUi.vertical(this);
        copy.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        copy.addView(VariantAUi.text(this, title, 14.5f, VariantAUi.INK,
                VariantAUi.WEIGHT_BOLD));
        if (sub != null && !sub.isEmpty()) {
            TextView subView = VariantAUi.text(this, sub, 11.5f, VariantAUi.MUTED,
                    VariantAUi.WEIGHT_REGULAR);
            subView.setLineSpacing(0f, 1.15f);
            copy.addView(subView, VariantAUi.lpMatchWrap(this, 2));
        }
        row.addView(copy);
        row.addView(VariantAUi.icon(this, R.drawable.variant_a_ic_chev,
                VariantAUi.MUTED, 18));
        parent.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        if (divider) addRowDivider(parent, 10, 10);
    }

    private void showLicensesSheet(String category) {
        String title;
        if ("themes".equals(category)) {
            title = getString(R.string.variant_a_about_license_themes_title);
        } else if ("fonts".equals(category)) {
            title = getString(R.string.variant_a_about_license_fonts_title);
        } else if ("icons".equals(category)) {
            title = getString(R.string.variant_a_about_license_icons_title);
        } else {
            title = getString(R.string.variant_a_about_license_data_title);
        }
        logEvent("ev=variant.a.license.open category=" + category, "variant.a.license.open");
        BottomSheetDialog dialog = new BottomSheetDialog(this);
        LinearLayout root = VariantAUi.vertical(this);
        root.setBackground(VariantAUi.topRounded(this, VariantAUi.PAPER, 28f));
        int height = Math.round(getResources().getDisplayMetrics().heightPixels * 0.82f);
        root.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, height));
        View handle = new View(this);
        handle.setBackground(VariantAUi.rounded(this, VariantAUi.LINE_STRONG, 2f));
        LinearLayout.LayoutParams handleLp = new LinearLayout.LayoutParams(
                VariantAUi.dp(this, 40), VariantAUi.dp(this, 4));
        handleLp.gravity = Gravity.CENTER_HORIZONTAL;
        handleLp.topMargin = VariantAUi.dp(this, 10);
        root.addView(handle, handleLp);
        LinearLayout header = VariantAUi.horizontal(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(VariantAUi.dp(this, 20), VariantAUi.dp(this, 8),
                VariantAUi.dp(this, 14), VariantAUi.dp(this, 8));
        LinearLayout copy = VariantAUi.vertical(this);
        copy.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        copy.addView(VariantAUi.eyebrow(this,
                getString(R.string.variant_a_license_sheet_kicker), VariantAUi.TEAL));
        copy.addView(VariantAUi.text(this, title, 22f, VariantAUi.INK,
                VariantAUi.WEIGHT_BOLD), VariantAUi.lpMatchWrap(this, 2));
        header.addView(copy);
        header.addView(VariantAUi.roundIconButton(this, R.drawable.variant_a_ic_close,
                VariantAUi.INK, getString(R.string.variant_a_close),
                v -> dialog.dismiss()));
        root.addView(header);
        ScrollView scroll = new ScrollView(this);
        scroll.setClipToPadding(false);
        LinearLayout content = VariantAUi.vertical(this);
        content.setPadding(VariantAUi.dp(this, 18), 0, VariantAUi.dp(this, 18),
                VariantAUi.dp(this, 10));
        scroll.addView(content, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        for (LicenseCatalog.Section section : LicenseCatalog.sections()) {
            if (!licenseSectionIncluded(category, section.id)) continue;
            TextView sectionTitle = VariantAUi.eyebrow(this,
                    licenseSectionTitle(section.id), VariantAUi.MUTED);
            content.addView(sectionTitle, VariantAUi.lpMatchWrap(this, 12));
            content.addView(VariantAUi.horizontalLine(this, 6));
            for (LicenseCatalog.Document doc : section.documents) {
                LinearLayout row = VariantAUi.horizontal(this);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setMinimumHeight(VariantAUi.dp(this, 58));
                row.setPadding(VariantAUi.dp(this, 4), VariantAUi.dp(this, 9),
                        VariantAUi.dp(this, 4), VariantAUi.dp(this, 9));
                row.setBackground(VariantAUi.ripple(this, Color.TRANSPARENT, 0, 0f, 12f,
                        0x1A171712));
                row.setClickable(true);
                row.setFocusable(true);
                row.setOnClickListener(v -> {
                    dialog.dismiss();
                    logEvent("ev=variant.a.license.open_doc asset=" + doc.assetPath,
                            "variant.a.license.open_doc");
                    Intent intent = new Intent(SettingsVariantAActivity.this,
                            LicenseTextActivity.class);
                    intent.putExtra(LicenseTextActivity.EXTRA_TITLE, doc.title);
                    intent.putExtra(LicenseTextActivity.EXTRA_ASSET, doc.assetPath);
                    startActivity(intent);
                });
                LinearLayout docCopy = VariantAUi.vertical(this);
                docCopy.setLayoutParams(new LinearLayout.LayoutParams(0,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                docCopy.addView(VariantAUi.text(this, doc.title, 13.5f, VariantAUi.INK,
                        VariantAUi.WEIGHT_BOLD));
                if (doc.detail != null && !doc.detail.isEmpty()) {
                    TextView detail = VariantAUi.text(this, doc.detail, 11f,
                            VariantAUi.MUTED, VariantAUi.WEIGHT_REGULAR);
                    detail.setLineSpacing(0f, 1.15f);
                    docCopy.addView(detail, VariantAUi.lpMatchWrap(this, 2));
                }
                row.addView(docCopy);
                row.addView(VariantAUi.icon(this, R.drawable.variant_a_ic_chev,
                        VariantAUi.MUTED, 16));
                content.addView(row, VariantAUi.lpMatchWrap(this, 2));
            }
        }
        TextView note = VariantAUi.text(this,
                getString(R.string.variant_a_license_sheet_note), 11.5f,
                VariantAUi.MUTED, VariantAUi.WEIGHT_REGULAR);
        note.setLineSpacing(0f, 1.25f);
        content.addView(note, VariantAUi.lpMatchWrap(this, 12));
        LinearLayout footer = VariantAUi.vertical(this);
        footer.setPadding(VariantAUi.dp(this, 18), VariantAUi.dp(this, 10),
                VariantAUi.dp(this, 18), VariantAUi.dp(this, 22));
        VariantATactileButton close = VariantAUi.inkButton(this,
                getString(R.string.variant_a_close));
        close.setLayoutParams(VariantAUi.lpMatchWrap(this, 0));
        close.setOnClickListener(v -> dialog.dismiss());
        footer.addView(close);
        root.addView(footer);
        dialog.setContentView(root);
        dialog.setOnShowListener(d -> {
            Window window = dialog.getWindow();
            if (window != null) window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            BottomSheetBehavior<FrameLayout> behavior = dialog.getBehavior();
            if (behavior != null) {
                behavior.setSkipCollapsed(true);
                behavior.setState(BottomSheetBehavior.STATE_EXPANDED);
            }
        });
        dialog.show();
    }

    private static boolean licenseSectionIncluded(String category, String sectionId) {
        if ("themes".equals(category)) return "themes".equals(sectionId);
        if ("fonts".equals(category)) return "fonts".equals(sectionId);
        if ("icons".equals(category)) return "icons".equals(sectionId);
        return "public".equals(sectionId) || "q6".equals(sectionId)
                || "morphology".equals(sectionId);
    }

    private String licenseSectionTitle(String id) {
        if ("public".equals(id)) return getString(R.string.variant_a_license_section_public);
        if ("q6".equals(id)) return getString(R.string.variant_a_license_section_q6);
        if ("morphology".equals(id)) {
            return getString(R.string.variant_a_license_section_morphology);
        }
        if ("themes".equals(id)) return getString(R.string.variant_a_about_license_themes_title);
        if ("fonts".equals(id)) return getString(R.string.variant_a_about_license_fonts_title);
        return getString(R.string.variant_a_about_license_icons_title);
    }

    private View buildSearch() {
        LinearLayout root = screenRoot();
        LinearLayout top = VariantAUi.horizontal(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(VariantAUi.dp(this, 12), VariantAUi.dp(this, 8),
                VariantAUi.dp(this, 12), VariantAUi.dp(this, 8));
        VariantAUi.InputBox searchBox = VariantAUi.input(this,
                getString(R.string.variant_a_search_hint),
                InputType.TYPE_CLASS_TEXT, EditorInfo.IME_ACTION_SEARCH,
                VariantAUi.TEAL, R.drawable.variant_a_ic_search, true);
        searchBox.box.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final EditText searchInput = searchBox.edit;
        searchInput.setContentDescription(getString(R.string.variant_a_home_search_cd));
        top.addView(searchBox.box);
        TextView cancel = VariantAUi.text(this,
                getString(R.string.variant_a_cancel), 14f, VariantAUi.INK,
                VariantAUi.WEIGHT_BOLD);
        cancel.setMinHeight(VariantAUi.dp(this, 48));
        cancel.setMinWidth(VariantAUi.dp(this, 56));
        cancel.setGravity(Gravity.CENTER);
        cancel.setPadding(VariantAUi.dp(this, 10), 0, VariantAUi.dp(this, 6), 0);
        cancel.setClickable(true);
        cancel.setFocusable(true);
        cancel.setOnClickListener(v -> {
            hideKeyboard(searchInput);
            goBack();
        });
        top.addView(cancel);
        root.addView(top, VariantAUi.lpMatchWrap(this, 0));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        LinearLayout results = VariantAUi.vertical(this);
        results.setPadding(VariantAUi.dp(this, 16), VariantAUi.dp(this, 4),
                VariantAUi.dp(this, 16), VariantAUi.dp(this, 34));
        scroll.addView(results, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        searchInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                renderSearchResults(results, s == null ? "" : s.toString());
            }
        });
        searchInput.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                if (firstSearchMatch != null) openSearchItem(firstSearchMatch);
                return true;
            }
            return false;
        });
        renderSearchResults(results, "");
        searchInput.postDelayed(() -> {
            if (!"search".equals(currentScreen)) return;
            searchInput.requestFocus();
            InputMethodManager manager = imm();
            if (manager != null) {
                manager.showSoftInput(searchInput, InputMethodManager.SHOW_IMPLICIT);
            }
        }, 250);
        return root;
    }

    private static String normalizeSearch(String raw) {
        return raw == null ? "" : raw.toLowerCase(Locale.ROOT).replace('ё', 'е');
    }

    private void addSearchHeading(LinearLayout parent, String text) {
        TextView heading = VariantAUi.eyebrow(this, text, VariantAUi.MUTED);
        heading.setPadding(VariantAUi.dp(this, 2), VariantAUi.dp(this, 12),
                VariantAUi.dp(this, 2), VariantAUi.dp(this, 6));
        parent.addView(heading);
    }

    private void addSearchRow(LinearLayout parent, SearchItem item) {
        LinearLayout row = VariantAUi.horizontal(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(VariantAUi.dp(this, 62));
        row.setPadding(VariantAUi.dp(this, 6), VariantAUi.dp(this, 5),
                VariantAUi.dp(this, 6), VariantAUi.dp(this, 5));
        row.setBackground(VariantAUi.ripple(this, Color.TRANSPARENT, 0, 0f, 14f,
                0x1A171712));
        row.setClickable(true);
        row.setFocusable(true);
        row.setOnClickListener(v -> openSearchItem(item));
        FrameLayout iconBox = new FrameLayout(this);
        iconBox.setBackground(VariantAUi.roundedStroke(this, VariantAUi.PAPER2,
                VariantAUi.LINE, 1f, 12f));
        AppCompatImageView icon = VariantAUi.icon(this, item.iconRes, VariantAUi.INK2,
                20);
        FrameLayout.LayoutParams iconLp = new FrameLayout.LayoutParams(
                VariantAUi.dp(this, 20), VariantAUi.dp(this, 20));
        iconLp.gravity = Gravity.CENTER;
        iconBox.addView(icon, iconLp);
        LinearLayout.LayoutParams boxLp = new LinearLayout.LayoutParams(
                VariantAUi.dp(this, 42), VariantAUi.dp(this, 42));
        boxLp.rightMargin = VariantAUi.dp(this, 10);
        row.addView(iconBox, boxLp);
        LinearLayout copy = VariantAUi.vertical(this);
        copy.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        copy.addView(VariantAUi.text(this, item.title, 14.5f, VariantAUi.INK,
                VariantAUi.WEIGHT_BOLD));
        TextView sub = VariantAUi.text(this, item.sub, 11.5f, VariantAUi.MUTED,
                VariantAUi.WEIGHT_REGULAR);
        sub.setLineSpacing(0f, 1.15f);
        copy.addView(sub, VariantAUi.lpMatchWrap(this, 2));
        row.addView(copy);
        row.addView(VariantAUi.icon(this, R.drawable.variant_a_ic_chev,
                VariantAUi.MUTED, 17));
        parent.addView(row, VariantAUi.lpMatchWrap(this, 0));
        addRowDivider(parent, 58, 0);
    }

    private void openSearchItem(SearchItem item) {
        if (item == null) return;
        hideKeyboard(getCurrentFocus());
        logEvent("ev=variant.a.search.open screen=" + item.screen + " share=" + item.share,
                "variant.a.search.open");
        if (item.anchor != null) pendingAnchor = item.anchor;
        if (item.share) pendingShare = true;
        renderScreen(item.screen, false);
    }

    private SearchItem searchItem(int titleRes, int subRes, String screen, int icon,
                                  String keywords) {
        return new SearchItem(getString(titleRes), getString(subRes), screen, icon,
                keywords);
    }

    private List<SearchItem> buildSearchItems() {
        List<SearchItem> items = new ArrayList<>();
        items.add(searchItem(R.string.variant_a_search_theme_title,
                R.string.variant_a_search_theme_sub, "appearance",
                R.drawable.variant_a_ic_keyboard,
                "тема цвет оформление светлая тёмная amoled графика систем стиль theme")
                .anchor("themes"));
        items.add(searchItem(R.string.variant_a_search_preview_title,
                R.string.variant_a_search_preview_sub, "preview",
                R.drawable.variant_a_ic_keyboard,
                "превью предпросмотр проверить клавиатура печать preview"));
        items.add(searchItem(R.string.variant_a_search_size_title,
                R.string.variant_a_search_size_sub, "appearance",
                R.drawable.variant_a_ic_sliders,
                "размер высота клавиши крупнее мельче компактная большая size")
                .anchor("size"));
        items.add(searchItem(R.string.variant_a_search_transparent_title,
                R.string.variant_a_search_transparent_sub, "appearance",
                R.drawable.variant_a_ic_keyboard,
                "прозрачные клавиши фон плашки transparent")
                .anchor("transparent"));
        items.add(searchItem(R.string.variant_a_search_hints_title,
                R.string.variant_a_search_hints_sub, "appearance",
                R.drawable.variant_a_ic_keyboard,
                "подсказки цифры символы углы клавиш hints")
                .anchor("hints"));
        items.add(searchItem(R.string.variant_a_search_fonts_title,
                R.string.variant_a_search_fonts_sub, "appearance",
                R.drawable.variant_a_ic_book,
                "шрифт буквы текст размер шрифта manrope roboto fira montserrat oswald font")
                .anchor("fonts"));
        items.add(searchItem(R.string.variant_a_search_typing_title,
                R.string.variant_a_search_typing_sub, "typing",
                R.drawable.variant_a_ic_sliders,
                "набор печать пресет профиль строгий сбалансированный свободный расслабленный"));
        items.add(searchItem(R.string.variant_a_search_calibration_title,
                R.string.variant_a_search_calibration_sub, "typing_advanced",
                R.drawable.variant_a_ic_sliders,
                "порог уверенность доказательства запас калибровка confidence evidence margin")
                .anchor("primary_knobs"));
        items.add(searchItem(R.string.variant_a_search_lengths_title,
                R.string.variant_a_search_lengths_sub, "typing_advanced",
                R.drawable.variant_a_ic_sliders,
                "длина короткие средние длинные бакет short medium long")
                .anchor("lengths"));
        items.add(searchItem(R.string.variant_a_search_detail_title,
                R.string.variant_a_search_detail_sub, "typing_advanced",
                R.drawable.variant_a_ic_sliders,
                "таблица пороги 48 язык длина calibration")
                .anchor("detail"));
        items.add(searchItem(R.string.variant_a_search_toggles_title,
                R.string.variant_a_search_toggles_sub, "typing",
                R.drawable.variant_a_ic_sliders,
                "переключатели автокоррекция свайп подсказки жесты toggles")
                .anchor("toggles"));
        items.add(searchItem(R.string.variant_a_search_reset_title,
                R.string.variant_a_search_reset_sub, "typing_advanced",
                R.drawable.variant_a_ic_reset,
                "сброс сбросить вернуть по умолчанию настройки набора reset")
                .anchor("reset_tuning"));
        items.add(searchItem(R.string.variant_a_search_sound_title,
                R.string.variant_a_search_sound_sub, "sound",
                R.drawable.variant_a_ic_sound,
                "звук щелчок громкость клавиши тише громче sound volume"));
        items.add(searchItem(R.string.variant_a_search_vibration_title,
                R.string.variant_a_search_vibration_sub, "sound",
                R.drawable.variant_a_ic_bolt,
                "вибрация тактильные тики длительность мс отклик vibration haptic"));
        items.add(searchItem(R.string.variant_a_search_language_title,
                R.string.variant_a_search_language_sub, "language",
                R.drawable.variant_a_ic_globe,
                "язык русский английский english раскладка language"));
        items.add(searchItem(R.string.variant_a_search_phonetic_title,
                R.string.variant_a_search_phonetic_sub, "language",
                R.drawable.variant_a_ic_globe,
                "фонетическая раскладка йцукен qwerty буквы phonetic")
                .anchor("phonetic"));
        items.add(searchItem(R.string.variant_a_search_space_title,
                R.string.variant_a_search_space_sub, "appearance",
                R.drawable.variant_a_ic_keyboard,
                "пробел надпись пробела раскладка приложение выкл space label")
                .anchor("space_label"));
        items.add(searchItem(R.string.variant_a_search_onehand_title,
                R.string.variant_a_search_onehand_sub, "language",
                R.drawable.variant_a_ic_keyboard,
                "одной рукой слева справа ширина one hand")
                .anchor("onehand"));
        items.add(searchItem(R.string.variant_a_search_dict_title,
                R.string.variant_a_search_dict_sub, "dictionary",
                R.drawable.variant_a_ic_book,
                "словарь слова добавить заблокировать импорт экспорт dictionary"));
        items.add(searchItem(R.string.variant_a_search_quick_title,
                R.string.variant_a_search_quick_sub, "quickactions",
                R.drawable.variant_a_ic_bolt,
                "быстрые действия меню буфер редактор лаунчер темы quick actions"));
        items.add(searchItem(R.string.variant_a_search_profile_title,
                R.string.variant_a_search_profile_sub, "developer",
                R.drawable.variant_a_ic_terminal,
                "профиль данные публичный локальный приватный debug разработчик profile"));
        items.add(searchItem(R.string.variant_a_search_logs_title,
                R.string.variant_a_search_logs_sub, "developer",
                R.drawable.variant_a_ic_send,
                "логи отправить telegram телеграм шифрование пароль скрыть слова debug logs")
                .share(true));
        items.add(searchItem(R.string.variant_a_search_help_title,
                R.string.variant_a_search_help_sub, "help",
                R.drawable.variant_a_ic_help,
                "помощь вопросы не работает клавиатура не появляется help"));
        items.add(searchItem(R.string.variant_a_search_about_title,
                R.string.variant_a_search_about_sub, "about",
                R.drawable.variant_a_ic_info,
                "о приложении лицензии версия шрифты данные автор about licenses"));
        for (ToggleDef def : TOGGLES) {
            String title = getString(def.titleRes);
            String desc = getString(def.descRes);
            items.add(new SearchItem(title, desc, "typing",
                    R.drawable.variant_a_ic_sliders,
                    def.key + " " + title + " " + desc + " переключатель настройка")
                    .anchor("switch_" + def.key));
        }
        return items;
    }

    private List<SearchItem> buildSearchSections() {
        List<SearchItem> items = new ArrayList<>();
        items.add(searchItem(R.string.variant_a_search_section_appearance,
                R.string.variant_a_search_section_appearance_sub, "appearance",
                R.drawable.variant_a_ic_keyboard, "облик тема вид"));
        items.add(searchItem(R.string.variant_a_search_section_typing,
                R.string.variant_a_search_section_typing_sub, "typing",
                R.drawable.variant_a_ic_sliders, "набор печать тюнинг"));
        items.add(searchItem(R.string.variant_a_search_section_sound,
                R.string.variant_a_search_section_sound_sub, "sound",
                R.drawable.variant_a_ic_sound, "звук отклик вибрация"));
        items.add(searchItem(R.string.variant_a_search_section_language,
                R.string.variant_a_search_section_language_sub, "language",
                R.drawable.variant_a_ic_globe, "язык раскладка"));
        items.add(searchItem(R.string.variant_a_search_section_dictionary,
                R.string.variant_a_search_section_dictionary_sub, "dictionary",
                R.drawable.variant_a_ic_book, "словарь слова"));
        items.add(searchItem(R.string.variant_a_search_section_quick,
                R.string.variant_a_search_section_quick_sub, "quickactions",
                R.drawable.variant_a_ic_bolt, "быстрые действия меню"));
        items.add(searchItem(R.string.variant_a_search_section_dev,
                R.string.variant_a_search_section_dev_sub, "developer",
                R.drawable.variant_a_ic_terminal, "разработчик отладка данные логи"));
        items.add(searchItem(R.string.variant_a_search_section_help,
                R.string.variant_a_search_section_help_sub, "help",
                R.drawable.variant_a_ic_help, "помощь вопросы"));
        items.add(searchItem(R.string.variant_a_search_section_about,
                R.string.variant_a_search_section_about_sub, "about",
                R.drawable.variant_a_ic_info, "о приложении лицензии"));
        return items;
    }

    private List<SearchItem> buildSearchFrequent() {
        List<SearchItem> items = new ArrayList<>();
        items.add(searchItem(R.string.variant_a_search_freq_theme_title,
                R.string.variant_a_search_freq_theme_sub, "appearance",
                R.drawable.variant_a_ic_keyboard, "тема шрифт").anchor("themes"));
        items.add(searchItem(R.string.variant_a_search_freq_autocorrect_title,
                R.string.variant_a_search_freq_autocorrect_sub, "typing",
                R.drawable.variant_a_ic_spark, "автокоррекция переключатели")
                .anchor("switch_auto_correct"));
        items.add(searchItem(R.string.variant_a_search_freq_size_title,
                R.string.variant_a_search_freq_size_sub, "appearance",
                R.drawable.variant_a_ic_sliders, "размер клавиши").anchor("size"));
        items.add(searchItem(R.string.variant_a_search_freq_sound_title,
                R.string.variant_a_search_freq_sound_sub, "sound",
                R.drawable.variant_a_ic_sound, "звук вибрация"));
        items.add(searchItem(R.string.variant_a_search_freq_logs_title,
                R.string.variant_a_search_freq_logs_sub, "developer",
                R.drawable.variant_a_ic_send, "логи telegram").share(true));
        return items;
    }

    private void renderSearchResults(LinearLayout results, String query) {
        results.removeAllViews();
        firstSearchMatch = null;
        String normalized = normalizeSearch(query).trim();
        if (normalized.isEmpty()) {
            addSearchHeading(results, getString(R.string.variant_a_search_frequent));
            for (SearchItem item : buildSearchFrequent()) addSearchRow(results, item);
            addSearchHeading(results, getString(R.string.variant_a_search_all));
            for (SearchItem item : buildSearchSections()) addSearchRow(results, item);
            return;
        }
        String[] words = normalized.split("\\s+");
        List<SearchItem> matches = new ArrayList<>();
        for (SearchItem item : buildSearchItems()) {
            String hay = normalizeSearch(item.title + " " + item.sub + " " + item.keywords);
            boolean ok = true;
            for (String word : words) {
                if (!word.isEmpty() && !hay.contains(word)) {
                    ok = false;
                    break;
                }
            }
            if (ok) matches.add(item);
        }
        if (matches.isEmpty()) {
            LinearLayout empty = VariantAUi.vertical(this);
            empty.setPadding(0, VariantAUi.dp(this, 28), 0, 0);
            TextView title = VariantAUi.text(this,
                    getString(R.string.variant_a_search_empty), 18f, VariantAUi.INK,
                    VariantAUi.WEIGHT_BOLD);
            title.setGravity(Gravity.CENTER);
            empty.addView(title, VariantAUi.lpMatchWrap(this, 0));
            TextView hint = VariantAUi.text(this,
                    getString(R.string.variant_a_search_empty_hint), 12.5f,
                    VariantAUi.MUTED, VariantAUi.WEIGHT_REGULAR);
            hint.setGravity(Gravity.CENTER);
            hint.setLineSpacing(0f, 1.25f);
            empty.addView(hint, VariantAUi.lpMatchWrap(this, 8));
            results.addView(empty);
            return;
        }
        firstSearchMatch = matches.get(0);
        addSearchHeading(results, str(R.string.variant_a_search_found, matches.size()));
        for (SearchItem item : matches) addSearchRow(results, item);
    }

}
