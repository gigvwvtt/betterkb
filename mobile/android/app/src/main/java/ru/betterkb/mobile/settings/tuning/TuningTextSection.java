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

/** Text/tuning presets page and grouped behavior switches. */
public final class TuningTextSection extends SettingsSection {
    private final List<PresetRef> presetRefs = new ArrayList<>();
    private TextView presetCustomNote;

    private static final class PresetRef {
        MaterialCardView card;
        TextView badge;
    }

    public TuningTextSection(ru.betterkb.mobile.settings.ui.SettingsFeature owner) {
        super(owner);
    }

    public void cleanup() {
        presetRefs.clear();
        presetCustomNote = null;
    }

    int presetDescRes(String id) {
        if (TuningSettings.PRESET_STRICT.equals(id)) return R.string.variant_final_preset_strict_desc;
        if (TuningSettings.PRESET_RELAXED.equals(id)) return R.string.variant_final_preset_relaxed_desc;
        return R.string.variant_final_preset_balanced_desc;
    }

    int[] presetTags(String id) {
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

    LinearLayout buildText() {
        LinearLayout page = standardPage(R.string.variant_final_text_title, 0);
        buildTextSimple();
        return page;
    }

    void buildTextSimple() {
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
                TuningToggleGroups.CORRECTIONS,
                new int[]{R.string.variant_final_toggle_auto_correct,
                        R.string.variant_final_toggle_autocorrect_after_punctuation,
                        R.string.variant_final_toggle_typo_guard,
                        R.string.variant_final_toggle_backspace_undo_autocorrection},
                new int[]{R.string.variant_final_toggle_auto_correct_sub,
                        R.string.variant_final_toggle_autocorrect_after_punctuation_sub,
                        R.string.variant_final_toggle_typo_guard_sub,
                        R.string.variant_final_toggle_backspace_undo_autocorrection_sub});
        addTextToggleGroup(R.string.variant_final_text_group_spaces,
                TuningToggleGroups.SPACES,
                new int[]{R.string.variant_final_toggle_smart_space,
                        R.string.variant_final_toggle_doubleSpaceTapAddsPunctuation,
                        R.string.variant_final_toggle_multipleSpaceTapAddsPunctuation,
                        R.string.variant_final_toggle_autoCapsBox},
                new int[]{R.string.variant_final_toggle_smart_space_sub,
                        R.string.variant_final_toggle_doubleSpaceTapAddsPunctuation_sub,
                        R.string.variant_final_toggle_multipleSpaceTapAddsPunctuation_sub,
                        R.string.variant_final_toggle_autoCapsBox_sub});
        addTextToggleGroup(R.string.variant_final_text_group_hints,
                TuningToggleGroups.HINTS,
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
                TuningToggleGroups.PRIVACY,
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

    void addTextToggleGroup(int titleRes, String[] keys, int[] titles, int[] subs) {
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

    MaterialCardView buildPresetCard(String id, boolean selected) {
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

    void updatePresetSelectionInPlace() {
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

    void applyPreset(String id) {
        long started = telemetry.startNanos();
        TuningSettings.ApplyResult result = engine.applyTuningPreset(id);
        engine.flushState();
        logTuningApply(id, result, started);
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
        render("tuning.preset");
    }

    void logTuningApply(String presetId, TuningSettings.ApplyResult result,
            long started) {
        String fields = "ok=" + result.ok() + " unknown=" + result.unknown
                + " applied=" + result.applied.size() + " failed=" + result.failed.size()
                + (presetId != null ? " id=" + presetId : "");
        telemetry.timed(presetId != null ? "tuning.preset" : "tuning.reset", fields, started);
    }
}
