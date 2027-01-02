package ru.betterkb.mobile.settings.home;

import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.widget.NestedScrollView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.textfield.TextInputLayout;

import java.util.List;

import ru.betterkb.mobile.BuildConfig;
import ru.betterkb.mobile.R;
import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.settings.HapticSettings;
import ru.betterkb.mobile.settings.QuickActionsPrefs;
import ru.betterkb.mobile.settings.core.Screen;
import ru.betterkb.mobile.settings.ui.MiniKeyboardPreview;
import ru.betterkb.mobile.settings.theme.SettingsPalette;
import ru.betterkb.mobile.settings.ui.SettingsSection;
import ru.betterkb.mobile.settings.ui.SettingsUiKit;
import ru.betterkb.mobile.theme.ThemeResolver;
import ru.betterkb.mobile.theme.ThemeRoles;
import ru.betterkb.mobile.ui.KeySurfaceStyle;
import ru.betterkb.mobile.ui.KeyboardSize;

/** Onboarding checklist, readiness warning and test-input state for the home screen. */
public final class HomeChecklistSection extends SettingsSection {
    private boolean homeTested;
    private boolean homeHasText;
    private String homeTestText = "";
    private MaterialCardView homeChecklistCard;
    private boolean homeChecklistCollapsed;
    private LinearLayout homeWarningLine;
    private TextView homeWarningText;
    private EditText homeTestField;
    private TextView homeStep3Badge;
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
    private final Runnable refreshRunnable = () -> refreshHomeReadinessFromSystem(true);

    public HomeChecklistSection(ru.betterkb.mobile.settings.ui.SettingsFeature owner) {
        super(owner);
        homeTested = HomeOnboardingPrefs.isTestTyped(prefs);
    }

    public void onStart() {
        ime.startObserving(() -> refreshHomeReadinessFromSystem(true));
        refreshHomeReadinessFromSystem(false);
    }

    public void onStop() {
        ime.stopObserving();
    }

