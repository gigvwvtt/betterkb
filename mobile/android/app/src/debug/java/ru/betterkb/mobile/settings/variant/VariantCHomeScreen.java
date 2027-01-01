package ru.betterkb.mobile.settings.variant;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.google.android.material.card.MaterialCardView;

import ru.betterkb.mobile.BuildConfig;
import ru.betterkb.mobile.R;
import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.settings.QuickActionsPrefs;
import ru.betterkb.mobile.ui.KeyboardSize;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Compact home screen with setup checklist, search, task tiles and grouped rows. */
final class VariantCHomeScreen {
    private final SettingsVariantCActivity activity;
    private final VariantCWidgets ui;
    private final Engine engine;
    private final SharedPreferences prefs;

    private LinearLayout normalBox;
    private LinearLayout resultsBox;
    private EditText searchInput;
    private View clearButton;
    private EditText testInput;
    private TextView statusKicker;
    private TextView statusTitle;
    private TextView statusSubtitle;
    private final StepRef[] steps = new StepRef[3];
    private String testQuery = "";
    private boolean testLogged = false;
    private final List<VariantCSearchIndex.Entry> entries = new ArrayList<>();

    private static final class StepRef {
        View tile;
        FrameLayout badge;
        TextView number;
        ImageView check;
        TextView label;
        String baseDescription = "";
    }

    VariantCHomeScreen(SettingsVariantCActivity activity) {
        this.activity = activity;
        this.ui = activity.ui;
        this.engine = activity.engine;
        this.prefs = activity.prefs;
        buildEntries();
    }

