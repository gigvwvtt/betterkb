package ru.betterkb.mobile.settings.quick;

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

/** Settings feature controller for QuickActionsController. */
public final class QuickActionsController extends SettingsFeature {
    private View quickDropZone;

    private MaterialCardView quickDropZoneCard;

    private View quickDragOverlay;

    private MaterialCardView quickDragOriginalCard;

    private String quickDraggingAction;

    private int quickDragFromIndex = -1;

    private int quickDragTargetIndex = -1;

    private float quickDragStartRawY;

    private boolean quickDropHover;

    private final int[] quickDragTmp = new int[2];

    private final List<String> quickActive = new ArrayList<>();

    private final List<String> quickHidden = new ArrayList<>();

    private LinearLayout quickActiveContainer;

    private LinearLayout quickHiddenContainer;

    private TextView quickCountView;

    private final List<FrameLayout> quickPlacementChips = new ArrayList<>();

    private final List<ImageView> quickPlacementIcons = new ArrayList<>();

    public void resetQuickState() {
        List<String> saved = QuickActionsPrefs.load(ctx);
        quickActive.clear();
        quickActive.addAll(QuickActionsModel.active(saved, QuickActionsPrefs.ACTIONS));
        quickHidden.clear();
        quickHidden.addAll(QuickActionsModel.hidden(quickActive, QuickActionsPrefs.ACTIONS));
    }

