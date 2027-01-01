package ru.betterkb.mobile.settings.home;

import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.widget.NestedScrollView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.textfield.TextInputLayout;

import java.util.List;

import ru.betterkb.mobile.BuildConfig;
import ru.betterkb.mobile.R;
import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.settings.HapticSettings;
import ru.betterkb.mobile.settings.QuickActionsPrefs;
import ru.betterkb.mobile.settings.core.Screen;
import ru.betterkb.mobile.settings.ui.MiniKeyboardPreview;
import ru.betterkb.mobile.settings.theme.SettingsPalette;
import ru.betterkb.mobile.settings.ui.SettingsSection;
import ru.betterkb.mobile.settings.ui.SettingsUiKit;
import ru.betterkb.mobile.theme.ThemeResolver;
import ru.betterkb.mobile.theme.ThemeRoles;
import ru.betterkb.mobile.ui.KeySurfaceStyle;
import ru.betterkb.mobile.ui.KeyboardSize;

/** Search index, filtering and result list for the home screen. */
public final class HomeSearchSection extends SettingsSection {
    private String homeSearchQuery = "";
    private boolean homeShowingResults;
    private int homeNormalScrollY;
    private SettingsSearchIndex searchIndex;
    private Runnable onSearchChanged;

    public HomeSearchSection(ru.betterkb.mobile.settings.ui.SettingsFeature owner) {
        super(owner);
    }

    public EditText buildSearchField(LinearLayout page) {
        final TextInputLayout searchLayout = ui.input(
                getString(R.string.variant_final_search_hint), InputType.TYPE_CLASS_TEXT,
                android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH, true);
        searchLayout.setStartIconDrawable(R.drawable.variant_final_ic_search);
        searchLayout.setStartIconTintList(android.content.res.ColorStateList.valueOf(palette.muted));
        ui.applyInputPadding(searchLayout, true, true);
        LinearLayout.LayoutParams searchLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        searchLp.leftMargin = dp(16f);
        searchLp.rightMargin = dp(16f);
        searchLp.topMargin = dp(2f);
        searchLp.bottomMargin = dp(8f);
        page.addView(searchLayout, searchLp);
        final EditText search = searchLayout.getEditText();
        if (search != null) {
            search.setText(homeSearchQuery);
            if (!homeSearchQuery.isEmpty()) search.setSelection(search.getText().length());
            search.setOnEditorActionListener((v, actionId, event) -> {
                if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH) {
                    List<SearchEntry> results = findSearchResults(homeSearchQuery);
                    if (!results.isEmpty()) openSearchEntry(results.get(0));
                    hideKeyboard(search);
                    return true;
                }
                return false;
            });
        }
        return search;
    }

    public void bindSearch(final EditText search, final NestedScrollView scroll,
            final LinearLayout normalContainer, final LinearLayout resultsContainer) {
        onSearchChanged = () -> {
            String q = homeSearchQuery == null ? "" : homeSearchQuery.trim();
            if (q.isEmpty()) {
                boolean wasResults = homeShowingResults;
                homeShowingResults = false;
                normalContainer.setVisibility(View.VISIBLE);
                resultsContainer.setVisibility(View.GONE);
                resultsContainer.removeAllViews();
                if (wasResults) {
                    normalContainer.setAlpha(0f);
                    normalContainer.animate().alpha(1f)
                            .setDuration(ANIM_FAST_MS).start();
                    scroll.post(() -> scroll.scrollTo(0, homeNormalScrollY));
                }
            } else {
                if (!homeShowingResults) {
                    homeNormalScrollY = scroll.getScrollY();
                    homeShowingResults = true;
                    scroll.scrollTo(0, 0);
                }
                normalContainer.setVisibility(View.GONE);
                resultsContainer.setVisibility(View.VISIBLE);
                populateHomeResults(resultsContainer, q);
                resultsContainer.setAlpha(0.55f);
                resultsContainer.setTranslationY(dp(6f));
                resultsContainer.animate().alpha(1f).translationY(0f)
                        .setDuration(ANIM_FAST_MS).start();
            }
        };
        if (search != null) {
            search.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
                @Override public void afterTextChanged(Editable s) {
                    homeSearchQuery = s == null ? "" : s.toString();
                    if (onSearchChanged != null) onSearchChanged.run();
                }
            });
        }
        homeShowingResults = false;
        if (onSearchChanged != null) onSearchChanged.run();
    }

    public void resetResults() {
        homeShowingResults = false;
    }

    private void populateHomeResults(LinearLayout container, String query) {
        container.removeAllViews();
        List<SearchEntry> results = findSearchResults(query);
        trace("home.search", "query_len=" + (query == null ? 0 : query.trim().length())
                + " results=" + results.size() + " shown=" + Math.min(results.size(), 24));
        TextView header = ui.heading(getString(R.string.variant_final_search_found, results.size()),
                14f, palette.ink);
        LinearLayout.LayoutParams headerLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        headerLp.topMargin = dp(6f);
        headerLp.bottomMargin = dp(8f);
        container.addView(header, headerLp);
        if (results.isEmpty()) {
            MaterialCardView empty = ui.card(palette.cardSoft, palette.line, 18f);
            LinearLayout col = ui.column();
            col.setPadding(dp(16f), dp(18f), dp(16f), dp(18f));
            col.addView(ui.heading(getString(R.string.variant_final_search_empty_title), 16f,
                    palette.ink));
            TextView body = ui.body(getString(R.string.variant_final_search_empty_body), 13f,
                    palette.muted);
            LinearLayout.LayoutParams bodyLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            bodyLp.topMargin = dp(4f);
            col.addView(body, bodyLp);
            empty.addView(col, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            addCard(container, empty, 0f);
            return;
        }
        MaterialCardView card = ui.card();
        LinearLayout list = ui.column();
        list.setPadding(0, dp(4f), 0, dp(4f));
        int count = 0;
        for (SearchEntry entry : results) {
            if (count++ >= 24) break;
            if (count > 1) ui.addDivider(list, 16f);
            LinearLayout row = ui.row();
            row.setMinimumHeight(dp(64f));
            row.setPadding(dp(14f), dp(10f), dp(12f), dp(10f));
            row.setBackground(ui.rowRipple());
            row.setClickable(true);
            row.setFocusable(true);
            LinearLayout texts = ui.column();
            texts.setLayoutParams(new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView title = ui.heading(highlight(entry.title, query, palette.ink,
                    palette.accentText), 14.5f, palette.ink);
            texts.addView(title);
            texts.addView(ui.body(entry.subtitle, 12f, palette.muted));
            row.addView(texts);
            row.addView(iconView(R.drawable.variant_final_ic_chevron, 20, palette.muted));
            row.setOnClickListener(v -> openSearchEntry(entry));
            list.addView(row);
        }
        card.addView(list, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(container, card, 0f);
    }

    private void openSearchEntry(SearchEntry entry) {
        trace("home.search.open", "screen=" + (entry.screen == null ? "-" : entry.screen.name())
                + " anchor=" + (entry.anchor == null ? "-" : entry.anchor));
        hideKeyboard(null);
        navigate(entry.screen, entry.anchor, true);
    }

    private List<SearchEntry> findSearchResults(String query) {
        if (searchIndex == null) {
            searchIndex = new SettingsSearchIndex(ctx::getString, BuildConfig.DEBUG);
        }
        return searchIndex.search(query);
    }

    private List<SearchEntry> allSearchEntries() {
        if (searchIndex == null) {
            searchIndex = new SettingsSearchIndex(ctx::getString, BuildConfig.DEBUG);
        }
        return searchIndex.all();
    }
}
