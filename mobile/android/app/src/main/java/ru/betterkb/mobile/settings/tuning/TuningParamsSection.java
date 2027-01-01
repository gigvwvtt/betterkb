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

/** Precision screen: primary calibration cards, grouped parameter catalog and edits. */
public final class TuningParamsSection extends SettingsSection {
    private final Map<String, Boolean> paramGroupOpen = new HashMap<>();
    private final TuningTextSection text;
    private final TuningTunerSection tuner;
    private final TuningParamEditor editor;

    public TuningParamsSection(ru.betterkb.mobile.settings.ui.SettingsFeature owner,
            TuningTextSection text, TuningTunerSection tuner) {
        super(owner);
        this.text = text;
        this.tuner = tuner;
        this.editor = new TuningParamEditor(owner, this);
    }

    public void cleanup() {
        paramGroupOpen.clear();
    }

    LinearLayout buildPrecision() {
        LinearLayout page = standardPage(R.string.variant_final_precision_title, 0);
        View marker = new View(ctx);
        marker.setLayoutParams(new LinearLayout.LayoutParams(1, 1));
        anchor("screen:precision", marker);
        content.addView(marker);
        TextView note = ui.body(getString(R.string.variant_final_precision_note), 12.5f,
                palette.muted);
        note.setLineSpacing(0f, 1.16f);
        content.addView(note);

        addSection(content, getString(R.string.variant_final_tuning_primary_title));
        TextView primarySub = ui.body(getString(R.string.variant_final_tuning_primary_sub,
                getString("en".equals(tuningLang())
                        ? R.string.variant_final_lang_en : R.string.variant_final_lang_ru)),
                12f, palette.muted);
        LinearLayout.LayoutParams primarySubLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        primarySubLp.bottomMargin = dp(4f);
        content.addView(primarySub, primarySubLp);
        String lang = tuningLang();
        addPrimaryParamCard("calibration.confidence_known." + lang + ".medium",
                R.string.variant_final_tuning_primary_confidence_known);
        addPrimaryParamCard("calibration.confidence_oov." + lang + ".medium",
                R.string.variant_final_tuning_primary_confidence_oov);
        addPrimaryParamCard("calibration.evidence_known." + lang + ".medium",
                R.string.variant_final_tuning_primary_evidence_known);
        addPrimaryParamCard("calibration.margin_known." + lang + ".medium",
                R.string.variant_final_tuning_primary_margin_known);
        addPrimaryParamCard("calibration.elongation_confidence_relief",
                R.string.variant_final_tuning_primary_relief_elongation);
        addPrimaryParamCard("calibration.user_confidence_relief",
                R.string.variant_final_tuning_primary_relief_user);

        addSection(content, getString(R.string.variant_final_tuning_all_params_title));
        List<TuningParam> catalog = engine.tuningCatalog();
        TextView paramsNote = ui.body(getString(R.string.variant_final_param_group_count,
                catalog.size()) + " · " + getString(R.string.variant_final_param_changed_count,
                countModifiedParams(catalog)), 12f, palette.muted);
        LinearLayout.LayoutParams paramsNoteLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        paramsNoteLp.bottomMargin = dp(4f);
        content.addView(paramsNote, paramsNoteLp);
        addParamGroup(content, "lengths", R.string.variant_final_param_group_lengths, catalog);
        addParamGroup(content, "confidence_oov",
                R.string.variant_final_param_group_confidence_oov, catalog);
        addParamGroup(content, "confidence_known",
                R.string.variant_final_param_group_confidence_known, catalog);
        addParamGroup(content, "evidence_oov",
                R.string.variant_final_param_group_evidence_oov, catalog);
        addParamGroup(content, "evidence_known",
                R.string.variant_final_param_group_evidence_known, catalog);
        addParamGroup(content, "margin_oov", R.string.variant_final_param_group_margin_oov, catalog);
        addParamGroup(content, "margin_known", R.string.variant_final_param_group_margin_known,
                catalog);
        addParamGroup(content, "reliefs", R.string.variant_final_param_group_reliefs, catalog);

        addSection(content, getString(R.string.variant_final_precision_rare_title));
        MaterialCardView rare = ui.card();
        LinearLayout rareList = ui.column();
        rareList.setPadding(0, dp(4f), 0, dp(4f));
        addEngineSwitch(rareList, TuningToggleGroups.PRECISION[0],
                R.string.variant_final_dev_record_gestures,
                R.string.variant_final_dev_record_gestures_sub, false, false, true);
        rare.addView(rareList, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, rare, 0f);

        tuner.build(content);
        addResetTuningCard(content);
        return page;
    }