    public void cleanup() {
        cancelHomeCollapse();
        mainHandler.removeCallbacks(refreshRunnable);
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

    public void onDestroy() {
        cancelHomeCollapse();
    }

    public void buildHomeNormal(LinearLayout parent, NestedScrollView scroll) {
        boolean enabled = ime.isEnabled();
        boolean selected = ime.isCurrent();
        homeEnabledCheck = enabled;
        homeSelectedCheck = selected;
        homeHasText = homeTestText != null && !homeTestText.trim().isEmpty();
        homeTested = HomeOnboardingPrefs.isTestTyped(prefs);
        HomeReadiness.State rawState = HomeReadiness.evaluate(enabled, selected,
                HomeReadiness.effectiveTestTyped(homeHasText, homeTested), false);
        syncPersistedTestFromState(rawState, "build");
        boolean effectiveTestTyped = HomeReadiness.effectiveTestTyped(homeHasText, homeTested);
        HomeReadiness.State state = HomeReadiness.evaluate(
                enabled, selected, effectiveTestTyped, false);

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
                getString(effectiveTestTyped
                        ? R.string.variant_final_home_step_check_done
                        : R.string.variant_final_step_check_sub), effectiveTestTyped,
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
                    if (hadText != homeHasText) {
                        trace("home.test_input", "chars=" + homeTestText.length()
                                + " has_text=" + homeHasText);
                    }
                    updateStep3Visual(HomeReadiness.effectiveTestTyped(
                            homeHasText, homeTested));
                    updateHomeReadiness(true, "test_input");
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
                homeEnabledCheck, homeSelectedCheck,
                HomeReadiness.effectiveTestTyped(homeHasText, homeTested), false);
        homeChecklistCollapsed = HomeReadiness.shouldCollapseChecklist(initialState);
        updateHomeWarning(initialState, false);
        if (homeChecklistCollapsed) {
            checkCard.setVisibility(View.GONE);
            checkCard.setAlpha(0f);
        }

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

    private void updateStep3Visual(boolean done) {
        styleStepBadge(homeStep3Badge, 3, done);
        if (homeStep3Sub != null) {
            homeStep3Sub.setText(getString(done
                    ? R.string.variant_final_home_step_check_done
                    : R.string.variant_final_step_check_sub));
        }
    }

    private HomeReadiness.State readinessState(boolean engineFailed) {
        return HomeReadiness.evaluate(homeEnabledCheck, homeSelectedCheck,
                HomeReadiness.effectiveTestTyped(homeHasText, homeTested), engineFailed);
    }

    private void syncPersistedTestFromState(HomeReadiness.State state, String source) {
        HomeReadiness.Warning warning = HomeReadiness.warning(state);
        if (HomeReadiness.shouldClearPersistedTest(state)) {
            clearPersistedTest(warning.name(), source);
            return;
        }
        if (homeHasText && !homeTested) {
            homeTested = true;
            HomeOnboardingPrefs.markTestTyped(prefs);
            trace("home.test_persist", "action=save source=" + source
                    + " persisted=true");
        }
    }

    private void clearPersistedTest(String reason, String source) {
        boolean stored = HomeOnboardingPrefs.isTestTyped(prefs);
        if (!homeTested && !stored) return;
        homeTested = false;
        HomeOnboardingPrefs.clearTestTyped(prefs);
        trace("home.test_persist", "action=clear reason=" + reason
                + " source=" + source + " persisted=false");
    }

    public void resetOnboardingTest() {
        boolean hadState = homeTested || HomeOnboardingPrefs.isTestTyped(prefs)
                || homeHasText || (homeTestText != null && !homeTestText.isEmpty());
        homeTested = false;
        homeTestText = "";
        homeHasText = false;
        HomeOnboardingPrefs.clearTestTyped(prefs);
        cancelHomeCollapse();
        if (hadState) {
            trace("home.test_persist", "action=clear reason=PROFILE_SWITCH"
                    + " source=profile_switch persisted=false");
        }
    }

    private void updateHomeReadiness(boolean animate, String source) {
        syncPersistedTestFromState(readinessState(false), source);
        HomeReadiness.State state = readinessState(false);
        updateStep3Visual(HomeReadiness.effectiveTestTyped(homeHasText, homeTested));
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
                HomeReadiness.State current = readinessState(false);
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
                + state.testTyped + "/" + homeTested + "/" + warning.name();
        if (!key.equals(homeLastReadinessKey)) {
            homeLastReadinessKey = key;
            trace("home.readiness", "enabled=" + state.keyboardEnabled
                    + " selected=" + state.keyboardSelected + " typed=" + state.testTyped
                    + " persisted=" + homeTested + " warning=" + warning.name());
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

    public void refreshFromSystem(boolean animate) {
        refreshHomeReadinessFromSystem(animate);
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
        if (!isEngineFailed()) updateHomeReadiness(animate, "ime");
        trace("ime.readiness", "enabled=" + enabled + " selected=" + selected);
    }

    public LinearLayout buildEngineFailurePage() {
        LinearLayout page = newPage();
        MaterialToolbar bar = ui.toolbar(getString(R.string.variant_final_home_title), null,
                false, null);
        setToolbar(bar);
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
        setScrollView(scroll);
        setContent(inner);
        clearPersistedTest(HomeReadiness.Warning.ENGINE_FAILED.name(), "engine_failure");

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
        boolean effectiveTestTyped = HomeReadiness.effectiveTestTyped(homeHasText, homeTested);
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
                getString(effectiveTestTyped
                        ? R.string.variant_final_home_step_check_done
                        : R.string.variant_final_step_check_sub), effectiveTestTyped,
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
                    updateStep3Visual(HomeReadiness.effectiveTestTyped(
                            homeHasText, homeTested));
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

    private void openImeSettings() {
        ime.openSettings();
        refreshHomeReadinessLater();
    }

    private void showPicker() {
        ime.showPicker();
        refreshHomeReadinessLater();
    }

    public void restoreState(Bundle state) {
        if (state == null) return;
        homeTestText = state.getString(STATE_HOME_TEXT, "");
        homeTested = homeTested || state.getBoolean(STATE_HOME_TESTED, false);
        homeHasText = homeTestText != null && !homeTestText.trim().isEmpty();
    }

    public void saveState(Bundle out) {
        out.putString(STATE_HOME_TEXT, homeTestText);
        out.putBoolean(STATE_HOME_TESTED, homeTested || homeHasText);
    }
}