    View build() {
        LinearLayout root = ui.column();
        root.setBackgroundColor(VariantCPalette.PAPER);
        root.addView(buildHeader());
        root.addView(buildSearchBar());

        ScrollView scroll = new ScrollView(activity);
        scroll.setFillViewport(true);
        scroll.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        scroll.setClipToPadding(false);
        LinearLayout content = ui.column();
        content.setPadding(ui.dp(16f), ui.dp(4f), ui.dp(16f), ui.dp(28f));

        normalBox = ui.column();
        content.addView(normalBox, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        resultsBox = ui.column();
        resultsBox.setVisibility(View.GONE);
        content.addView(resultsBox, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        scroll.addView(content, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        activity.activeScroll = scroll;

        buildNormalContent();
        renderSearch(activity.homeQuery == null ? "" : activity.homeQuery);
        return root;
    }

    private View buildHeader() {
        LinearLayout header = ui.column();
        header.setPadding(ui.dp(16f), ui.dp(10f), ui.dp(14f), ui.dp(6f));
        LinearLayout row = ui.row();
        TextView logo = ui.text("bk", 18f, VariantCPalette.CREAM, 2);
        logo.setGravity(Gravity.CENTER);
        logo.setBackground(VariantCPalette.round(activity, VariantCPalette.INK, 14f));
        row.addView(logo, new LinearLayout.LayoutParams(ui.dp(44f), ui.dp(44f)));

        LinearLayout labels = ui.column();
        labels.setPadding(ui.dp(10f), 0, 0, 0);
        TextView title = ui.text(getString(R.string.variant_c_home_title), 25f,
                VariantCPalette.INK, 2);
        labels.addView(title);
        labels.addView(ui.text(getString(R.string.variant_c_home_subtitle), 12.5f,
                VariantCPalette.MUTED, 0));
        row.addView(labels, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        row.addView(ui.iconButton(R.drawable.variant_c_ic_help, VariantCPalette.INK,
                VariantCPalette.CARD, getString(R.string.variant_c_help_cd),
                v -> activity.openScreen(SettingsVariantCActivity.Screen.HELP, true)));
        header.addView(row);
        return header;
    }

    private View buildSearchBar() {
        MaterialCardView card = ui.outlinedCard(VariantCPalette.CARD,
                VariantCPalette.LINE, 18f);
        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ui.dp(54f));
        cardLp.setMargins(ui.dp(16f), ui.dp(2f), ui.dp(16f), ui.dp(8f));
        card.setLayoutParams(cardLp);
        card.setClickable(true);
        card.setFocusable(false);

        LinearLayout row = ui.row();
        row.setPadding(0, 0, ui.dp(3f), 0);
        ImageView icon = new ImageView(activity);
        icon.setImageResource(R.drawable.variant_c_ic_search);
        icon.setImageTintList(VariantCPalette.color(VariantCPalette.MUTED));
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(
                ui.dp(20f), ui.dp(20f));
        iconLp.leftMargin = ui.dp(12f);
        iconLp.rightMargin = ui.dp(6f);
        row.addView(icon, iconLp);

        searchInput = new EditText(activity);
        searchInput.setHint(R.string.variant_c_search_hint);
        searchInput.setContentDescription(getString(R.string.variant_c_search_hint));
        searchInput.setTextSize(15f);
        searchInput.setTextColor(VariantCPalette.INK);
        searchInput.setHintTextColor(VariantCPalette.MUTED);
        searchInput.setTypeface(VariantCPalette.typeface(activity, 0), Typeface.NORMAL);
        searchInput.setBackground(null);
        searchInput.setSingleLine(true);
        searchInput.setInputType(InputType.TYPE_CLASS_TEXT);
        searchInput.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        searchInput.setPadding(0, 0, 0, 0);
        searchInput.setMinimumHeight(ui.dp(48f));
        searchInput.setText(activity.homeQuery == null ? "" : activity.homeQuery);
        searchInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                String text = s == null ? "" : s.toString();
                activity.homeQuery = text;
                renderSearch(text);
            }
        });
        searchInput.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH || actionId == EditorInfo.IME_ACTION_DONE) {
                List<VariantCSearchIndex.Entry> found = VariantCSearchIndex.filter(entries,
                        searchInput.getText().toString());
                activity.track("variant.c.search.submit",
                        "ev=variant.c.search.submit query_len="
                                + searchInput.getText().length() + " results=" + found.size());
                if (!found.isEmpty()) {
                    openEntry(found.get(0));
                }
                return true;
            }
            return false;
        });
        row.addView(searchInput, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));

        clearButton = ui.iconButton(R.drawable.variant_c_ic_close, VariantCPalette.MUTED,
                VariantCPalette.SOFT_BG, getString(R.string.variant_c_search_clear_cd),
                v -> clearSearch());
        clearButton.setVisibility(View.GONE);
        row.addView(clearButton);
        card.addView(row, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        card.setOnClickListener(v -> {
            if (searchInput != null) {
                searchInput.requestFocus();
                InputMethodManager imm = (InputMethodManager) activity.getSystemService(
                        Context.INPUT_METHOD_SERVICE);
                if (imm != null) imm.showSoftInput(searchInput, InputMethodManager.SHOW_IMPLICIT);
            }
        });
        return card;
    }

    private String getString(int res) {
        return activity.getString(res);
    }

    private String getString(int res, Object... args) {
        return activity.getString(res, args);
    }

    private void buildNormalContent() {
        normalBox.addView(buildStatusCard(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView what = ui.sectionLabel(getString(R.string.variant_c_section_what));
        what.setPadding(ui.dp(2f), ui.dp(14f), 0, ui.dp(6f));
        normalBox.addView(what);

        LinearLayout tiles = ui.row();
        tiles.setBaselineAligned(false);
        String preset = VariantCFormatting.currentPresetLabel(activity, engine);
        String lookSummary = VariantCFormatting.themeName(activity, prefs, engine)
                + " · " + VariantCFormatting.sizeLabel(activity,
                prefs.getString("keyboard_size", "M"));
        tiles.addView(buildTile(R.string.variant_c_tile_look_kicker,
                R.string.variant_c_tile_look_title, VariantCPalette.MINT,
                R.drawable.variant_c_ic_palette, VariantCPalette.TEAL, lookSummary,
                v -> activity.openScreen(SettingsVariantCActivity.Screen.APPEARANCE, true)),
                tileParams(0));
        tiles.addView(buildTile(R.string.variant_c_tile_typing_kicker,
                R.string.variant_c_tile_typing_title, VariantCPalette.PEACH,
                R.drawable.variant_c_ic_typing, VariantCPalette.CORAL_DARK,
                getString(R.string.variant_c_summary_typing_preset, preset),
                v -> activity.openScreen(SettingsVariantCActivity.Screen.TUNING, true)),
                tileParams(1));
        tiles.addView(buildTile(R.string.variant_c_tile_sound_kicker,
                R.string.variant_c_tile_sound_title, VariantCPalette.LAVENDER,
                R.drawable.variant_c_ic_sound, VariantCPalette.BLUE, soundSummary(),
                v -> activity.openScreen(SettingsVariantCActivity.Screen.SOUND, true)),
                tileParams(2));
        normalBox.addView(tiles);

        addGroupLabel(getString(R.string.variant_c_group_language));
        MaterialCardView languageCard = ui.outlinedCard(VariantCPalette.CARD,
                VariantCPalette.LINE, 20f);
        LinearLayout languageRows = ui.column();
        languageCard.addView(languageRows);
        addNavRow(languageRows, R.drawable.variant_c_ic_globe, VariantCPalette.MINT,
                VariantCPalette.TEAL, getString(R.string.variant_c_section_row_language),
                getString(R.string.variant_c_summary_language,
                        VariantCFormatting.langLabel(activity,
                                engine == null ? "ru" : engine.lang()),
                        getString(engine != null && engine.phonetic()
                                ? R.string.variant_c_on : R.string.variant_c_off)),
                v -> activity.openScreen(SettingsVariantCActivity.Screen.LANGUAGE, true));
        languageRows.addView(ui.divider());
        addNavRow(languageRows, R.drawable.variant_c_ic_book, VariantCPalette.PEACH,
                VariantCPalette.CORAL_DARK, getString(R.string.variant_c_section_row_dictionary),
                getString(R.string.variant_c_summary_dictionary,
                        engine == null ? 0 : engine.userWords().size(),
                        engine == null ? 0 : engine.blockedWords().size()),
                v -> activity.openScreen(SettingsVariantCActivity.Screen.DICTIONARY, true));
        languageRows.addView(ui.divider());
        int quickCount = QuickActionsPrefs.load(activity).size();
        String quickSummary = quickCount == 0
                ? getString(R.string.variant_c_summary_quick_empty)
                : getString(R.string.variant_c_summary_quick, quickCount,
                        QuickActionsPrefs.ACTIONS.length);
        addNavRow(languageRows, R.drawable.variant_c_ic_bolt, VariantCPalette.LAVENDER,
                VariantCPalette.BLUE, getString(R.string.variant_c_section_row_quick),
                quickSummary,
                v -> activity.openScreen(SettingsVariantCActivity.Screen.QUICK_ACTIONS, true));
        normalBox.addView(languageCard, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        addGroupLabel(getString(R.string.variant_c_group_help));
        MaterialCardView helpCard = ui.outlinedCard(VariantCPalette.CARD,
                VariantCPalette.LINE, 20f);
        LinearLayout helpRows = ui.column();
        helpCard.addView(helpRows);
        addNavRow(helpRows, R.drawable.variant_c_ic_help, VariantCPalette.CORAL_SOFT,
                VariantCPalette.CORAL_DARK, getString(R.string.variant_c_help_title),
                getString(R.string.variant_c_summary_help),
                v -> activity.openScreen(SettingsVariantCActivity.Screen.HELP, true));
        helpRows.addView(ui.divider());
        addNavRow(helpRows, R.drawable.variant_c_ic_info, VariantCPalette.MINT,
                VariantCPalette.TEAL, getString(R.string.variant_c_section_row_about),
                getString(R.string.variant_c_summary_about, BuildConfig.VERSION_NAME),
                v -> activity.openScreen(SettingsVariantCActivity.Screen.ABOUT, true));
        normalBox.addView(helpCard, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        MaterialCardView devCard = ui.outlinedCard(VariantCPalette.CARD,
                VariantCPalette.LINE, 20f);
        LinearLayout devRow = ui.column();
        devCard.addView(devRow);
        addNavRow(devRow, R.drawable.variant_c_ic_bug, VariantCPalette.SOFT_BG,
                VariantCPalette.MUTED, getString(R.string.variant_c_dev_footer),
                getString(R.string.variant_c_dev_footer_summary),
                v -> activity.openScreen(SettingsVariantCActivity.Screen.DEVELOPER, true));
        LinearLayout.LayoutParams devLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        devLp.topMargin = ui.dp(16f);
        normalBox.addView(devCard, devLp);
    }

    private String soundSummary() {
        boolean sound = prefs.getBoolean("sound", true);
        boolean vibrate = prefs.getBoolean("vibrate", true);
        if (!sound && !vibrate) return getString(R.string.variant_c_summary_sound_silent);
        String vib = getString(vibrate ? R.string.variant_c_on : R.string.variant_c_off);
        if (!sound) return getString(R.string.variant_c_summary_sound_off, vib);
        int volume = Math.max(0, Math.min(100, prefs.getInt("sound_volume", 60)));
        return getString(R.string.variant_c_summary_sound,
                getString(R.string.variant_c_volume_short, volume), vib);
    }

    private void addGroupLabel(String text) {
        TextView label = ui.sectionLabel(text.toUpperCase(Locale.forLanguageTag("ru")));
        label.setPadding(ui.dp(2f), ui.dp(16f), 0, ui.dp(6f));
        normalBox.addView(label);
    }

    private LinearLayout.LayoutParams tileParams(int index) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, ui.dp(146f), 1f);
        int gap = ui.dp(4f);
        lp.setMargins(index == 0 ? 0 : gap, 0, index == 2 ? 0 : gap, 0);
        return lp;
    }

    private MaterialCardView buildTile(int kickerRes, int titleRes, int bg,
            int iconRes, int iconTint, String summary, View.OnClickListener click) {
        MaterialCardView card = ui.card(bg, 20f);
        card.setClickable(true);
        card.setFocusable(true);
        card.setContentDescription(getString(titleRes) + ", " + summary);
        card.setOnClickListener(click);
        LinearLayout box = ui.column();
        box.setPadding(ui.dp(10f), ui.dp(10f), ui.dp(10f), ui.dp(10f));
        LinearLayout top = ui.row();
        ImageView icon = new ImageView(activity);
        icon.setImageResource(iconRes);
        icon.setImageTintList(VariantCPalette.color(iconTint));
        top.addView(icon, new LinearLayout.LayoutParams(ui.dp(22f), ui.dp(22f)));
        top.addView(new View(activity), new LinearLayout.LayoutParams(
                0, 1, 1f));
        ImageView chevron = new ImageView(activity);
        chevron.setImageResource(R.drawable.variant_c_ic_chevron);
        chevron.setImageTintList(VariantCPalette.color(VariantCPalette.INK));
        chevron.setAlpha(0.45f);
        top.addView(chevron, new LinearLayout.LayoutParams(ui.dp(16f), ui.dp(16f)));
        box.addView(top);

        TextView kicker = ui.text(getString(kickerRes), 9f, iconTint, 2);
        kicker.setLetterSpacing(0.06f);
        kicker.setPadding(0, ui.dp(8f), 0, 0);
        box.addView(kicker);

        TextView title = ui.text(getString(titleRes), 14.5f, VariantCPalette.INK, 2);
        title.setMaxLines(2);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        title.setPadding(0, ui.dp(2f), 0, 0);
        box.addView(title);

        TextView summaryView = ui.text(summary, 11.5f, VariantCPalette.MUTED, 0);
        summaryView.setMaxLines(2);
        summaryView.setEllipsize(android.text.TextUtils.TruncateAt.END);
        summaryView.setPadding(0, ui.dp(3f), 0, 0);
        box.addView(summaryView);

        card.addView(box, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return card;
    }

    private void addNavRow(LinearLayout parent, int iconRes, int iconBg, int iconTint,
            String title, String summary, View.OnClickListener click) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(ui.dp(62f));
        row.setPadding(ui.dp(12f), ui.dp(8f), ui.dp(10f), ui.dp(8f));
        row.setClickable(true);
        row.setFocusable(true);
        row.setBackground(VariantCPalette.ripple(activity,
                new android.graphics.drawable.GradientDrawable(), 0x1F1F1B16));
        row.setContentDescription(title + ", " + summary);
        row.setOnClickListener(click);

        FrameLayout iconWrap = new FrameLayout(activity);
        iconWrap.setBackground(VariantCPalette.round(activity, iconBg, 12f));
        ImageView icon = new ImageView(activity);
        icon.setImageResource(iconRes);
        icon.setImageTintList(VariantCPalette.color(iconTint));
        iconWrap.addView(icon, new FrameLayout.LayoutParams(
                ui.dp(20f), ui.dp(20f), Gravity.CENTER));
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(
                ui.dp(38f), ui.dp(38f));
        iconLp.rightMargin = ui.dp(10f);
        row.addView(iconWrap, iconLp);

        LinearLayout labels = ui.column();
        TextView titleView = ui.text(title, 14.5f, VariantCPalette.INK, 1);
        labels.addView(titleView);
        TextView summaryView = ui.text(summary, 12f, VariantCPalette.MUTED, 0);
        summaryView.setPadding(0, ui.dp(1f), 0, 0);
        summaryView.setMaxLines(2);
        summaryView.setEllipsize(android.text.TextUtils.TruncateAt.END);
        labels.addView(summaryView);
        row.addView(labels, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        ImageView chevron = new ImageView(activity);
        chevron.setImageResource(R.drawable.variant_c_ic_chevron);
        chevron.setImageTintList(VariantCPalette.color(VariantCPalette.MUTED));
        row.addView(chevron, new LinearLayout.LayoutParams(ui.dp(18f), ui.dp(18f)));
        parent.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private View buildStatusCard() {
        MaterialCardView card = ui.card(VariantCPalette.INK_CARD, 24f);
        LinearLayout box = ui.column();
        box.setPadding(ui.dp(16f), ui.dp(14f), ui.dp(16f), ui.dp(14f));

        statusKicker = ui.kicker(getString(R.string.variant_c_status_setup),
                0xFFF3A58B);
        box.addView(statusKicker);

        statusTitle = ui.text(getString(R.string.variant_c_status_title_off), 21f,
                VariantCPalette.CREAM, 2);
        statusTitle.setPadding(0, ui.dp(3f), 0, 0);
        box.addView(statusTitle);

        statusSubtitle = ui.text(getString(R.string.variant_c_status_sub_off), 12.5f,
                VariantCPalette.INK_SOFT, 0);
        statusSubtitle.setPadding(0, ui.dp(2f), 0, 0);
        statusSubtitle.setMaxLines(2);
        statusSubtitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
        box.addView(statusSubtitle);

        LinearLayout stepRow = ui.row();
        int[] labelRes = {R.string.variant_c_step_enable, R.string.variant_c_step_pick,
                R.string.variant_c_step_test};
        int[] descRes = {R.string.variant_c_step_enable_cd, R.string.variant_c_step_pick_cd,
                R.string.variant_c_step_test_cd};
        for (int i = 0; i < 3; i++) {
            final int index = i;
            StepRef ref = new StepRef();
            ref.baseDescription = getString(descRes[i]);
            LinearLayout tile = new LinearLayout(activity);
            tile.setOrientation(LinearLayout.HORIZONTAL);
            tile.setGravity(Gravity.CENTER_VERTICAL);
            tile.setBackground(VariantCPalette.ripple(activity,
                    VariantCPalette.round(activity, VariantCPalette.INK_ROW, 14f),
                    0x33FFFFFF));
            tile.setPadding(ui.dp(8f), 0, ui.dp(6f), 0);
            tile.setClickable(true);
            tile.setFocusable(true);
            tile.setContentDescription(ref.baseDescription);
            tile.setOnClickListener(v -> onStepClicked(index));

            FrameLayout badge = new FrameLayout(activity);
            badge.setBackground(VariantCPalette.circle(activity, 0xFF3A342C));
            TextView number = ui.text(String.valueOf(index + 1), 11f,
                    VariantCPalette.CREAM, 2);
            number.setGravity(Gravity.CENTER);
            badge.addView(number, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            ImageView check = new ImageView(activity);
            check.setImageResource(R.drawable.variant_c_ic_check);
            check.setImageTintList(VariantCPalette.color(VariantCPalette.CREAM));
            check.setVisibility(View.GONE);
            badge.addView(check, new FrameLayout.LayoutParams(
                    ui.dp(14f), ui.dp(14f), Gravity.CENTER));
            tile.addView(badge, new LinearLayout.LayoutParams(ui.dp(22f), ui.dp(22f)));

            TextView label = ui.text(getString(labelRes[i]), 11.5f,
                    VariantCPalette.INK_SOFT, 1);
            label.setSingleLine(true);
            label.setPadding(ui.dp(5f), 0, 0, 0);
            tile.addView(label, new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            ref.tile = tile;
            ref.badge = badge;
            ref.number = number;
            ref.check = check;
            ref.label = label;
            steps[i] = ref;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, ui.dp(54f), 1f);
            int gap = ui.dp(3f);
            lp.setMargins(i == 0 ? 0 : gap, 0, i == 2 ? 0 : gap, 0);
            stepRow.addView(tile, lp);
        }
        LinearLayout.LayoutParams stepLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        stepLp.topMargin = ui.dp(12f);
        box.addView(stepRow, stepLp);

        testInput = new EditText(activity);
        testInput.setHint(R.string.variant_c_test_hint);
        testInput.setContentDescription(getString(R.string.variant_c_test_content_desc));
        testInput.setTextSize(15f);
        testInput.setTextColor(VariantCPalette.INK);
        testInput.setHintTextColor(0xFF8A7F72);
        testInput.setTypeface(VariantCPalette.typeface(activity, 0), Typeface.NORMAL);
        testInput.setSingleLine(true);
        testInput.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        testInput.setImeOptions(EditorInfo.IME_ACTION_DONE);
        testInput.setBackground(VariantCPalette.round(activity, VariantCPalette.CREAM, 14f));
        testInput.setPadding(ui.dp(14f), ui.dp(10f), ui.dp(14f), ui.dp(10f));
        testInput.setMinimumHeight(ui.dp(46f));
        testInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                updateStatus();
                boolean hasText = s != null && s.length() > 0;
                if (hasText && !testLogged) {
                    testLogged = true;
                    activity.track("variant.c.test_input.active",
                            "ev=variant.c.test_input active=true");
                } else if (!hasText) {
                    testLogged = false;
                }
            }
        });
        testInput.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                hideIme(v);
                v.clearFocus();
                return true;
            }
            return false;
        });
        LinearLayout.LayoutParams inputLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        inputLp.topMargin = ui.dp(10f);
        box.addView(testInput, inputLp);

        card.addView(box);
        updateStatus();
        return card;
    }

    private void onStepClicked(int index) {
        if (index == 0) {
            openImeSettings();
        } else if (index == 1) {
            showPicker();
        } else {
            focusTestInput();
        }
    }

    private void openImeSettings() {
        activity.track("variant.c.setup.enable", "ev=variant.c.setup step=enable");
        try {
            activity.startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS));
        } catch (RuntimeException ex) {
            showPicker();
        }
    }

    private void showPicker() {
        activity.track("variant.c.setup.pick", "ev=variant.c.setup step=pick");
        try {
            InputMethodManager imm = (InputMethodManager) activity.getSystemService(
                    Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.showInputMethodPicker();
                return;
            }
        } catch (RuntimeException ignored) {
        }
        activity.toast(getString(R.string.variant_c_picker_missing));
    }

    private void hideIme(View view) {
        InputMethodManager imm = (InputMethodManager) activity.getSystemService(
                Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(view.getWindowToken(), 0);
    }

    void focusTestInput() {
        if (testInput == null) return;
        testInput.post(() -> {
            if (testInput == null) return;
            testInput.requestFocus();
            testInput.setSelection(testInput.getText().length());
            InputMethodManager imm = (InputMethodManager) activity.getSystemService(
                    Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.showSoftInput(testInput, InputMethodManager.SHOW_IMPLICIT);
            activity.track("variant.c.test_input.focus", "ev=variant.c.test_input focus=true");
        });
    }

    private boolean isKeyboardEnabled() {
        try {
            InputMethodManager imm = (InputMethodManager) activity.getSystemService(
                    Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                List<InputMethodInfo> enabled = imm.getEnabledInputMethodList();
                String pkg = activity.getPackageName();
                for (InputMethodInfo info : enabled) {
                    if (info != null && pkg.equals(info.getPackageName())) return true;
                }
            }
        } catch (RuntimeException ignored) {
        }
        try {
            String enabled = Settings.Secure.getString(activity.getContentResolver(),
                    Settings.Secure.ENABLED_INPUT_METHODS);
            return enabled != null && enabled.contains(activity.getPackageName() + "/");
        } catch (RuntimeException ex) {
            return false;
        }
    }

    private boolean isKeyboardSelected() {
        try {
            String def = Settings.Secure.getString(activity.getContentResolver(),
                    Settings.Secure.DEFAULT_INPUT_METHOD);
            return def != null && def.startsWith(activity.getPackageName() + "/");
        } catch (RuntimeException ex) {
            return false;
        }
    }

    void updateStatus() {
        if (statusTitle == null || statusKicker == null) return;
        boolean enabled = isKeyboardEnabled();
        boolean selected = isKeyboardSelected();
        boolean tested = testInput != null && testInput.getText().length() > 0;
        boolean ready = enabled && selected;
        statusKicker.setText(getString(ready
                ? R.string.variant_c_status_ready : R.string.variant_c_status_setup));
        statusKicker.setTextColor(ready ? 0xFF8ED6B8 : 0xFFF3A58B);
        if (selected) {
            statusTitle.setText(R.string.variant_c_status_title_ready);
            String lang = VariantCFormatting.langLabel(activity,
                    engine == null ? "ru" : engine.lang());
            statusSubtitle.setText(getString(R.string.variant_c_status_sub_ready, lang));
        } else if (enabled) {
            statusTitle.setText(R.string.variant_c_status_title_not_chosen);
            statusSubtitle.setText(R.string.variant_c_status_sub_not_chosen);
        } else {
            statusTitle.setText(R.string.variant_c_status_title_off);
            statusSubtitle.setText(R.string.variant_c_status_sub_off);
        }
        updateStep(0, enabled);
        updateStep(1, selected);
        updateStep(2, tested);
    }

    private void updateStep(int index, boolean done) {
        StepRef ref = steps[index];
        if (ref == null) return;
        ref.number.setVisibility(done ? View.GONE : View.VISIBLE);
        ref.check.setVisibility(done ? View.VISIBLE : View.GONE);
        ref.badge.setBackground(VariantCPalette.circle(activity,
                done ? VariantCPalette.SUCCESS : 0xFF3A342C));
        ref.label.setTextColor(done ? VariantCPalette.CREAM : VariantCPalette.INK_SOFT);
        ref.tile.setContentDescription(ref.baseDescription
                + (done ? ", " + getString(R.string.variant_c_step_done_cd) : ""));
    }

    boolean hasActiveSearch() {
        return activity.homeQuery != null && !activity.homeQuery.trim().isEmpty();
    }

    void clearSearch() {
        if (searchInput != null) {
            searchInput.setText("");
            searchInput.clearFocus();
            hideIme(searchInput);
        } else {
            activity.homeQuery = "";
            renderSearch("");
        }
    }

    private void renderSearch(String rawQuery) {
        if (resultsBox == null || normalBox == null) return;
        String q = rawQuery == null ? "" : rawQuery;
        boolean active = !VariantCSearchIndex.normalize(q).isEmpty();
        if (clearButton != null) clearButton.setVisibility(active ? View.VISIBLE : View.GONE);
        if (!active) {
            normalBox.setVisibility(View.VISIBLE);
            resultsBox.setVisibility(View.GONE);
            resultsBox.removeAllViews();
            return;
        }
        normalBox.setVisibility(View.GONE);
        resultsBox.setVisibility(View.VISIBLE);
        resultsBox.removeAllViews();
        List<VariantCSearchIndex.Entry> found = VariantCSearchIndex.filter(entries, q);
        TextView count = ui.text(getString(R.string.variant_c_search_results_count,
                found.size()).toUpperCase(Locale.forLanguageTag("ru")),
                10.5f, VariantCPalette.MUTED, 2);
        count.setLetterSpacing(0.08f);
        count.setPadding(ui.dp(2f), ui.dp(4f), 0, ui.dp(8f));
        resultsBox.addView(count);
        if (found.isEmpty()) {
            MaterialCardView emptyCard = ui.outlinedCard(VariantCPalette.CARD,
                    VariantCPalette.LINE, 18f);
            TextView empty = ui.text(getString(R.string.variant_c_search_empty), 13.5f,
                    VariantCPalette.MUTED, 0);
            empty.setPadding(ui.dp(16f), ui.dp(16f), ui.dp(16f), ui.dp(16f));
            emptyCard.addView(empty);
            resultsBox.addView(emptyCard);
            return;
        }
        MaterialCardView card = ui.outlinedCard(VariantCPalette.CARD,
                VariantCPalette.LINE, 20f);
        LinearLayout rows = ui.column();
        card.addView(rows);
        for (int i = 0; i < found.size(); i++) {
            final VariantCSearchIndex.Entry entry = found.get(i);
            if (i > 0) rows.addView(ui.divider());
            addSearchRow(rows, entry);
        }
        resultsBox.addView(card);
        if (activity.activeScroll != null) activity.activeScroll.scrollTo(0, 0);
    }

    private void addSearchRow(LinearLayout parent, VariantCSearchIndex.Entry entry) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(ui.dp(60f));
        row.setPadding(ui.dp(14f), ui.dp(8f), ui.dp(10f), ui.dp(8f));
        row.setClickable(true);
        row.setFocusable(true);
        row.setBackground(VariantCPalette.ripple(activity,
                new android.graphics.drawable.GradientDrawable(), 0x1F1F1B16));
        row.setContentDescription(entry.title + ", " + entry.subtitle);
        row.setOnClickListener(v -> openEntry(entry));
        LinearLayout labels = ui.column();
        labels.addView(ui.text(entry.title, 14.5f, VariantCPalette.INK, 1));
        if (!entry.subtitle.isEmpty()) {
            TextView sub = ui.text(entry.subtitle, 12f, VariantCPalette.MUTED, 0);
            sub.setPadding(0, ui.dp(1f), 0, 0);
            labels.addView(sub);
        }
        row.addView(labels, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        ImageView chevron = new ImageView(activity);
        chevron.setImageResource(R.drawable.variant_c_ic_chevron);
        chevron.setImageTintList(VariantCPalette.color(VariantCPalette.MUTED));
        row.addView(chevron, new LinearLayout.LayoutParams(ui.dp(18f), ui.dp(18f)));
        parent.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void openEntry(VariantCSearchIndex.Entry entry) {
        SettingsVariantCActivity.Screen target;
        try {
            target = SettingsVariantCActivity.Screen.valueOf(entry.screen);
        } catch (RuntimeException ex) {
            return;
        }
        activity.track("variant.c.search.open", "ev=variant.c.search.open screen="
                + target.name().toLowerCase(Locale.ROOT) + " anchor="
                + (entry.anchor.isEmpty() ? "-" : entry.anchor));
        if (target == SettingsVariantCActivity.Screen.HOME) {
            clearSearch();
            activity.pendingTestFocus = true;
            activity.showScreen(SettingsVariantCActivity.Screen.HOME);
            return;
        }
        clearSearch();
        activity.openScreenWithAnchor(target, true, entry.anchor, entry.advanced);
    }

    private void addEntry(int titleRes, int subtitleRes, String keywords, String screen,
            String anchor, boolean advanced) {
        entries.add(new VariantCSearchIndex.Entry(
                getString(titleRes), subtitleRes == 0 ? "" : getString(subtitleRes),
                keywords, screen, anchor, advanced));
    }

    private void addEntryText(String title, int subtitleRes, String keywords, String screen,
            String anchor, boolean advanced) {
        entries.add(new VariantCSearchIndex.Entry(
                title, subtitleRes == 0 ? "" : getString(subtitleRes),
                keywords, screen, anchor, advanced));
    }

    private void buildEntries() {
        addEntry(R.string.variant_c_appearance_title, R.string.variant_c_appearance_subtitle,
                "облик тема темы шрифт размер клавиатуры превью theme appearance",
                "APPEARANCE", "theme", false);
        addEntry(R.string.variant_c_search_title_size, R.string.variant_c_search_subtitle_appearance,
                "размер клавиатуры ползунок высота размер", "APPEARANCE", "size", false);
        addEntry(R.string.variant_c_toggle_transparent, R.string.variant_c_search_subtitle_appearance,
                "прозрачные клавиши фон transparent", "APPEARANCE",
                "toggle:transparent_keys", false);
        addEntry(R.string.variant_c_tuning_title, R.string.variant_c_tuning_subtitle,
                "печатает печать набор автозамена подсказки пороги уверенность доказательства отрыв калибровка тюнер",
                "TUNING", "", false);
        addEntry(R.string.variant_c_search_title_presets, R.string.variant_c_search_subtitle_presets,
                "пресеты профили печати", "TUNING", "presets", false);
        addEntry(R.string.variant_c_search_title_strict, R.string.variant_c_search_subtitle_presets,
                "строгий профиль пресет", "TUNING", "presets", false);
        addEntry(R.string.variant_c_search_title_balanced, R.string.variant_c_search_subtitle_presets,
                "сбалансированный профиль пресет", "TUNING", "presets", false);
        addEntry(R.string.variant_c_search_title_relaxed, R.string.variant_c_search_subtitle_presets,
                "расслабленный профиль пресет", "TUNING", "presets", false);
        addEntry(R.string.variant_c_search_title_autocorrect,
                R.string.variant_c_search_subtitle_tuning_advanced,
                "автозамена autocorrect исправление", "TUNING",
                "toggle:auto_correct", true);
        addEntry(R.string.variant_c_search_title_incognito,
                R.string.variant_c_search_subtitle_tuning_advanced,
                "инкогнито приватность incognito", "TUNING",
                "toggle:incognito", true);
        addEntry(R.string.variant_c_search_title_swipe,
                R.string.variant_c_search_subtitle_tuning_advanced,
                "свайп набор swipe typing жесты", "TUNING",
                "toggle:swipe_typing", true);
        addEntry(R.string.variant_c_search_title_reset,
                R.string.variant_c_search_subtitle_reset,
                "сброс reset настройки печати", "TUNING", "reset", true);
        addEntry(R.string.variant_c_sound_title, R.string.variant_c_sound_subtitle,
                "звук громкость вибрация тики щелчок sound vibrate haptics", "SOUND", "", false);
        addEntry(R.string.variant_c_language_title, R.string.variant_c_language_subtitle,
                "язык раскладка русский english фонетика пробел одна рука language layout",
                "LANGUAGE", "", false);
        addEntry(R.string.variant_c_dictionary_title, R.string.variant_c_dictionary_subtitle,
                "словарь слова блокировка экспорт импорт dictionary", "DICTIONARY", "", false);
        addEntry(R.string.variant_c_quick_title, R.string.variant_c_quick_subtitle,
                "быстрые действия панель кнопки quick actions", "QUICK_ACTIONS", "", false);
        addEntry(R.string.variant_c_help_title, R.string.variant_c_help_subtitle,
                "помощь вопросы faq справка", "HELP", "", false);
        addEntry(R.string.variant_c_about_title, R.string.variant_c_about_subtitle,
                "о приложении версия about", "ABOUT", "", false);
        addEntry(R.string.variant_c_licenses_title, R.string.variant_c_licenses_subtitle,
                "лицензии данные шрифты темы licenses", "LICENSES", "", false);
        addEntry(R.string.variant_c_dev_title, R.string.variant_c_dev_subtitle,
                "разработчик debug профиль данных диагностика", "DEVELOPER", "profile", false);
        addEntry(R.string.variant_c_search_title_profile, R.string.variant_c_search_subtitle_profile,
                "профиль данных публичный локальные private profile", "DEVELOPER", "profile", false);
        addEntry(R.string.variant_c_search_title_logs, R.string.variant_c_search_subtitle_developer,
                "отправить логи debug share диагностика", "DEVELOPER", "logs", false);
        addEntry(R.string.variant_c_search_title_test_input, R.string.variant_c_search_subtitle_test_input,
                "проверить ввод тест клавиатура поле", "HOME", "test_input", false);
    }
}