    void addResetTuningCard(LinearLayout parent) {
        MaterialCardView card = ui.clickableCard(palette.card, palette.line, 18f,
                v -> showConfirmDialog(getString(R.string.variant_final_reset_confirm_title),
                        getString(R.string.variant_final_reset_confirm_message),
                        getString(R.string.variant_final_reset_confirm_ok), true,
                        this::resetTuningBackend));
        LinearLayout col = ui.column();
        col.setPadding(dp(16f), dp(12f), dp(16f), dp(12f));
        col.addView(ui.heading(getString(R.string.variant_final_reset_tuning), 14.5f, palette.warn));
        TextView sub = ui.body(getString(R.string.variant_final_reset_tuning_sub), 12f,
                palette.muted);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = dp(2f);
        col.addView(sub, subLp);
        card.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(parent, card, 18f);
    }

    void resetTuningBackend() {
        long started = telemetry.startNanos();
        TuningSettings.ApplyResult result = engine.resetTuning();
        engine.flushState();
        text.logTuningApply(null, result, started);
        notifyService();
        if (!result.failed.isEmpty()) {
            toast(getString(R.string.variant_final_reset_failed,
                    String.join(", ", result.failed)));
        } else {
            toast(getString(R.string.variant_final_reset_done));
        }
        saveScroll();
        render("tuning.reset");
    }

    int countModifiedParams(List<TuningParam> catalog) {
        int count = 0;
        for (TuningParam param : catalog) {
            double current = tuningValueOr(param.key, param.defaultValue);
            if (TuningMath.differs(current, param.defaultValue, param.step)) count++;
        }
        return count;
    }

    String tuningLang() {
        String lang = engine == null ? "ru" : engine.lang();
        return "en".equalsIgnoreCase(lang) ? "en" : "ru";
    }

    double tuningValueOr(String key, double fallback) {
        Double value = engine == null ? null : engine.tuningValue(key);
        if (value == null || Double.isNaN(value)) return fallback;
        return value;
    }

    String formatNumber(double value, boolean integer) {
        if (integer) return String.valueOf(Math.round(value));
        return String.format(Locale.ROOT, "%.3f", value);
    }

    String formatLogValue(double value) {
        if (Math.abs(value - Math.rint(value)) < 1e-9) {
            return String.valueOf((long) Math.rint(value));
        }
        return String.format(Locale.ROOT, "%.3f", value);
    }

    String formatParamValue(TuningParam param, double value) {
        String number = formatNumber(value, param.isInt());
        if (param.isInt() || "chars".equals(param.unit)) {
            return number + " " + getString(R.string.variant_final_param_unit_chars);
        }
        return number;
    }

    int groupTitleFor(String subgroup) {
        switch (subgroup == null ? "" : subgroup) {
            case "lengths": return R.string.variant_final_param_group_lengths;
            case "confidence_oov": return R.string.variant_final_param_group_confidence_oov;
            case "confidence_known": return R.string.variant_final_param_group_confidence_known;
            case "evidence_oov": return R.string.variant_final_param_group_evidence_oov;
            case "evidence_known": return R.string.variant_final_param_group_evidence_known;
            case "margin_oov": return R.string.variant_final_param_group_margin_oov;
            case "margin_known": return R.string.variant_final_param_group_margin_known;
            case "reliefs": return R.string.variant_final_param_group_reliefs;
            default: return R.string.variant_final_tuning_advanced_title;
        }
    }

    int groupDescriptionFor(TuningParam param) {
        if (param == null) return 0;
        switch (param.subgroup == null ? "" : param.subgroup) {
            case "lengths": return R.string.variant_final_param_group_lengths_sub;
            case "confidence_oov": return R.string.variant_final_param_group_confidence_oov_sub;
            case "confidence_known": return R.string.variant_final_param_group_confidence_known_sub;
            case "evidence_oov": return R.string.variant_final_param_group_evidence_oov_sub;
            case "evidence_known": return R.string.variant_final_param_group_evidence_known_sub;
            case "margin_oov": return R.string.variant_final_param_group_margin_oov_sub;
            case "margin_known": return R.string.variant_final_param_group_margin_known_sub;
            case "reliefs": return R.string.variant_final_param_group_reliefs_sub;
            default: return 0;
        }
    }

