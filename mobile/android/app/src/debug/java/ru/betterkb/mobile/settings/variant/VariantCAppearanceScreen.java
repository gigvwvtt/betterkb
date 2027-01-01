package ru.betterkb.mobile.settings.variant;

import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

import com.google.android.material.card.MaterialCardView;

import ru.betterkb.mobile.R;
import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.theme.ThemeResolver;
import ru.betterkb.mobile.theme.ThemeRoles;
import ru.betterkb.mobile.ui.KeyHints;
import ru.betterkb.mobile.ui.KeySurfaceStyle;
import ru.betterkb.mobile.ui.KeyboardFonts;
import ru.betterkb.mobile.ui.KeyboardSize;
import ru.betterkb.mobile.ui.KeyboardTextSize;
import ru.betterkb.mobile.ui.KeyboardView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/** Sticky live keyboard preview, real theme catalog, size and key options. */
final class VariantCAppearanceScreen {
    private final SettingsVariantCActivity activity;
    private final VariantCWidgets ui;
    private final Engine engine;
    private final SharedPreferences prefs;

    private MaterialCardView previewCard;
    private KeyboardView keyboardView;
    private TextView previewText;
    private TextView previewKicker;
    private TextView themeChip;
    private TextView fullButton;
    private LinearLayout themeRow;
    private LinearLayout fontRow;
    private TextView sizeValue;

    private int chromeSurface = VariantCPalette.PAPER;
    private int chromeKeyFg = VariantCPalette.INK;
    private int chromeSecondary = VariantCPalette.MUTED;
    private int chromeAccent = VariantCPalette.CORAL_DARK;

    private static final class ThemeOption {
        final String key;
        final String name;
        final String subtitle;
        final Engine.Theme previewTheme;
        final boolean system;

        ThemeOption(String key, String name, String subtitle, Engine.Theme previewTheme,
                boolean system) {
            this.key = key;
            this.name = name;
            this.subtitle = subtitle;
            this.previewTheme = previewTheme;
            this.system = system;
        }
    }

    VariantCAppearanceScreen(SettingsVariantCActivity activity) {
        this.activity = activity;
        this.ui = activity.ui;
        this.engine = activity.engine;
        this.prefs = activity.prefs;
    }

