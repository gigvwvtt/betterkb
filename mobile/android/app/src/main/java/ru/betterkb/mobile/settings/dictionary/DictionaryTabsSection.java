package ru.betterkb.mobile.settings.dictionary;

import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.view.inputmethod.EditorInfo;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.widget.NestedScrollView;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.tabs.TabLayout;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.ArrayList;
import java.util.List;

import ru.betterkb.mobile.R;
import ru.betterkb.mobile.settings.core.Screen;
import ru.betterkb.mobile.settings.ui.DictSwipeLayout;
import ru.betterkb.mobile.settings.ui.SettingsSection;
import ru.betterkb.mobile.settings.ui.SettingsUiKit;
import ru.betterkb.mobile.ui.UiDialogs;

/** Dictionary tab model, query/cache state, filtered list binding and focus refresh. */
public final class DictionaryTabsSection extends SettingsSection {
    private DictionaryListSection list;
    private DictionarySwipeSection swipe;
    String dictQuery = "";
    int dictTab = 0;
    int dictScrollPosition = 0;
    final List<String> dictItems = new ArrayList<>();
    final List<String> dictLower = new ArrayList<>();
    int dictLowerTab = -1;
    int dictLowerSize = -1;
    boolean dictLowerDirty = true;
    String dictSizeSignature = "";
    int tabsGuard = 0;
    boolean dictFilterPending;
    private final Runnable dictFilterRunnable = new Runnable() {
        @Override public void run() {
            dictFilterPending = false;
            if (list.dictAdapter != null) refreshDictionaryAdapter(true);
        }
    };

    public DictionaryTabsSection(ru.betterkb.mobile.settings.ui.SettingsFeature owner) {
        super(owner);
    }

    void setList(DictionaryListSection list) {
        this.list = list;
    }

    void setSwipe(DictionarySwipeSection swipe) {
        this.swipe = swipe;
    }

