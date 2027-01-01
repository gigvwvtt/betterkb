package ru.betterkb.mobile.settings.appearance;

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

/** Settings feature controller for AppearanceController. */
public final class AppearanceController extends SettingsFeature {
    private KeyboardView keyboardView;

    private FrameLayout appearanceKeyboardFrame;

    private ValueAnimator appearanceHeightAnimator;

    private int appearanceKeyboardFrameHeight;

    private TextView appearanceBubbleView;

    private HorizontalScrollView appearanceThemeScroll;

    private int appearanceThemeScrollX = 0;

    private static final class FontRef {
        MaterialCardView card;
        String file;
    }

    private LinearLayout buildAppearance() {
        LinearLayout page = newPage();
        MaterialToolbar bar = ui.toolbar(getString(isExternalAppearanceEntry()
                        ? R.string.customization_title : R.string.variant_final_appearance_title),
                null, true, v -> goBack());
        toolbar = bar;
        page.addView(bar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(64f)));

        LinearLayout previewHost = ui.column();
        previewHost.setPadding(dp(16f), dp(2f), dp(16f), dp(8f));
        buildAppearancePreview(previewHost);
        page.addView(previewHost, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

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
                SettingsUiKit.BUTTON_TONAL);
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
        final FrameLayout keyboardFrame = new FrameLayout(ctx);
        appearanceKeyboardFrame = keyboardFrame;
        keyboardFrame.setBackground(ui.roundedStroke(surface, palette.line, 1f, 18f));
        keyboardFrame.setClipToOutline(true);
        keyboardFrame.setClipChildren(true);
        keyboardView = new KeyboardView(ctx);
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
            View dot = new View(ctx);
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
        SegmentControl textSegment = ui.segment(textSizeLabels, textSizeIndex, index -> {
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
        SegmentControl spaceSegment = ui.segment(new String[]{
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
        SegmentControl iconSegment = ui.segment(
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

    private MaterialCardView buildThemeCard(Engine.Theme theme, Engine.Theme display,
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

    private void onThemePicked(String themeKey, boolean system) {
        saveAppearanceThemeScroll();
        if (!selectTheme(themeKey, system)) return;
        trace("appearance.theme_pick", "theme=" + themeKey + " system=" + system);
        saveScroll();
        render("appearance.theme");
    }

    private void applyFont(String file) {
        String normalized = KeyboardFonts.normalize(file);
        prefs.edit().putString(KeyboardFonts.PREFS_KEY, normalized).apply();
        if (keyboardView != null) keyboardView.reloadAppearance();
        notifyService();
        trace("key.font", "file=" + normalized);
        saveScroll();
        render("appearance.font");
    }

    private String sizeCaption(int index) {
        if (index <= 2) return getString(R.string.variant_final_size_small);
        if (index <= 5) return getString(R.string.variant_final_size_normal);
        return getString(R.string.variant_final_size_xlarge);
    }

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

        FrameLayout keyboardFrame = new FrameLayout(ctx);
        keyboardFrame.setBackground(ui.roundedStroke(themeSurfaceColor(theme), palette.line,
                1f, 22f));
        keyboardFrame.setClipToOutline(true);
        keyboardView = new KeyboardView(ctx);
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
            if (ThemeState.matches(stored, themes.get(i).key,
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
                SettingsUiKit.BUTTON_OUTLINED);
        prev.setOnClickListener(v -> stepPreviewTheme(-1));
        controls.addView(prev, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(46f)));
        TextView counter = ui.heading(getString(R.string.variant_final_preview_counter, idx + 1,
                themes.size()), 14f, palette.ink);
        counter.setGravity(Gravity.CENTER);
        controls.addView(counter, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        MaterialButton next = ui.button(getString(R.string.variant_final_preview_next_theme),
                SettingsUiKit.BUTTON_OUTLINED);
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
            if (ThemeState.matches(stored, themes.get(i).key,
                    ThemeResolver.isSystem(themes.get(i).key))) {
                idx = i;
                break;
            }
        }
        int nextIdx = ((idx + delta) % themes.size() + themes.size()) % themes.size();
        Engine.Theme target = themes.get(nextIdx);
        trace("preview.theme_step", "delta=" + delta + " index=" + nextIdx
                + " total=" + themes.size() + " theme=" + target.key);
        if (selectTheme(target.key, ThemeResolver.isSystem(target.key))) {
            saveScroll();
            render("preview.theme");
        }
    }

    public void releasePreviewKeyboard() {
        cancelAppearanceHeightAnimator();
        if (keyboardView != null) {
            trace("keyboard.release", "");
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
        trace("appearance.preview_height", "from=" + start + " to=" + target);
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

    private void saveAppearanceThemeScroll() {
        if (currentScreen() == Screen.APPEARANCE && appearanceThemeScroll != null) {
            appearanceThemeScrollX = appearanceThemeScroll.getScrollX();
        }
    }

    public void saveThemeScroll() {
        saveAppearanceThemeScroll();
    }

    @Override
    public void onRenderCleanup() {
        releasePreviewKeyboard();
        cancelAppearanceHeightAnimator();
        super.onRenderCleanup();
        appearanceBubbleView = null;
        appearanceThemeScroll = null;
        appearanceKeyboardFrame = null;
        appearanceKeyboardFrameHeight = 0;
    }

    @Override
    public void onDestroy() {
        releasePreviewKeyboard();
        cancelAppearanceHeightAnimator();
        super.onDestroy();
    }

    public AppearanceController(SettingsHost host, SettingsDependencies deps, SettingsPalette palette,
            SettingsUiKit ui) {
        super(host, deps, palette, ui);
    }

    @Override
    public Screen[] screens() {
        return new Screen[]{Screen.APPEARANCE, Screen.PREVIEW};
    }

    @Override
    public LinearLayout build(Screen screen) {
        return screen == Screen.PREVIEW ? buildPreview() : buildAppearance();
    }
}