    String groupDescriptionText(TuningParam param) {
        int res = groupDescriptionFor(param);
        return res == 0 ? "" : getString(res);
    }

    String paramTitle(TuningParam param) {
        if ("lengths".equals(param.subgroup)) {
            if (param.key.endsWith(".short_max_len")) {
                return getString(R.string.variant_final_param_label_length_short);
            }
            if (param.key.endsWith(".medium_max_len")) {
                return getString(R.string.variant_final_param_label_length_medium);
            }
            return getString(R.string.variant_final_param_label_length_long);
        }
        if ("reliefs".equals(param.subgroup)) {
            if (param.key.endsWith("elongation_confidence_relief")) {
                return getString(R.string.variant_final_tuning_primary_relief_elongation);
            }
            if (param.key.endsWith("user_confidence_relief")) {
                return getString(R.string.variant_final_tuning_primary_relief_user);
            }
            return getString(R.string.variant_final_param_label_elongation_margin_relief);
        }
        return getString(groupTitleFor(param.subgroup));
    }

    String paramSubtitle(TuningParam param) {
        if ("lengths".equals(param.subgroup) || "reliefs".equals(param.subgroup)) {
            return param.key;
        }
        String lang = "en".equalsIgnoreCase(param.lang)
                ? getString(R.string.variant_final_param_lang_en)
                : getString(R.string.variant_final_param_lang_ru);
        String bucket;
        if ("short".equals(param.bucket)) bucket = getString(R.string.variant_final_param_bucket_short);
        else if ("medium".equals(param.bucket)) bucket = getString(R.string.variant_final_param_bucket_medium);
        else if ("long".equals(param.bucket)) bucket = getString(R.string.variant_final_param_bucket_long);
        else bucket = getString(R.string.variant_final_param_bucket_extra_long);
        return lang + " · " + bucket;
    }

