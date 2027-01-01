package ru.betterkb.mobile.settings.home;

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
import ru.betterkb.mobile.BuildConfig;
import ru.betterkb.mobile.R;
import ru.betterkb.mobile.BetterKbService;
import ru.betterkb.mobile.settings.core.*;
import ru.betterkb.mobile.settings.theme.*;
import ru.betterkb.mobile.settings.ui.*;
import ru.betterkb.mobile.settings.home.*;
import ru.betterkb.mobile.settings.tuning.*;
import ru.betterkb.mobile.settings.dictionary.*;
import ru.betterkb.mobile.settings.quick.*;
import ru.betterkb.mobile.settings.appearance.*;
import ru.betterkb.mobile.settings.sound.*;
import ru.betterkb.mobile.settings.language.*;
import ru.betterkb.mobile.settings.gestures.*;
import ru.betterkb.mobile.settings.info.*;
import ru.betterkb.mobile.settings.developer.*;

/** Settings feature controller for HomeController. */
public final class HomeController extends SettingsFeature {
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

    private Runnable homeCollapseRunnable;

    private String homeLastReadinessKey = "";

    private LinearLayout buildHome() {
        LinearLayout page = newPage();
        MaterialToolbar bar = ui.toolbar(getString(R.string.variant_final_home_title), null,
                false, null);
        toolbar = bar;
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

        NestedScrollView scroll = new NestedScrollView(ctx);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(palette.bg);
        scroll.setClipToPadding(false);
        LinearLayout inner = ui.column();
        inner.setPadding(dp(16f), dp(2f), dp(16f), dp(28f));
        scroll.addView(inner, new NestedScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        page.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        scrollView = scroll;
        content = inner;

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
        boolean enabled = ime.isEnabled();
        boolean selected = ime.isCurrent();
        homeEnabledCheck = enabled;
        homeSelectedCheck = selected;
        homeHasText = homeTestText != null && !homeTestText.trim().isEmpty();
        HomeReadiness.State state = HomeReadiness.evaluate(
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
                    boolean hadText = homeHasText;
                    homeTestText = s == null ? "" : s.toString();
                    homeHasText = !homeTestText.trim().isEmpty();
                    if (homeHasText) homeTested = true;
                    if (hadText != homeHasText) {
                        trace("home.test_input", "chars=" + homeTestText.length()
                                + " has_text=" + homeHasText);
                    }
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

        HomeReadiness.State initialState = HomeReadiness.evaluate(
                homeEnabledCheck, homeSelectedCheck, homeHasText, false);
        homeChecklistCollapsed = HomeReadiness.shouldCollapseChecklist(initialState);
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
        HomeReadiness.State state = HomeReadiness.evaluate(
                homeEnabledCheck, homeSelectedCheck, homeHasText, false);
        updateHomeWarning(state, animate);
        boolean collapse = HomeReadiness.shouldCollapseChecklist(state);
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
                if (!isRendered() || isEngineFailed() || isProfileSwitching()) return;
                if (currentScreen() != Screen.HOME || homeChecklistCard != card
                        || homeChecklistCollapsed) return;
                HomeReadiness.State current = HomeReadiness.evaluate(
                        homeEnabledCheck, homeSelectedCheck, homeHasText, false);
                if (!HomeReadiness.shouldCollapseChecklist(current)) return;
                homeChecklistCollapsed = true;
                animateViewVisibility(card, false, true, ANIM_CARD_MS);
                trace("home.checklist.collapse", "delay_ms=" + HOME_COLLAPSE_DELAY_MS);
            }
        };
        homeCollapseRunnable = runnable;
        mainHandler.postDelayed(runnable, HOME_COLLAPSE_DELAY_MS);
    }

