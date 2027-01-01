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

/** Drag reorder overlay, drop-zone hide target and reorder persistence wiring. */
public final class QuickDragSection extends SettingsSection {
    private final QuickListsSection lists;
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

    public QuickDragSection(ru.betterkb.mobile.settings.ui.SettingsFeature owner,
            QuickListsSection lists) {
        super(owner);
        this.lists = lists;
    }

    void buildDropZone(LinearLayout page) {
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
    }

    void destroy() {
        cleanupQuickDrag();
        quickDropZone = null;
        quickDropZoneCard = null;
    }

    void cleanupQuickDrag() {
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

    void setQuickDropZoneVisible(boolean show) {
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

    void setQuickDropHover(boolean over) {
        if (quickDropZoneCard == null) return;
        quickDropZoneCard.setStrokeWidth(dp(over ? 3f : 2f));
        quickDropZoneCard.setCardBackgroundColor(over ? palette.accentSoft : palette.card);
        quickDropZoneCard.setAlpha(over ? 1f : 0.94f);
    }

    boolean isOverQuickDropZone(float rawY) {
        View zone = quickDropZone;
        if (zone == null || zone.getVisibility() != View.VISIBLE) return false;
        int[] location = new int[2];
        zone.getLocationOnScreen(location);
        return rawY >= location[1] - dp(4f)
                && rawY <= location[1] + zone.getHeight() + dp(4f);
    }

    void beginQuickDrag(MaterialCardView source, String action, int index, float rawY) {
        if (root == null || source == null || action == null) return;
        cleanupQuickDrag();
        quickDraggingAction = action;
        quickDragFromIndex = index;
        quickDragTargetIndex = index;
        quickDragStartRawY = rawY;
        quickDragOriginalCard = source;
        source.setAlpha(0.18f);
        MaterialCardView overlay = lists.createQuickActiveRow(action, index, false);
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

    void updateQuickDrag(float rawY) {
        if (quickDragOverlay == null) return;
        quickDragOverlay.setTranslationY(rawY - quickDragStartRawY);
        boolean over = isOverQuickDropZone(rawY);
        if (over != quickDropHover) {
            quickDropHover = over;
            setQuickDropHover(over);
        }
        if (lists.quickActiveContainer != null && !lists.quickActive.isEmpty()) {
            int count = lists.quickActive.size();
            int gap = count;
            for (int i = 0; i < lists.quickActiveContainer.getChildCount() && i < count; i++) {
                View child = lists.quickActiveContainer.getChildAt(i);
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

    void finishQuickDrag(float rawY, boolean commit) {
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
            int pos = lists.quickActive.indexOf(action);
            if (pos < 0) return;
            lists.quickActive.remove(pos);
            lists.persistQuick();
            lists.rebuildQuickActive();
            lists.rebuildQuickHidden();
            trace("quick.drag_hide", "action=" + action + " from=" + pos + " mode=drop_zone");
            return;
        }
        if (target >= 0 && target != from && target < lists.quickActive.size()) {
            List<String> moved = QuickActionsModel.move(lists.quickActive, from, target);
            lists.quickActive.clear();
            lists.quickActive.addAll(moved);
            lists.persistQuick();
            lists.rebuildQuickActive();
            trace("quick.drag_reorder", "action=" + action + " from=" + from + " to=" + target);
        }
    }
}
