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
import ru.betterkb.mobile.settings.ui.SettingsSection;
import ru.betterkb.mobile.settings.ui.SettingsUiKit;
import ru.betterkb.mobile.ui.UiDialogs;

/** Dictionary screen scaffold, search field, tabs/list widgets and empty state. */
public final class DictionaryListSection extends SettingsSection {
    DictSwipeLayout dictSwipeHost;
    FrameLayout dictContentHost;
    TabLayout dictTabs;
    RecyclerView dictRecycler;
    DictionaryAdapter dictAdapter;
    LinearLayout dictEmptyContainer;
    TextView dictEmptyText;
    MaterialButton dictEmptyAdd;
    MaterialButton dictForgetAllButton;
    TextView dictHeaderView;
    TextInputEditText dictSearchEdit;
    private final DictionaryTabsSection tabs;
    private DictionarySwipeSection swipe;
    private DictionaryWordsSection words;

    public DictionaryListSection(ru.betterkb.mobile.settings.ui.SettingsFeature owner,
            DictionaryTabsSection tabs) {
        super(owner);
        this.tabs = tabs;
    }

    void setSwipe(DictionarySwipeSection swipe) {
        this.swipe = swipe;
    }

    void setWords(DictionaryWordsSection words) {
        this.words = words;
    }

    CharSequence highlightWord(String word, String query, int baseColor, int accentColor) {
        return highlight(word, query, baseColor, accentColor);
    }

    void clearViews() {
        dictSwipeHost = null;
        dictContentHost = null;
        dictTabs = null;
        dictRecycler = null;
        dictAdapter = null;
        dictEmptyContainer = null;
        dictEmptyText = null;
        dictEmptyAdd = null;
        dictForgetAllButton = null;
        dictHeaderView = null;
        dictSearchEdit = null;
    }

    LinearLayout buildDictionary() {
        LinearLayout page = newPage();
        MaterialToolbar bar = ui.toolbar(getString(R.string.variant_final_dictionary_title),
                null, true, v -> goBack());
        setToolbar(bar);
        page.addView(bar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(64f)));

        LinearLayout body = ui.column();
        body.setPadding(dp(16f), dp(8f), dp(16f), dp(10f));
        LinearLayout.LayoutParams bodyLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        page.addView(body, bodyLp);

