package ru.betterkb.mobile.settings.appearance;

import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.slider.Slider;

import java.util.List;

import ru.betterkb.mobile.R;
import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.settings.core.Screen;
import ru.betterkb.mobile.settings.core.SettingsDependencies;
import ru.betterkb.mobile.settings.core.SettingsHost;
import ru.betterkb.mobile.settings.theme.SettingsPalette;
import ru.betterkb.mobile.settings.theme.ThemeState;
import ru.betterkb.mobile.settings.ui.SettingsFeature;
import ru.betterkb.mobile.settings.ui.SettingsUiKit;
import ru.betterkb.mobile.theme.ThemeResolver;
import ru.betterkb.mobile.ui.KeyboardView;

/** Fullscreen live keyboard preview with theme stepping. */
public final class PreviewController extends SettingsFeature {
    private KeyboardView keyboardView;

    public PreviewController(SettingsHost host, SettingsDependencies deps,
            SettingsPalette palette, SettingsUiKit ui) {
        super(host, deps, palette, ui);
    }

    public void releasePreviewKeyboard() {
        if (keyboardView != null) {
            trace("keyboard.release", "screen=PREVIEW");
            keyboardView.release();
            keyboardView = null;
        }
    }

    @Override
    public Screen[] screens() {
        return new Screen[]{Screen.PREVIEW};
    }

    @Override
    public LinearLayout build(Screen screen) {
        return buildPreview();
    }

    @Override
    public void onRenderCleanup() {
        releasePreviewKeyboard();
        super.onRenderCleanup();
    }

    @Override
    public void onDestroy() {
        releasePreviewKeyboard();
        super.onDestroy();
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
}
