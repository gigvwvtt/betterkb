package ru.betterkb.mobile.settings.ui;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.android.material.card.MaterialCardView;
import com.google.android.material.progressindicator.CircularProgressIndicator;

import ru.betterkb.mobile.R;
import ru.betterkb.mobile.settings.theme.SettingsPalette;

/** Transient blocking overlays (profile switch progress) above the settings root. */
public final class SettingsOverlays {
    private static final long ANIM_FAST_MS = 160L;
    private final Context ctx;
    private final FrameLayout root;
    private FrameLayout blockingOverlay;

    public SettingsOverlays(Context ctx, FrameLayout root) {
        this.ctx = ctx;
        this.root = root;
    }

    public void show(String requested, SettingsUiKit ui, SettingsPalette palette) {
        if (root == null) return;
        dismiss(false);
        FrameLayout overlay = new FrameLayout(ctx);
        overlay.setBackgroundColor(palette.withAlpha(palette.bg, 0xE8));
        overlay.setClickable(true);
        overlay.setFocusable(true);
        overlay.setOnClickListener(v -> { });
        MaterialCardView card = ui.card(palette.card, palette.line, 20f);
        LinearLayout col = ui.column();
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setPadding(ui.dp(22f), ui.dp(18f), ui.dp(22f), ui.dp(18f));
        CircularProgressIndicator progress = new CircularProgressIndicator(ctx);
        progress.setIndeterminate(true);
        progress.setIndicatorColor(palette.accent);
        progress.setTrackColor(palette.line);
        LinearLayout.LayoutParams progressLp = new LinearLayout.LayoutParams(ui.dp(34f), ui.dp(34f));
        progressLp.bottomMargin = ui.dp(10f);
        col.addView(progress, progressLp);
        TextView text = ui.body(ctx.getString(R.string.variant_final_profile_switching),
                14f, palette.ink);
        text.setGravity(Gravity.CENTER);
        col.addView(text);
        card.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        FrameLayout.LayoutParams cardLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER);
        cardLp.leftMargin = ui.dp(28f);
        cardLp.rightMargin = ui.dp(28f);
        overlay.addView(card, cardLp);
        overlay.setAlpha(0f);
        root.addView(overlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        overlay.animate().alpha(1f).setDuration(ANIM_FAST_MS).start();
        blockingOverlay = overlay;
    }

    public void dismiss(boolean animate) {
        final FrameLayout overlay = blockingOverlay;
        blockingOverlay = null;
        if (overlay == null) return;
        if (overlay.getParent() == null) return;
        if (!animate) {
            try {
                ((ViewGroup) overlay.getParent()).removeView(overlay);
            } catch (Throwable ignored) {
            }
            return;
        }
        overlay.animate().cancel();
        overlay.animate().alpha(0f).setDuration(ANIM_FAST_MS)
                .withEndAction(() -> {
                    try {
                        if (overlay.getParent() instanceof ViewGroup) {
                            ((ViewGroup) overlay.getParent()).removeView(overlay);
                        }
                    } catch (Throwable ignored) {
                    }
                }).start();
    }

    public void destroy() {
        dismiss(false);
        if (root != null) root.animate().cancel();
    }
}
