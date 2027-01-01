package ru.betterkb.mobile.settings.variant;

import android.content.SharedPreferences;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import ru.betterkb.mobile.R;
import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.settings.TunerStatus;
import ru.betterkb.mobile.settings.TuningParam;
import ru.betterkb.mobile.settings.TuningSettings;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

/** Tuning screen: simple real thresholds + presets, detailed grouped backend params. */
final class VariantCTuningScreen {
    private final SettingsVariantCActivity activity;
    private final VariantCWidgets ui;
    private final Engine engine;
    private final SharedPreferences prefs;

    private ExampleRefs example;
    private int tunerRefreshGuard = 0;

    private static final class ExampleRefs {
        TextView input;
        TextView output;
        TextView reason;
        TextView next;
        LinearLayout thresholds;
        TextView thresholdConfidence;
        TextView thresholdEvidence;
        TextView thresholdMargin;
    }

    VariantCTuningScreen(SettingsVariantCActivity activity) {
        this.activity = activity;
        this.ui = activity.ui;
        this.engine = activity.engine;
        this.prefs = activity.prefs;
    }

    View build() {
        LinearLayout root = ui.column();
        root.setBackgroundColor(VariantCPalette.PAPER);
        root.addView(activity.screenHeader(
                getString(R.string.variant_c_tuning_kicker),
                getString(R.string.variant_c_tuning_title),
                getString(R.string.variant_c_tuning_subtitle)));

        ScrollView scroll = new ScrollView(activity);
        scroll.setFillViewport(true);
        scroll.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        scroll.setClipToPadding(false);
        LinearLayout content = ui.column();
        content.setPadding(ui.dp(16f), ui.dp(4f), ui.dp(16f), ui.dp(28f));

        VariantCSegmented mode = new VariantCSegmented(activity,
                new String[]{getString(R.string.variant_c_mode_simple),
                        getString(R.string.variant_c_mode_advanced)},
                new String[]{"simple", "advanced"},
                activity.tuningAdvanced ? "advanced" : "simple",
                value -> {
                    boolean advanced = "advanced".equals(value);
                    if (advanced == activity.tuningAdvanced) return;
                    activity.tuningAdvanced = advanced;
                    activity.track("variant.c.tuning.mode",
                            "ev=variant.c.tuning.mode value=" + value);
                    if (activity.activeScroll != null) activity.activeScroll.scrollTo(0, 0);
                    activity.refreshCurrentScreen();
                });
        content.addView(mode, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        buildExampleCard(content);

        if (activity.tuningAdvanced) buildAdvanced(content);
        else buildSimple(content);

        scroll.addView(content, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        activity.activeScroll = scroll;
        updateExample();
        return root;
    }

    private String getString(int res) {
        return activity.getString(res);
    }

    private String getString(int res, Object... args) {
        return activity.getString(res, args);
    }

    private void buildExampleCard(LinearLayout content) {
        MaterialCardView card = ui.card(VariantCPalette.INK_CARD, 22f);
        LinearLayout box = ui.column();
        box.setPadding(ui.dp(16f), ui.dp(14f), ui.dp(16f), ui.dp(14f));
        TextView kicker = ui.kicker(getString(R.string.variant_c_example_kicker), 0xFFF3A58B);
        box.addView(kicker);

        LinearLayout phrase = ui.row();
        phrase.setPadding(0, ui.dp(8f), 0, 0);
        ExampleRefs refs = new ExampleRefs();
        refs.input = ui.text(getString(R.string.variant_c_example_input), 22f,
                0xFFBDB2A3, 1);
        phrase.addView(refs.input);
        TextView arrow = ui.text(getString(R.string.variant_c_example_arrow), 18f,
                0xFFF3A58B, 1);
        arrow.setPadding(ui.dp(10f), 0, ui.dp(10f), 0);
        phrase.addView(arrow);
        refs.output = ui.text(getString(R.string.variant_c_example_output_same), 25f,
                VariantCPalette.CREAM, 2);
        phrase.addView(refs.output);
        box.addView(phrase);

        refs.reason = ui.text("", 13f, 0xFFF6EBDD, 0);
        refs.reason.setPadding(0, ui.dp(6f), 0, 0);
        box.addView(refs.reason);

        refs.thresholds = ui.column();
        refs.thresholds.setPadding(0, ui.dp(8f), 0, 0);
        refs.thresholdConfidence = ui.text("", 11.5f, 0xFFC9BFB0, 0);
        refs.thresholdEvidence = ui.text("", 11.5f, 0xFFC9BFB0, 0);
        refs.thresholdEvidence.setPadding(0, ui.dp(2f), 0, 0);
        refs.thresholdMargin = ui.text("", 11.5f, 0xFFC9BFB0, 0);
        refs.thresholdMargin.setPadding(0, ui.dp(2f), 0, 0);
        refs.thresholds.addView(refs.thresholdConfidence);
        refs.thresholds.addView(refs.thresholdEvidence);
        refs.thresholds.addView(refs.thresholdMargin);
        box.addView(refs.thresholds);

        refs.next = ui.text("", 12.5f, 0xFFE8D9C7, 0);
        refs.next.setPadding(0, ui.dp(8f), 0, 0);
        box.addView(refs.next);

        TextView note = ui.text(getString(R.string.variant_c_example_demo_note), 10.5f,
                0xFF9F9384, 0);
        note.setPadding(0, ui.dp(8f), 0, 0);
        box.addView(note);

        card.addView(box);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = ui.dp(12f);
        content.addView(card, lp);
        example = refs;
        updateExample();
    }

    private void updateExample() {
        if (example == null || engine == null) return;
        TuningParam confParam = engine.tuningParam(VariantCTuningDemo.KEY_CONFIDENCE);
        TuningParam evParam = engine.tuningParam(VariantCTuningDemo.KEY_EVIDENCE);
        TuningParam marginParam = engine.tuningParam(VariantCTuningDemo.KEY_MARGIN);
        boolean autoCorrect = engine.flag("auto_correct");
        if (confParam == null || evParam == null || marginParam == null) {
            example.output.setText(R.string.variant_c_example_output_same);
            example.reason.setText(R.string.variant_c_numeric_catalog_missing);
            example.thresholds.setVisibility(View.GONE);
            return;
        }
        example.thresholds.setVisibility(View.VISIBLE);
        double confidence = valueOf(confParam);
        double evidence = valueOf(evParam);
        double margin = valueOf(marginParam);
        VariantCTuningDemo.Result result = VariantCTuningDemo.evaluate(
                autoCorrect,
                confidence, confParam.defaultValue,
                evidence, evParam.defaultValue,
                margin, marginParam.defaultValue);
        example.output.setText(result.corrected
                ? R.string.variant_c_example_output_ok : R.string.variant_c_example_output_same);
        int flags = example.input.getPaintFlags();
        if (result.corrected) {
            example.input.setPaintFlags(flags | Paint.STRIKE_THRU_TEXT_FLAG);
        } else {
            example.input.setPaintFlags(flags & ~Paint.STRIKE_THRU_TEXT_FLAG);
        }
        switch (result.reason) {
            case VariantCTuningDemo.REASON_AUTOCORRECT_OFF:
                example.reason.setText(R.string.variant_c_example_reason_off);
                break;
            case VariantCTuningDemo.REASON_CONFIDENCE_ABOVE_DEFAULT:
                example.reason.setText(R.string.variant_c_example_reason_conf_high);
                break;
            case VariantCTuningDemo.REASON_EVIDENCE_ABOVE_DEFAULT:
                example.reason.setText(R.string.variant_c_example_reason_evidence_high);
                break;
            case VariantCTuningDemo.REASON_MARGIN_ABOVE_DEFAULT:
                example.reason.setText(R.string.variant_c_example_reason_margin_high);
                break;
            default:
                example.reason.setText(R.string.variant_c_example_reason_fixed);
                break;
        }
        example.thresholdConfidence.setText(getString(
                R.string.variant_c_example_threshold_confidence,
                VariantCFormatting.paramValue(activity, confParam, confidence),
                VariantCFormatting.paramValue(activity, confParam, confParam.defaultValue)));
        example.thresholdEvidence.setText(getString(
                R.string.variant_c_example_threshold_evidence,
                VariantCFormatting.paramValue(activity, evParam, evidence),
                VariantCFormatting.paramValue(activity, evParam, evParam.defaultValue)));
        example.thresholdMargin.setText(getString(
                R.string.variant_c_example_threshold_margin,
                VariantCFormatting.paramValue(activity, marginParam, margin),
                VariantCFormatting.paramValue(activity, marginParam,
                        marginParam.defaultValue)));
        if (!engine.flag("next_word_predictions")) {
            example.next.setText(R.string.variant_c_example_next_engine_off);
        } else {
            example.next.setText(getString(R.string.variant_c_example_next,
                    getString(R.string.variant_c_example_next_words_low)));
        }
    }

    private double valueOf(TuningParam param) {
        if (param == null) return 0.0;
        Double value = engine.tuningValue(param.key);
        return value == null ? param.defaultValue : value;
    }

    // ------------------------------------------------------------ simple mode

    private void buildSimple(LinearLayout content) {
        LinearLayout presets = ui.column();
        presets.setTag("presets");
        TextView presetsHead = ui.sectionLabel(
                getString(R.string.variant_c_presets_kicker));
        presetsHead.setPadding(ui.dp(2f), ui.dp(18f), 0, ui.dp(2f));
        presets.addView(presetsHead);
        String currentId = VariantCFormatting.currentPresetId(engine);
        TextView current = ui.text(currentId == null
                        ? getString(R.string.variant_c_current_custom)
                        : getString(R.string.variant_c_current_preset,
                        VariantCFormatting.presetLabel(activity, currentId)),
                12.5f, VariantCPalette.MUTED, 0);
        current.setPadding(ui.dp(2f), 0, 0, ui.dp(6f));
        presets.addView(current);

        addPresetCard(presets, TuningSettings.PRESET_STRICT,
                R.string.variant_c_preset_strict,
                R.string.variant_c_preset_strict_desc,
                R.string.variant_c_preset_strict_tag1,
                R.string.variant_c_preset_strict_tag2,
                TuningSettings.PRESET_STRICT.equals(currentId));
        addPresetCard(presets, TuningSettings.PRESET_BALANCED,
                R.string.variant_c_preset_balanced,
                R.string.variant_c_preset_balanced_desc,
                R.string.variant_c_preset_balanced_tag1,
                R.string.variant_c_preset_balanced_tag2,
                TuningSettings.PRESET_BALANCED.equals(currentId));
        addPresetCard(presets, TuningSettings.PRESET_RELAXED,
                R.string.variant_c_preset_relaxed,
                R.string.variant_c_preset_relaxed_desc,
                R.string.variant_c_preset_relaxed_tag1,
                R.string.variant_c_preset_relaxed_tag2,
                TuningSettings.PRESET_RELAXED.equals(currentId));
        content.addView(presets);

        // Primary real numeric thresholds
        TextView paramsHead = ui.sectionLabel(
                getString(R.string.variant_c_simple_params_section));
        paramsHead.setPadding(ui.dp(2f), ui.dp(18f), 0, ui.dp(4f));
        content.addView(paramsHead);
        TextView paramsNote = ui.body(getString(R.string.variant_c_simple_params_note));
        paramsNote.setPadding(ui.dp(2f), 0, ui.dp(2f), ui.dp(8f));
        content.addView(paramsNote);

        MaterialCardView paramsCard = ui.outlinedCard(VariantCPalette.CARD,
                VariantCPalette.LINE, 20f);
        LinearLayout paramsBox = ui.column();
        paramsBox.setPadding(ui.dp(12f), ui.dp(2f), ui.dp(12f), ui.dp(4f));
        String[] keys = {VariantCTuningDemo.KEY_CONFIDENCE,
                VariantCTuningDemo.KEY_EVIDENCE, VariantCTuningDemo.KEY_MARGIN};
        boolean any = false;
        for (String key : keys) {
            TuningParam param = engine.tuningParam(key);
            if (param == null) continue;
            if (any) paramsBox.addView(ui.divider());
            addParamControl(paramsBox, param,
                    VariantCFormatting.primaryTitle(activity, key),
                    VariantCFormatting.primaryDescription(activity, key), true);
            any = true;
        }
        if (!any) {
            TextView missing = ui.body(getString(R.string.variant_c_numeric_catalog_missing));
            missing.setPadding(ui.dp(4f), ui.dp(12f), ui.dp(4f), ui.dp(12f));
            paramsBox.addView(missing);
        }
        paramsBox.addView(ui.divider());
        View autoRow = ui.toggleRow(
                getString(R.string.variant_c_toggle_autocorrect),
                getString(R.string.variant_c_toggle_autocorrect_desc),
                engine.flag("auto_correct"),
                false,
                checked -> applyEngineToggle("auto_correct",
                        getString(R.string.variant_c_toggle_autocorrect), checked));
        autoRow.setTag("toggle:auto_correct");
        paramsBox.addView(autoRow);
        paramsCard.addView(paramsBox);
        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardLp.topMargin = ui.dp(2f);
        content.addView(paramsCard, cardLp);

        MaterialButton allButton = ui.secondaryButton(
                getString(R.string.variant_c_advanced_link));
        allButton.setOnClickListener(v -> {
            activity.tuningAdvanced = true;
            activity.track("variant.c.tuning.mode",
                    "ev=variant.c.tuning.mode value=advanced via=button");
            if (activity.activeScroll != null) activity.activeScroll.scrollTo(0, 0);
            activity.refreshCurrentScreen();
        });
        LinearLayout.LayoutParams allLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        allLp.topMargin = ui.dp(14f);
        content.addView(allButton, allLp);
    }

    private void addPresetCard(LinearLayout parent, String id, int titleRes, int descRes,
            int tag1Res, int tag2Res, boolean selected) {
        MaterialCardView card = ui.outlinedCard(VariantCPalette.CARD,
                selected ? VariantCPalette.CORAL : VariantCPalette.LINE, 18f);
        if (selected) card.setStrokeWidth(ui.dp(2f));
        card.setClickable(true);
        card.setFocusable(true);
        card.setContentDescription(getString(titleRes) + ", " + getString(descRes));
        card.setOnClickListener(v -> applyPreset(id));
        LinearLayout box = ui.column();
        box.setPadding(ui.dp(14f), ui.dp(12f), ui.dp(14f), ui.dp(12f));
        LinearLayout titleRow = ui.row();
        TextView title = ui.text(getString(titleRes), 17f, VariantCPalette.INK, 2);
        titleRow.addView(title, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (selected) {
            TextView badge = ui.text(getString(R.string.variant_c_selected), 11f,
                    VariantCPalette.CORAL_DARK, 1);
            badge.setBackground(VariantCPalette.round(activity,
                    VariantCPalette.CORAL_SOFT, 9f));
            badge.setPadding(ui.dp(8f), ui.dp(3f), ui.dp(8f), ui.dp(3f));
            titleRow.addView(badge);
        }
        box.addView(titleRow);
        TextView desc = ui.body(getString(descRes));
        desc.setPadding(0, ui.dp(4f), 0, 0);
        box.addView(desc);
        LinearLayout tags = ui.row();
        tags.setPadding(0, ui.dp(8f), 0, 0);
        TextView tag1 = ui.tag(getString(tag1Res));
        tags.addView(tag1);
        LinearLayout.LayoutParams gap = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        gap.leftMargin = ui.dp(6f);
        tags.addView(ui.tag(getString(tag2Res)), gap);
        box.addView(tags);
        card.addView(box);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = ui.dp(8f);
        parent.addView(card, lp);
    }

    private void applyPreset(String id) {
        TuningSettings.ApplyResult result = engine.applyTuningPreset(id);
        engine.flushState();
        activity.settingsChanged();
        activity.track("variant.c.tuning.preset", "ev=variant.c.tuning.preset id=" + id
                + " unknown=" + result.unknown
                + " applied=" + result.applied.size()
                + " failed=" + result.failed.size());
        if (result.unknown) {
            activity.toast(getString(R.string.variant_c_preset_unknown, id));
        } else if (!result.failed.isEmpty()) {
            activity.toast(getString(R.string.variant_c_preset_failed,
                    String.join(", ", result.failed)));
        } else {
            activity.toast(getString(R.string.variant_c_preset_applied,
                    VariantCFormatting.presetLabel(activity, id)));
        }
        activity.refreshCurrentScreen();
    }

    // ---------------------------------------------------------- advanced mode

    private void buildAdvanced(LinearLayout content) {
        List<TuningParam> catalog = engine.tuningCatalog();
        TextView numericHead = ui.sectionLabel(
                getString(R.string.variant_c_numeric_section));
        numericHead.setPadding(ui.dp(2f), ui.dp(18f), 0, ui.dp(4f));
        content.addView(numericHead);
        TextView numericHint = ui.body(getString(R.string.variant_c_numeric_hint,
                catalog.size()));
        numericHint.setPadding(ui.dp(2f), 0, ui.dp(2f), ui.dp(6f));
        content.addView(numericHint);

        if (catalog.isEmpty()) {
            MaterialCardView miss = ui.outlinedCard(VariantCPalette.CARD,
                    VariantCPalette.LINE, 18f);
            TextView t = ui.body(getString(R.string.variant_c_numeric_catalog_missing));
            t.setPadding(ui.dp(14f), ui.dp(14f), ui.dp(14f), ui.dp(14f));
            miss.addView(t);
            content.addView(miss);
        } else {
            Map<String, List<TuningParam>> groups = new LinkedHashMap<>();
            for (TuningParam p : catalog) {
                String subgroup = p.subgroup == null || p.subgroup.isEmpty()
                        ? "other" : p.subgroup;
                List<TuningParam> list = groups.get(subgroup);
                if (list == null) {
                    list = new ArrayList<>();
                    groups.put(subgroup, list);
                }
                list.add(p);
            }
            for (Map.Entry<String, List<TuningParam>> entry : groups.entrySet()) {
                final String subgroup = entry.getKey();
                final List<TuningParam> params = entry.getValue();
                String title = groupTitle(subgroup);
                String summary = groupSummary(subgroup, params);
                addAccordion(content, title, summary, "group:" + subgroup, false,
                        box -> {
                            for (int i = 0; i < params.size(); i++) {
                                if (i > 0) box.addView(ui.divider());
                                TuningParam param = params.get(i);
                                addParamControl(box, param,
                                        VariantCFormatting.paramTitle(activity, param),
                                        VariantCFormatting.paramDescription(activity, param),
                                        true);
                            }
                        });
            }
        }

        // Local tuner (real backend status and actions)
        buildTunerCard(content);

        // Boolean settings (19 real keys; clipboard_suggestions intentionally absent)
        addSectionTitle(content, getString(R.string.variant_c_section_autocorrect));
        addSectionNote(content, getString(R.string.variant_c_advanced_toggles_note));
        MaterialCardView typingCard = ui.outlinedCard(VariantCPalette.CARD,
                VariantCPalette.LINE, 20f);
        LinearLayout typingBox = ui.column();
        typingBox.setPadding(ui.dp(12f), 0, ui.dp(12f), 0);
        addBoolToggle(typingBox, "auto_correct",
                R.string.variant_c_toggle_autocorrect,
                R.string.variant_c_toggle_autocorrect_desc, true);
        addBoolToggle(typingBox, "autocorrect_after_punctuation",
                R.string.variant_c_toggle_autocorrect_punct,
                R.string.variant_c_toggle_autocorrect_punct_desc, true);
        addBoolToggle(typingBox, "typo_guard",
                R.string.variant_c_toggle_typo_guard,
                R.string.variant_c_toggle_typo_guard_desc, true);
        addBoolToggle(typingBox, "backspace_undo_autocorrection",
                R.string.variant_c_toggle_backspace_undo,
                R.string.variant_c_toggle_backspace_undo_desc, true);
        addBoolToggle(typingBox, "smart_space",
                R.string.variant_c_toggle_smart_space,
                R.string.variant_c_toggle_smart_space_desc, true);
        addBoolToggle(typingBox, "doubleSpaceTapAddsPunctuation",
                R.string.variant_c_toggle_double_space,
                R.string.variant_c_toggle_double_space_desc, true);
        addBoolToggle(typingBox, "multipleSpaceTapAddsPunctuation",
                R.string.variant_c_toggle_multiple_space,
                R.string.variant_c_toggle_multiple_space_desc, true);
        addBoolToggle(typingBox, "auto_learn",
                R.string.variant_c_toggle_auto_learn,
                R.string.variant_c_toggle_auto_learn_desc, true);
        addBoolToggle(typingBox, "next_word_predictions",
                R.string.variant_c_toggle_next_word,
                R.string.variant_c_toggle_next_word_desc, true);
        addBoolToggle(typingBox, "context_model",
                R.string.variant_c_toggle_context_model,
                R.string.variant_c_toggle_context_model_desc, true);
        addBoolToggle(typingBox, "emoji_suggestions",
                R.string.variant_c_toggle_emoji,
                R.string.variant_c_toggle_emoji_desc, true);
        addBoolToggle(typingBox, "autoCapsBox",
                R.string.variant_c_toggle_autocaps,
                R.string.variant_c_toggle_autocaps_desc, true);
        addBoolToggle(typingBox, "auto_yo",
                R.string.variant_c_toggle_auto_yo,
                R.string.variant_c_toggle_auto_yo_desc, false);
        typingCard.addView(typingBox);
        content.addView(typingCard, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        addSectionTitle(content, getString(R.string.variant_c_section_gestures));
        MaterialCardView gesturesCard = ui.outlinedCard(VariantCPalette.CARD,
                VariantCPalette.LINE, 20f);
        LinearLayout gesturesBox = ui.column();
        gesturesBox.setPadding(ui.dp(12f), 0, ui.dp(12f), 0);
        addBoolToggle(gesturesBox, "swipe_typing",
                R.string.variant_c_toggle_swipe,
                R.string.variant_c_toggle_swipe_desc, true);
        addBoolToggle(gesturesBox, "swipeLeft",
                R.string.variant_c_toggle_swipe_left,
                R.string.variant_c_toggle_swipe_left_desc, true);
        addBoolToggle(gesturesBox, "swipeRightToAddSpace",
                R.string.variant_c_toggle_swipe_right,
                R.string.variant_c_toggle_swipe_right_desc, true);
        addBoolToggle(gesturesBox, "holdSwipeDelete",
                R.string.variant_c_toggle_hold_delete,
                R.string.variant_c_toggle_hold_delete_desc, true);
        addBoolToggle(gesturesBox, "record_gestures",
                R.string.variant_c_toggle_record_gestures,
                R.string.variant_c_toggle_record_gestures_desc, true);
        addBoolToggle(gesturesBox, "slide_modifiers",
                R.string.variant_c_toggle_slide_modifiers,
                R.string.variant_c_toggle_slide_modifiers_desc, false);
        gesturesCard.addView(gesturesBox);
        content.addView(gesturesCard, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        addSectionTitle(content, getString(R.string.variant_c_section_privacy));
        MaterialCardView privacyCard = ui.outlinedCard(VariantCPalette.CARD,
                VariantCPalette.LINE, 20f);
        LinearLayout privacyBox = ui.column();
        privacyBox.setPadding(ui.dp(12f), 0, ui.dp(12f), 0);
        View incognitoRow = ui.toggleRow(
                getString(R.string.variant_c_toggle_incognito),
                getString(R.string.variant_c_toggle_incognito_desc),
                engine.incognito(), false, checked -> {
                    boolean ok = engine.setIncognito(checked);
                    if (!ok) {
                        activity.toast(getString(R.string.variant_c_toggle_failed,
                                getString(R.string.variant_c_toggle_incognito)));
                        activity.refreshCurrentScreen();
                        return;
                    }
                    engine.flushState();
                    activity.settingsChanged();
                    activity.track("variant.c.tuning.toggle",
                            "ev=variant.c.tuning.toggle key=incognito value=" + checked);
                    activity.toast(getString(checked
                            ? R.string.variant_c_incognito_on
                            : R.string.variant_c_incognito_off));
                });
        incognitoRow.setTag("toggle:incognito");
        privacyBox.addView(incognitoRow);
        privacyCard.addView(privacyBox);
        content.addView(privacyCard, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        addSectionTitle(content, getString(R.string.variant_c_section_reset));
        MaterialCardView resetCard = ui.outlinedCard(VariantCPalette.CARD,
                VariantCPalette.LINE, 20f);
        resetCard.setTag("reset");
        resetCard.setClickable(true);
        resetCard.setFocusable(true);
        resetCard.setContentDescription(getString(R.string.variant_c_reset_title));
        resetCard.setOnClickListener(v -> showResetDialog());
        LinearLayout resetBox = ui.column();
        resetBox.setPadding(ui.dp(14f), ui.dp(12f), ui.dp(14f), ui.dp(12f));
        resetBox.addView(ui.text(getString(R.string.variant_c_reset_title), 15f,
                VariantCPalette.CORAL_DARK, 1));
        TextView resetSummary = ui.body(getString(R.string.variant_c_reset_summary));
        resetSummary.setPadding(0, ui.dp(3f), 0, 0);
        resetBox.addView(resetSummary);
        resetCard.addView(resetBox);
        content.addView(resetCard, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void addSectionTitle(LinearLayout content, String title) {
        TextView view = ui.sectionLabel(title);
        view.setPadding(ui.dp(2f), ui.dp(18f), 0, ui.dp(4f));
        content.addView(view);
    }

    private void addSectionNote(LinearLayout content, String text) {
        TextView view = ui.body(text);
        view.setPadding(ui.dp(2f), 0, ui.dp(2f), ui.dp(8f));
        content.addView(view);
    }

    private void addBoolToggle(LinearLayout parent, String key, int titleRes, int descRes,
            boolean divider) {
        final String title = getString(titleRes);
        boolean checked = engine.flag(key);
        View row = ui.toggleRow(title, getString(descRes), checked, divider,
                value -> applyEngineToggle(key, title, value));
        row.setTag("toggle:" + key);
        parent.addView(row);
    }

    private void applyEngineToggle(String key, String title, boolean on) {
        boolean ok = engine.setSetting(key, on);
        if (!ok) {
            activity.track("variant.c.tuning.toggle", "ev=variant.c.tuning.toggle key="
                    + key + " value=" + on + " ok=false");
            activity.toast(getString(R.string.variant_c_toggle_failed, title));
            activity.refreshCurrentScreen();
            return;
        }
        engine.flushState();
        activity.settingsChanged();
        activity.track("variant.c.tuning.toggle", "ev=variant.c.tuning.toggle key="
                + key + " value=" + on + " ok=true");
        if ("auto_correct".equals(key) || "next_word_predictions".equals(key)) {
            updateExample();
        }
    }

    private String groupTitle(String subgroup) {
        if ("lengths".equals(subgroup)) return getString(R.string.variant_c_group_lengths);
        if ("confidence_oov".equals(subgroup)) return getString(R.string.variant_c_group_confidence_oov);
        if ("confidence_known".equals(subgroup)) return getString(R.string.variant_c_group_confidence_known);
        if ("evidence_oov".equals(subgroup)) return getString(R.string.variant_c_group_evidence_oov);
        if ("evidence_known".equals(subgroup)) return getString(R.string.variant_c_group_evidence_known);
        if ("margin_oov".equals(subgroup)) return getString(R.string.variant_c_group_margin_oov);
        if ("margin_known".equals(subgroup)) return getString(R.string.variant_c_group_margin_known);
        if ("reliefs".equals(subgroup)) return getString(R.string.variant_c_group_reliefs);
        return subgroup;
    }

    private String groupSummary(String subgroup, List<TuningParam> params) {
        if (params == null || params.isEmpty()) return "";
        if ("lengths".equals(subgroup)) {
            Double shortLen = engine.tuningValue("calibration.short_max_len");
            Double mediumLen = engine.tuningValue("calibration.medium_max_len");
            Double longLen = engine.tuningValue("calibration.long_max_len");
            return getString(R.string.variant_c_group_summary_lengths,
                    VariantCFormatting.formatNumber(shortLen == null ? 0 : shortLen),
                    VariantCFormatting.formatNumber(mediumLen == null ? 0 : mediumLen),
                    VariantCFormatting.formatNumber(longLen == null ? 0 : longLen));
        }
        double min = Double.MAX_VALUE;
        double max = -Double.MAX_VALUE;
        for (TuningParam p : params) {
            min = Math.min(min, p.minValue);
            max = Math.max(max, p.maxValue);
        }
        TuningParam sample = params.get(0);
        return getString(R.string.variant_c_group_count, params.size())
                + " · " + getString(R.string.variant_c_group_summary_range,
                VariantCFormatting.rangeValue(sample, min),
                VariantCFormatting.rangeValue(sample, max));
    }

    private void addAccordion(LinearLayout parent, String title, String summary, String tag,
            boolean expanded, Consumer<LinearLayout> populate) {
        MaterialCardView card = ui.outlinedCard(VariantCPalette.CARD,
                VariantCPalette.LINE, 18f);
        LinearLayout wrap = ui.column();

        LinearLayout header = new LinearLayout(activity);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setMinimumHeight(ui.dp(54f));
        header.setPadding(ui.dp(14f), ui.dp(8f), ui.dp(10f), ui.dp(8f));
        header.setClickable(true);
        header.setFocusable(true);
        header.setBackground(VariantCPalette.ripple(activity,
                new android.graphics.drawable.GradientDrawable(), 0x1F1F1B16));
        header.addView(ui.text(title, 14f, VariantCPalette.INK, 1),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (summary != null && !summary.isEmpty()) {
            TextView sum = ui.text(summary, 11.5f, VariantCPalette.MUTED, 0);
            sum.setPadding(ui.dp(8f), 0, ui.dp(4f), 0);
            header.addView(sum);
        }
        ImageView chevron = new ImageView(activity);
        chevron.setImageResource(R.drawable.variant_c_ic_chevron);
        chevron.setImageTintList(VariantCPalette.color(VariantCPalette.MUTED));
        header.addView(chevron, new LinearLayout.LayoutParams(ui.dp(18f), ui.dp(18f)));
        wrap.addView(header);
        wrap.addView(ui.divider());

        LinearLayout body = ui.column();
        body.setPadding(ui.dp(14f), ui.dp(2f), ui.dp(14f), ui.dp(8f));
        wrap.addView(body, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        final boolean[] built = {false};
        final boolean[] open = {expanded};
        Runnable applyOpen = () -> {
            body.setVisibility(open[0] ? View.VISIBLE : View.GONE);
            chevron.setRotation(open[0] ? 90f : 0f);
        };
        if (expanded) {
            populate.accept(body);
            built[0] = true;
        }
        applyOpen.run();
        header.setOnClickListener(v -> {
            if (!built[0]) {
                populate.accept(body);
                built[0] = true;
            }
            open[0] = !open[0];
            applyOpen.run();
            if (open[0]) {
                activity.track("variant.c.tuning.group",
                        "ev=variant.c.tuning.group open=" + tag);
            }
        });
        if (tag != null) card.setTag(tag);
        card.addView(wrap);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = ui.dp(8f);
        parent.addView(card, lp);
    }

    private void addParamControl(LinearLayout parent, TuningParam param, String title,
            String description, boolean showDescription) {
        if (param == null) return;
        final double step = param.step > 0.0 ? param.step : (param.isInt() ? 1.0 : 0.001);
        final int steps = Math.max(1, (int) Math.round(
                (param.maxValue - param.minValue) / step));
        double current = valueOf(param);
        int progress = (int) Math.round((current - param.minValue) / step);
        progress = Math.max(0, Math.min(steps, progress));
        final int initialProgress = progress;
        final double currentValue = param.clamp(param.minValue + progress * step);

        LinearLayout box = ui.column();
        box.setPadding(0, ui.dp(10f), 0, ui.dp(4f));
        LinearLayout head = ui.row();
        TextView titleView = ui.text(title, 13.5f, VariantCPalette.INK, 1);
        head.addView(titleView, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final TextView valueView = ui.text(
                VariantCFormatting.paramValue(activity, param, currentValue),
                12.5f, VariantCPalette.CORAL_DARK, 2);
        head.addView(valueView);
        box.addView(head);

        SeekBar seek = new SeekBar(activity);
        styleSeekBar(seek);
        seek.setMax(steps);
        seek.setProgress(progress);
        seek.setContentDescription(title + ": "
                + VariantCFormatting.paramValue(activity, param, currentValue));
        box.addView(seek, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView meta = ui.text(VariantCFormatting.paramMeta(activity, param), 11.5f,
                VariantCPalette.MUTED, 0);
        meta.setPadding(0, 0, 0, ui.dp(2f));
        box.addView(meta);
        if (showDescription && description != null && !description.isEmpty()) {
            TextView desc = ui.text(getString(R.string.variant_c_param_what, description),
                    12f, 0xFF5E554A, 0);
            desc.setPadding(0, ui.dp(2f), 0, 0);
            box.addView(desc);
        }

        final int[] lastGood = {initialProgress};
        final boolean[] updating = {false};
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int value, boolean fromUser) {
                if (!fromUser || updating[0]) return;
                double raw = param.minValue + value * step;
                if (param.isInt()) raw = Math.rint(raw);
                else raw = Math.round(raw * 1000.0) / 1000.0;
                double clamped = param.clamp(raw);
                boolean ok = engine.setTuningValue(param.key, clamped);
                if (!ok) {
                    updating[0] = true;
                    seekBar.setProgress(lastGood[0]);
                    updating[0] = false;
                    activity.track("variant.c.tuning.param",
                            "ev=variant.c.tuning.param key=" + param.key
                                    + " value=" + clamped + " ok=false");
                    activity.toast(getString(R.string.variant_c_param_failed, title));
                    return;
                }
                lastGood[0] = value;
                valueView.setText(VariantCFormatting.paramValue(activity, param, clamped));
                seekBar.setContentDescription(title + ": "
                        + VariantCFormatting.paramValue(activity, param, clamped));
                updateExample();
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                engine.flushState();
                activity.settingsChanged();
                Double value = engine.tuningValue(param.key);
                double shown = value == null ? param.defaultValue : value;
                activity.track("variant.c.tuning.param",
                        "ev=variant.c.tuning.param key=" + param.key
                                + " value=" + shown + " ok=true");
                updateExample();
            }
        });
        parent.addView(box);
    }

    private void styleSeekBar(SeekBar seekBar) {
        seekBar.setProgressTintList(VariantCPalette.color(VariantCPalette.CORAL));
        seekBar.setThumbTintList(VariantCPalette.color(VariantCPalette.CORAL));
        seekBar.setProgressBackgroundTintList(VariantCPalette.color(VariantCPalette.LINE));
        seekBar.setPadding(0, 0, 0, 0);
    }

    // --------------------------------------------------------------- tuner

    private void buildTunerCard(LinearLayout content) {
        addSectionTitle(content, getString(R.string.variant_c_tuner_section));
        MaterialCardView card = ui.outlinedCard(VariantCPalette.CARD,
                VariantCPalette.LINE, 20f);
        card.setTag("tuner");
        LinearLayout box = ui.column();
        box.setPadding(ui.dp(14f), ui.dp(10f), ui.dp(14f), ui.dp(14f));

        TunerStatus status = engine.tunerStatus();
        LinearLayout titleRow = ui.row();
        titleRow.addView(ui.text(getString(R.string.variant_c_tuner_title), 15f,
                VariantCPalette.INK, 2), new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView badge = ui.text(getString(status.enabled
                        ? R.string.variant_c_tuner_badge_on : R.string.variant_c_tuner_badge_off),
                10.5f, status.enabled ? VariantCPalette.TEAL : VariantCPalette.MUTED, 2);
        badge.setBackground(VariantCPalette.round(activity,
                status.enabled ? VariantCPalette.MINT : VariantCPalette.SOFT_BG, 9f));
        badge.setPadding(ui.dp(8f), ui.dp(3f), ui.dp(8f), ui.dp(3f));
        titleRow.addView(badge);
        box.addView(titleRow);

        TextView desc = ui.body(getString(R.string.variant_c_tuner_desc));
        desc.setPadding(0, ui.dp(4f), 0, ui.dp(4f));
        box.addView(desc);

        View toggle = ui.toggleRow(
                getString(R.string.variant_c_tuner_toggle),
                getString(R.string.variant_c_tuner_toggle_desc),
                status.enabled, true, checked -> onTunerToggle(checked));
        box.addView(toggle);

        TextView stats = ui.text(getString(R.string.variant_c_tuner_stats,
                        status.windowSignals, status.positiveSignals(),
                        status.negativeSignals(), status.applies),
                12f, VariantCPalette.INK, 1);
        stats.setPadding(0, ui.dp(8f), 0, 0);
        box.addView(stats);

        boolean allowed = TunerStatus.allowsSignalCollection(status.enabled,
                engine.flag("auto_learn"), engine.incognito());
        TextView collect = ui.text(getString(allowed
                        ? R.string.variant_c_tuner_collect_allowed
                        : R.string.variant_c_tuner_collect_blocked),
                12f, allowed ? VariantCPalette.TEAL : VariantCPalette.MUTED, 0);
        collect.setPadding(0, ui.dp(4f), 0, 0);
        box.addView(collect);

        String deltaText;
        if (status.applies <= 0 && status.lastDeltaMilli == 0) {
            deltaText = getString(R.string.variant_c_tuner_delta_none);
        } else {
            deltaText = getString(R.string.variant_c_tuner_value_delta,
                    VariantCFormatting.signedMillis((int) status.lastDeltaMilli));
        }
        TextView last = ui.text(getString(R.string.variant_c_tuner_last_delta, deltaText),
                12f, VariantCPalette.MUTED, 0);
        last.setPadding(0, ui.dp(4f), 0, 0);
        box.addView(last);

        TextView applyDesc = ui.text(getString(R.string.variant_c_tuner_apply_desc),
                11.5f, VariantCPalette.MUTED, 0);
        applyDesc.setPadding(0, ui.dp(10f), 0, ui.dp(6f));
        box.addView(applyDesc);

        MaterialButton apply = ui.secondaryButton(getString(R.string.variant_c_tuner_apply));
        apply.setTextSize(13f);
        boolean canApply = status.enabled && status.windowSignals >= 24;
        apply.setEnabled(canApply);
        apply.setAlpha(canApply ? 1f : 0.45f);
        apply.setOnClickListener(v -> onTunerApply());
        box.addView(apply, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        MaterialButton reset = ui.secondaryButton(getString(R.string.variant_c_tuner_reset));
        reset.setTextSize(13f);
        reset.setOnClickListener(v -> onTunerReset());
        LinearLayout.LayoutParams resetLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        resetLp.topMargin = ui.dp(8f);
        box.addView(reset, resetLp);

        card.addView(box);
        content.addView(card, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void onTunerToggle(boolean on) {
        boolean ok = engine.setTunerEnabled(on);
        if (!ok) {
            activity.toast(getString(R.string.variant_c_tuner_apply_fail));
            activity.refreshCurrentScreen();
            return;
        }
        engine.flushState();
        activity.settingsChanged();
        activity.track("variant.c.tuner.toggle",
                "ev=variant.c.tuner.toggle enabled=" + on);
        activity.toast(getString(on
                ? R.string.variant_c_tuner_enabled_toast
                : R.string.variant_c_tuner_disabled_toast));
        activity.refreshCurrentScreen();
    }

    private void onTunerApply() {
        boolean ok = engine.applyTuner();
        engine.flushState();
        activity.settingsChanged();
        if (!ok) {
            activity.track("variant.c.tuner.apply",
                    "ev=variant.c.tuner.apply result=fail");
            activity.toast(getString(R.string.variant_c_tuner_apply_fail));
            activity.refreshCurrentScreen();
            return;
        }
        TunerStatus status = engine.tunerStatus();
        activity.track("variant.c.tuner.apply",
                "ev=variant.c.tuner.apply result=ok delta_milli=" + status.lastDeltaMilli
                        + " applies=" + status.applies);
        activity.toast(getString(R.string.variant_c_tuner_apply_ok,
                getString(R.string.variant_c_tuner_value_delta,
                        VariantCFormatting.signedMillis((int) status.lastDeltaMilli))));
        activity.refreshCurrentScreen();
    }

    private void onTunerReset() {
        boolean ok = engine.resetTuner();
        engine.flushState();
        activity.settingsChanged();
        activity.track("variant.c.tuner.reset",
                "ev=variant.c.tuner.reset result=" + (ok ? "ok" : "fail"));
        activity.toast(getString(ok
                ? R.string.variant_c_tuner_reset_done
                : R.string.variant_c_tuner_apply_fail));
        activity.refreshCurrentScreen();
    }

    // --------------------------------------------------------------- reset

    private void showResetDialog() {
        new MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.variant_c_reset_dialog_title)
                .setMessage(R.string.variant_c_reset_dialog_message)
                .setPositiveButton(R.string.variant_c_reset_ok, (dialog, which) -> resetTuning())
                .setNegativeButton(R.string.variant_c_reset_cancel, null)
                .show();
    }

    private void resetTuning() {
        TuningSettings.ApplyResult result = engine.resetTuning();
        engine.flushState();
        activity.settingsChanged();
        activity.track("variant.c.tuning.reset", "ev=variant.c.tuning.reset applied="
                + result.applied.size() + " failed=" + result.failed.size());
        if (!result.failed.isEmpty()) {
            activity.toast(getString(R.string.variant_c_reset_failed,
                    String.join(", ", result.failed)));
        } else {
            activity.toast(getString(R.string.variant_c_reset_done));
        }
        activity.refreshCurrentScreen();
    }
}
