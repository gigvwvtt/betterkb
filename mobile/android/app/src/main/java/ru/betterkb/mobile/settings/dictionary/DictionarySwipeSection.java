package ru.betterkb.mobile.settings.dictionary;

import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;

import com.google.android.material.tabs.TabLayout;

import ru.betterkb.mobile.R;
import ru.betterkb.mobile.settings.core.Screen;
import ru.betterkb.mobile.settings.ui.SettingsSection;

/** Horizontal tab swipe gesture and content slide animation for the dictionary list. */
public final class DictionarySwipeSection extends SettingsSection {
    private final DictionaryListSection list;
    private final DictionaryTabsSection tabs;
    private int dictDragStartTab;
    private float dictDragWidth;
    private boolean dictDragging;

    public DictionarySwipeSection(ru.betterkb.mobile.settings.ui.SettingsFeature owner,
            DictionaryListSection list, DictionaryTabsSection tabs) {
        super(owner);
        this.list = list;
        this.tabs = tabs;
    }

    void cancel() {
        dictDragging = false;
        if (list.dictContentHost != null) list.dictContentHost.animate().cancel();
    }

    void beginDictDrag() {
        if (list.dictContentHost == null) return;
        dictDragging = true;
        dictDragStartTab = tabs.dictTab;
        dictDragWidth = Math.max(1f, list.dictSwipeHost != null
                ? list.dictSwipeHost.getWidth() : dp(240f));
        list.dictContentHost.animate().cancel();
    }

    void updateDictDrag(float dx) {
        if (list.dictContentHost == null || !dictDragging) return;
        float width = Math.max(1f, dictDragWidth);
        if ((dictDragStartTab == 0 && dx > 0) || (dictDragStartTab == 2 && dx < 0)) {
            dx *= 0.28f;
        }
        dx = Math.max(-width, Math.min(width, dx));
        list.dictContentHost.setTranslationX(dx);
        list.dictContentHost.setAlpha(1f - Math.min(0.32f, Math.abs(dx) / width * 0.38f));
        if (list.dictTabs != null) {
            float position = dictDragStartTab - dx / width;
            position = Math.max(0f, Math.min(2f, position));
            int index = (int) Math.floor(position);
            float offset = position - index;
            if (index >= 2) {
                index = 2;
                offset = 0f;
            }
            list.dictTabs.setScrollPosition(index, offset, false);
        }
    }

    void finishDictDrag(float dx) {
        if (list.dictContentHost == null) {
            dictDragging = false;
            return;
        }
        dictDragging = false;
        float width = Math.max(1f, dictDragWidth);
        float effective = dx;
        if ((dictDragStartTab == 0 && effective > 0)
                || (dictDragStartTab == 2 && effective < 0)) {
            effective *= 0.28f;
        }
        float threshold = Math.max(dp(SWIPE_TAB_DP), width * 0.22f);
        int direction = effective < 0 ? 1 : (effective > 0 ? -1 : 0);
        int target = dictDragStartTab + direction;
        final FrameLayout host = list.dictContentHost;
        if (Math.abs(effective) >= threshold && direction != 0 && target >= 0 && target <= 2) {
            final int targetTab = target;
            final int dragDirection = direction;
            final int startTab = dictDragStartTab;
            host.animate().cancel();
            host.animate().translationX(-dragDirection * width * 0.34f).alpha(0.35f)
                    .setDuration(130L)
                    .setInterpolator(new DecelerateInterpolator())
                    .withEndAction(() -> {
                        if (list.dictContentHost != host) return;
                        tabs.selectDictTab(targetTab);
                        if (list.dictContentHost != host) return;
                        host.animate().cancel();
                        float enter = dragDirection * Math.min(dp(72f), width * 0.22f);
                        host.setTranslationX(enter);
                        host.setAlpha(0.65f);
                        host.animate().translationX(0f).alpha(1f)
                                .setDuration(ANIM_PAGE_MS)
                                .setInterpolator(new DecelerateInterpolator())
                                .start();
                        trace("dictionary.swipe", "from=" + startTab + " to=" + targetTab
                                + " dir=" + dragDirection);
                    }).start();
        } else {
            if (list.dictTabs != null) list.dictTabs.setScrollPosition(dictDragStartTab, 0f, false);
            host.animate().cancel();
            host.animate().translationX(0f).alpha(1f)
                    .setDuration(ANIM_FAST_MS)
                    .setInterpolator(new DecelerateInterpolator())
                    .start();
        }
    }

    void cancelDictDrag() {
        dictDragging = false;
        if (list.dictContentHost == null) return;
        if (list.dictTabs != null) list.dictTabs.setScrollPosition(dictDragStartTab, 0f, false);
        list.dictContentHost.animate().cancel();
        list.dictContentHost.animate().translationX(0f).alpha(1f)
                .setDuration(ANIM_FAST_MS)
                .setInterpolator(new DecelerateInterpolator())
                .start();
    }

    void animateContent(int direction) {
        if (list.dictContentHost == null) return;
        float width = list.dictSwipeHost != null ? list.dictSwipeHost.getWidth() : dp(320f);
        float offset = direction == 0 ? 0f
                : (direction > 0 ? 1f : -1f) * Math.min(dp(96f), Math.max(dp(24f), width * 0.24f));
        list.dictContentHost.animate().cancel();
        list.dictContentHost.setTranslationX(offset);
        list.dictContentHost.setAlpha(0.55f);
        list.dictContentHost.animate().translationX(0f).alpha(1f)
                .setDuration(ANIM_FAST_MS)
                .setInterpolator(new DecelerateInterpolator())
                .start();
    }
}
