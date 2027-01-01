package ru.betterkb.mobile.settings.tuning;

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

/** Settings feature controller for TuningController. */
public final class TuningController extends SettingsFeature {
    private final Map<String, Boolean> paramGroupOpen = new HashMap<>();

    private final List<PresetRef> presetRefs = new ArrayList<>();

    private TextView presetCustomNote;

    private FrameLayout tunerHost;

    private static final class PresetRef {
        MaterialCardView card;
        TextView badge;
    }

    private String combinedPresetId() {
        String boolPreset = TuningSettings.detectPreset(engine.settings());
        String calibrationPreset = engine.tuningPreset();
        if (boolPreset != null && boolPreset.equals(calibrationPreset)) return boolPreset;
        return null;
    }

    private String presetName(String id) {
        if (TuningSettings.PRESET_STRICT.equals(id)) return getString(R.string.variant_final_preset_strict);
        if (TuningSettings.PRESET_RELAXED.equals(id)) return getString(R.string.variant_final_preset_relaxed);
        return getString(R.string.variant_final_preset_balanced);
    }

    private int presetDescRes(String id) {
        if (TuningSettings.PRESET_STRICT.equals(id)) return R.string.variant_final_preset_strict_desc;
        if (TuningSettings.PRESET_RELAXED.equals(id)) return R.string.variant_final_preset_relaxed_desc;
        return R.string.variant_final_preset_balanced_desc;
    }

    private int[] presetTags(String id) {
        if (TuningSettings.PRESET_STRICT.equals(id)) {
            return new int[]{R.string.variant_final_preset_strict_tag1,
                    R.string.variant_final_preset_strict_tag2, R.string.variant_final_preset_strict_tag3};
        }
        if (TuningSettings.PRESET_RELAXED.equals(id)) {
            return new int[]{R.string.variant_final_preset_relaxed_tag1,
                    R.string.variant_final_preset_relaxed_tag2, R.string.variant_final_preset_relaxed_tag3};
        }
        return new int[]{R.string.variant_final_preset_balanced_tag1};
    }

    private LinearLayout buildText() {
        LinearLayout page = standardPage(R.string.variant_final_text_title, 0);
        buildTextSimple();
        return page;
    }

