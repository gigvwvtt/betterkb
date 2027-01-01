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
import android.view.animation.DecelerateInterpolator;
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

/** Inline live keyboard preview, typing bubble and animated preview height. */
public final class AppearancePreviewSection extends SettingsSection {
    private KeyboardView keyboardView;
    private FrameLayout appearanceKeyboardFrame;
    private ValueAnimator appearanceHeightAnimator;
    private int appearanceKeyboardFrameHeight;
    private TextView appearanceBubbleView;

    public AppearancePreviewSection(ru.betterkb.mobile.settings.ui.SettingsFeature owner) {
        super(owner);
    }

    KeyboardView keyboard() {
        return keyboardView;
    }

    void updateHeight(boolean animate) {
        updateAppearancePreviewHeight(animate);
    }

    void cleanup() {
        releasePreviewKeyboard();
        cancelAppearanceHeightAnimator();
        appearanceBubbleView = null;
        appearanceKeyboardFrame = null;
        appearanceKeyboardFrameHeight = 0;
    }

    void buildAppearancePreview(LinearLayout host) {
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

    void updateAppearanceBubble(String text) {
        if (appearanceBubbleView == null) return;
        String shown = text == null ? "" : text;
        appearanceBubbleView.setText(shown.isEmpty()
                ? getString(R.string.variant_final_preview_chat_empty) : shown);
        appearanceBubbleView.setTextColor(palette.onAccent);
    }

    public void releasePreviewKeyboard() {
        cancelAppearanceHeightAnimator();
        if (keyboardView != null) {
            trace("keyboard.release", "");
            keyboardView.release();
            keyboardView = null;
        }
    }

    void cancelAppearanceHeightAnimator() {
        ValueAnimator old = appearanceHeightAnimator;
        appearanceHeightAnimator = null;
        if (old != null) old.cancel();
    }

    int measureKeyboardHeight(KeyboardView view, int widthPx) {
        if (view == null || widthPx <= 0) return dp(160f);
        view.measure(View.MeasureSpec.makeMeasureSpec(widthPx, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        return Math.max(dp(88f), view.getMeasuredHeight());
    }

    void updateAppearancePreviewHeight(boolean animate) {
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
}
