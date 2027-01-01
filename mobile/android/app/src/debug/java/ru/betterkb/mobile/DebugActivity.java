package ru.betterkb.mobile;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import ru.betterkb.mobile.engine.DataProfile;
import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.engine.EngineHolder;
import ru.betterkb.mobile.panels.PanelMode;
import ru.betterkb.mobile.ui.EdgeToEdge;
import ru.betterkb.mobile.ui.KeyboardSize;
import ru.betterkb.mobile.ui.KeyboardView;
import ru.betterkb.mobile.ui.UiDialogs;

import java.util.ArrayList;
import java.util.List;

/** Debug-only e2e playground: inline keyboard, test text field and control panel. */
public class DebugActivity extends Activity {
    private static final String[] FLAG_KEYS = {
            "flag_emoji_search_split",
            "flag_emoji_search_row",
    };
    private static final String[] SETTING_KEYS = {
            "slide_modifiers",
            "auto_correct",
            "swipe_typing",
            "next_word_predictions",
            "emoji_suggestions",
            "autoCapsBox",
    };
    private static final String[] DEBUG_CLIPS = {
            "Debug clip alpha",
            "Debug clip beta",
            "Привет из буфера",
    };

    private KeyboardView keyboardView;
    private EditText editText;
    private TextView statusView;
    private TextView profileBadge;
    private TextView profilePublicButton;
    private TextView profilePrivateButton;
    private TextView themeButton;
    private TextView controlsToggle;
    private TextView stateSummary;
    private TextView sizeValue;
    private TextView langRuButton;
    private TextView langEnButton;
    private TextView sideOffButton;
    private TextView sideLeftButton;
    private TextView sideRightButton;
    private final List<CheckBox> flagBoxes = new ArrayList<>();
    private final List<String> flagKeys = new ArrayList<>();
    private final List<CheckBox> settingBoxes = new ArrayList<>();
    private final List<String> settingKeys = new ArrayList<>();
    private CheckBox incognitoBox;
    private CheckBox soundBox;
    private CheckBox vibrateBox;
    private boolean controlsExpanded = true;
    private boolean updatingControls = false;
    private boolean syncingText = false;
    private ClipboardManager clipboardManager;
    private ClipboardManager.OnPrimaryClipChangedListener clipListener;
    private SharedPreferences prefs;

