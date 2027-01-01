package ru.betterkb.mobile.settings.tuning;

import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.NonNull;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.slider.Slider;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import ru.betterkb.mobile.R;
import ru.betterkb.mobile.settings.TunerStatus;
import ru.betterkb.mobile.settings.TuningParam;
import ru.betterkb.mobile.settings.TuningSettings;
import ru.betterkb.mobile.settings.core.Screen;
import ru.betterkb.mobile.settings.ui.SettingsSection;
import ru.betterkb.mobile.settings.ui.SettingsUiKit;

/** Adaptive tuner card, apply/reset actions and status view. */
public final class TuningTunerSection extends SettingsSection {
    private FrameLayout tunerHost;

    public TuningTunerSection(ru.betterkb.mobile.settings.ui.SettingsFeature owner) {
        super(owner);
    }

    public void build(LinearLayout parent) {
        addSection(parent, getString(R.string.variant_final_tuner_title));
        tunerHost = new FrameLayout(ctx);
        anchor("screen:tuner", tunerHost);
        parent.addView(tunerHost);
        rebuildTunerCard();
    }

    public void cleanup() {
        tunerHost = null;
    }

    void rebuildTunerCard() {
        if (tunerHost == null) return;
        tunerHost.removeAllViews();
        TunerStatus status = engine.tunerStatus();
        if (status == null) status = TunerStatus.defaults();
        final TunerStatus current = status;
        MaterialCardView card = ui.card();
        LinearLayout col = ui.column();
        col.setPadding(0, dp(4f), 0, dp(12f));
        col.addView(ui.switchRow(getString(R.string.variant_final_tuner_enable),
                getString(R.string.variant_final_tuner_enable_sub), current.enabled, on -> {
                    if (!engine.setTunerEnabled(on)) return false;
                    engine.flushState();
                    trace("tuner.enable", "on=" + on);
                    notifyService();
                    if (tunerHost != null) tunerHost.post(this::rebuildTunerCard);
                    return true;
                }));
        ui.addDivider(col, 16f);
        LinearLayout body = ui.column();
        body.setPadding(dp(16f), dp(10f), dp(16f), 0);
        String delta = String.format(Locale.ROOT, "%+.3f", current.lastDeltaMilli / 1000.0);
        body.addView(ui.body(getString(R.string.variant_final_tuner_status,
                current.enabled ? getString(R.string.variant_final_tuner_enabled_on)
                        : getString(R.string.variant_final_tuner_enabled_off),
                current.windowSignals, current.totalSignals), 12.5f, palette.ink));
        TextView counts = ui.body(getString(R.string.variant_final_tuner_counts,
                current.acceptedCorrections, current.manualPicks, current.undos, current.reverts,
                current.backspacesAfterCommit), 11.5f, palette.muted);
        body.addView(counts);
        body.addView(ui.body(getString(R.string.variant_final_tuner_applies,
                current.applies, delta), 11.5f, palette.muted));
        if (engine.incognito()) {
            body.addView(ui.body(getString(R.string.variant_final_tuner_incognito), 11.5f,
                    palette.warn));
        }
        body.addView(ui.body(getString(R.string.variant_final_tuner_apply_hint), 11.5f,
                palette.muted));
        LinearLayout buttons = ui.row();
        LinearLayout.LayoutParams btnLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        btnLp.topMargin = dp(10f);
        MaterialButton apply = ui.button(getString(R.string.variant_final_tuner_apply),
                SettingsUiKit.BUTTON_TONAL);
        LinearLayout.LayoutParams applyLp = new LinearLayout.LayoutParams(0, dp(48f), 1f);
        applyLp.rightMargin = dp(8f);
        apply.setOnClickListener(v -> applyTunerAction());
        buttons.addView(apply, applyLp);
        MaterialButton reset = ui.button(getString(R.string.variant_final_tuner_reset),
                SettingsUiKit.BUTTON_OUTLINED);
        reset.setOnClickListener(v -> resetTunerAction());
        buttons.addView(reset, new LinearLayout.LayoutParams(0, dp(48f), 1f));
        body.addView(buttons, btnLp);
        col.addView(body);
        card.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        tunerHost.addView(card, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    void applyTunerAction() {
        TunerStatus status = engine.tunerStatus();
        if (status == null) status = TunerStatus.defaults();
        if (!status.enabled) {
            toast(getString(R.string.variant_final_tuner_apply_disabled));
            return;
        }
        long have = Math.max(status.windowSignals, status.sampleSize());
        if (have < 24) {
            toast(getString(R.string.variant_final_tuner_apply_need, have));
            return;
        }
        boolean ok = engine.applyTuner();
        engine.flushState();
        trace("tuner.apply", "ok=" + ok);
        TunerStatus after = engine.tunerStatus();
        long delta = after == null ? 0L : after.lastDeltaMilli;
        if (ok && delta != 0L) {
            toast(getString(R.string.variant_final_tuner_applied,
                    String.format(Locale.ROOT, "%+.3f", delta / 1000.0)));
        } else {
            toast(getString(R.string.variant_final_tuner_no_change));
        }
        notifyService();
        rebuildTunerCard();
    }

    void resetTunerAction() {
        boolean ok = engine.resetTuner();
        engine.flushState();
        trace("tuner.reset", "ok=" + ok);
        toast(getString(R.string.variant_final_tuner_reset_done));
        notifyService();
        rebuildTunerCard();
    }
}