    private void buildTextSimple() {
        addSection(content, getString(R.string.variant_final_tuning_presets));
        View presetMarker = new View(ctx);
        presetMarker.setLayoutParams(new LinearLayout.LayoutParams(1, 1));
        anchor("presets", presetMarker);
        content.addView(presetMarker);
        final String currentPreset = combinedPresetId();
        String[] ids = {TuningSettings.PRESET_STRICT, TuningSettings.PRESET_BALANCED,
                TuningSettings.PRESET_RELAXED};
        presetRefs.clear();
        for (String id : ids) {
            boolean selected = id.equals(currentPreset);
            MaterialCardView card = buildPresetCard(id, selected);
            addCard(content, card, 10f);
        }
        presetCustomNote = ui.body(getString(R.string.variant_final_preset_custom_note), 12.5f,
                palette.accentText);
        presetCustomNote.setVisibility(currentPreset == null ? View.VISIBLE : View.GONE);
        presetCustomNote.setPadding(dp(4f), dp(8f), dp(4f), 0);
        content.addView(presetCustomNote);

        addTextToggleGroup(R.string.variant_final_text_group_corrections,
                new String[]{"auto_correct", "autocorrect_after_punctuation", "typo_guard",
                        "backspace_undo_autocorrection"},
                new int[]{R.string.variant_final_toggle_auto_correct,
                        R.string.variant_final_toggle_autocorrect_after_punctuation,
                        R.string.variant_final_toggle_typo_guard,
                        R.string.variant_final_toggle_backspace_undo_autocorrection},
                new int[]{R.string.variant_final_toggle_auto_correct_sub,
                        R.string.variant_final_toggle_autocorrect_after_punctuation_sub,
                        R.string.variant_final_toggle_typo_guard_sub,
                        R.string.variant_final_toggle_backspace_undo_autocorrection_sub});
        addTextToggleGroup(R.string.variant_final_text_group_spaces,
                new String[]{"smart_space", "doubleSpaceTapAddsPunctuation",
                        "multipleSpaceTapAddsPunctuation", "autoCapsBox"},
                new int[]{R.string.variant_final_toggle_smart_space,
                        R.string.variant_final_toggle_doubleSpaceTapAddsPunctuation,
                        R.string.variant_final_toggle_multipleSpaceTapAddsPunctuation,
                        R.string.variant_final_toggle_autoCapsBox},
                new int[]{R.string.variant_final_toggle_smart_space_sub,
                        R.string.variant_final_toggle_doubleSpaceTapAddsPunctuation_sub,
                        R.string.variant_final_toggle_multipleSpaceTapAddsPunctuation_sub,
                        R.string.variant_final_toggle_autoCapsBox_sub});
        addTextToggleGroup(R.string.variant_final_text_group_hints,
                new String[]{"next_word_predictions", "context_model", "emoji_suggestions",
                        "auto_learn", "auto_yo"},
                new int[]{R.string.variant_final_toggle_next_word_predictions,
                        R.string.variant_final_toggle_context_model,
                        R.string.variant_final_toggle_emoji_suggestions,
                        R.string.variant_final_toggle_auto_learn,
                        R.string.variant_final_toggle_auto_yo},
                new int[]{R.string.variant_final_toggle_next_word_predictions_sub,
                        R.string.variant_final_toggle_context_model_sub,
                        R.string.variant_final_toggle_emoji_suggestions_sub,
                        R.string.variant_final_toggle_auto_learn_sub,
                        R.string.variant_final_toggle_auto_yo_sub});
        addTextToggleGroup(R.string.variant_final_text_group_privacy,
                new String[]{"incognito"},
                new int[]{R.string.variant_final_toggle_incognito},
                new int[]{R.string.variant_final_toggle_incognito_sub});

        MaterialCardView precision = ui.clickableCard(palette.card, palette.line, 20f,
                v -> navigate(Screen.PRECISION, null));
        LinearLayout pRow = ui.row();
        pRow.setPadding(dp(16f), dp(14f), dp(12f), dp(14f));
        pRow.setMinimumHeight(dp(68f));
        LinearLayout pTexts = ui.column();
        pTexts.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        pTexts.addView(ui.heading(getString(R.string.variant_final_precision_entry), 15.5f,
                palette.ink));
        pTexts.addView(ui.body(getString(R.string.variant_final_precision_entry_sub), 12.5f,
                palette.muted));
        pRow.addView(pTexts);
        pRow.addView(iconView(R.drawable.variant_final_ic_chevron, 20, palette.muted));
        precision.addView(pRow, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        anchor("precision_entry", precision);
        addCard(content, precision, 18f);
    }

    private void addTextToggleGroup(int titleRes, String[] keys, int[] titles, int[] subs) {
        addSection(content, getString(titleRes));
        MaterialCardView group = ui.card();
        LinearLayout list = ui.column();
        list.setPadding(0, dp(4f), 0, dp(4f));
        for (int i = 0; i < keys.length; i++) {
            if (i > 0) ui.addDivider(list, 16f);
            addEngineSwitch(list, keys[i], titles[i], subs[i], false, false, true);
        }
        group.addView(list, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, group, 0f);
    }

    private MaterialCardView buildPresetCard(String id, boolean selected) {
        MaterialCardView card = ui.clickableCard(palette.card,
                selected ? palette.accent : palette.line, 20f, v -> applyPreset(id));
        if (selected) card.setStrokeWidth(dp(2f));
        card.setCardBackgroundColor(selected ? palette.accentSoft : palette.card);
        LinearLayout col = ui.column();
        col.setPadding(dp(16f), dp(14f), dp(16f), dp(14f));
        LinearLayout titleRow = ui.row();
        titleRow.addView(ui.heading(presetName(id), 18f, palette.ink),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView badge = ui.pill(getString(R.string.variant_final_preset_selected),
                palette.accent, palette.onAccent);
        badge.setVisibility(selected ? View.VISIBLE : View.INVISIBLE);
        titleRow.addView(badge);
        col.addView(titleRow);
        TextView desc = ui.body(getString(presetDescRes(id)), 13.5f, palette.muted);
        LinearLayout.LayoutParams descLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        descLp.topMargin = dp(4f);
        col.addView(desc, descLp);
        ChipGroup chips = new ChipGroup(ctx);
        chips.setChipSpacingHorizontal(dp(6f));
        chips.setChipSpacingVertical(dp(4f));
        LinearLayout.LayoutParams chipLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        chipLp.topMargin = dp(10f);
        for (int tagRes : presetTags(id)) {
            Chip chip = new Chip(ctx);
            chip.setText(getString(tagRes));
            chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
            chip.setTypeface(ui.semibold());
            chip.setTextColor(palette.muted);
            chip.setChipBackgroundColor(ColorStateList.valueOf(
                    selected ? palette.card : palette.cardSoft));
            chip.setChipStrokeColor(ColorStateList.valueOf(palette.line));
            chip.setChipStrokeWidth(dp(1f));
            chip.setCheckable(false);
            chip.setClickable(false);
            chip.setFocusable(false);
            chip.setEnsureMinTouchTargetSize(false);
            chips.addView(chip);
        }
        col.addView(chips, chipLp);
        card.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        card.setContentDescription(presetName(id) + ", " + getString(presetDescRes(id))
                + (selected ? ", " + getString(R.string.variant_final_preset_selected) : ""));
        PresetRef ref = new PresetRef();
        ref.card = card;
        ref.badge = badge;
        presetRefs.add(ref);
        return card;
    }

    private void updatePresetSelectionInPlace() {
        String current = combinedPresetId();
        String[] ids = {TuningSettings.PRESET_STRICT, TuningSettings.PRESET_BALANCED,
                TuningSettings.PRESET_RELAXED};
        for (int i = 0; i < presetRefs.size() && i < ids.length; i++) {
            PresetRef ref = presetRefs.get(i);
            boolean selected = ids[i].equals(current);
            ref.card.setStrokeColor(selected ? palette.accent : palette.line);
            ref.card.setStrokeWidth(selected ? dp(2f) : dp(1f));
            ref.card.setCardBackgroundColor(selected ? palette.accentSoft : palette.card);
            ref.badge.setVisibility(selected ? View.VISIBLE : View.INVISIBLE);
        }
        if (presetCustomNote != null) {
            presetCustomNote.setVisibility(current == null ? View.VISIBLE : View.GONE);
        }
    }

    private void applyPreset(String id) {
        TuningSettings.ApplyResult result = engine.applyTuningPreset(id);
        engine.flushState();
        logTuningApply(id, result);
        notifyService();
        if (result.unknown) {
            toast(getString(R.string.variant_final_preset_unknown, id));
        } else if (!result.failed.isEmpty()) {
            toast(getString(R.string.variant_final_preset_apply_failed,
                    String.join(", ", result.failed)));
        } else {
            toast(getString(R.string.variant_final_preset_applied, presetName(id)));
        }
        saveScroll();
        render();
    }

    private LinearLayout buildPrecision() {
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
        addEngineSwitch(rareList, "record_gestures",
                R.string.variant_final_dev_record_gestures,
                R.string.variant_final_dev_record_gestures_sub, false, false, true);
        rare.addView(rareList, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, rare, 0f);

        addSection(content, getString(R.string.variant_final_tuner_title));
        tunerHost = new FrameLayout(ctx);
        anchor("screen:tuner", tunerHost);
        content.addView(tunerHost);
        rebuildTunerCard();
        addResetTuningCard();
        return page;
    }

    private void addResetTuningCard() {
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
        addCard(content, card, 18f);
    }

    private void resetTuningBackend() {
        TuningSettings.ApplyResult result = engine.resetTuning();
        engine.flushState();
        logTuningApply(null, result);
        notifyService();
        if (!result.failed.isEmpty()) {
            toast(getString(R.string.variant_final_reset_failed,
                    String.join(", ", result.failed)));
        } else {
            toast(getString(R.string.variant_final_reset_done));
        }
        saveScroll();
        render();
    }

    private void logTuningApply(String presetId, TuningSettings.ApplyResult result) {
        String fields = "ok=" + result.ok() + " unknown=" + result.unknown
                + " applied=" + result.applied.size() + " failed=" + result.failed.size()
                + (presetId != null ? " id=" + presetId : "");
        trace(presetId != null ? "tuning.preset" : "tuning.reset", fields);
    }

    private int countModifiedParams(List<TuningParam> catalog) {
        int count = 0;
        for (TuningParam param : catalog) {
            double current = tuningValueOr(param.key, param.defaultValue);
            if (TuningMath.differs(current, param.defaultValue, param.step)) count++;
        }
        return count;
    }

    private String tuningLang() {
        String lang = engine == null ? "ru" : engine.lang();
        return "en".equalsIgnoreCase(lang) ? "en" : "ru";
    }

    private double tuningValueOr(String key, double fallback) {
        Double value = engine == null ? null : engine.tuningValue(key);
        if (value == null || Double.isNaN(value)) return fallback;
        return value;
    }

    private String formatNumber(double value, boolean integer) {
        if (integer) return String.valueOf(Math.round(value));
        return String.format(Locale.ROOT, "%.3f", value);
    }

    private String formatLogValue(double value) {
        if (Math.abs(value - Math.rint(value)) < 1e-9) {
            return String.valueOf((long) Math.rint(value));
        }
        return String.format(Locale.ROOT, "%.3f", value);
    }

    private String formatParamValue(TuningParam param, double value) {
        String number = formatNumber(value, param.isInt());
        if (param.isInt() || "chars".equals(param.unit)) {
            return number + " " + getString(R.string.variant_final_param_unit_chars);
        }
        return number;
    }

    private int groupTitleFor(String subgroup) {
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

    private int groupDescriptionFor(TuningParam param) {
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

    private String groupDescriptionText(TuningParam param) {
        int res = groupDescriptionFor(param);
        return res == 0 ? "" : getString(res);
    }

    private String paramTitle(TuningParam param) {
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

    private String paramSubtitle(TuningParam param) {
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

    private TextView buildWhatChanges(TuningParam param) {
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

    private int seekMax(TuningParam param) {
        double span = param.maxValue - param.minValue;
        double step = param.step > 0 ? param.step : 1.0;
        return Math.max(1, (int) Math.round(span / step));
    }

    private int progressFor(TuningParam param, double value) {
        double step = param.step > 0 ? param.step : 1.0;
        int progress = (int) Math.round((value - param.minValue) / step);
        return Math.max(0, Math.min(seekMax(param), progress));
    }

    private double valueForProgress(TuningParam param, int progress) {
        double step = param.step > 0 ? param.step : 1.0;
        double value = param.minValue + progress * step;
        return TuningMath.snapToStep(value, param.minValue, param.maxValue, step);
    }

    private Slider buildParamSlider(TuningParam param, float progress) {
        Slider slider = ui.slider(0f, seekMax(param), 1f, progress);
        slider.setLabelFormatter(v -> formatParamValue(param,
                valueForProgress(param, Math.round(v))));
        slider.setContentDescription(paramTitle(param));
        return slider;
    }

    private void addPrimaryParamCard(String key, int titleRes) {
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

    private boolean applyTuningValue(String key, double value) {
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

    private void addParamGroup(LinearLayout parent, String subgroup, int titleRes,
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

    private View buildParamRow(TuningParam p) {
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
        row.setOnClickListener(v -> showParamEditor(p));
        return row;
    }

    private void showParamEditor(TuningParam param) {
        double initial = tuningValueOr(param.key, param.defaultValue);
        BottomSheetDialog dialog = new BottomSheetDialog(ctx);
        activeSheet = dialog;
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
        content.addView(ui.heading(paramTitle(param), 21f, palette.ink));
        content.addView(ui.body(paramSubtitle(param), 12f, palette.muted));
        final TextView valueView = ui.heading(formatParamValue(param, initial), 30f,
                palette.ink);
        LinearLayout.LayoutParams valueLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        valueLp.topMargin = dp(14f);
        content.addView(valueView, valueLp);
        final Slider slider = buildParamSlider(param, progressFor(param, initial));
        content.addView(slider);
        TextView meta = ui.body(getString(R.string.variant_final_param_sheet_range,
                formatNumber(param.minValue, param.isInt()),
                formatNumber(param.maxValue, param.isInt()),
                formatNumber(param.step, param.isInt()))
                + "\n" + getString(R.string.variant_final_param_sheet_default,
                formatParamValue(param, param.defaultValue))
                + "\n" + getString(R.string.variant_final_param_sheet_key, param.key),
                12f, palette.muted);
        meta.setLineSpacing(0f, 1.25f);
        content.addView(meta);
        TextView what = buildWhatChanges(param);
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
            double v = valueForProgress(param, Math.round(value));
            pending[0] = v;
            valueView.setText(formatParamValue(param, v));
        });
        slider.addOnSliderTouchListener(new Slider.OnSliderTouchListener() {
            @Override public void onStartTrackingTouch(@NonNull Slider s) {}
            @Override public void onStopTrackingTouch(@NonNull Slider s) {
                double value = valueForProgress(param, Math.round(s.getValue()));
                pending[0] = value;
                if (TuningMath.differs(value, lastApplied[0], param.step)) {
                    if (applyTuningValue(param.key, value)) {
                        lastApplied[0] = value;
                        changed[0] = true;
                    } else {
                        s.setValue(progressFor(param, lastApplied[0]));
                        pending[0] = lastApplied[0];
                        valueView.setText(formatParamValue(param, lastApplied[0]));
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
            if (applyTuningValue(param.key, def)) {
                lastApplied[0] = def;
                pending[0] = def;
                changed[0] = true;
                slider.setValue(progressFor(param, def));
                valueView.setText(formatParamValue(param, def));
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
                if (applyTuningValue(param.key, pending[0])) {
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
            if (activeSheet == dialog) activeSheet = null;
            if (changed[0]) {
                saveScroll();
                render();
            }
        });
        dialog.show();
    }

    private void rebuildTunerCard() {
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

    private void applyTunerAction() {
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

    private void resetTunerAction() {
        boolean ok = engine.resetTuner();
        engine.flushState();
        trace("tuner.reset", "ok=" + ok);
        toast(getString(R.string.variant_final_tuner_reset_done));
        notifyService();
        rebuildTunerCard();
    }

    @Override
    protected void onEngineSwitchChanged(String key, boolean on, boolean refreshTuner) {
        if (refreshTuner) rebuildTunerCard();
        updatePresetSelectionInPlace();
    }

    @Override
    public void onRenderCleanup() {
        super.onRenderCleanup();
        presetRefs.clear();
        presetCustomNote = null;
        tunerHost = null;
    }

    @Override
    public void onDestroy() {
        dismissActiveSheet();
        super.onDestroy();
    }

    public TuningController(SettingsHost host, SettingsDependencies deps, SettingsPalette palette,
            SettingsUiKit ui) {
        super(host, deps, palette, ui);
    }

    @Override
    public Screen[] screens() {
        return new Screen[]{Screen.TEXT, Screen.PRECISION};
    }

    @Override
    public LinearLayout build(Screen screen) {
        return screen == Screen.PRECISION ? buildPrecision() : buildText();
    }
}
