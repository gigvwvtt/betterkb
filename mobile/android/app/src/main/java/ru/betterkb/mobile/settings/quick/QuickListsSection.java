package ru.betterkb.mobile.settings.quick;

import android.content.res.ColorStateList;
import android.graphics.Color;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;

import java.util.ArrayList;
import java.util.List;

import ru.betterkb.mobile.R;
import ru.betterkb.mobile.settings.QuickActionsPrefs;
import ru.betterkb.mobile.settings.ui.SettingsSection;
import ru.betterkb.mobile.settings.ui.SettingsUiKit;

/** Active/hidden quick action lists, placement preview, persistence and preview sheet. */
public final class QuickListsSection extends SettingsSection {
    final List<String> quickActive = new ArrayList<>();
    final List<String> quickHidden = new ArrayList<>();
    LinearLayout quickActiveContainer;
    LinearLayout quickHiddenContainer;
    TextView quickCountView;
    final List<FrameLayout> quickPlacementChips = new ArrayList<>();
    final List<ImageView> quickPlacementIcons = new ArrayList<>();
    private QuickDragSection dragSection;

    public QuickListsSection(ru.betterkb.mobile.settings.ui.SettingsFeature owner) {
        super(owner);
    }

    void setDrag(QuickDragSection drag) {
        this.dragSection = drag;
    }

    public void resetQuickState() {
        List<String> saved = QuickActionsPrefs.load(ctx);
        quickActive.clear();
        quickActive.addAll(QuickActionsModel.active(saved, QuickActionsPrefs.ACTIONS));
        quickHidden.clear();
        quickHidden.addAll(QuickActionsModel.hidden(quickActive, QuickActionsPrefs.ACTIONS));
    }

    void cleanupViews() {
        quickActiveContainer = null;
        quickHiddenContainer = null;
        quickCountView = null;
        quickPlacementChips.clear();
        quickPlacementIcons.clear();
    }

    LinearLayout buildQuick() {
        LinearLayout page = standardPage(R.string.variant_final_quick_title, 0);
        TextView note = ui.body(getString(R.string.variant_final_quick_note), 12.5f, palette.muted);
        note.setLineSpacing(0f, 1.16f);
        content.addView(note);
        addQuickPlacementPreview(content);

        quickCountView = ui.heading("", 14.5f, palette.ink);
        LinearLayout.LayoutParams countLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        countLp.topMargin = dp(12f);
        countLp.bottomMargin = dp(8f);
        content.addView(quickCountView, countLp);
        updateQuickCount();

        quickActiveContainer = ui.column();
        content.addView(quickActiveContainer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        View divider = new View(ctx);
        divider.setBackgroundColor(palette.line);
        LinearLayout.LayoutParams dividerLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1f));
        dividerLp.topMargin = dp(10f);
        dividerLp.bottomMargin = dp(10f);
        content.addView(divider, dividerLp);

        addSection(content, getString(R.string.variant_final_quick_hidden_section));
        quickHiddenContainer = ui.column();
        content.addView(quickHiddenContainer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        rebuildQuickHidden();
        rebuildQuickActive();

        dragSection.buildDropZone(page);
        return page;
    }

