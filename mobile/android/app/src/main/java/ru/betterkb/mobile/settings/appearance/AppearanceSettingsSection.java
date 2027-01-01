package ru.betterkb.mobile.settings.appearance;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.slider.Slider;

import java.util.ArrayList;
import java.util.List;

import ru.betterkb.mobile.R;
import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.settings.core.Screen;
import ru.betterkb.mobile.settings.ui.MiniKeyboardPreview;
import ru.betterkb.mobile.settings.ui.SegmentControl;
import ru.betterkb.mobile.settings.ui.SettingsSection;
import ru.betterkb.mobile.settings.ui.SettingsUiKit;
import ru.betterkb.mobile.settings.theme.ThemeState;
import ru.betterkb.mobile.theme.ThemeResolver;
import ru.betterkb.mobile.ui.IconStyle;
import ru.betterkb.mobile.ui.KeyHints;
import ru.betterkb.mobile.ui.KeySurfaceStyle;
import ru.betterkb.mobile.ui.KeyboardFonts;
import ru.betterkb.mobile.ui.KeyboardSize;
import ru.betterkb.mobile.ui.KeyboardTextSize;
import ru.betterkb.mobile.ui.KeyboardView;

/** Theme picker, font, size, key options and appearance control wiring. */
public final class AppearanceSettingsSection extends SettingsSection {
    private final AppearancePreviewSection preview;
    private HorizontalScrollView appearanceThemeScroll;
    private int appearanceThemeScrollX = 0;

    private static final class FontRef {
        MaterialCardView card;
        String file;
    }

    public AppearanceSettingsSection(ru.betterkb.mobile.settings.ui.SettingsFeature owner,
            AppearancePreviewSection preview) {
        super(owner);
        this.preview = preview;
    }

    private KeyboardView keyboard() {
        return preview.keyboard();
    }

    void cleanup() {
        appearanceThemeScroll = null;
    }

    public void saveThemeScroll() {
        saveAppearanceThemeScroll();
    }

    void buildAppearanceSettings(LinearLayout parent) {
        addSection(parent, getString(R.string.variant_final_theme_section));
        final List<Engine.Theme> themes = themeChoices();
        final String stored = selectedStoredTheme();
        int selectedIndex = 0;
        Engine.Theme systemDisplay = engine.theme();
        for (int i = 0; i < themes.size(); i++) {
            if (ThemeState.matches(stored, themes.get(i).key,
                    ThemeResolver.isSystem(themes.get(i).key))) {
                selectedIndex = i;
                break;
            }
        }
        appearanceThemeScroll = new HorizontalScrollView(ctx);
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
            boolean selected = ThemeState.matches(stored, theme.key, system);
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
            if (keyboard() != null) {
                keyboard().setKeyboardSize(key);
                keyboard().requestLayout();
                preview.updateHeight(true);
            } else {
                prefs.edit().putString("keyboard_size", key).apply();
            }
            notifyService();
        });
        sizeSlider.addOnSliderTouchListener(new Slider.OnSliderTouchListener() {
            @Override public void onStartTrackingTouch(@NonNull Slider s) {}
            @Override public void onStopTrackingTouch(@NonNull Slider s) {
                if (keyboard() != null) {
                    trace("keyboard.size", "value=" + keyboard().keyboardSize());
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
        SegmentControl textSegment = ui.segment(textSizeLabels, textSizeIndex, index -> {
            String key = KeyboardTextSize.KEYS[Math.max(0,
                    Math.min(KeyboardTextSize.KEYS.length - 1, index))];
            if (keyboard() != null) {
                keyboard().setKeyTextSize(key);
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
        HorizontalScrollView fontScroll = new HorizontalScrollView(ctx);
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
            Typeface typeface = SettingsUiKit.assetTypeface(ctx, "data/fonts/" + entry.file,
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
                    if (keyboard() != null) keyboard().setTransparentKeys(on);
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
                    if (keyboard() != null) keyboard().reloadFromState();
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
                    if (keyboard() != null) keyboard().setKeyHintsEnabled(on);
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
        SegmentControl spaceSegment = ui.segment(new String[]{
                getString(R.string.variant_final_space_label_layout),
                getString(R.string.variant_final_space_label_app),
                getString(R.string.variant_final_space_label_off)}, spaceIndex, index -> {
            String value = index == 1 ? "app" : (index == 2 ? "off" : "layout");
            prefs.edit().putString("space_label", value).apply();
            if (keyboard() != null) keyboard().setSpaceLabelMode(value);
            notifyService();
            trace("appearance.space_label", "value=" + value);
        });
        parent.addView(spaceSegment, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        anchor("control:space_label", spaceSegment);

        addSection(parent, getString(R.string.variant_final_keys_icon_style));
        String iconStyle = IconStyle.normalize(prefs.getString(IconStyle.PREFS_KEY,
                IconStyle.OUTLINE));
        SegmentControl iconSegment = ui.segment(
                new String[]{getString(R.string.variant_final_keys_icon_outline),
                        getString(R.string.variant_final_keys_icon_filled)},
                IconStyle.FILLED.equals(iconStyle) ? 1 : 0, index -> {
                    String style = index == 1 ? IconStyle.FILLED : IconStyle.OUTLINE;
                    prefs.edit().putString(IconStyle.PREFS_KEY, style).apply();
                    if (keyboard() != null) keyboard().reloadAppearance();
                    notifyService();
                    trace("key.icon_style", "value=" + style);
                });
        parent.addView(iconSegment, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        anchor("control:icon_style", iconSegment);
    }

    MaterialCardView buildThemeCard(Engine.Theme theme, Engine.Theme display,
            boolean selected) {
        boolean system = ThemeResolver.isSystem(theme.key);
        MaterialCardView card = ui.clickableCard(palette.card,
                selected ? palette.accent : palette.line, 20f,
                v -> onThemePicked(theme.key, system));
        if (selected) card.setStrokeWidth(dp(2f));
        LinearLayout col = ui.column();
        col.setPadding(dp(10f), dp(10f), dp(10f), dp(10f));
        MiniKeyboardPreview mini = new MiniKeyboardPreview(ctx, display, false);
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
                    SettingsUiKit.BUTTON_TONAL);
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

    void onThemePicked(String themeKey, boolean system) {
        saveAppearanceThemeScroll();
        if (!selectTheme(themeKey, system)) return;
        trace("appearance.theme_pick", "theme=" + themeKey + " system=" + system);
        saveScroll();
        render("appearance.theme");
    }

    void applyFont(String file) {
        String normalized = KeyboardFonts.normalize(file);
        prefs.edit().putString(KeyboardFonts.PREFS_KEY, normalized).apply();
        if (keyboard() != null) keyboard().reloadAppearance();
        notifyService();
        trace("key.font", "file=" + normalized);
        saveScroll();
        render("appearance.font");
    }

    String sizeCaption(int index) {
        if (index <= 2) return getString(R.string.variant_final_size_small);
        if (index <= 5) return getString(R.string.variant_final_size_normal);
        return getString(R.string.variant_final_size_xlarge);
    }

    void saveAppearanceThemeScroll() {
        if (currentScreen() == Screen.APPEARANCE && appearanceThemeScroll != null) {
            appearanceThemeScrollX = appearanceThemeScroll.getScrollX();
        }
    }
}