        LinearLayout searchRow = ui.row();
        searchRow.setGravity(Gravity.CENTER_VERTICAL);
        final TextInputLayout searchLayout = ui.input(
                getString(R.string.variant_final_dict_search_hint),
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS,
                EditorInfo.IME_ACTION_DONE, true);
        searchLayout.setStartIconDrawable(R.drawable.variant_final_ic_search);
        searchLayout.setStartIconTintList(ColorStateList.valueOf(palette.muted));
        ui.applyInputPadding(searchLayout, true, true);
        dictSearchEdit = (TextInputEditText) searchLayout.getEditText();
        searchRow.addView(searchLayout, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        MaterialButton addButton = ui.button(getString(R.string.variant_final_dict_add_button),
                SettingsUiKit.BUTTON_PRIMARY);
        addButton.setMinimumHeight(dp(48f));
        addButton.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        addButton.setPadding(dp(12f), dp(8f), dp(12f), dp(8f));
        LinearLayout.LayoutParams addLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(52f));
        addLp.leftMargin = dp(8f);
        searchRow.addView(addButton, addLp);
        body.addView(searchRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        if (dictSearchEdit != null) {
            dictSearchEdit.setText(tabs.dictQuery);
            if (!tabs.dictQuery.isEmpty()) dictSearchEdit.setSelection(dictSearchEdit.getText().length());
            dictSearchEdit.setOnEditorActionListener((v, actionId, event) -> {
                if (actionId == EditorInfo.IME_ACTION_DONE
                        || actionId == EditorInfo.IME_ACTION_SEARCH) {
                    words.submitDictionaryQuery();
                    hideKeyboard(dictSearchEdit);
                    return true;
                }
                return false;
            });
            dictSearchEdit.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
                @Override public void afterTextChanged(Editable s) {
                    tabs.dictQuery = s == null ? "" : s.toString();
                    tabs.scheduleDictFilter();
                }
            });
        }
        addButton.setOnClickListener(v -> {
            words.submitDictionaryQuery();
            hideKeyboard(dictSearchEdit);
        });

        dictTabs = new TabLayout(ctx);
        dictTabs.setTabMode(TabLayout.MODE_FIXED);
        dictTabs.setTabGravity(TabLayout.GRAVITY_FILL);
        dictTabs.setSelectedTabIndicatorColor(palette.accent);
        dictTabs.setTabTextColors(palette.muted, palette.ink);
        dictTabs.setBackgroundColor(Color.TRANSPARENT);
        dictTabs.setSelectedTabIndicatorHeight(dp(3f));
        dictTabs.setTabIndicatorFullWidth(true);
        for (int i = 0; i < 3; i++) {
            TabLayout.Tab tab = dictTabs.newTab();
            tab.setText("");
            dictTabs.addTab(tab, false);
        }
        dictTabs.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override public void onTabSelected(TabLayout.Tab tab) {
                if (tabs.tabsGuard > 0) return;
                tabs.onTabBarSelected(tab.getPosition());
            }
            @Override public void onTabUnselected(TabLayout.Tab tab) {}
            @Override public void onTabReselected(TabLayout.Tab tab) {}
        });
        LinearLayout.LayoutParams tabsLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tabsLp.topMargin = dp(4f);
        body.addView(dictTabs, tabsLp);

        dictForgetAllButton = ui.button(getString(R.string.variant_final_dict_forget_all),
                SettingsUiKit.BUTTON_OUTLINED);
        dictForgetAllButton.setMinimumHeight(dp(42f));
        dictForgetAllButton.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        dictForgetAllButton.setOnClickListener(v -> words.confirmForgetAllLearned());
        LinearLayout.LayoutParams forgetLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(42f));
        forgetLp.topMargin = dp(4f);
        body.addView(dictForgetAllButton, forgetLp);

        dictHeaderView = ui.body("", 12f, palette.muted);
        LinearLayout.LayoutParams headLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        headLp.topMargin = dp(6f);
        headLp.bottomMargin = dp(4f);
        body.addView(dictHeaderView, headLp);

        dictSwipeHost = new DictSwipeLayout(ctx, new DictSwipeLayout.Listener() {
            @Override public void onDragStart() { if (swipe != null) swipe.beginDictDrag(); }
            @Override public void onDrag(float dx) { if (swipe != null) swipe.updateDictDrag(dx); }
            @Override public void onDragEnd(float dx) { if (swipe != null) swipe.finishDictDrag(dx); }
            @Override public void onDragCancel() { if (swipe != null) swipe.cancelDictDrag(); }
        });
        dictSwipeHost.setBackground(ui.roundedStroke(palette.card, palette.line, 1f, 18f));
        dictSwipeHost.setClipToOutline(true);
        dictSwipeHost.setOutlineProvider(android.view.ViewOutlineProvider.BACKGROUND);
        dictSwipeHost.setClipChildren(true);
        dictContentHost = new FrameLayout(ctx);
        dictRecycler = new RecyclerView(ctx);
        dictRecycler.setLayoutManager(new LinearLayoutManager(ctx));
        dictRecycler.setHasFixedSize(true);
        dictRecycler.setItemAnimator(null);
        dictRecycler.setItemViewCacheSize(16);
        dictRecycler.setClipToPadding(false);
        dictRecycler.setPadding(0, dp(2f), 0, dp(2f));
        dictAdapter = new DictionaryAdapter(ui, palette, new DictionaryAdapter.Host() {
            @Override public List<String> visibleItems() { return tabs.dictItems; }
            @Override public int tab() { return tabs.dictTab; }
            @Override public CharSequence highlight(String word, String query, int baseColor,
                    int accentColor) {
                return highlightWord(word, query, baseColor, accentColor);
            }
            @Override public void onBlock(String word) { words.blockDictionaryWord(word); }
            @Override public void onUnblock(String word) { words.unblockDictionaryWord(word); }
            @Override public void onForget(String word) { words.forgetDictionaryWord(word); }
        });
        dictRecycler.setAdapter(dictAdapter);
        dictContentHost.addView(dictRecycler, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        dictEmptyContainer = ui.column();
        dictEmptyContainer.setGravity(Gravity.CENTER);
        dictEmptyContainer.setPadding(dp(24f), dp(18f), dp(24f), dp(18f));
        dictEmptyText = ui.body("", 13f, palette.muted);
        dictEmptyText.setGravity(Gravity.CENTER);
        dictEmptyContainer.addView(dictEmptyText);
        dictEmptyAdd = ui.button("", SettingsUiKit.BUTTON_TONAL);
        dictEmptyAdd.setMinimumHeight(dp(42f));
        dictEmptyAdd.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        dictEmptyAdd.setOnClickListener(v -> words.submitDictionaryQuery());
        LinearLayout.LayoutParams emptyAddLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(42f));
        emptyAddLp.topMargin = dp(10f);
        dictEmptyContainer.addView(dictEmptyAdd, emptyAddLp);
        dictEmptyContainer.setVisibility(View.GONE);
        dictContentHost.addView(dictEmptyContainer, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER));
        dictSwipeHost.addView(dictContentHost, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        LinearLayout.LayoutParams listLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        body.addView(dictSwipeHost, listLp);

        MaterialButton transfer = ui.button(getString(R.string.variant_final_dict_open_full),
                SettingsUiKit.BUTTON_OUTLINED);
        transfer.setMinimumHeight(dp(46f));
        transfer.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        transfer.setOnClickListener(v -> {
            trace("dictionary.open_full", "");
            UiDialogs.showDictionary(ctx, null);
        });
        LinearLayout.LayoutParams transferLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(46f));
        transferLp.topMargin = dp(8f);
        body.addView(transfer, transferLp);

        MaterialButton privatePack = ui.button(
                getString(R.string.variant_final_private_pack_open),
                SettingsUiKit.BUTTON_OUTLINED);
        privatePack.setMinimumHeight(dp(46f));
        privatePack.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        privatePack.setOnClickListener(v -> {
            trace("dictionary.open_private_pack", "");
            navigate(Screen.PRIVATE_PACK, null);
        });
        LinearLayout.LayoutParams privatePackLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(46f));
        privatePackLp.topMargin = dp(8f);
        body.addView(privatePack, privatePackLp);

        tabs.refreshDictionaryTabs();
        if (dictTabs != null) {
            tabs.tabsGuard++;
            TabLayout.Tab tab = dictTabs.getTabAt(Math.max(0, Math.min(2, tabs.dictTab)));
            if (tab != null) tab.select();
            tabs.tabsGuard--;
        }
        tabs.dictLowerDirty = true;
        final int restorePos = tabs.dictScrollPosition;
        dictRecycler.post(() -> {
            if (dictRecycler == null) return;
            tabs.refreshDictionaryAdapter(false);
            if (dictRecycler != null
                    && dictRecycler.getLayoutManager() instanceof LinearLayoutManager
                    && restorePos > 0 && tabs.dictItems.size() > restorePos) {
                ((LinearLayoutManager) dictRecycler.getLayoutManager())
                        .scrollToPositionWithOffset(restorePos, 0);
            }
        });
        return page;
    }
}
