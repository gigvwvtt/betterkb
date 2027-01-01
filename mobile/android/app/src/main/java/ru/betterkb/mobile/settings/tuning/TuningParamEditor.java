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

/** Bottom sheet editor for a single precision parameter. */
public final class TuningParamEditor extends SettingsSection {
    private final TuningParamsSection params;

    public TuningParamEditor(ru.betterkb.mobile.settings.ui.SettingsFeature owner,
            TuningParamsSection params) {
        super(owner);
        this.params = params;
    }

    void showParamEditor(TuningParam param) {
        double initial = params.tuningValueOr(param.key, param.defaultValue);
        trace("tuning.editor.open", "key=" + param.key);
        BottomSheetDialog dialog = new BottomSheetDialog(ctx);
        setActiveSheet(dialog);
        LinearLayout content = ui.column();
        content.setPadding(dp(20f), dp(8f), dp(20f), dp(24f));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(palette.card);
        float corner = dp(28f);
        bg.setCornerRadii(new float[]{corner, corner, corner, corner, 0f, 0f, 0f, 0f});
        content.setBackground(bg);
        View handle = new View(ctx);
        LinearLayout.LayoutParams handleLp = new LinearLayout.LayoutParams(dp(38f), dp(5f));
        handleLp.gravity = Gravity.CENTER_HORIZONTAL;
        handleLp.bottomMargin = dp(16f);
        handle.setLayoutParams(handleLp);
        handle.setBackground(ui.rounded(palette.lineStrong, 999f));
        content.addView(handle);
        content.addView(ui.label(getString(R.string.variant_final_param_sheet_title), 11.5f,
                palette.accentText));
        content.addView(ui.heading(params.paramTitle(param), 21f, palette.ink));
        content.addView(ui.body(params.paramSubtitle(param), 12f, palette.muted));
        final TextView valueView = ui.heading(params.formatParamValue(param, initial), 30f,
                palette.ink);
        LinearLayout.LayoutParams valueLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        valueLp.topMargin = dp(14f);
        content.addView(valueView, valueLp);
        final Slider slider = params.buildParamSlider(param, params.progressFor(param, initial));
        content.addView(slider);
        TextView meta = ui.body(getString(R.string.variant_final_param_sheet_range,
                params.formatNumber(param.minValue, param.isInt()),
                params.formatNumber(param.maxValue, param.isInt()),
                params.formatNumber(param.step, param.isInt()))
                + "\n" + getString(R.string.variant_final_param_sheet_default,
                params.formatParamValue(param, param.defaultValue))
                + "\n" + getString(R.string.variant_final_param_sheet_key, param.key),
                12f, palette.muted);
        meta.setLineSpacing(0f, 1.25f);
        content.addView(meta);
        TextView what = params.buildWhatChanges(param);
        if (what != null) {
            LinearLayout.LayoutParams whatLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            whatLp.topMargin = dp(8f);
            content.addView(what, whatLp);
        }

        final boolean[] changed = {false};
        final double[] pending = {initial};
        final double[] lastApplied = {initial};
        slider.addOnChangeListener((s, value, fromUser) -> {
            if (!fromUser) return;
            double v = params.valueForProgress(param, Math.round(value));
            pending[0] = v;
            valueView.setText(params.formatParamValue(param, v));
        });
        slider.addOnSliderTouchListener(new Slider.OnSliderTouchListener() {
            @Override public void onStartTrackingTouch(@NonNull Slider s) {}
            @Override public void onStopTrackingTouch(@NonNull Slider s) {
                double value = params.valueForProgress(param, Math.round(s.getValue()));
                pending[0] = value;
                if (TuningMath.differs(value, lastApplied[0], param.step)) {
                    if (params.applyTuningValue(param.key, value)) {
                        lastApplied[0] = value;
                        changed[0] = true;
                    } else {
                        s.setValue(params.progressFor(param, lastApplied[0]));
                        pending[0] = lastApplied[0];
                        valueView.setText(params.formatParamValue(param, lastApplied[0]));
                    }
                }
            }
        });
        MaterialButton reset = ui.button(getString(R.string.variant_final_param_sheet_reset),
                SettingsUiKit.BUTTON_OUTLINED);
        LinearLayout.LayoutParams resetLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(48f));
        resetLp.topMargin = dp(14f);
        reset.setOnClickListener(v -> {
            double def = param.defaultValue;
            if (params.applyTuningValue(param.key, def)) {
                lastApplied[0] = def;
                pending[0] = def;
                changed[0] = true;
                slider.setValue(params.progressFor(param, def));
                valueView.setText(params.formatParamValue(param, def));
            }
        });
        content.addView(reset, resetLp);
        MaterialButton done = ui.button(getString(R.string.variant_final_param_sheet_done),
                SettingsUiKit.BUTTON_PRIMARY);
        LinearLayout.LayoutParams doneLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(48f));
        doneLp.topMargin = dp(10f);
        done.setOnClickListener(v -> {
            if (TuningMath.differs(pending[0], lastApplied[0], param.step)) {
                if (params.applyTuningValue(param.key, pending[0])) {
                    lastApplied[0] = pending[0];
                    changed[0] = true;
                }
            }
            dialog.dismiss();
        });
        content.addView(done, doneLp);
        ScrollView scroll = new ScrollView(ctx);
        scroll.setFillViewport(true);
        scroll.addView(content);
        dialog.setContentView(scroll);
        dialog.setOnShowListener(d -> {
            View sheet = dialog.findViewById(
                    com.google.android.material.R.id.design_bottom_sheet);
            if (sheet != null) sheet.setBackgroundColor(Color.TRANSPARENT);
            SettingsUiKit.styleBottomSheetWindow(dialog, palette);
        });
        dialog.setOnDismissListener(d -> {
            if (activeSheet() == dialog) setActiveSheet(null);
            trace("tuning.editor.close", "key=" + param.key + " changed=" + changed[0]);
            if (changed[0]) {
                saveScroll();
                render("tuning.param");
            }
        });
        dialog.show();
    }
}