    private float density;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        DataProfile.applyDebugIntent(this, getIntent());
        EngineHolder.prewarm(this);
        density = getResources().getDisplayMetrics().density;
        prefs = getSharedPreferences("betterkb_ui", Context.MODE_PRIVATE);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(12), dp(16), dp(4));
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFF0B1220, 0xFF101B30});
        root.setBackground(bg);
        setContentView(root);
        applySystemBarInsets(root);

        TextView title = new TextView(this);
        title.setText(R.string.app_name);
        title.setTextColor(Color.WHITE);
        title.setTextSize(26f);
        title.setLineSpacing(0f, 1f);
        title.setIncludeFontPadding(false);
        title.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        root.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText(R.string.debug_subtitle);
        subtitle.setTextColor(0xFF94A3B8);
        subtitle.setTextSize(12.5f);
        subtitle.setIncludeFontPadding(false);
        root.addView(subtitle, lpMatchWrap(dp(4)));

        profileBadge = new TextView(this);
        profileBadge.setId(R.id.debug_profile_badge);
        profileBadge.setTextSize(11f);
        profileBadge.setTypeface(Typeface.DEFAULT_BOLD);
        profileBadge.setTextColor(0xFFE2E8F0);
        profileBadge.setPadding(dp(9), dp(4), dp(9), dp(4));
        profileBadge.setBackground(rounded(0xCC1E293B, dp(12), 0x33FFFFFF));
        LinearLayout.LayoutParams badgeLp = lpWrapWrap(dp(6));
        badgeLp.gravity = Gravity.START;
        root.addView(profileBadge, badgeLp);

        statusView = new TextView(this);
        statusView.setTextSize(12f);
        statusView.setTypeface(Typeface.DEFAULT_BOLD);
        statusView.setPadding(dp(10), dp(5), dp(10), dp(5));
        LinearLayout.LayoutParams statusLp = lpWrapWrap(dp(8));
        statusLp.gravity = Gravity.START;
        root.addView(statusView, statusLp);

        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams buttonsLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        buttonsLp.topMargin = dp(8);
        root.addView(buttons, buttonsLp);

        TextView enableButton = styledButton(getString(R.string.debug_enable_keyboard),
                0xFF60A5FA, 0xFF081120);
        enableButton.setOnClickListener(v -> openSettings());
        buttons.addView(enableButton, weightLp(dp(8)));

        TextView pickButton = styledButton(getString(R.string.debug_pick_keyboard),
                0xFF1E293B, 0xFFE2E8F0);
        pickButton.setOnClickListener(v -> showPicker());
        buttons.addView(pickButton, weightLp(dp(8)));

        TextView settingsButton = styledButton(getString(R.string.debug_settings),
                0xFF1E293B, 0xFFE2E8F0);
        settingsButton.setTextSize(12f);
        settingsButton.setOnClickListener(v -> startActivity(new Intent(DebugActivity.this, SettingsActivity.class)));
        buttons.addView(settingsButton, weightLp(dp(8)));

        buildDebugControls(root);

        editText = new EditText(this);
        editText.setId(R.id.debug_edit_text);
        editText.setHint(R.string.debug_test_hint);
        editText.setHintTextColor(0xFF64748B);
        editText.setTextColor(Color.WHITE);
        editText.setTextSize(17f);
        editText.setGravity(Gravity.TOP | Gravity.START);
        editText.setPadding(dp(12), dp(10), dp(12), dp(10));
        editText.setMinLines(2);
        editText.setMaxLines(4);
        editText.setBackground(rounded(0xFF16233B, dp(14), 0x33FFFFFF));
        editText.setShowSoftInputOnFocus(false);
        LinearLayout.LayoutParams editLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        editLp.topMargin = dp(8);
        root.addView(editText, editLp);

        LinearLayout toolbar = new LinearLayout(this);
        toolbar.setOrientation(LinearLayout.HORIZONTAL);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams toolbarLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        toolbarLp.topMargin = dp(6);
        toolbarLp.bottomMargin = dp(2);
        root.addView(toolbar, toolbarLp);

        TextView hint = new TextView(this);
        hint.setText(R.string.debug_hint);
        hint.setTextColor(0xFF64748B);
        hint.setTextSize(10.5f);
        hint.setMaxLines(1);
        toolbar.addView(hint, weightLp(0));

        themeButton = styledButton(getString(R.string.debug_themes), 0xFF1E293B, 0xFFE2E8F0);
        themeButton.setTextSize(12f);
        themeButton.setPadding(dp(10), dp(6), dp(10), dp(6));
        themeButton.setOnClickListener(v -> {
            if (keyboardView != null) UiDialogs.showThemes(this, keyboardView);
        });
        themeButton.setOnLongClickListener(v -> {
            if (keyboardView != null) {
                String name = keyboardView.cycleTheme();
                if (keyboardView.isReady() && keyboardView.engine() != null) {
                    keyboardView.engine().flushState();
                }
                themeButton.setText(getString(R.string.debug_theme_label, name));
                updateControlState();
            }
            return true;
        });
        toolbar.addView(themeButton, lpWrapWrap(0));

        keyboardView = new KeyboardView(this);
        keyboardView.setId(R.id.debug_keyboard_view);
        keyboardView.setListener(new KeyboardView.Listener() {
            @Override
            public void onTextChanged(String text) {
                if (syncingText) return;
                syncingText = true;
                editText.setText(text);
                editText.setSelection(text.length());
                syncingText = false;
            }

            @Override
            public void onOpenSettings() {
                startActivity(new Intent(DebugActivity.this, SettingsActivity.class));
            }

            @Override
            public void onOpenEditor() {
                UiDialogs.showEditor(DebugActivity.this, keyboardView);
            }

            @Override
            public void onOpenLauncher() {
                UiDialogs.showLauncher(DebugActivity.this, keyboardView);
            }

            @Override
            public void onOpenThemes() {
                UiDialogs.showThemes(DebugActivity.this, keyboardView);
            }

            @Override
            public void onThemeChanged(Engine.Theme theme) {
                if (themeButton != null && theme != null) {
                    String label = keyboardView != null ? keyboardView.themeName() : "";
                    if (label == null || label.isEmpty()) label = theme.name;
                    themeButton.setText(getString(R.string.debug_theme_label, label));
                }
                updateControlState();
            }

            @Override
            public void onSelectionChanged(int start, int end) {
                if (editText == null || keyboardView == null || keyboardView.engine() == null) return;
                if (editText.getText().toString().equals(keyboardView.engine().text())) {
                    try {
                        editText.setSelection(Math.max(0, Math.min(start, editText.length())),
                                Math.max(0, Math.min(end, editText.length())));
                    } catch (RuntimeException ignored) {
                    }
                }
            }
        });
        LinearLayout.LayoutParams kbLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        root.addView(keyboardView, kbLp);

        editText.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                if (syncingText || keyboardView == null) return;
                keyboardView.resetText(s == null ? "" : s.toString());
            }
        });

        keyboardView.start();
        EngineHolder.whenReady(this, e -> {
            if (isFinishing() || isDestroyed()) return;
            updateControlState();
            updateStatus();
            updateProfileBadge();
        });
        String themeName = keyboardView.themeName();
        if (!themeName.isEmpty()) {
            themeButton.setText(getString(R.string.debug_theme_label, themeName));
        }
        updateControlState();
        updateProfileBadge();
        clipboardManager = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboardManager != null) {
            clipListener = () -> {
                try {
                    if (keyboardView == null || !keyboardView.isReady()) return;
                    if (!clipboardManager.hasPrimaryClip()) return;
                    ClipData clip = clipboardManager.getPrimaryClip();
                    if (clip == null || clip.getItemCount() == 0) return;
                    CharSequence cs = clip.getItemAt(0).coerceToText(this);
                    if (cs != null && !cs.toString().trim().isEmpty()) {
                        keyboardView.rememberClip(cs.toString());
                        updateControlState();
                    }
                } catch (RuntimeException ignored) {
                }
            };
            clipboardManager.addPrimaryClipChangedListener(clipListener);
        }
    }

    private void buildDebugControls(LinearLayout root) {
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams headerLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        headerLp.topMargin = dp(8);
        root.addView(header, headerLp);

        stateSummary = new TextView(this);
        stateSummary.setId(R.id.debug_state_summary);
        stateSummary.setText(R.string.debug_ui_loading);
        stateSummary.setTextColor(0xFF94A3B8);
        stateSummary.setTextSize(10.5f);
        stateSummary.setIncludeFontPadding(false);
        stateSummary.setMaxLines(3);
        header.addView(stateSummary, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        controlsToggle = styledButton(getString(R.string.debug_ui_controls_hide),
                0xFF1E293B, 0xFFE2E8F0);
        controlsToggle.setId(R.id.debug_controls_toggle);
        controlsToggle.setContentDescription(getString(R.string.debug_ui_controls_cd));
        controlsToggle.setTextSize(11f);
        controlsToggle.setPadding(dp(9), dp(5), dp(9), dp(5));
        controlsToggle.setOnClickListener(v -> toggleControls());
        LinearLayout.LayoutParams toggleLp = lpWrapWrap(0);
        toggleLp.leftMargin = dp(6);
        header.addView(controlsToggle, toggleLp);

        ScrollView scroll = new ScrollView(this);
        scroll.setId(R.id.debug_controls_scroll);
        scroll.setBackground(rounded(0xCC0F172A, dp(12), 0x33FFFFFF));
        scroll.setPadding(dp(8), dp(6), dp(8), dp(6));
        LinearLayout.LayoutParams scrollLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(154));
        scrollLp.topMargin = dp(6);
        root.addView(scroll, scrollLp);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(content, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));

        content.addView(sectionLabel(R.string.debug_ui_section_flags));
        addCheckRow(content,
                flagCheck(R.string.debug_ui_flag_emoji_split, "flag_emoji_search_split",
                        R.id.debug_flag_emoji_search_split),
                flagCheck(R.string.debug_ui_flag_emoji_row, "flag_emoji_search_row",
                        R.id.debug_flag_emoji_search_row));

        content.addView(sectionLabel(R.string.debug_ui_section_profile));
        LinearLayout profileRow = controlRow(content, R.string.debug_ui_profile);
        profilePublicButton = smallButton(R.string.debug_ui_profile_public, R.id.debug_profile_public,
                "Public data profile", () -> switchDataProfile(DataProfile.PUBLIC));
        profilePrivateButton = smallButton(R.string.debug_ui_profile_private, R.id.debug_profile_private,
                "Private local data profile", () -> switchDataProfile(DataProfile.PRIVATE));
        addWeighted(profileRow, profilePublicButton);
        addWeighted(profileRow, profilePrivateButton);

        content.addView(sectionLabel(R.string.debug_ui_section_settings));

        LinearLayout languageRow = controlRow(content, R.string.debug_ui_language);
        langRuButton = smallButton(R.string.debug_ui_ru, R.id.debug_lang_ru, "RU",
                () -> applyLanguage("ru"));
        langEnButton = smallButton(R.string.debug_ui_en, R.id.debug_lang_en, "EN",
                () -> applyLanguage("en"));
        addWeighted(languageRow, langRuButton);
        addWeighted(languageRow, langEnButton);

        LinearLayout sizeRow = controlRow(content, R.string.debug_ui_size);
        TextView sizeDec = smallButton(R.string.debug_ui_size_dec, R.id.debug_size_dec,
                "Keyboard size smaller", () -> stepSize(-1));
        addWeighted(sizeRow, sizeDec);
        sizeValue = new TextView(this);
        sizeValue.setId(R.id.debug_size_value);
        sizeValue.setTextColor(Color.WHITE);
        sizeValue.setTextSize(11.5f);
        sizeValue.setTypeface(Typeface.DEFAULT_BOLD);
        sizeValue.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams sizeValueLp = new LinearLayout.LayoutParams(
                dp(34), LinearLayout.LayoutParams.WRAP_CONTENT);
        sizeRow.addView(sizeValue, sizeValueLp);
        TextView sizeInc = smallButton(R.string.debug_ui_size_inc, R.id.debug_size_inc,
                "Keyboard size larger", () -> stepSize(1));
        addWeighted(sizeRow, sizeInc);

        LinearLayout sideRow = controlRow(content, R.string.debug_ui_side);
        sideOffButton = smallButton(R.string.debug_ui_side_off, R.id.debug_one_handed_off,
                "One-handed side off", () -> applyOneHandedSide("off"));
        sideLeftButton = smallButton(R.string.debug_ui_side_left, R.id.debug_one_handed_left,
                "One-handed side left", () -> applyOneHandedSide("left"));
        sideRightButton = smallButton(R.string.debug_ui_side_right, R.id.debug_one_handed_right,
                "One-handed side right", () -> applyOneHandedSide("right"));
        addWeighted(sideRow, sideOffButton);
        addWeighted(sideRow, sideLeftButton);
        addWeighted(sideRow, sideRightButton);

        addCheckRow(content,
                settingCheck(R.string.debug_ui_setting_slide_modifiers, "slide_modifiers",
                        R.id.debug_setting_slide_modifiers),
                settingCheck(R.string.debug_ui_setting_autocorrect, "auto_correct",
                        R.id.debug_setting_autocorrect));
        addCheckRow(content,
                settingCheck(R.string.debug_ui_setting_swipe_typing, "swipe_typing",
                        R.id.debug_setting_swipe_typing),
                settingCheck(R.string.debug_ui_setting_next_word, "next_word_predictions",
                        R.id.debug_setting_next_word));
        addCheckRow(content,
                settingCheck(R.string.debug_ui_setting_emoji_suggestions, "emoji_suggestions",
                        R.id.debug_setting_emoji_suggestions),
                settingCheck(R.string.debug_ui_setting_autocaps, "autoCapsBox",
                        R.id.debug_setting_autocaps));
        incognitoBox = makeCheck(R.string.debug_ui_setting_incognito, "incognito",
                R.id.debug_setting_incognito);
        incognitoBox.setOnCheckedChangeListener((b, checked) -> {
            if (updatingControls) return;
            applyIncognito(checked);
        });
        soundBox = makeCheck(R.string.debug_ui_setting_sound, "sound",
                R.id.debug_setting_sound);
        soundBox.setOnCheckedChangeListener((b, checked) -> {
            if (updatingControls) return;
            applyFeedback();
        });
        vibrateBox = makeCheck(R.string.debug_ui_setting_vibrate, "vibrate",
                R.id.debug_setting_vibrate);
        vibrateBox.setOnCheckedChangeListener((b, checked) -> {
            if (updatingControls) return;
            applyFeedback();
        });
        addCheckRow(content, incognitoBox, soundBox);
        addCheckRow(content, vibrateBox, null);

        content.addView(sectionLabel(R.string.debug_ui_section_actions));
        addButtonRow(content,
                actionButton(R.string.debug_ui_action_clear_field, R.id.debug_action_clear_field,
                        this::clearTestField),
                actionButton(R.string.debug_ui_action_sample_ru, R.id.debug_action_sample_ru,
                        () -> insertSample("привет ")),
                actionButton(R.string.debug_ui_action_sample_en, R.id.debug_action_sample_en,
                        () -> insertSample("hello ")));
        addButtonRow(content,
                actionButton(R.string.debug_ui_action_toggle_language,
                        R.id.debug_action_toggle_language, this::toggleLanguage),
                actionButton(R.string.debug_ui_action_cycle_theme,
                        R.id.debug_action_cycle_theme, this::cycleTheme),
                actionButton(R.string.debug_ui_action_toggle_incognito,
                        R.id.debug_action_toggle_incognito, this::toggleIncognito));
        addButtonRow(content,
                actionButton(R.string.debug_ui_action_seed_clips,
                        R.id.debug_action_seed_clips, this::seedClips),
                actionButton(R.string.debug_ui_action_clear_clips,
                        R.id.debug_action_clear_clips, this::clearClips),
                actionButton(R.string.debug_ui_action_panel_clipboard,
                        R.id.debug_action_panel_clipboard, () -> togglePanel(PanelMode.CLIPBOARD)));
        addButtonRow(content,
                actionButton(R.string.debug_ui_action_panel_emoji,
                        R.id.debug_action_panel_emoji, () -> togglePanel(PanelMode.EMOJI)),
                actionButton(R.string.debug_ui_action_panel_letters,
                        R.id.debug_action_panel_letters, this::showLettersPanel),
                actionButton(R.string.debug_ui_action_quick_actions,
                        R.id.debug_action_quick_actions, this::toggleQuickActions));
        addButtonRow(content,
                actionButton(R.string.debug_ui_action_popover,
                        R.id.debug_action_popover, this::showCandidatePopover),
                actionButton(R.string.debug_ui_action_reset,
                        R.id.debug_action_reset, this::resetDebugDefaults),
                new View(this));
    }

    private void switchDataProfile(String requested) {
        EngineHolder.switchProfile(this, requested);
        BetterKbService.notifyProfileChanged();
        if (keyboardView != null) keyboardView.release();
        recreate();
    }

    private void updateProfileBadge() {
        if (profileBadge == null) return;
        DataProfile.Resolution res = EngineHolder.activeResolution(this);
        String text;
        if (res.fallback) {
            String reason = res.detail.isEmpty() ? res.reason : res.reason + " " + res.detail;
            text = getString(R.string.debug_profile_badge_fallback,
                    res.active, res.requested, reason);
        } else {
            text = getString(R.string.debug_profile_badge, res.active, res.source);
        }
        profileBadge.setText(text);
    }

    private void toggleControls() {
        controlsExpanded = !controlsExpanded;
        ScrollView scroll = findViewById(R.id.debug_controls_scroll);
        if (scroll != null) scroll.setVisibility(controlsExpanded ? View.VISIBLE : View.GONE);
        if (controlsToggle != null) {
            controlsToggle.setText(controlsExpanded
                    ? R.string.debug_ui_controls_hide : R.string.debug_ui_controls_show);
        }
    }

    private CheckBox flagCheck(int labelRes, String key, int id) {
        CheckBox box = makeCheck(labelRes, key, id);
        box.setOnCheckedChangeListener((b, checked) -> {
            if (updatingControls) return;
            applyEngineSetting(key, checked);
        });
        flagBoxes.add(box);
        flagKeys.add(key);
        return box;
    }

    private CheckBox settingCheck(int labelRes, String key, int id) {
        CheckBox box = makeCheck(labelRes, key, id);
        box.setOnCheckedChangeListener((b, checked) -> {
            if (updatingControls) return;
            applyEngineSetting(key, checked);
        });
        settingBoxes.add(box);
        settingKeys.add(key);
        return box;
    }

    private CheckBox makeCheck(int labelRes, String contentDesc, int id) {
        CheckBox cb = new CheckBox(this);
        cb.setText(labelRes);
        cb.setTextSize(11.5f);
        cb.setTextColor(0xFFE2E8F0);
        cb.setIncludeFontPadding(false);
        cb.setMinHeight(0);
        cb.setMinimumHeight(0);
        cb.setPadding(0, dp(2), 0, dp(2));
        cb.setId(id);
        cb.setContentDescription(contentDesc);
        return cb;
    }

    private TextView sectionLabel(int textRes) {
        TextView v = new TextView(this);
        v.setText(textRes);
        v.setTextColor(0xFF60A5FA);
        v.setTextSize(10.5f);
        v.setTypeface(Typeface.DEFAULT_BOLD);
        v.setIncludeFontPadding(false);
        v.setPadding(0, dp(4), 0, dp(2));
        return v;
    }

    private void addCheckRow(LinearLayout parent, CheckBox first, CheckBox second) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        parent.addView(row, rowLp);
        if (first != null) addWeighted(row, first);
        if (second != null) {
            addWeighted(row, second);
        } else {
            row.addView(new View(this), new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        }
    }

    private LinearLayout controlRow(LinearLayout parent, int labelRes) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rowLp.topMargin = dp(3);
        parent.addView(row, rowLp);
        TextView label = new TextView(this);
        label.setText(labelRes);
        label.setTextColor(0xFF94A3B8);
        label.setTextSize(11f);
        label.setIncludeFontPadding(false);
        row.addView(label, new LinearLayout.LayoutParams(
                dp(92), LinearLayout.LayoutParams.WRAP_CONTENT));
        return row;
    }

    private void addWeighted(LinearLayout row, View view) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        lp.leftMargin = dp(2);
        lp.rightMargin = dp(2);
        row.addView(view, lp);
    }

    private void addButtonRow(LinearLayout parent, View left, View middle, View right) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rowLp.topMargin = dp(3);
        parent.addView(row, rowLp);
        addWeighted(row, left);
        addWeighted(row, middle);
        addWeighted(row, right);
    }

    private TextView smallButton(int labelRes, int id, String cd, Runnable action) {
        TextView b = styledButton(getString(labelRes), 0xFF1E293B, 0xFFE2E8F0);
        b.setTextSize(10.5f);
        b.setPadding(dp(6), dp(6), dp(6), dp(6));
        b.setId(id);
        b.setContentDescription(cd);
        b.setOnClickListener(v -> action.run());
        return b;
    }

    private TextView actionButton(int labelRes, int id, Runnable action) {
        String label = getString(labelRes);
        return smallButton(labelRes, id, label, action);
    }

    private Engine currentEngine() {
        if (keyboardView != null && keyboardView.engine() != null) return keyboardView.engine();
        return EngineHolder.peek();
    }

    private void applyEngineSetting(String key, boolean on) {
        Engine engine = currentEngine();
        if (engine == null) {
            updateControlState();
            return;
        }
        engine.setSetting(key, on);
        engine.flushState();
        if (keyboardView != null && keyboardView.isReady()) {
            keyboardView.reloadFromState();
            keyboardView.syncFromEngine();
        }
        BetterKbService.notifySettingsChanged();
        updateControlState();
    }

    private void applyLanguage(String code) {
        if (keyboardView == null) return;
        keyboardView.setLanguage(code);
        if (keyboardView.isReady()) {
            keyboardView.afterChange();
            if (keyboardView.engine() != null) keyboardView.engine().flushState();
        }
        BetterKbService.notifySettingsChanged();
        updateControlState();
    }

    private void toggleLanguage() {
        if (keyboardView == null) return;
        keyboardView.toggleLanguage();
        if (keyboardView.isReady() && keyboardView.engine() != null) {
            keyboardView.engine().flushState();
        }
        BetterKbService.notifySettingsChanged();
        updateControlState();
    }

    private void cycleTheme() {
        if (keyboardView == null || !keyboardView.isReady()) return;
        keyboardView.cycleTheme();
        if (keyboardView.engine() != null) keyboardView.engine().flushState();
        BetterKbService.notifySettingsChanged();
        updateControlState();
    }

    private void stepSize(int delta) {
        if (keyboardView == null) return;
        String[] keys = KeyboardSize.KEYS;
        int index = KeyboardSize.index(keyboardView.keyboardSize());
        int next = Math.max(0, Math.min(keys.length - 1, index + delta));
        if (next == index) return;
        keyboardView.setKeyboardSize(keys[next]);
        BetterKbService.notifySettingsChanged();
        updateControlState();
    }

    private void applyOneHandedSide(String side) {
        if (keyboardView == null) return;
        keyboardView.setOneHandedSide(side);
        if (keyboardView.isReady() && keyboardView.engine() != null) {
            keyboardView.engine().flushState();
        }
        BetterKbService.notifySettingsChanged();
        updateControlState();
    }

    private void applyIncognito(boolean on) {
        Engine engine = currentEngine();
        if (engine == null) {
            updateControlState();
            return;
        }
        engine.setIncognito(on);
        engine.flushState();
        if (keyboardView != null && keyboardView.isReady()) {
            keyboardView.syncFromEngine();
            keyboardView.showFeedback(getString(on
                    ? R.string.feedback_incognito_on : R.string.feedback_incognito_off));
        }
        BetterKbService.notifySettingsChanged();
        updateControlState();
    }

    private void toggleIncognito() {
        Engine engine = currentEngine();
        if (engine == null) return;
        applyIncognito(!engine.incognito());
    }

    private void applyFeedback() {
        if (keyboardView == null) return;
        boolean sound = soundBox != null && soundBox.isChecked();
        boolean vibrate = vibrateBox != null && vibrateBox.isChecked();
        keyboardView.setFeedback(sound, vibrate);
        BetterKbService.notifySettingsChanged();
        updateControlState();
    }

    private void clearTestField() {
        if (editText == null || keyboardView == null) return;
        syncingText = true;
        editText.setText("");
        syncingText = false;
        editText.setSelection(0);
        keyboardView.resetText("");
        if (keyboardView.isReady()) keyboardView.afterChange();
        updateControlState();
    }

    private void insertSample(String sample) {
        if (keyboardView == null || !keyboardView.isReady()) return;
        keyboardView.insertText(sample);
        updateControlState();
    }

    private void seedClips() {
        Engine engine = currentEngine();
        if (engine == null) return;
        for (String clip : DEBUG_CLIPS) engine.rememberClip(clip);
        engine.flushState();
        if (keyboardView != null && keyboardView.isReady()) {
            keyboardView.syncFromEngine();
            keyboardView.invalidate();
        }
        BetterKbService.notifySettingsChanged();
        updateControlState();
    }

    private void clearClips() {
        Engine engine = currentEngine();
        if (engine == null) return;
        engine.clipboardClear();
        engine.flushState();
        if (keyboardView != null && keyboardView.isReady()) {
            keyboardView.syncFromEngine();
            keyboardView.invalidate();
        }
        BetterKbService.notifySettingsChanged();
        updateControlState();
    }

    private void togglePanel(PanelMode mode) {
        if (keyboardView == null || !keyboardView.isReady()) return;
        if (keyboardView.panelMode() == mode) {
            keyboardView.setPanelMode(PanelMode.LETTERS);
        } else {
            keyboardView.setPanelMode(mode);
        }
        updateControlState();
    }

    private void showLettersPanel() {
        if (keyboardView == null || !keyboardView.isReady()) return;
        keyboardView.setPanelMode(PanelMode.LETTERS);
        updateControlState();
    }

    private void toggleQuickActions() {
        if (keyboardView == null || !keyboardView.isReady()) return;
        if (keyboardView.quickActions().active()) {
            keyboardView.quickActions().reset();
        } else {
            keyboardView.quickActions().load(this);
            keyboardView.quickActions().open();
        }
        keyboardView.invalidate();
        updateControlState();
    }

    private void showCandidatePopover() {
        if (keyboardView == null || !keyboardView.isReady()) return;
        Engine engine = keyboardView.engine();
        String word = "";
        if (engine != null && !engine.candidates().isEmpty()) {
            word = engine.candidates().get(0);
        }
        if (word == null || word.isEmpty()) {
            word = engine != null && "en".equals(engine.lang()) ? "hello" : "привет";
        }
        keyboardView.showCandidatePopover(word);
        updateControlState();
    }

    private void resetDebugDefaults() {
        if (keyboardView != null) {
            keyboardView.setLanguage("ru");
            boolean fresh = keyboardView.setTheme("Fresh");
            if (!fresh && keyboardView.isReady() && keyboardView.engine() != null) {
                List<Engine.Theme> themes = keyboardView.engine().themes();
                if (!themes.isEmpty()) keyboardView.setTheme(themes.get(0).key);
            }
        }
        Engine engine = currentEngine();
        if (engine != null) {
            for (String key : FLAG_KEYS) engine.setSetting(key, false);
            engine.setSetting("slide_modifiers", true);
            engine.setSetting("auto_correct", true);
            engine.setSetting("swipe_typing", true);
            engine.setSetting("next_word_predictions", true);
            engine.setSetting("emoji_suggestions", true);
            engine.setSetting("autoCapsBox", false);
            engine.setSetting("flag_haptic_ticks", false);
            engine.setIncognito(false);
        }
        if (keyboardView != null) {
            keyboardView.setKeyboardSize("M");
            keyboardView.setOneHandedSide("off");
            keyboardView.setFeedback(true, true);
        }
        if (engine != null) engine.flushState();
        if (keyboardView != null && keyboardView.isReady()) {
            keyboardView.reloadFromState();
            keyboardView.syncFromEngine();
            keyboardView.invalidate();
        }
        BetterKbService.notifySettingsChanged();
        updateControlState();
    }

    private void updateControlState() {
        updatingControls = true;
        try {
            Engine engine = currentEngine();
            for (int i = 0; i < flagBoxes.size(); i++) {
                flagBoxes.get(i).setChecked(engine != null && engine.flag(flagKeys.get(i)));
            }
            for (int i = 0; i < settingBoxes.size(); i++) {
                settingBoxes.get(i).setChecked(engine != null
                        && Boolean.TRUE.equals(engine.settings().get(settingKeys.get(i))));
            }
            if (incognitoBox != null) {
                incognitoBox.setChecked(engine != null && engine.incognito());
            }
            if (soundBox != null) soundBox.setChecked(prefs.getBoolean("sound", true));
            if (vibrateBox != null) vibrateBox.setChecked(prefs.getBoolean("vibrate", true));

            String lang = engine != null ? engine.lang() : prefs.getString("language", "ru");
            styleActive(langRuButton, "ru".equals(lang));
            styleActive(langEnButton, "en".equals(lang));
            String side = prefs.getString("one_handed_side", "off");
            if (!"left".equals(side) && !"right".equals(side)) side = "off";
            styleActive(sideOffButton, "off".equals(side));
            styleActive(sideLeftButton, "left".equals(side));
            styleActive(sideRightButton, "right".equals(side));
            String size = keyboardView != null ? keyboardView.keyboardSize() : prefs.getString("keyboard_size", "M");
            if (sizeValue != null) sizeValue.setText(size);
            DataProfile.Resolution profileRes = EngineHolder.activeResolution(this);
            styleActive(profilePublicButton, DataProfile.PUBLIC.equals(profileRes.active));
            styleActive(profilePrivateButton, DataProfile.PRIVATE.equals(profileRes.active));
            updateProfileBadge();

            if (stateSummary == null) return;
            if (engine == null) {
                stateSummary.setText(R.string.debug_ui_loading);
                return;
            }
            StringBuilder enabledFlags = new StringBuilder();
            for (String key : FLAG_KEYS) {
                if (!engine.flag(key)) continue;
                if (enabledFlags.length() > 0) enabledFlags.append(',');
                enabledFlags.append(key.startsWith("flag_") ? key.substring(5) : key);
            }
            String theme = keyboardView != null && keyboardView.isReady()
                    ? keyboardView.themeName() : engine.theme().name;
            String panel = keyboardView != null
                    ? keyboardView.panelMode().name().toLowerCase(java.util.Locale.US) : "letters";
            String line1 = lang + " · " + size + " · side " + side
                    + " · incognito " + (engine.incognito() ? "on" : "off")
                    + " · theme " + theme;
            String line2 = "flags: " + (enabledFlags.length() == 0 ? "none" : enabledFlags)
                    + " · clips " + engine.clipboard().size()
                    + " · panel " + panel;
            stateSummary.setText(line1 + "\n" + line2);
        } finally {
            updatingControls = false;
        }
    }

    private void styleActive(TextView view, boolean active) {
        if (view == null) return;
        view.setBackground(rounded(active ? 0xFF2563EB : 0xFF1E293B, dp(9), 0));
        view.setTextColor(active ? Color.WHITE : 0xFFE2E8F0);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (keyboardView != null && keyboardView.isReady()) keyboardView.reloadFromState();
        updateStatus();
        updateControlState();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (keyboardView != null && keyboardView.engine() != null) {
            keyboardView.engine().flushState();
        }
    }

    @Override
    protected void onDestroy() {
        if (clipboardManager != null && clipListener != null) {
            try {
                clipboardManager.removePrimaryClipChangedListener(clipListener);
            } catch (Exception ignored) {
            }
        }
        if (keyboardView != null) {
            keyboardView.release();
        }
        super.onDestroy();
    }

    private void updateStatus() {
        boolean enabled = false;
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) {
            List<InputMethodInfo> list = imm.getEnabledInputMethodList();
            for (InputMethodInfo info : list) {
                if (getPackageName().equals(info.getPackageName())) {
                    enabled = true;
                    break;
                }
            }
        }
        if (enabled) {
            statusView.setText(R.string.debug_status_enabled);
            statusView.setTextColor(0xFF34D399);
            statusView.setBackground(rounded(0x1F34D399, dp(20), 0x5534D399));
        } else {
            statusView.setText(R.string.debug_status_disabled);
            statusView.setTextColor(0xFFFBBF24);
            statusView.setBackground(rounded(0x1FFBBF24, dp(20), 0x55FBBF24));
        }
    }

    private void openSettings() {
        try {
            startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS));
        } catch (Exception ignored) {
            showPicker();
        }
    }

    private void showPicker() {
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.showInputMethodPicker();
    }

    private TextView styledButton(String label, int bg, int fg) {
        TextView v = new TextView(this);
        v.setText(label);
        v.setTextColor(fg);
        v.setTextSize(13.5f);
        v.setTypeface(Typeface.DEFAULT_BOLD);
        v.setGravity(Gravity.CENTER);
        v.setPadding(dp(14), dp(11), dp(14), dp(11));
        v.setBackground(rounded(bg, dp(12), 0));
        v.setClickable(true);
        v.setFocusable(true);
        return v;
    }

    /**
     * Android 15+ draws the activity edge-to-edge; reserve the system bar and
     * cutout areas so the title and inline keyboard stay on screen.
     */
    private void applySystemBarInsets(View root) {
        EdgeToEdge.apply(this, root);
    }

    private GradientDrawable rounded(int color, float radius, int strokeColor) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(radius);
        if (strokeColor != 0) d.setStroke(Math.max(1, (int) dp(1)), strokeColor);
        return d;
    }

    private int dp(float v) {
        return Math.round(v * density);
    }

    private LinearLayout.LayoutParams lpMatchWrap(int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        p.topMargin = top;
        return p;
    }

    private LinearLayout.LayoutParams lpWrapWrap(int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        p.topMargin = top;
        return p;
    }

    private LinearLayout.LayoutParams weightLp(int margin) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        p.setMargins(margin, 0, margin, 0);
        return p;
    }
}