    View build() {
        LinearLayout root = ui.column();
        root.setBackgroundColor(VariantCPalette.PAPER);
        root.addView(activity.screenHeader(
                getString(R.string.variant_c_appearance_kicker),
                getString(R.string.variant_c_appearance_title),
                getString(R.string.variant_c_appearance_subtitle)));

        root.addView(buildPreviewCard(false));

        ScrollView scroll = new ScrollView(activity);
        scroll.setFillViewport(true);
        scroll.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        scroll.setClipToPadding(false);
        LinearLayout content = ui.column();
        content.setPadding(ui.dp(16f), ui.dp(8f), ui.dp(16f), ui.dp(28f));
        buildContent(content);
        scroll.addView(content, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        activity.activeScroll = scroll;
        return root;
    }

    View buildFullPreview() {
        LinearLayout root = ui.column();
        root.setBackgroundColor(VariantCPalette.PAPER);
        root.addView(activity.screenHeader(
                getString(R.string.variant_c_preview_full_kicker),
                getString(R.string.variant_c_preview_full_title), null));
        LinearLayout content = ui.column();
        content.setPadding(ui.dp(16f), ui.dp(6f), ui.dp(16f), ui.dp(24f));
        content.addView(buildPreviewCard(true),
                new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView note = ui.body(getString(R.string.variant_c_preview_note));
        note.setPadding(ui.dp(4f), ui.dp(12f), ui.dp(4f), 0);
        content.addView(note);
        root.addView(content, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return root;
    }

    private MaterialCardView buildPreviewCard(boolean full) {
        previewCard = ui.outlinedCard(VariantCPalette.CARD, VariantCPalette.LINE, 22f);
        previewCard.setClipToOutline(true);
        if (!full) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(ui.dp(16f), ui.dp(2f), ui.dp(16f), ui.dp(8f));
            previewCard.setLayoutParams(lp);
        }
        LinearLayout box = ui.column();

        LinearLayout headerRow = ui.row();
        headerRow.setPadding(ui.dp(12f), ui.dp(4f), ui.dp(6f), 0);
        headerRow.setMinimumHeight(ui.dp(44f));
        previewKicker = ui.kicker(getString(R.string.variant_c_preview_kicker),
                VariantCPalette.MUTED);
        headerRow.addView(previewKicker);

        themeChip = ui.text(themeChipText(), 11.5f, VariantCPalette.INK, 1);
        themeChip.setPadding(ui.dp(9f), ui.dp(3f), ui.dp(9f), ui.dp(3f));
        themeChip.setBackground(VariantCPalette.round(activity, VariantCPalette.SOFT_BG, 10f));
        themeChip.setSingleLine(true);
        themeChip.setEllipsize(android.text.TextUtils.TruncateAt.END);
        themeChip.setMaxWidth(ui.dp(112f));
        LinearLayout.LayoutParams chipLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        chipLp.leftMargin = ui.dp(8f);
        headerRow.addView(themeChip, chipLp);

        headerRow.addView(new View(activity), new LinearLayout.LayoutParams(0, 1, 1f));

        if (!full) {
            fullButton = ui.text(getString(R.string.variant_c_preview_full), 12f,
                    VariantCPalette.CORAL_DARK, 1);
            fullButton.setGravity(Gravity.CENTER);
            fullButton.setMinHeight(ui.dp(44f));
            fullButton.setPadding(ui.dp(10f), 0, ui.dp(8f), 0);
            fullButton.setClickable(true);
            fullButton.setFocusable(true);
            fullButton.setContentDescription(getString(R.string.variant_c_preview_full));
            fullButton.setBackground(VariantCPalette.ripple(activity,
                    new android.graphics.drawable.GradientDrawable(), 0x1F1F1B16));
            fullButton.setOnClickListener(v -> activity.openScreen(
                    SettingsVariantCActivity.Screen.PREVIEW, true));
            headerRow.addView(fullButton);
        }
        box.addView(headerRow);

        previewText = ui.text("", 17f, VariantCPalette.INK, 1);
        previewText.setSingleLine(true);
        previewText.setEllipsize(android.text.TextUtils.TruncateAt.END);
        previewText.setPadding(ui.dp(14f), 0, ui.dp(14f), ui.dp(4f));
        previewText.setMinimumHeight(ui.dp(32f));
        box.addView(previewText);

        keyboardView = new KeyboardView(activity);
        keyboardView.setListener(new KeyboardView.Listener() {
            @Override
            public void onTextChanged(String text) {
                updatePreviewText(text);
            }

            @Override
            public void onThemeChanged(Engine.Theme theme) {
                applyPreviewChrome(theme);
            }
        });
        box.addView(keyboardView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        previewCard.addView(box);
        activity.activeKeyboard = keyboardView;
        keyboardView.start();
        applyPreviewChrome(engine.theme());
        updatePreviewText(keyboardView.isReady() ? engine.text() : "");
        return previewCard;
    }

    private String getString(int res) {
        return activity.getString(res);
    }

    private String getString(int res, Object... args) {
        return activity.getString(res, args);
    }

    private String themeChipText() {
        String pref = prefs.getString("theme", "");
        if (ThemeResolver.isSystem(pref)) return getString(R.string.variant_c_theme_system);
        return engine.theme().name;
    }

    private void buildContent(LinearLayout content) {
        // Theme cards
        LinearLayout themeSection = ui.column();
        themeSection.setTag("theme");
        LinearLayout themeHead = ui.row();
        themeHead.addView(ui.text(getString(R.string.variant_c_theme_section), 16f,
                VariantCPalette.INK, 2), new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        themeHead.addView(ui.text(getString(R.string.variant_c_theme_hint), 11.5f,
                VariantCPalette.MUTED, 0));
        themeSection.addView(themeHead);
        HorizontalScrollView themeScroll = new HorizontalScrollView(activity);
        themeScroll.setHorizontalScrollBarEnabled(false);
        themeScroll.setClipToPadding(false);
        themeScroll.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        themeRow = new LinearLayout(activity);
        themeRow.setOrientation(LinearLayout.HORIZONTAL);
        themeRow.setPadding(0, ui.dp(8f), ui.dp(4f), ui.dp(4f));
        themeScroll.addView(themeRow);
        themeSection.addView(themeScroll);
        content.addView(themeSection);

        // Size slider
        LinearLayout sizeSection = ui.column();
        sizeSection.setTag("size");
        LinearLayout sizeHead = ui.row();
        sizeHead.setPadding(0, ui.dp(12f), 0, 0);
        sizeHead.addView(ui.text(getString(R.string.variant_c_size_section), 16f,
                VariantCPalette.INK, 2), new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        String currentSize = KeyboardSize.normalize(prefs.getString("keyboard_size", "M"));
        sizeValue = ui.text(VariantCFormatting.sizeLabel(activity, currentSize), 12.5f,
                VariantCPalette.CORAL_DARK, 1);
        sizeHead.addView(sizeValue);
        sizeSection.addView(sizeHead);

        SeekBar sizeSeek = new SeekBar(activity);
        styleSeekBar(sizeSeek);
        sizeSeek.setMax(KeyboardSize.KEYS.length - 1);
        sizeSeek.setProgress(KeyboardSize.index(currentSize));
        sizeSeek.setContentDescription(getString(R.string.variant_c_size_section));
        sizeSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (!fromUser) return;
                String key = KeyboardSize.KEYS[Math.max(0,
                        Math.min(KeyboardSize.KEYS.length - 1, progress))];
                if (keyboardView != null) keyboardView.setKeyboardSize(key);
                if (sizeValue != null) {
                    sizeValue.setText(VariantCFormatting.sizeLabel(activity, key));
                }
                if (previewCard != null) previewCard.requestLayout();
                activity.settingsChanged();
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {
                String key = KeyboardSize.KEYS[Math.max(0, Math.min(
                        KeyboardSize.KEYS.length - 1, seekBar.getProgress()))];
                activity.track("variant.c.size.change",
                        "ev=variant.c.size.change key=" + key);
            }
        });
        sizeSection.addView(sizeSeek, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout captions = ui.row();
        TextView low = ui.text(getString(R.string.variant_c_size_caption_low), 11f,
                VariantCPalette.MUTED, 0);
        captions.addView(low, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView high = ui.text(getString(R.string.variant_c_size_caption_high), 11f,
                VariantCPalette.MUTED, 0);
        high.setGravity(Gravity.END);
        captions.addView(high);
        sizeSection.addView(captions);
        content.addView(sizeSection);

        // Text size chips
        LinearLayout textSizeSection = ui.column();
        textSizeSection.setPadding(0, ui.dp(14f), 0, 0);
        textSizeSection.addView(ui.text(getString(R.string.variant_c_textsize_section), 16f,
                VariantCPalette.INK, 2));
        String currentTextSize = KeyboardTextSize.normalize(
                prefs.getString(KeyboardTextSize.PREFS_KEY, KeyboardTextSize.DEFAULT));
        VariantCSegmented textSizeSeg = new VariantCSegmented(activity,
                new String[]{
                        getString(R.string.variant_c_textsize_adaptive),
                        getString(R.string.variant_c_textsize_small),
                        getString(R.string.variant_c_textsize_large),
                        getString(R.string.variant_c_textsize_xlarge)},
                KeyboardTextSize.KEYS,
                currentTextSize,
                value -> {
                    if (keyboardView != null) keyboardView.setKeyTextSize(value);
                    activity.settingsChanged();
                    activity.track("variant.c.key_text_size",
                            "ev=variant.c.key_text_size mode=" + value);
                });
        LinearLayout.LayoutParams segLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        segLp.topMargin = ui.dp(8f);
        textSizeSection.addView(textSizeSeg, segLp);
        content.addView(textSizeSection);

        // Font pills
        LinearLayout fontSection = ui.column();
        fontSection.setPadding(0, ui.dp(14f), 0, 0);
        fontSection.addView(ui.text(getString(R.string.variant_c_font_section), 16f,
                VariantCPalette.INK, 2));
        HorizontalScrollView fontScroll = new HorizontalScrollView(activity);
        fontScroll.setHorizontalScrollBarEnabled(false);
        fontScroll.setClipToPadding(false);
        fontRow = new LinearLayout(activity);
        fontRow.setOrientation(LinearLayout.HORIZONTAL);
        fontRow.setPadding(0, ui.dp(8f), ui.dp(4f), ui.dp(2f));
        fontScroll.addView(fontRow);
        fontSection.addView(fontScroll);
        renderFontPills();
        content.addView(fontSection);

        // Key toggles
        LinearLayout keysSection = ui.column();
        keysSection.setPadding(0, ui.dp(16f), 0, 0);
        LinearLayout keysHead = ui.row();
        keysHead.addView(ui.text(getString(R.string.variant_c_keys_section), 16f,
                VariantCPalette.INK, 2), new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        keysHead.addView(ui.text(getString(R.string.variant_c_keys_hint), 11.5f,
                VariantCPalette.MUTED, 0));
        keysSection.addView(keysHead);

        MaterialCardView keysCard = ui.outlinedCard(VariantCPalette.CARD,
                VariantCPalette.LINE, 20f);
        LinearLayout keysBox = ui.column();
        keysBox.setPadding(ui.dp(12f), 0, ui.dp(12f), 0);

        View transparentRow = ui.toggleRow(
                getString(R.string.variant_c_toggle_transparent),
                getString(R.string.variant_c_toggle_transparent_desc),
                prefs.getBoolean(KeySurfaceStyle.PREFS_KEY, false),
                true,
                checked -> {
                    if (keyboardView != null) keyboardView.setTransparentKeys(checked);
                    prefs.edit().putBoolean(KeySurfaceStyle.PREFS_KEY, checked).apply();
                    activity.settingsChanged();
                    activity.track("variant.c.keys.transparent",
                            "ev=variant.c.keys.transparent value=" + checked);
                });
        transparentRow.setTag("toggle:transparent_keys");
        keysBox.addView(transparentRow);

        View boxedRow = ui.toggleRow(
                getString(R.string.variant_c_toggle_boxed),
                getString(R.string.variant_c_toggle_boxed_desc),
                prefs.getBoolean("boxed_keys", false),
                true,
                checked -> {
                    prefs.edit().putBoolean("boxed_keys", checked).apply();
                    if (keyboardView != null) {
                        keyboardView.reloadFromState();
                        applyPreviewChrome(engine.theme());
                    }
                    activity.settingsChanged();
                    activity.track("variant.c.keys.boxed",
                            "ev=variant.c.keys.boxed value=" + checked);
                });
        boxedRow.setTag("toggle:boxed_keys");
        keysBox.addView(boxedRow);

        View hintsRow = ui.toggleRow(
                getString(R.string.variant_c_toggle_hints),
                getString(R.string.variant_c_toggle_hints_desc),
                KeyHints.normalize(prefs.getBoolean(KeyHints.PREFS_KEY, KeyHints.DEFAULT)),
                false,
                checked -> {
                    if (keyboardView != null) keyboardView.setKeyHintsEnabled(checked);
                    prefs.edit().putBoolean(KeyHints.PREFS_KEY, checked).apply();
                    activity.settingsChanged();
                    activity.track("variant.c.keys.hints",
                            "ev=variant.c.keys.hints value=" + checked);
                });
        hintsRow.setTag("toggle:key_hints");
        keysBox.addView(hintsRow);

        keysCard.addView(keysBox);
        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardLp.topMargin = ui.dp(8f);
        keysSection.addView(keysCard, cardLp);
        content.addView(keysSection);
    }

    private void styleSeekBar(SeekBar seekBar) {
        seekBar.setProgressTintList(VariantCPalette.color(VariantCPalette.CORAL));
        seekBar.setThumbTintList(VariantCPalette.color(VariantCPalette.CORAL));
        seekBar.setProgressBackgroundTintList(VariantCPalette.color(VariantCPalette.LINE));
        seekBar.setPadding(0, 0, 0, 0);
    }

    private void renderFontPills() {
        if (fontRow == null) return;
        fontRow.removeAllViews();
        String current = KeyboardFonts.normalize(
                prefs.getString(KeyboardFonts.PREFS_KEY, KeyboardFonts.DEFAULT_FILE));
        for (KeyboardFonts.Entry entry : KeyboardFonts.selectable()) {
            boolean selected = entry.file.equals(current);
            TextView pill = ui.text(entry.name, 12f,
                    selected ? VariantCPalette.CREAM : VariantCPalette.MUTED,
                    selected ? 1 : 0);
            pill.setGravity(Gravity.CENTER);
            pill.setSingleLine(true);
            pill.setMinHeight(ui.dp(44f));
            pill.setPadding(ui.dp(12f), 0, ui.dp(12f), 0);
            pill.setBackground(VariantCPalette.round(activity,
                    selected ? VariantCPalette.INK : VariantCPalette.SOFT_BG, 12f));
            pill.setClickable(true);
            pill.setFocusable(true);
            pill.setContentDescription(getString(R.string.variant_c_font_cd, entry.name));
            pill.setOnClickListener(v -> {
                prefs.edit().putString(KeyboardFonts.PREFS_KEY, entry.file).apply();
                if (keyboardView != null) keyboardView.reloadAppearance();
                activity.settingsChanged();
                activity.track("variant.c.font",
                        "ev=variant.c.font file=" + entry.file);
                renderFontPills();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = ui.dp(8f);
            fontRow.addView(pill, lp);
        }
    }

    private List<ThemeOption> resolveOptions() {
        List<ThemeOption> out = new ArrayList<>();
        List<Engine.Theme> themes = engine.themes();
        boolean night = ThemeResolver.isNightMode(
                activity.getResources().getConfiguration().uiMode);
        String systemKey = ThemeResolver.resolveSystemKey(night);
        Engine.Theme systemPreview = engine.theme();
        for (Engine.Theme theme : themes) {
            if (theme.key != null && theme.key.equals(systemKey)) {
                systemPreview = theme;
                break;
            }
        }
        boolean hasSystem = false;
        for (Engine.Theme theme : themes) {
            if (ThemeResolver.isSystem(theme.key)) {
                hasSystem = true;
                out.add(new ThemeOption(ThemeResolver.SYSTEM_KEY,
                        getString(R.string.variant_c_theme_system),
                        getString(R.string.variant_c_theme_auto), systemPreview, true));
            } else {
                out.add(new ThemeOption(theme.key, theme.name,
                        getString(theme.dark ? R.string.variant_c_theme_dark
                                : R.string.variant_c_theme_light),
                        theme, false));
            }
        }
        if (!hasSystem) {
            out.add(0, new ThemeOption(ThemeResolver.SYSTEM_KEY,
                    getString(R.string.variant_c_theme_system),
                    getString(R.string.variant_c_theme_auto), systemPreview, true));
        }
        if (out.isEmpty()) {
            Engine.Theme current = engine.theme();
            out.add(new ThemeOption(current.key, current.name,
                    getString(current.dark ? R.string.variant_c_theme_dark
                            : R.string.variant_c_theme_light), current, false));
        }
        return out;
    }

    private void renderThemeCards() {
        if (themeRow == null) return;
        themeRow.removeAllViews();
        List<ThemeOption> options = resolveOptions();
        String prefTheme = prefs.getString("theme", "");
        boolean systemPref = ThemeResolver.isSystem(prefTheme);
        String activeKey = engine.theme().key;
        for (ThemeOption option : options) {
            boolean selected = option.system
                    ? systemPref
                    : (!systemPref && option.key != null && option.key.equals(activeKey));
            MaterialCardView card = ui.outlinedCard(VariantCPalette.CARD,
                    selected ? VariantCPalette.CORAL : VariantCPalette.LINE, 18f);
            if (selected) card.setStrokeWidth(ui.dp(2f));
            LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                    ui.dp(116f), ViewGroup.LayoutParams.WRAP_CONTENT);
            cardLp.rightMargin = ui.dp(10f);
            card.setLayoutParams(cardLp);
            card.setClickable(true);
            card.setFocusable(true);
            card.setContentDescription(getString(selected
                    ? R.string.variant_c_theme_card_selected_cd
                    : R.string.variant_c_theme_card_cd, option.name, option.subtitle));
            card.setOnClickListener(v -> applyThemeOption(option));

            LinearLayout box = ui.column();
            box.setPadding(ui.dp(8f), ui.dp(8f), ui.dp(8f), ui.dp(8f));
            VariantCThemePreview preview = new VariantCThemePreview(activity);
            preview.setTheme(option.previewTheme);
            LinearLayout.LayoutParams pvLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ui.dp(58f));
            pvLp.bottomMargin = ui.dp(6f);
            box.addView(preview, pvLp);

            LinearLayout nameRow = ui.row();
            TextView name = ui.text(option.name, 13f, VariantCPalette.INK, 1);
            name.setSingleLine(true);
            name.setEllipsize(android.text.TextUtils.TruncateAt.END);
            nameRow.addView(name, new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            if (selected) {
                ImageView check = new ImageView(activity);
                check.setImageResource(R.drawable.variant_c_ic_check);
                check.setImageTintList(VariantCPalette.color(VariantCPalette.CORAL_DARK));
                nameRow.addView(check, new LinearLayout.LayoutParams(
                        ui.dp(16f), ui.dp(16f)));
            }
            box.addView(nameRow);
            TextView sub = ui.text(option.subtitle, 10.5f, VariantCPalette.MUTED, 0);
            sub.setPadding(0, ui.dp(1f), 0, 0);
            box.addView(sub);
            card.addView(box);
            themeRow.addView(card);
        }
    }

    private void applyThemeOption(ThemeOption option) {
        if (keyboardView == null) return;
        String request = option.system ? ThemeResolver.SYSTEM_KEY : option.key;
        boolean ok = keyboardView.setTheme(request);
        if (!ok) {
            activity.toast(getString(R.string.variant_c_toggle_failed, option.name));
            return;
        }
        engine.flushState();
        activity.settingsChanged();
        renderThemeCards();
        applyPreviewChrome(engine.theme());
        activity.track("variant.c.theme.change",
                "ev=variant.c.theme.change key=" + engine.theme().key
                        + " requested=" + request + " system=" + option.system);
    }

    private void applyPreviewChrome(Engine.Theme theme) {
        if (theme == null) return;
        boolean dark = ThemeRoles.isDarkSurface(theme.bg1, theme.dark, theme.companionIsDark);
        int surface = ThemeRoles.surfaceColor(theme.bg1, theme.bg2, dark);
        int fg = ThemeRoles.readable(surface, theme.keyFg, ThemeRoles.contrastInk(surface));
        int secondary = ThemeRoles.readable(surface, theme.suggestionFg, fg);
        int keyBg = ThemeRoles.keycapColor(theme.keyBg, surface, theme.keyFg, dark);
        int actionBg = ThemeRoles.accentColor(theme.actionBg, surface, theme.keyFg, dark);
        int accentText = ThemeRoles.readable(surface, actionBg, fg);
        chromeSurface = surface;
        chromeKeyFg = fg;
        chromeSecondary = secondary;
        chromeAccent = accentText;

        if (previewCard != null) {
            previewCard.setCardBackgroundColor(surface);
            previewCard.setStrokeColor(VariantCPalette.LINE);
        }
        if (previewKicker != null) previewKicker.setTextColor(secondary);
        if (themeChip != null) {
            themeChip.setText(themeChipText());
            themeChip.setBackground(VariantCPalette.round(activity, keyBg, 10f));
            themeChip.setTextColor(ThemeRoles.readable(keyBg, theme.keyFg, fg));
        }
        if (fullButton != null) fullButton.setTextColor(accentText);
        if (previewText != null) {
            previewText.setBackgroundColor(surface);
            updatePreviewText(keyboardView != null && keyboardView.isReady()
                    ? engine.text() : "");
        }
    }

    private void updatePreviewText(String text) {
        if (previewText == null) return;
        boolean empty = text == null || text.isEmpty();
        previewText.setText(empty ? getString(R.string.variant_c_preview_hint) : text);
        previewText.setTextColor(empty ? chromeSecondary : chromeKeyFg);
    }
}