    private void updateHomeWarning(HomeReadiness.State state, boolean animate) {
        if (homeWarningLine == null || homeWarningText == null) return;
        HomeReadiness.Warning warning = HomeReadiness.warning(state);
        String key = state.keyboardEnabled + "/" + state.keyboardSelected + "/"
                + state.testTyped + "/" + warning.name();
        if (!key.equals(homeLastReadinessKey)) {
            homeLastReadinessKey = key;
            trace("home.readiness", "enabled=" + state.keyboardEnabled
                    + " selected=" + state.keyboardSelected + " typed=" + state.testTyped
                    + " warning=" + warning.name());
        }
        boolean show = warning != HomeReadiness.Warning.NONE;
        if (show) {
            int textRes = warning == HomeReadiness.Warning.KEYBOARD_DISABLED
                    ? R.string.variant_final_warn_keyboard_disabled
                    : R.string.variant_final_warn_keyboard_not_selected;
            homeWarningText.setText(textRes);
        }
        if (show != homeWarningShown) {
            homeWarningShown = show;
            animateViewVisibility(homeWarningLine, show, animate, ANIM_FAST_MS);
        }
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
        int lookInk = SettingsPalette.readableColor(lookFill, palette.ink, palette.ink, 7.0);
        int lookMuted = SettingsPalette.readableColor(lookFill, palette.muted, palette.ink, 4.5);
        int lookAccent = SettingsPalette.readableColor(lookFill, lookSeed, palette.ink, 4.5);

        int typingSeed = dark ? 0xFFE0A080 : 0xFFB56245;
        int typingFill = ThemeRoles.blendColor(palette.card, typingSeed, dark ? 0.20f : 0.13f);
        int typingBorder = ThemeRoles.blendColor(typingFill, typingSeed, dark ? 0.42f : 0.30f);
        int typingInk = SettingsPalette.readableColor(typingFill, palette.ink, palette.ink, 7.0);
        int typingMuted = SettingsPalette.readableColor(typingFill, palette.muted, palette.ink, 4.5);
        int typingAccent = SettingsPalette.readableColor(typingFill, typingSeed, palette.ink, 4.5);

        int soundSeed = dark ? 0xFF9BB6FF : 0xFF4F73C7;
        int soundFill = ThemeRoles.blendColor(palette.card, soundSeed, dark ? 0.20f : 0.13f);
        int soundBorder = ThemeRoles.blendColor(soundFill, soundSeed, dark ? 0.42f : 0.30f);
        int soundInk = SettingsPalette.readableColor(soundFill, palette.ink, palette.ink, 7.0);
        int soundMuted = SettingsPalette.readableColor(soundFill, palette.muted, palette.ink, 4.5);
        int soundAccent = SettingsPalette.readableColor(soundFill, soundSeed, palette.ink, 4.5);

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

        FrameLayout miniFrame = new FrameLayout(ctx);
        miniFrame.setBackground(ui.roundedStroke(themeSurfaceColor(theme), palette.line,
                1f, 14f));
        MiniKeyboardPreview mini = new MiniKeyboardPreview(ctx, theme, false);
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
            View bar = new View(ctx);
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
        int accent = SettingsPalette.readableColor(fill, seed, palette.ink, 4.5);
        FrameLayout iconBox = new FrameLayout(ctx);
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
            View line = new View(ctx);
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
        int n = QuickActionsPrefs.load(ctx).size();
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
        trace("home.search", "query_len=" + (query == null ? 0 : query.trim().length())
                + " results=" + results.size() + " shown=" + Math.min(results.size(), 24));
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

    private void openSearchEntry(SearchEntry entry) {
        trace("home.search.open", "screen=" + (entry.screen == null ? "-" : entry.screen.name())
                + " anchor=" + (entry.anchor == null ? "-" : entry.anchor));
        hideKeyboard(null);
        navigate(entry.screen, entry.anchor, true);
    }

    private void refreshHomeReadinessLater() {
        if (root == null) return;
        mainHandler.removeCallbacks(refreshRunnable);
        mainHandler.postDelayed(refreshRunnable, 450L);
    }

    private void refreshHomeReadinessFromSystem(boolean animate) {
        if (isFinishing() || isDestroyed()) return;
        if (!isRendered() || isProfileSwitching() || currentScreen() != Screen.HOME) return;
        if (homeChecklistCard == null) return;
        boolean selected = ime.isCurrent();
        boolean enabled = ime.isEnabled();
        boolean changed = enabled != homeEnabledCheck || selected != homeSelectedCheck;
        if (!changed) return;
        homeEnabledCheck = enabled;
        homeSelectedCheck = selected;
        styleStepBadge(homeStep1Badge, 1, enabled);
        styleStepBadge(homeStep2Badge, 2, selected);
        if (!isEngineFailed()) updateHomeReadiness(animate);
        trace("ime.readiness", "enabled=" + enabled + " selected=" + selected);
    }

    private LinearLayout buildEngineFailurePage() {
        LinearLayout page = newPage();
        MaterialToolbar bar = ui.toolbar(getString(R.string.variant_final_home_title), null,
                false, null);
        toolbar = bar;
        page.addView(bar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(64f)));
        NestedScrollView scroll = new NestedScrollView(ctx);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(palette.bg);
        scroll.setClipToPadding(false);
        LinearLayout inner = ui.column();
        inner.setPadding(dp(16f), dp(8f), dp(16f), dp(28f));
        scroll.addView(inner, new NestedScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        page.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        scrollView = scroll;
        content = inner;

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
                SettingsUiKit.BUTTON_PRIMARY);
        retry.setMinimumHeight(dp(46f));
        retry.setOnClickListener(v -> retryEngine());
        LinearLayout.LayoutParams retryLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(46f));
        retryLp.topMargin = dp(10f);
        retryLp.bottomMargin = dp(12f);
        inner.addView(retry, retryLp);