    TextView buildWhatChanges(TuningParam param) {
        String desc = groupDescriptionText(param);
        if (desc == null || desc.isEmpty()) return null;
        String prefix = getString(R.string.variant_final_param_what);
        SpannableString text = new SpannableString(prefix + " " + desc);
        text.setSpan(new ForegroundColorSpan(palette.accentText), 0, prefix.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        TextView view = ui.body(text, 12f, palette.ink);
        view.setLineSpacing(0f, 1.16f);
        view.setPadding(dp(11f), dp(9f), dp(11f), dp(9f));
        view.setBackground(ui.rounded(palette.cardSoft, 12f));
        return view;
    }

    int seekMax(TuningParam param) {
        double span = param.maxValue - param.minValue;
        double step = param.step > 0 ? param.step : 1.0;
        return Math.max(1, (int) Math.round(span / step));
    }

    int progressFor(TuningParam param, double value) {
        double step = param.step > 0 ? param.step : 1.0;
        int progress = (int) Math.round((value - param.minValue) / step);
        return Math.max(0, Math.min(seekMax(param), progress));
    }

    double valueForProgress(TuningParam param, int progress) {
        double step = param.step > 0 ? param.step : 1.0;
        double value = param.minValue + progress * step;
        return TuningMath.snapToStep(value, param.minValue, param.maxValue, step);
    }

    Slider buildParamSlider(TuningParam param, float progress) {
        Slider slider = ui.slider(0f, seekMax(param), 1f, progress);
        slider.setLabelFormatter(v -> formatParamValue(param,
                valueForProgress(param, Math.round(v))));
        slider.setContentDescription(paramTitle(param));
        return slider;
    }

    void addPrimaryParamCard(String key, int titleRes) {
        TuningParam param = engine.tuningParam(key);
        if (param == null) return;
        double current = tuningValueOr(key, param.defaultValue);
        MaterialCardView card = ui.card();
        LinearLayout col = ui.column();
        col.setPadding(dp(16f), dp(14f), dp(16f), dp(14f));
        LinearLayout titleRow = ui.row();
        titleRow.addView(ui.heading(getString(titleRes), 15.5f, palette.ink),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final TextView valuePill = ui.pill(formatParamValue(param, current), palette.accentSoft,
                palette.accentText);
        LinearLayout.LayoutParams pillLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pillLp.leftMargin = dp(8f);
        titleRow.addView(valuePill, pillLp);
        col.addView(titleRow);
        TextView meta = ui.body(getString(R.string.variant_final_param_range_default,
                formatNumber(param.minValue, param.isInt()),
                formatNumber(param.maxValue, param.isInt()),
                formatNumber(param.step, param.isInt()),
                formatParamValue(param, param.defaultValue)), 11.5f, palette.muted);
        LinearLayout.LayoutParams metaLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        metaLp.topMargin = dp(4f);
        col.addView(meta, metaLp);
        final Slider slider = buildParamSlider(param, progressFor(param, current));
        col.addView(slider);
        TextView what = buildWhatChanges(param);
        if (what != null) {
            LinearLayout.LayoutParams whatLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            whatLp.topMargin = dp(4f);
            col.addView(what, whatLp);
        }
        final MaterialButton reset = ui.button(getString(R.string.variant_final_param_reset_action),
                SettingsUiKit.BUTTON_TEXT);
        reset.setMinimumHeight(dp(40f));
        reset.setVisibility(TuningMath.differs(current, param.defaultValue, param.step)
                ? View.VISIBLE : View.GONE);
        reset.setContentDescription(getString(R.string.variant_final_param_reset_action)
                + " " + getString(titleRes));
        reset.setOnClickListener(v -> {
            if (applyTuningValue(param.key, param.defaultValue)) {
                double actual = tuningValueOr(param.key, param.defaultValue);
                slider.setValue(progressFor(param, actual));
                valuePill.setText(formatParamValue(param, actual));
                reset.setVisibility(TuningMath.differs(actual, param.defaultValue,
                        param.step) ? View.VISIBLE : View.GONE);
            }
        });
        LinearLayout.LayoutParams resetLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        resetLp.topMargin = dp(2f);
        col.addView(reset, resetLp);
        slider.addOnChangeListener((s, value, fromUser) -> {
            if (!fromUser) return;
            double v = valueForProgress(param, Math.round(value));
            valuePill.setText(formatParamValue(param, v));
        });
        slider.addOnSliderTouchListener(new Slider.OnSliderTouchListener() {
            @Override public void onStartTrackingTouch(@NonNull Slider s) {}
            @Override public void onStopTrackingTouch(@NonNull Slider s) {
                double value = valueForProgress(param, Math.round(s.getValue()));
                if (!TuningMath.differs(value,
                        tuningValueOr(param.key, param.defaultValue), param.step)) return;
                if (applyTuningValue(param.key, value)) {
                    double actual = tuningValueOr(param.key, param.defaultValue);
                    valuePill.setText(formatParamValue(param, actual));
                    reset.setVisibility(TuningMath.differs(actual, param.defaultValue,
                            param.step) ? View.VISIBLE : View.GONE);
                } else {
                    double actual = tuningValueOr(param.key, param.defaultValue);
                    s.setValue(progressFor(param, actual));
                    valuePill.setText(formatParamValue(param, actual));
                }
            }
        });
        card.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, card, 10f);
    }

    boolean applyTuningValue(String key, double value) {
        boolean ok = engine.setTuningValue(key, value);
        if (!ok) {
            trace("tuning.set.failed", "key=" + key + " value=" + formatLogValue(value));
            toast(getString(R.string.variant_final_param_sheet_failed, key));
            return false;
        }
        engine.flushState();
        trace("tuning.set", "key=" + key + " value=" + formatLogValue(value));
        notifyService();
        return true;
    }

    void addParamGroup(LinearLayout parent, String subgroup, int titleRes,
            List<TuningParam> catalog) {
        List<TuningParam> params = new ArrayList<>();
        for (TuningParam p : catalog) if (subgroup.equals(p.subgroup)) params.add(p);
        if (params.isEmpty()) return;
        int modified = 0;
        for (TuningParam p : params) {
            double current = tuningValueOr(p.key, p.defaultValue);
            if (TuningMath.differs(current, p.defaultValue, p.step)) modified++;
        }
        final boolean open = paramGroupOpen.containsKey(subgroup)
                ? Boolean.TRUE.equals(paramGroupOpen.get(subgroup))
                : ("lengths".equals(subgroup) || "reliefs".equals(subgroup));
        paramGroupOpen.put(subgroup, open);
        MaterialCardView card = ui.card();
        LinearLayout col = ui.column();
        col.setPadding(dp(14f), dp(6f), dp(14f), dp(6f));
        LinearLayout header = ui.row();
        header.setMinimumHeight(dp(56f));
        header.setBackground(ui.rowRipple());
        header.setClickable(true);
        header.setFocusable(true);
        LinearLayout texts = ui.column();
        texts.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        texts.addView(ui.heading(getString(titleRes), 15f, palette.ink));
        int descRes = groupDescriptionFor(params.get(0));
        String subText = getString(R.string.variant_final_param_group_count, params.size());
        if (descRes != 0) subText = getString(descRes) + " · " + subText;
        TextView subView = ui.body(subText, 11.5f, palette.muted);
        subView.setMaxLines(2);
        subView.setEllipsize(android.text.TextUtils.TruncateAt.END);
        texts.addView(subView);
        header.addView(texts);
        if (modified > 0) {
            LinearLayout.LayoutParams modLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            modLp.leftMargin = dp(6f);
            header.addView(ui.pill(getString(R.string.variant_final_param_changed_count, modified),
                    palette.accentSoft, palette.accentText), modLp);
        }
        ImageView chev = iconView(open ? R.drawable.variant_final_ic_up
                : R.drawable.variant_final_ic_down, 20, palette.muted);
        LinearLayout.LayoutParams chevLp = new LinearLayout.LayoutParams(dp(20f), dp(20f));
        chevLp.leftMargin = dp(6f);
        header.addView(chev, chevLp);
        col.addView(header);

        LinearLayout body = ui.column();
        View divider = ui.divider();
        body.addView(divider, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1f)));
        for (TuningParam p : params) body.addView(buildParamRow(p));
        if (open) {
            body.setVisibility(View.VISIBLE);
            body.setAlpha(1f);
        } else {
            body.setVisibility(View.GONE);
            body.setAlpha(0f);
            LinearLayout.LayoutParams bodyLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0);
            body.setLayoutParams(bodyLp);
        }
        col.addView(body);
        header.setOnClickListener(v -> {
            boolean nowOpen = !Boolean.TRUE.equals(paramGroupOpen.get(subgroup));
            paramGroupOpen.put(subgroup, nowOpen);
            chev.animate().rotation(nowOpen ? 180f : 0f)
                    .setDuration(ANIM_FAST_MS).start();
            animateViewVisibility(body, nowOpen, true, ANIM_EXPAND_MS);
            trace("precision.group", "group=" + subgroup + " open=" + nowOpen);
        });
        chev.setRotation(0f);
        chev.setContentDescription(getString(titleRes));
        card.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(parent, card, 10f);
    }

    View buildParamRow(TuningParam p) {
        double current = tuningValueOr(p.key, p.defaultValue);
        boolean modified = TuningMath.differs(current, p.defaultValue, p.step);
        LinearLayout row = ui.row();
        row.setPadding(0, dp(8f), 0, dp(8f));
        row.setMinimumHeight(dp(56f));
        row.setBackground(ui.rowRipple());
        row.setClickable(true);
        row.setFocusable(true);
        LinearLayout texts = ui.column();
        texts.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        texts.addView(ui.heading(paramTitle(p), 13.5f, palette.ink));
        String sub = paramSubtitle(p);
        if (modified) sub = getString(R.string.variant_final_param_modified) + " · " + sub;
        TextView subView = ui.body(sub, 11f, modified ? palette.accentText : palette.muted);
        subView.setSingleLine(true);
        subView.setEllipsize(android.text.TextUtils.TruncateAt.END);
        texts.addView(subView);
        row.addView(texts);
        LinearLayout.LayoutParams valueLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        valueLp.leftMargin = dp(8f);
        row.addView(ui.pill(formatParamValue(p, current),
                modified ? palette.accentSoft : palette.cardSoft,
                modified ? palette.accentText : palette.ink), valueLp);
        row.setContentDescription(paramTitle(p) + ", " + formatParamValue(p, current));
        row.setOnClickListener(v -> editor.showParamEditor(p));
        return row;
    }
}