    void addQuickPlacementPreview(LinearLayout parent) {
        MaterialCardView card = ui.card(palette.cardSoft, palette.line, 18f);
        LinearLayout row = ui.row();
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12f), dp(10f), dp(12f), dp(10f));
        LinearLayout copy = ui.column();
        LinearLayout.LayoutParams copyLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        copy.setLayoutParams(copyLp);
        copy.addView(ui.label(getString(R.string.variant_final_quick_placement_title), 11.5f,
                palette.accentText));
        TextView sub = ui.body(getString(R.string.variant_final_quick_placement_sub), 11.5f,
                palette.ink);
        sub.setLineSpacing(0f, 1.12f);
        sub.setMaxLines(3);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = dp(3f);
        copy.addView(sub, subLp);
        row.addView(copy);

        FrameLayout preview = new FrameLayout(ctx);
        preview.setBackground(ui.roundedStroke(palette.card, palette.line, 1f, 12f));
        preview.setPadding(dp(6f), dp(6f), dp(6f), dp(6f));
        LinearLayout stack = ui.column();
        LinearLayout toolbar = ui.row();
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        quickPlacementChips.clear();
        quickPlacementIcons.clear();
        for (int i = 0; i < QuickActionsPrefs.ACTIONS.length; i++) {
            String action = QuickActionsPrefs.ACTIONS[i];
            boolean active = quickActive.contains(action);
            FrameLayout chip = new FrameLayout(ctx);
            chip.setBackground(ui.roundedStroke(active ? palette.accentSoft : palette.card,
                    active ? palette.accent : palette.line, 1f, 6f));
            ImageView icon = iconView(QuickActionsPresentation.iconRes(action), 11,
                    active ? palette.accentText : palette.faint);
            chip.addView(icon, new FrameLayout.LayoutParams(dp(11f), dp(11f), Gravity.CENTER));
            chip.setContentDescription(getString(QuickActionsPresentation.labelRes(action)));
            LinearLayout.LayoutParams chipLp = new LinearLayout.LayoutParams(
                    0, dp(20f), 1f);
            if (i > 0) chipLp.leftMargin = dp(3f);
            toolbar.addView(chip, chipLp);
            quickPlacementChips.add(chip);
            quickPlacementIcons.add(icon);
        }
        stack.addView(toolbar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        int[] keyCounts = {8, 7};
        for (int r = 0; r < keyCounts.length; r++) {
            LinearLayout keys = ui.row();
            for (int k = 0; k < keyCounts[r]; k++) {
                View key = new View(ctx);
                key.setBackground(ui.rounded(palette.cardSoft, 3f));
                LinearLayout.LayoutParams keyLp = new LinearLayout.LayoutParams(
                        0, dp(r == 0 ? 9f : 11f), r == 1 && k == 3 ? 2.4f : 1f);
                keyLp.leftMargin = dp(2f);
                keys.addView(key, keyLp);
            }
            LinearLayout.LayoutParams keysLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            keysLp.topMargin = dp(r == 0 ? 3f : 2f);
            stack.addView(keys, keysLp);
        }
        preview.addView(stack, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams previewLp = new LinearLayout.LayoutParams(
                dp(104f), dp(64f));
        previewLp.leftMargin = dp(10f);
        row.addView(preview, previewLp);
        card.addView(row, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(parent, card, 10f);
    }

    MaterialCardView createQuickActiveRow(final String action, final int index,
            boolean interactive) {
        final MaterialCardView card = ui.card();
        LinearLayout row = ui.row();
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(4f), dp(8f), dp(8f), dp(8f));
        ImageView drag = iconView(R.drawable.variant_final_ic_drag, 24, palette.muted);
        drag.setPadding(dp(10f), 0, dp(10f), 0);
        drag.setLayoutParams(new LinearLayout.LayoutParams(dp(44f), dp(48f)));
        drag.setClickable(true);
        drag.setFocusable(false);
        row.addView(drag);
        LinearLayout texts = ui.column();
        texts.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final TextView title = ui.heading(getString(QuickActionsPresentation.labelRes(action)), 15f, palette.ink);
        final TextView sub = ui.body(getString(QuickActionsPresentation.subRes(action)), 12f, palette.muted);
        texts.addView(title);
        texts.addView(sub);
        row.addView(texts);
        MaterialButton hide = ui.button(getString(R.string.variant_final_quick_hide),
                SettingsUiKit.BUTTON_TEXT);
        hide.setMinimumHeight(dp(40f));
        hide.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        hide.setPadding(dp(8f), dp(6f), dp(8f), dp(6f));
        hide.setContentDescription(getString(R.string.variant_final_quick_hide_cd,
                title.getText()));
        row.addView(hide);
        card.addView(row, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        card.setContentDescription(title.getText() + ", " + sub.getText());
        if (interactive) {
            card.setClickable(true);
            card.setFocusable(true);
            card.setRippleColor(ColorStateList.valueOf(
                    palette.withAlpha(palette.ink, 0x1C)));
            card.setOnClickListener(v -> openQuickPreview(action));
            drag.setContentDescription(getString(R.string.variant_final_quick_drag_cd,
                    title.getText()));
            hide.setOnClickListener(v -> hideQuickAction(action));
            drag.setOnTouchListener((v, event) -> {
                int kind = event.getActionMasked();
                if (kind == MotionEvent.ACTION_DOWN) {
                    ViewParent parent = v.getParent();
                    if (parent != null) parent.requestDisallowInterceptTouchEvent(true);
                    dragSection.beginQuickDrag(card, action, index, event.getRawY());
                    return true;
                }
                if (kind == MotionEvent.ACTION_MOVE) {
                    dragSection.updateQuickDrag(event.getRawY());
                    return true;
                }
                if (kind == MotionEvent.ACTION_UP) {
                    ViewParent parent = v.getParent();
                    if (parent != null) parent.requestDisallowInterceptTouchEvent(false);
                    dragSection.finishQuickDrag(event.getRawY(), true);
                    return true;
                }
                if (kind == MotionEvent.ACTION_CANCEL) {
                    ViewParent parent = v.getParent();
                    if (parent != null) parent.requestDisallowInterceptTouchEvent(false);
                    dragSection.finishQuickDrag(event.getRawY(), false);
                    return true;
                }
                return false;
            });
        }
        return card;
    }

    void rebuildQuickActive() {
        if (quickActiveContainer == null) return;
        quickActiveContainer.removeAllViews();
        if (quickActive.isEmpty()) {
            quickActiveContainer.addView(ui.body(
                    getString(R.string.variant_final_quick_active_empty), 12.5f, palette.muted));
            return;
        }
        for (int i = 0; i < quickActive.size(); i++) {
            String action = quickActive.get(i);
            MaterialCardView card = createQuickActiveRow(action, i, true);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(8f);
            quickActiveContainer.addView(card, lp);
        }
    }

    void hideQuickAction(String action) {
        if (action == null) return;
        int pos = quickActive.indexOf(action);
        if (pos < 0) return;
        quickActive.remove(pos);
        persistQuick();
        rebuildQuickActive();
        rebuildQuickHidden();
        trace("quick.hide", "action=" + action + " from=" + pos);
    }

    void persistQuick() {
        QuickActionsPrefs.save(ctx, quickActive);
        quickHidden.clear();
        quickHidden.addAll(QuickActionsModel.hidden(quickActive, QuickActionsPrefs.ACTIONS));
        notifyService();
        trace("quick_actions.change", "enabled=" + quickActive.size());
        updateQuickCount();
    }

    void updateQuickCount() {
        if (quickCountView == null) return;
        quickCountView.setText(getString(R.string.variant_final_quick_count, quickActive.size(),
                QuickActionsPrefs.ACTIONS.length));
        refreshQuickPlacementPreview();
    }

    void refreshQuickPlacementPreview() {
        int count = Math.min(QuickActionsPrefs.ACTIONS.length,
                Math.min(quickPlacementChips.size(), quickPlacementIcons.size()));
        for (int i = 0; i < count; i++) {
            boolean active = quickActive.contains(QuickActionsPrefs.ACTIONS[i]);
            quickPlacementChips.get(i).setBackground(ui.roundedStroke(
                    active ? palette.accentSoft : palette.card,
                    active ? palette.accent : palette.line, 1f, 6f));
            quickPlacementIcons.get(i).setImageTintList(ColorStateList.valueOf(
                    active ? palette.accentText : palette.faint));
        }
    }

    void rebuildQuickHidden() {
        if (quickHiddenContainer == null) return;
        quickHiddenContainer.removeAllViews();
        if (quickHidden.isEmpty()) {
            quickHiddenContainer.addView(ui.body(
                    getString(R.string.variant_final_quick_hidden_empty), 12.5f, palette.muted));
            quickHiddenContainer.setAlpha(0.55f);
            quickHiddenContainer.setTranslationY(dp(6f));
            quickHiddenContainer.animate().alpha(1f).translationY(0f)
                    .setDuration(ANIM_FAST_MS).start();
            return;
        }
        MaterialCardView card = ui.card(palette.cardSoft, palette.line, 18f);
        LinearLayout list = ui.column();
        list.setPadding(0, dp(4f), 0, dp(4f));
        for (int i = 0; i < quickHidden.size(); i++) {
            final String action = quickHidden.get(i);
            if (i > 0) ui.addDivider(list, 16f);
            LinearLayout row = ui.row();
            row.setMinimumHeight(dp(60f));
            row.setPadding(dp(16f), dp(8f), dp(10f), dp(8f));
            row.setBackground(ui.rowRipple());
            row.setClickable(true);
            row.setFocusable(true);
            row.setOnClickListener(v -> openQuickPreview(action));
            LinearLayout texts = ui.column();
            texts.setLayoutParams(new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            texts.addView(ui.heading(getString(QuickActionsPresentation.labelRes(action)), 14.5f, palette.ink));
            texts.addView(ui.body(getString(QuickActionsPresentation.subRes(action)), 12f, palette.muted));
            row.addView(texts);
            MaterialButton restore = ui.button(getString(R.string.variant_final_quick_restore),
                    SettingsUiKit.BUTTON_TONAL);
            restore.setMinimumHeight(dp(44f));
            restore.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
            restore.setPadding(dp(10f), dp(8f), dp(10f), dp(8f));
            restore.setContentDescription(getString(R.string.variant_final_quick_restore_cd,
                    getString(QuickActionsPresentation.labelRes(action))));
            restore.setOnClickListener(v -> {
                List<String> restored = QuickActionsModel.restore(quickActive, action,
                        QuickActionsPrefs.ACTIONS);
                quickActive.clear();
                quickActive.addAll(restored);
                persistQuick();
                rebuildQuickActive();
                rebuildQuickHidden();
                trace("quick.restore", "action=" + action);
            });
            row.addView(restore);
            list.addView(row);
        }
        card.addView(list, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        quickHiddenContainer.addView(card);
        quickHiddenContainer.setAlpha(0.55f);
        quickHiddenContainer.setTranslationY(dp(6f));
        quickHiddenContainer.animate().alpha(1f).translationY(0f)
                .setDuration(ANIM_FAST_MS).start();
    }

    void openQuickPreview(String action) {
        if (engine == null || !engine.isOpen()) return;
        if (isFinishing() || isDestroyed()) return;
        if (activeSheet() != null) {
            try {
                activeSheet().dismiss();
            } catch (Throwable ignored) {
            }
            setActiveSheet(null);
        }
        BottomSheetDialog dialog = null;
        try {
            dialog = QuickPreviewSheet.create(ctx, ui, palette, engine, themeChoices(),
                    this::displayThemeName, action);
            final BottomSheetDialog shown = dialog;
            shown.setOnDismissListener(d -> {
                if (activeSheet() == shown) setActiveSheet(null);
                trace("quick.preview.close", "action=" + action);
            });
            setActiveSheet(shown);
            shown.show();
            trace("quick.preview.open", "action=" + action);
        } catch (Throwable t) {
            trace("quick.preview.failed", "reason=exception");
            if (dialog != null) {
                try {
                    dialog.dismiss();
                } catch (Throwable ignored) {
                }
            }
            setActiveSheet(null);
            toast(getString(R.string.variant_final_quick_preview_error));
        }
    }
}