        boolean enabled = ime.isEnabled();
        boolean selected = ime.isCurrent();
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

    private SettingsSearchIndex searchIndex;

    private final Runnable refreshRunnable = () -> refreshHomeReadinessFromSystem(true);

    @Override
    public void onStart() {
        ime.startObserving(() -> refreshHomeReadinessFromSystem(true));
        refreshHomeReadinessFromSystem(false);
    }

    @Override
    public void onStop() {
        ime.stopObserving();
    }

    @Override
    public void onRenderCleanup() {
        cancelHomeCollapse();
        mainHandler.removeCallbacks(refreshRunnable);
        super.onRenderCleanup();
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
        homeWarningShown = false;
        homeLastReadinessKey = "";
    }

    @Override
    public void onDestroy() {
        cancelHomeCollapse();
        super.onDestroy();
    }

    public void restoreState(Bundle state) {
        if (state == null) return;
        homeTestText = state.getString(STATE_HOME_TEXT, "");
        homeTested = state.getBoolean(STATE_HOME_TESTED, false);
        homeHasText = homeTestText != null && !homeTestText.trim().isEmpty();
    }

    public void saveState(Bundle out) {
        out.putString(STATE_HOME_TEXT, homeTestText);
        out.putBoolean(STATE_HOME_TESTED, homeTested || homeHasText);
    }

    private void openImeSettings() {
        ime.openSettings();
        refreshHomeReadinessLater();
    }

    private void showPicker() {
        ime.showPicker();
        refreshHomeReadinessLater();
    }

    private List<SearchEntry> findSearchResults(String query) {
        if (searchIndex == null) {
            searchIndex = new SettingsSearchIndex(ctx::getString, BuildConfig.DEBUG);
        }
        return searchIndex.search(query);
    }

    private List<SearchEntry> allSearchEntries() {
        if (searchIndex == null) {
            searchIndex = new SettingsSearchIndex(ctx::getString, BuildConfig.DEBUG);
        }
        return searchIndex.all();
    }

    public void refreshFromSystem(boolean animate) {
        refreshHomeReadinessFromSystem(animate);
    }

    public LinearLayout buildFailurePage() {
        return buildEngineFailurePage();
    }

    public HomeController(SettingsHost host, SettingsDependencies deps, SettingsPalette palette,
            SettingsUiKit ui) {
        super(host, deps, palette, ui);
    }

    @Override
    public Screen[] screens() {
        return new Screen[]{Screen.HOME};
    }

    @Override
    public LinearLayout build(Screen screen) {
        return buildHome();
    }
}