    void animateDictContent(int direction) {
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

    void refreshDictionaryTabs() {
        if (list.dictTabs == null || engine == null) return;
        int[] counts = dictionaryCounts();
        int[] labels = {R.string.variant_final_dict_tab_user,
                R.string.variant_final_dict_tab_blocked,
                R.string.variant_final_dict_tab_learned};
        for (int i = 0; i < 3; i++) {
            TabLayout.Tab tab = list.dictTabs.getTabAt(i);
            if (tab != null) tab.setText(getString(labels[i], counts[i]));
        }
        if (list.dictForgetAllButton != null) {
            list.dictForgetAllButton.setVisibility(dictTab == 2 && counts[2] > 0
                    ? View.VISIBLE : View.GONE);
        }
    }

    int[] dictionaryCounts() {
        if (engine == null) return new int[]{0, 0, 0};
        return new int[]{engine.userWords().size(), engine.blockedWords().size(),
                engine.learnedWords().size()};
    }

    String dictSourceSignature() {
        int[] counts = dictionaryCounts();
        return counts[0] + "/" + counts[1] + "/" + counts[2];
    }

    void scheduleDictFilter() {
        if (dictFilterPending && list.dictRecycler != null) {
            list.dictRecycler.removeCallbacks(dictFilterRunnable);
        }
        dictFilterPending = true;
        if (list.dictRecycler != null) {
            list.dictRecycler.postDelayed(dictFilterRunnable, 120L);
        } else {
            dictFilterPending = false;
            refreshDictionaryAdapter(true);
        }
    }

    void selectDictTab(int index) {
        int target = Math.max(0, Math.min(2, index));
        int dir = target > dictTab ? 1 : (target < dictTab ? -1 : 0);
        int from = dictTab;
        dictTab = target;
        trace("dictionary.tab", "tab=" + target + " from=" + from
                + " direction=" + dir + " source=action");
        if (list.dictTabs != null) {
            tabsGuard++;
            TabLayout.Tab tab = list.dictTabs.getTabAt(dictTab);
            if (tab != null) tab.select();
            tabsGuard--;
        }
        refreshDictionaryTabs();
        swipe.animateContent(dir);
        refreshDictionaryAdapter(true);
    }

    void selectDictTabInternal(int index, int direction) {
        int from = dictTab;
        dictTab = Math.max(0, Math.min(2, index));
        trace("dictionary.tab", "tab=" + dictTab + " from=" + from
                + " direction=" + direction + " source=internal");
        if (list.dictTabs != null) {
            tabsGuard++;
            TabLayout.Tab tab = list.dictTabs.getTabAt(dictTab);
            if (tab != null) tab.select();
            tabsGuard--;
        }
        refreshDictionaryTabs();
        swipe.animateContent(direction);
        refreshDictionaryAdapter(true);
    }

    void refreshDictionaryAdapter(boolean scrollTop) {
        if (list.dictAdapter == null || engine == null) return;
        long started = telemetry.startNanos();
        List<String> source;
        int headerRes;
        int emptyRes;
        switch (dictTab) {
            case 1:
                source = engine.blockedWords();
                headerRes = R.string.variant_final_dict_blocked_header;
                emptyRes = R.string.variant_final_dict_empty_blocked;
                break;
            case 2:
                source = engine.learnedWords();
                headerRes = R.string.variant_final_dict_learned_header;
                emptyRes = R.string.variant_final_dict_empty_learned;
                break;
            case 0:
            default:
                source = engine.userWords();
                headerRes = R.string.variant_final_dict_user_header;
                emptyRes = R.string.variant_final_dict_empty_user;
                break;
        }
        String query = DictionaryModel.normalize(dictQuery);
        List<String> lower = null;
        boolean lowerCached = false;
        if (!query.isEmpty()) {
            if (dictLowerDirty || dictLowerTab != dictTab || dictLowerSize != source.size()) {
                DictionaryModel.fillLower(source, dictLower);
                dictLowerTab = dictTab;
                dictLowerSize = source.size();
                dictLowerDirty = false;
            } else {
                lowerCached = true;
            }
            lower = dictLower;
        }
        DictionaryModel.filterInto(source, lower, query, list.dictItems);
        telemetry.timed("dictionary.filter", "tab=" + dictTab
                + " query_len=" + query.length() + " shown=" + list.dictItems.size()
                + " total=" + source.size() + " lower_cached=" + lowerCached
                + " scroll_top=" + scrollTop, started);
        dictSizeSignature = dictSourceSignature();
        list.dictAdapter.setQuery(query);
        list.dictAdapter.notifyDataSetChanged();
        if (list.dictHeaderView != null) {
            list.dictHeaderView.setText(query.isEmpty()
                    ? getString(headerRes, source.size())
                    : getString(R.string.variant_final_dict_filtered_header,
                    list.dictItems.size(), source.size()));
        }
        if (list.dictForgetAllButton != null) {
            list.dictForgetAllButton.setVisibility(dictTab == 2 && !source.isEmpty()
                    ? View.VISIBLE : View.GONE);
        }
        if (list.dictRecycler != null && scrollTop) list.dictRecycler.scrollToPosition(0);
        if (list.dictEmptyContainer != null) {
            boolean empty = list.dictItems.isEmpty();
            list.dictEmptyContainer.setVisibility(empty ? View.VISIBLE : View.GONE);
            if (empty) {
                list.dictEmptyText.setText(query.isEmpty() ? getString(emptyRes)
                        : getString(R.string.variant_final_dict_empty_filtered));
                boolean canAdd = !query.isEmpty() && dictTab != 1;
                list.dictEmptyAdd.setVisibility(canAdd ? View.VISIBLE : View.GONE);
                if (canAdd) {
                    list.dictEmptyAdd.setText(getString(
                            R.string.variant_final_dict_empty_filtered_action, query));
                }
            }
        }
    }

    public void onWindowFocus() {
        if (!engine.isOpen() || currentScreen() != Screen.DICTIONARY || list.dictAdapter == null) return;
        String signature = dictSourceSignature();
        if (!signature.equals(dictSizeSignature)) {
            trace("dictionary.focus_refresh", "signature=" + signature);
            refreshDictionaryTabs();
            refreshDictionaryAdapter(false);
        }
    }

    public void restoreState(Bundle state) {
        if (state == null) return;
        dictTab = state.getInt(STATE_DICT_TAB, 0);
        dictQuery = state.getString(STATE_DICT_QUERY, "");
    }

    public void saveState(Bundle out) {
        out.putInt(STATE_DICT_TAB, dictTab);
        out.putString(STATE_DICT_QUERY, dictQuery);
    }
    void onTabBarSelected(int pos) {
        int dir = pos > dictTab ? 1 : (pos < dictTab ? -1 : 0);
        int from = dictTab;
        dictTab = pos;
        trace("dictionary.tab", "tab=" + pos + " from=" + from
                + " direction=" + dir + " source=tab_bar");
        swipe.animateContent(dir);
        refreshDictionaryAdapter(true);
    }

    void onDestroy() {
        if (list != null && list.dictRecycler != null) {
            list.dictRecycler.removeCallbacks(dictFilterRunnable);
        }
    }

    void cleanup() {
        if (list.dictRecycler != null) list.dictRecycler.removeCallbacks(dictFilterRunnable);
        dictFilterPending = false;
        dictItems.clear();
        dictLower.clear();
        dictLowerTab = -1;
        dictLowerSize = -1;
        dictLowerDirty = true;
        dictSizeSignature = "";
    }

}