    private LinearLayout buildQuick() {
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

        quickDropZoneCard = ui.card(palette.card, palette.accent, 18f);
        quickDropZoneCard.setStrokeWidth(dp(2f));
        quickDropZoneCard.setCardElevation(dp(6f));
        quickDropZoneCard.setClickable(false);
        quickDropZoneCard.setFocusable(false);
        LinearLayout zoneRow = ui.row();
        zoneRow.setGravity(Gravity.CENTER_VERTICAL);
        zoneRow.setPadding(dp(16f), dp(8f), dp(16f), dp(8f));
        zoneRow.setMinimumHeight(dp(50f));
        ImageView zoneIcon = iconView(R.drawable.variant_final_ic_down, 20, palette.accent);
        LinearLayout.LayoutParams zoneIconLp = new LinearLayout.LayoutParams(dp(20f), dp(20f));
        zoneIconLp.rightMargin = dp(10f);
        zoneRow.addView(zoneIcon, zoneIconLp);
        TextView zoneLabel = ui.heading(getString(R.string.variant_final_quick_drop_hide), 14f,
                palette.ink);
        zoneLabel.setSingleLine(true);
        zoneLabel.setEllipsize(android.text.TextUtils.TruncateAt.END);
        zoneRow.addView(zoneLabel, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        quickDropZoneCard.addView(zoneRow, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout zoneWrap = ui.column();
        zoneWrap.setPadding(dp(16f), dp(4f), dp(16f), dp(8f));
        zoneWrap.addView(quickDropZoneCard, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        zoneWrap.setVisibility(View.GONE);
        zoneWrap.setAlpha(0f);
        zoneWrap.setTranslationY(dp(8f));
        page.addView(zoneWrap, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        quickDropZone = zoneWrap;
        return page;
    }

    private void addQuickPlacementPreview(LinearLayout parent) {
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

    private MaterialCardView createQuickActiveRow(final String action, final int index,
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
                    beginQuickDrag(card, action, index, event.getRawY());
                    return true;
                }
                if (kind == MotionEvent.ACTION_MOVE) {
                    updateQuickDrag(event.getRawY());
                    return true;
                }
                if (kind == MotionEvent.ACTION_UP) {
                    ViewParent parent = v.getParent();
                    if (parent != null) parent.requestDisallowInterceptTouchEvent(false);
                    finishQuickDrag(event.getRawY(), true);
                    return true;
                }
                if (kind == MotionEvent.ACTION_CANCEL) {
                    ViewParent parent = v.getParent();
                    if (parent != null) parent.requestDisallowInterceptTouchEvent(false);
                    finishQuickDrag(event.getRawY(), false);
                    return true;
                }
                return false;
            });
        }
        return card;
    }

    private void rebuildQuickActive() {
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

    private void beginQuickDrag(MaterialCardView source, String action, int index, float rawY) {
        if (root == null || source == null || action == null) return;
        cleanupQuickDrag();
        quickDraggingAction = action;
        quickDragFromIndex = index;
        quickDragTargetIndex = index;
        quickDragStartRawY = rawY;
        quickDragOriginalCard = source;
        source.setAlpha(0.18f);
        MaterialCardView overlay = createQuickActiveRow(action, index, false);
        int[] rootLoc = new int[2];
        int[] sourceLoc = new int[2];
        root.getLocationOnScreen(rootLoc);
        source.getLocationOnScreen(sourceLoc);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                Math.max(1, source.getWidth()), Math.max(1, source.getHeight()));
        lp.leftMargin = sourceLoc[0] - rootLoc[0] - root.getPaddingLeft();
        lp.topMargin = sourceLoc[1] - rootLoc[1] - root.getPaddingTop();
        overlay.setTranslationZ(dp(16f));
        overlay.setScaleX(1.02f);
        overlay.setScaleY(1.02f);
        overlay.setAlpha(0.98f);
        root.addView(overlay, lp);
        quickDragOverlay = overlay;
        setQuickDropHover(false);
        setQuickDropZoneVisible(true);
        trace("quick.drag.start", "action=" + action + " index=" + index);
    }

    private void updateQuickDrag(float rawY) {
        if (quickDragOverlay == null) return;
        quickDragOverlay.setTranslationY(rawY - quickDragStartRawY);
        boolean over = isOverQuickDropZone(rawY);
        if (over != quickDropHover) {
            quickDropHover = over;
            setQuickDropHover(over);
        }
        if (quickActiveContainer != null && !quickActive.isEmpty()) {
            int count = quickActive.size();
            int gap = count;
            for (int i = 0; i < quickActiveContainer.getChildCount() && i < count; i++) {
                View child = quickActiveContainer.getChildAt(i);
                child.getLocationOnScreen(quickDragTmp);
                if (rawY < quickDragTmp[1] + child.getHeight() / 2f) {
                    gap = i;
                    break;
                }
            }
            quickDragTargetIndex = QuickActionsModel.destinationForGap(
                    quickDragFromIndex, gap, count);
        }
    }

    private void finishQuickDrag(float rawY, boolean commit) {
        if (quickDragOverlay == null) {
            cleanupQuickDrag();
            return;
        }
        if (commit) updateQuickDrag(rawY);
        String action = quickDraggingAction;
        int from = quickDragFromIndex;
        int target = quickDragTargetIndex;
        boolean over = commit && isOverQuickDropZone(rawY);
        trace("quick.drag.end", "action=" + (action == null ? "-" : action)
                + " from=" + from + " target=" + target + " commit=" + commit
                + " over_drop=" + over);
        cleanupQuickDrag();
        if (!commit || action == null) return;
        if (over) {
            int pos = quickActive.indexOf(action);
            if (pos < 0) return;
            quickActive.remove(pos);
            persistQuick();
            rebuildQuickActive();
            rebuildQuickHidden();
            trace("quick.drag_hide", "action=" + action + " from=" + pos + " mode=drop_zone");
            return;
        }
        if (target >= 0 && target != from && target < quickActive.size()) {
            List<String> moved = QuickActionsModel.move(quickActive, from, target);
            quickActive.clear();
            quickActive.addAll(moved);
            persistQuick();
            rebuildQuickActive();
            trace("quick.drag_reorder", "action=" + action + " from=" + from + " to=" + target);
        }
    }

    private void cleanupQuickDrag() {
        if (quickDragOverlay != null) {
            ViewParent parent = quickDragOverlay.getParent();
            if (parent instanceof ViewGroup) {
                try {
                    ((ViewGroup) parent).removeView(quickDragOverlay);
                } catch (Throwable ignored) {
                }
            }
            quickDragOverlay = null;
        }
        if (quickDragOriginalCard != null) {
            quickDragOriginalCard.setAlpha(1f);
            quickDragOriginalCard = null;
        }
        if (quickDropZoneCard != null) {
            quickDropZoneCard.setStrokeWidth(dp(2f));
            quickDropZoneCard.setCardBackgroundColor(palette.card);
        }
        setQuickDropZoneVisible(false);
        quickDraggingAction = null;
        quickDragFromIndex = -1;
        quickDragTargetIndex = -1;
        quickDragStartRawY = 0f;
        quickDropHover = false;
    }

    private void setQuickDropZoneVisible(boolean show) {
        View zone = quickDropZone;
        if (zone == null) return;
        zone.animate().cancel();
        if (show) {
            zone.setVisibility(View.VISIBLE);
            zone.setAlpha(0f);
            zone.setTranslationY(dp(8f));
            zone.animate().alpha(1f).translationY(0f)
                    .setDuration(ANIM_FAST_MS).start();
        } else if (zone.getVisibility() == View.VISIBLE) {
            zone.animate().alpha(0f).translationY(dp(8f)).setDuration(120L)
                    .withEndAction(() -> {
                        if (quickDropZone == zone) zone.setVisibility(View.GONE);
                    }).start();
        }
    }

    private void setQuickDropHover(boolean over) {
        if (quickDropZoneCard == null) return;
        quickDropZoneCard.setStrokeWidth(dp(over ? 3f : 2f));
        quickDropZoneCard.setCardBackgroundColor(over ? palette.accentSoft : palette.card);
        quickDropZoneCard.setAlpha(over ? 1f : 0.94f);
    }

    private boolean isOverQuickDropZone(float rawY) {
        View zone = quickDropZone;
        if (zone == null || zone.getVisibility() != View.VISIBLE) return false;
        int[] location = new int[2];
        zone.getLocationOnScreen(location);
        return rawY >= location[1] - dp(4f)
                && rawY <= location[1] + zone.getHeight() + dp(4f);
    }

    private void hideQuickAction(String action) {
        if (action == null) return;
        int pos = quickActive.indexOf(action);
        if (pos < 0) return;
        quickActive.remove(pos);
        persistQuick();
        rebuildQuickActive();
        rebuildQuickHidden();
        trace("quick.hide", "action=" + action + " from=" + pos);
    }

    private void persistQuick() {
        QuickActionsPrefs.save(ctx, quickActive);
        quickHidden.clear();
        quickHidden.addAll(QuickActionsModel.hidden(quickActive, QuickActionsPrefs.ACTIONS));
        notifyService();
        trace("quick_actions.change", "enabled=" + quickActive.size());
        updateQuickCount();
    }

    private void updateQuickCount() {
        if (quickCountView == null) return;
        quickCountView.setText(getString(R.string.variant_final_quick_count, quickActive.size(),
                QuickActionsPrefs.ACTIONS.length));
        refreshQuickPlacementPreview();
    }

    private void refreshQuickPlacementPreview() {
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

    private void rebuildQuickHidden() {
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

    private void openQuickPreview(String action) {
        if (engine == null || !engine.isOpen()) return;
        if (isFinishing() || isDestroyed()) return;
        if (activeSheet != null) {
            try {
                activeSheet.dismiss();
            } catch (Throwable ignored) {
            }
            activeSheet = null;
        }
        BottomSheetDialog dialog = null;
        try {
            dialog = QuickPreviewSheet.create(ctx, ui, palette, engine, themeChoices(),
                    this::displayThemeName, action);
            final BottomSheetDialog shown = dialog;
            shown.setOnDismissListener(d -> {
                if (activeSheet == shown) activeSheet = null;
                trace("quick.preview.close", "action=" + action);
            });
            activeSheet = shown;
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
            activeSheet = null;
            toast(getString(R.string.variant_final_quick_preview_error));
        }
    }
    @Override
    public void onRenderCleanup() {
        cleanupQuickDrag();
        super.onRenderCleanup();
        quickDropZone = null;
        quickDropZoneCard = null;
        quickActiveContainer = null;
        quickHiddenContainer = null;
        quickCountView = null;
        quickPlacementChips.clear();
        quickPlacementIcons.clear();
    }

    @Override
    public void onDestroy() {
        cleanupQuickDrag();
        dismissActiveSheet();
        super.onDestroy();
    }

    public QuickActionsController(SettingsHost host, SettingsDependencies deps, SettingsPalette palette,
            SettingsUiKit ui) {
        super(host, deps, palette, ui);
    }

    @Override
    public Screen[] screens() {
        return new Screen[]{Screen.QUICK};
    }

    @Override
    public LinearLayout build(Screen screen) {
        return buildQuick();
    }

    @Override
    public void onScreenReset() {
        resetQuickState();
    }
}
