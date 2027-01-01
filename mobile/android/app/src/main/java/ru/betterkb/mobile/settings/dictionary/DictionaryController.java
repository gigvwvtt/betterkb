package ru.betterkb.mobile.settings.dictionary;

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

/** Settings feature controller for DictionaryController. */
public final class DictionaryController extends SettingsFeature {
    private DictSwipeLayout dictSwipeHost;

    private FrameLayout dictContentHost;

    private int dictDragStartTab;

    private float dictDragWidth;

    private boolean dictDragging;

    private int dictScrollPosition = 0;

    private String dictQuery = "";

    private int dictTab = 0;

    private TabLayout dictTabs;

    private RecyclerView dictRecycler;

    private DictionaryAdapter dictAdapter;

    private LinearLayout dictEmptyContainer;

    private TextView dictEmptyText;

    private MaterialButton dictEmptyAdd;

    private MaterialButton dictForgetAllButton;

    private TextView dictHeaderView;

    private TextInputEditText dictSearchEdit;

    private final List<String> dictItems = new ArrayList<>();

    private final List<String> dictLower = new ArrayList<>();

    private int dictLowerTab = -1;

    private int dictLowerSize = -1;

    private boolean dictLowerDirty = true;

    private String dictSizeSignature = "";

    private int dictTabsGuard = 0;

    private boolean dictFilterPending;

    private final Runnable dictFilterRunnable = new Runnable() {
        @Override public void run() {
            dictFilterPending = false;
            if (dictAdapter != null) refreshDictionaryAdapter(true);
        }
    };

    private final class DictSwipeLayout extends FrameLayout {
        private float downX;
        private float downY;
        private boolean tracking;
        private int pointerId = -1;

        DictSwipeLayout(Context context) {
            super(context);
        }

        @Override
        public boolean onInterceptTouchEvent(MotionEvent e) {
            int action = e.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                downX = e.getX();
                downY = e.getY();
                tracking = true;
                pointerId = e.getPointerId(0);
                return false;
            }
            if (action == MotionEvent.ACTION_MOVE && tracking) {
                int idx = e.findPointerIndex(pointerId);
                if (idx < 0) return false;
                float dx = e.getX(idx) - downX;
                float dy = e.getY(idx) - downY;
                if (Math.abs(dx) > dp(8f) && Math.abs(dx) > Math.abs(dy) * 1.2f) {
                    tracking = false;
                    beginDictDrag();
                    if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                    updateDictDrag(dx);
                    return true;
                }
                if (Math.abs(dy) > dp(8f) && Math.abs(dy) > Math.abs(dx) * 1.2f) tracking = false;
                return false;
            }
            if (action == MotionEvent.ACTION_CANCEL) tracking = false;
            return false;
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            if (!dictDragging) return false;
            int action = e.getActionMasked();
            if (action == MotionEvent.ACTION_MOVE) {
                int idx = e.findPointerIndex(pointerId);
                if (idx >= 0) updateDictDrag(e.getX(idx) - downX);
                return true;
            }
            if (action == MotionEvent.ACTION_UP) {
                int idx = e.findPointerIndex(pointerId);
                float dx = idx >= 0 ? e.getX(idx) - downX : e.getX() - downX;
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
                finishDictDrag(dx);
                return true;
            }
            if (action == MotionEvent.ACTION_CANCEL) {
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
                cancelDictDrag();
                return true;
            }
            return true;
        }
    }

    private final class DictionaryAdapter extends RecyclerView.Adapter<DictHolder> {
        private final String subBlocked = getString(R.string.variant_final_dict_row_blocked);
        private final String subLearned = getString(R.string.variant_final_dict_row_learned);
        private final String subOwn = getString(R.string.variant_final_dict_row_own);
        private final String blockLabel = getString(R.string.variant_final_dict_action_block);
        private final String unblockLabel = getString(R.string.variant_final_dict_action_unblock);
        private final String forgetLabel = getString(R.string.variant_final_dict_action_forget);
        private String query = "";

        void setQuery(String value) {
            query = value == null ? "" : value;
        }

        @NonNull
        @Override
        public DictHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            LinearLayout wrapper = ui.column();
            wrapper.setLayoutParams(new RecyclerView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(65f)));
            LinearLayout row = ui.row();
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(12f), dp(6f), dp(8f), dp(6f));
            row.setBackground(ui.rowRipple());
            LinearLayout texts = ui.column();
            texts.setLayoutParams(new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView title = ui.heading("", 14.5f, palette.ink);
            title.setSingleLine(true);
            title.setEllipsize(android.text.TextUtils.TruncateAt.END);
            TextView sub = ui.body("", 11.5f, palette.muted);
            sub.setSingleLine(true);
            sub.setEllipsize(android.text.TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            subLp.topMargin = dp(1f);
            texts.addView(title);
            texts.addView(sub, subLp);
            row.addView(texts);
            TextView block = dictAction(blockLabel, palette.ink);
            row.addView(block);
            TextView forget = dictAction(forgetLabel, palette.warn);
            row.addView(forget);
            wrapper.addView(row, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(64f)));
            View divider = ui.divider();
            LinearLayout.LayoutParams divLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(1f));
            divLp.leftMargin = dp(12f);
            wrapper.addView(divider, divLp);
            DictHolder holder = new DictHolder(wrapper, row, title, sub, block, forget, divider);
            block.setOnClickListener(v -> {
                String word = holder.word;
                if (word == null || word.isEmpty()) return;
                if (dictTab == 1) unblockDictionaryWord(word);
                else blockDictionaryWord(word);
            });
            forget.setOnClickListener(v -> {
                String word = holder.word;
                if (word == null || word.isEmpty()) return;
                forgetDictionaryWord(word);
            });
            return holder;
        }

        @Override
        public void onBindViewHolder(@NonNull DictHolder holder, int position) {
            final String word = dictItems.get(position);
            holder.word = word;
            holder.title.setText(query.isEmpty() ? word
                    : highlight(word, query, palette.ink, palette.accentText));
            String subText = dictTab == 1 ? subBlocked : (dictTab == 2 ? subLearned : subOwn);
            holder.sub.setText(subText);
            if (dictTab == 1) {
                holder.block.setVisibility(View.VISIBLE);
                holder.block.setText(unblockLabel);
                holder.block.setContentDescription(unblockLabel + " " + word);
                holder.forget.setVisibility(View.GONE);
            } else {
                holder.block.setVisibility(View.VISIBLE);
                holder.block.setText(blockLabel);
                holder.block.setContentDescription(blockLabel + " " + word);
                holder.forget.setVisibility(View.VISIBLE);
                holder.forget.setContentDescription(forgetLabel + " " + word);
            }
            holder.divider.setVisibility(position < getItemCount() - 1
                    ? View.VISIBLE : View.GONE);
            holder.row.setContentDescription(word + ", " + subText);
        }

        @Override
        public int getItemCount() {
            return dictItems.size();
        }
    }

    private static final class DictHolder extends RecyclerView.ViewHolder {
        final LinearLayout row;
        final TextView title;
        final TextView sub;
        final TextView block;
        final TextView forget;
        final View divider;
        String word = "";

        DictHolder(LinearLayout wrapper, LinearLayout row, TextView title, TextView sub,
                TextView block, TextView forget, View divider) {
            super(wrapper);
            this.row = row;
            this.title = title;
            this.sub = sub;
            this.block = block;
            this.forget = forget;
            this.divider = divider;
        }
    }

    private LinearLayout buildDictionary() {
        LinearLayout page = newPage();
        MaterialToolbar bar = ui.toolbar(getString(R.string.variant_final_dictionary_title),
                null, true, v -> goBack());
        toolbar = bar;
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
            dictSearchEdit.setText(dictQuery);
            if (!dictQuery.isEmpty()) dictSearchEdit.setSelection(dictSearchEdit.getText().length());
            dictSearchEdit.setOnEditorActionListener((v, actionId, event) -> {
                if (actionId == EditorInfo.IME_ACTION_DONE
                        || actionId == EditorInfo.IME_ACTION_SEARCH) {
                    submitDictionaryQuery();
                    hideKeyboard(dictSearchEdit);
                    return true;
                }
                return false;
            });
            dictSearchEdit.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
                @Override public void afterTextChanged(Editable s) {
                    dictQuery = s == null ? "" : s.toString();
                    scheduleDictFilter();
                }
            });
        }
        addButton.setOnClickListener(v -> {
            submitDictionaryQuery();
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
                if (dictTabsGuard > 0) return;
                int pos = tab.getPosition();
                int dir = pos > dictTab ? 1 : (pos < dictTab ? -1 : 0);
                int from = dictTab;
                dictTab = pos;
                trace("dictionary.tab", "tab=" + pos + " from=" + from
                        + " direction=" + dir + " source=tab_bar");
                animateDictContent(dir);
                refreshDictionaryAdapter(true);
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
        dictForgetAllButton.setOnClickListener(v -> confirmForgetAllLearned());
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

        dictSwipeHost = new DictSwipeLayout(ctx);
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
        dictAdapter = new DictionaryAdapter();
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
        dictEmptyAdd.setOnClickListener(v -> submitDictionaryQuery());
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

        refreshDictionaryTabs();
        if (dictTabs != null) {
            dictTabsGuard++;
            TabLayout.Tab tab = dictTabs.getTabAt(Math.max(0, Math.min(2, dictTab)));
            if (tab != null) tab.select();
            dictTabsGuard--;
        }
        dictLowerDirty = true;
        final int restorePos = dictScrollPosition;
        dictRecycler.post(() -> {
            if (dictRecycler == null) return;
            refreshDictionaryAdapter(false);
            if (dictRecycler != null
                    && dictRecycler.getLayoutManager() instanceof LinearLayoutManager
                    && restorePos > 0 && dictItems.size() > restorePos) {
                ((LinearLayoutManager) dictRecycler.getLayoutManager())
                        .scrollToPositionWithOffset(restorePos, 0);
            }
        });
        return page;
    }

    private void beginDictDrag() {
        if (dictContentHost == null) return;
        dictDragging = true;
        dictDragStartTab = dictTab;
        dictDragWidth = Math.max(1f, dictSwipeHost != null
                ? dictSwipeHost.getWidth() : dp(240f));
        dictContentHost.animate().cancel();
    }

    private void updateDictDrag(float dx) {
        if (dictContentHost == null || !dictDragging) return;
        float width = Math.max(1f, dictDragWidth);
        if ((dictDragStartTab == 0 && dx > 0) || (dictDragStartTab == 2 && dx < 0)) {
            dx *= 0.28f;
        }
        dx = Math.max(-width, Math.min(width, dx));
        dictContentHost.setTranslationX(dx);
        dictContentHost.setAlpha(1f - Math.min(0.32f, Math.abs(dx) / width * 0.38f));
        if (dictTabs != null) {
            float position = dictDragStartTab - dx / width;
            position = Math.max(0f, Math.min(2f, position));
            int index = (int) Math.floor(position);
            float offset = position - index;
            if (index >= 2) {
                index = 2;
                offset = 0f;
            }
            dictTabs.setScrollPosition(index, offset, false);
        }
    }

    private void finishDictDrag(float dx) {
        if (dictContentHost == null) {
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
        final FrameLayout host = dictContentHost;
        if (Math.abs(effective) >= threshold && direction != 0 && target >= 0 && target <= 2) {
            final int targetTab = target;
            final int dragDirection = direction;
            final int startTab = dictDragStartTab;
            host.animate().cancel();
            host.animate().translationX(-dragDirection * width * 0.34f).alpha(0.35f)
                    .setDuration(130L)
                    .setInterpolator(new DecelerateInterpolator())
                    .withEndAction(() -> {
                        if (dictContentHost != host) return;
                        selectDictTab(targetTab);
                        if (dictContentHost != host) return;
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
            if (dictTabs != null) dictTabs.setScrollPosition(dictDragStartTab, 0f, false);
            host.animate().cancel();
            host.animate().translationX(0f).alpha(1f)
                    .setDuration(ANIM_FAST_MS)
                    .setInterpolator(new DecelerateInterpolator())
                    .start();
        }
    }

    private void cancelDictDrag() {
        dictDragging = false;
        if (dictContentHost == null) return;
        if (dictTabs != null) dictTabs.setScrollPosition(dictDragStartTab, 0f, false);
        dictContentHost.animate().cancel();
        dictContentHost.animate().translationX(0f).alpha(1f)
                .setDuration(ANIM_FAST_MS)
                .setInterpolator(new DecelerateInterpolator())
                .start();
    }

    private void animateDictContent(int direction) {
        if (dictContentHost == null) return;
        float width = dictSwipeHost != null ? dictSwipeHost.getWidth() : dp(320f);
        float offset = direction == 0 ? 0f
                : (direction > 0 ? 1f : -1f) * Math.min(dp(96f), Math.max(dp(24f), width * 0.24f));
        dictContentHost.animate().cancel();
        dictContentHost.setTranslationX(offset);
        dictContentHost.setAlpha(0.55f);
        dictContentHost.animate().translationX(0f).alpha(1f)
                .setDuration(ANIM_FAST_MS)
                .setInterpolator(new DecelerateInterpolator())
                .start();
    }

    private void refreshDictionaryTabs() {
        if (dictTabs == null || engine == null) return;
        int[] counts = dictionaryCounts();
        int[] labels = {R.string.variant_final_dict_tab_user,
                R.string.variant_final_dict_tab_blocked,
                R.string.variant_final_dict_tab_learned};
        for (int i = 0; i < 3; i++) {
            TabLayout.Tab tab = dictTabs.getTabAt(i);
            if (tab != null) tab.setText(getString(labels[i], counts[i]));
        }
        if (dictForgetAllButton != null) {
            dictForgetAllButton.setVisibility(dictTab == 2 && counts[2] > 0
                    ? View.VISIBLE : View.GONE);
        }
    }

    private int[] dictionaryCounts() {
        if (engine == null) return new int[]{0, 0, 0};
        return new int[]{engine.userWords().size(), engine.blockedWords().size(),
                engine.learnedWords().size()};
    }

    private String dictSourceSignature() {
        int[] counts = dictionaryCounts();
        return counts[0] + "/" + counts[1] + "/" + counts[2];
    }

    private void scheduleDictFilter() {
        if (dictFilterPending && dictRecycler != null) {
            dictRecycler.removeCallbacks(dictFilterRunnable);
        }
        dictFilterPending = true;
        if (dictRecycler != null) {
            dictRecycler.postDelayed(dictFilterRunnable, 120L);
        } else {
            dictFilterPending = false;
            refreshDictionaryAdapter(true);
        }
    }

    private void submitDictionaryQuery() {
        String raw = dictSearchEdit != null && dictSearchEdit.getText() != null
                ? dictSearchEdit.getText().toString() : dictQuery;
        String word = DictionaryModel.normalize(raw);
        if (word.isEmpty()) {
            trace("dictionary.add_result", "result=empty reason=empty_input");
            toast(getString(R.string.variant_final_dict_empty_input));
            return;
        }
        DictionaryModel.AddResult result = DictionaryModel.classify(
                word, engine.userWords(), engine.blockedWords(), engine.learnedWords());
        if (result == DictionaryModel.AddResult.NEW_WORD) {
            if (!engine.addWord(word)) {
                trace("dictionary.add_failed", "reason=engine_rejected");
                toast(getString(R.string.variant_final_dict_add_failed, word));
                return;
            }
            engine.flushState();
            dictLowerDirty = true;
            trace("dictionary.add", "ok=true");
            notifyService();
            dictQuery = "";
            if (dictSearchEdit != null) dictSearchEdit.setText("");
            dictTab = 0;
            refreshDictionaryTabs();
            selectDictTabInternal(0, 1);
            toast(getString(R.string.variant_final_dict_added, word));
            return;
        }
        int targetTab = DictionaryModel.tabForResult(result);
        trace("dictionary.add_result", "result=" + result.name() + " tab=" + targetTab);
        dictQuery = word;
        if (dictSearchEdit != null) {
            dictSearchEdit.setText(word);
            dictSearchEdit.setSelection(dictSearchEdit.getText().length());
        }
        refreshDictionaryTabs();
        selectDictTabInternal(targetTab, targetTab > dictTab ? 1 : (targetTab < dictTab ? -1 : 0));
        if (result == DictionaryModel.AddResult.EXISTS_USER) {
            toast(getString(R.string.variant_final_dict_exists_user, word));
        } else if (result == DictionaryModel.AddResult.EXISTS_BLOCKED) {
            toast(getString(R.string.variant_final_dict_exists_blocked, word));
        } else if (result == DictionaryModel.AddResult.EXISTS_LEARNED) {
            toast(getString(R.string.variant_final_dict_exists_learned, word));
        }
    }

    private void selectDictTab(int index) {
        int target = Math.max(0, Math.min(2, index));
        int dir = target > dictTab ? 1 : (target < dictTab ? -1 : 0);
        int from = dictTab;
        dictTab = target;
        trace("dictionary.tab", "tab=" + target + " from=" + from
                + " direction=" + dir + " source=action");
        if (dictTabs != null) {
            dictTabsGuard++;
            TabLayout.Tab tab = dictTabs.getTabAt(dictTab);
            if (tab != null) tab.select();
            dictTabsGuard--;
        }
        refreshDictionaryTabs();
        animateDictContent(dir);
        refreshDictionaryAdapter(true);
    }

    private void selectDictTabInternal(int index, int direction) {
        int from = dictTab;
        dictTab = Math.max(0, Math.min(2, index));
        trace("dictionary.tab", "tab=" + dictTab + " from=" + from
                + " direction=" + direction + " source=internal");
        if (dictTabs != null) {
            dictTabsGuard++;
            TabLayout.Tab tab = dictTabs.getTabAt(dictTab);
            if (tab != null) tab.select();
            dictTabsGuard--;
        }
        refreshDictionaryTabs();
        animateDictContent(direction);
        refreshDictionaryAdapter(true);
    }

    private void refreshDictionaryAdapter(boolean scrollTop) {
        if (dictAdapter == null || engine == null) return;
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
        DictionaryModel.filterInto(source, lower, query, dictItems);
        telemetry.timed("dictionary.filter", "tab=" + dictTab
                + " query_len=" + query.length() + " shown=" + dictItems.size()
                + " total=" + source.size() + " lower_cached=" + lowerCached
                + " scroll_top=" + scrollTop, started);
        dictSizeSignature = dictSourceSignature();
        dictAdapter.setQuery(query);
        dictAdapter.notifyDataSetChanged();
        if (dictHeaderView != null) {
            dictHeaderView.setText(query.isEmpty()
                    ? getString(headerRes, source.size())
                    : getString(R.string.variant_final_dict_filtered_header,
                    dictItems.size(), source.size()));
        }
        if (dictForgetAllButton != null) {
            dictForgetAllButton.setVisibility(dictTab == 2 && !source.isEmpty()
                    ? View.VISIBLE : View.GONE);
        }
        if (dictRecycler != null && scrollTop) dictRecycler.scrollToPosition(0);
        if (dictEmptyContainer != null) {
            boolean empty = dictItems.isEmpty();
            dictEmptyContainer.setVisibility(empty ? View.VISIBLE : View.GONE);
            if (empty) {
                dictEmptyText.setText(query.isEmpty() ? getString(emptyRes)
                        : getString(R.string.variant_final_dict_empty_filtered));
                boolean canAdd = !query.isEmpty() && dictTab != 1;
                dictEmptyAdd.setVisibility(canAdd ? View.VISIBLE : View.GONE);
                if (canAdd) {
                    dictEmptyAdd.setText(getString(
                            R.string.variant_final_dict_empty_filtered_action, query));
                }
            }
        }
    }

    private void blockDictionaryWord(String word) {
        if (!engine.blockWord(word)) {
            trace("dictionary.block_failed", "reason=engine_rejected");
            toast(getString(R.string.variant_final_dict_add_failed, word));
            return;
        }
        if (containsWord(engine.userWords(), word)) engine.removeWord(word);
        engine.removeLearnedWord(word);
        engine.flushState();
        dictLowerDirty = true;
        trace("dictionary.block", "ok=true");
        notifyService();
        toast(getString(R.string.variant_final_dict_blocked, word));
        refreshDictionaryTabs();
        refreshDictionaryAdapter(true);
    }

    private void unblockDictionaryWord(String word) {
        if (!engine.unblockWord(word)) {
            trace("dictionary.unblock_failed", "reason=engine_rejected");
            toast(getString(R.string.variant_final_dict_add_failed, word));
            return;
        }
        engine.flushState();
        dictLowerDirty = true;
        trace("dictionary.unblock", "ok=true");
        notifyService();
        toast(getString(R.string.variant_final_dict_unblocked, word));
        refreshDictionaryTabs();
        refreshDictionaryAdapter(true);
    }

    private void forgetDictionaryWord(String word) {
        boolean ok = dictTab == 2 ? engine.removeLearnedWord(word) : engine.removeWord(word);
        if (!ok) {
            trace("dictionary.forget_failed", "tab=" + dictTab + " reason=engine_rejected");
            toast(getString(R.string.variant_final_dict_add_failed, word));
            return;
        }
        engine.flushState();
        dictLowerDirty = true;
        trace("dictionary.forget", "ok=true");
        notifyService();
        toast(getString(R.string.variant_final_dict_forgotten, word));
        refreshDictionaryTabs();
        refreshDictionaryAdapter(true);
    }

    private void confirmForgetAllLearned() {
        showConfirmDialog(getString(R.string.variant_final_dict_forget_all_confirm_title),
                getString(R.string.variant_final_dict_forget_all_confirm_message),
                getString(R.string.variant_final_dict_forget_all_confirm_ok), true, () -> {
                    if (engine.clearLearnedWords()) {
                        engine.flushState();
                        dictLowerDirty = true;
                        trace("dictionary.forget_all", "ok=true");
                        notifyService();
                        toast(getString(R.string.variant_final_dict_forget_all_done));
                        refreshDictionaryTabs();
                        refreshDictionaryAdapter(true);
                    } else {
                        trace("dictionary.forget_all", "ok=false reason=engine_rejected");
                    }
                });
    }

    private boolean containsWord(List<String> words, String word) {
        return DictionaryModel.containsIgnoreCase(words, word);
    }

    private TextView dictAction(String label, int color) {
        TextView action = ui.text(label, 11.5f, color, ui.semibold());
        action.setGravity(Gravity.CENTER);
        action.setSingleLine(true);
        action.setMinHeight(dp(40f));
        action.setMinWidth(dp(52f));
        action.setPadding(dp(8f), dp(6f), dp(8f), dp(6f));
        action.setBackground(ui.ripple(ui.roundedStroke(palette.cardSoft, palette.line,
                1f, 10f), palette.withAlpha(palette.ink, 0x16)));
        action.setClickable(true);
        action.setFocusable(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(40f));
        lp.leftMargin = dp(4f);
        action.setLayoutParams(lp);
        return action;
    }

    public void saveScrollPosition() {
        if (currentScreen() == Screen.DICTIONARY && dictRecycler != null
                && dictRecycler.getLayoutManager() instanceof LinearLayoutManager) {
            dictScrollPosition = ((LinearLayoutManager) dictRecycler.getLayoutManager())
                    .findFirstVisibleItemPosition();
            if (dictScrollPosition < 0) dictScrollPosition = 0;
        }
    }

    @Override
    public void onWindowFocus() {
        if (!engine.isOpen() || currentScreen() != Screen.DICTIONARY || dictAdapter == null) return;
        String signature = dictSourceSignature();
        if (!signature.equals(dictSizeSignature)) {
            trace("dictionary.focus_refresh", "signature=" + signature);
            refreshDictionaryTabs();
            refreshDictionaryAdapter(false);
        }
    }

    @Override
    public void onRenderCleanup() {
        if (dictRecycler != null) dictRecycler.removeCallbacks(dictFilterRunnable);
        dictFilterPending = false;
        if (dictContentHost != null) dictContentHost.animate().cancel();
        super.onRenderCleanup();
        dictSwipeHost = null;
        dictContentHost = null;
        dictDragging = false;
        dictTabs = null;
        dictRecycler = null;
        dictAdapter = null;
        dictEmptyContainer = null;
        dictEmptyText = null;
        dictEmptyAdd = null;
        dictForgetAllButton = null;
        dictHeaderView = null;
        dictSearchEdit = null;
        dictItems.clear();
        dictLower.clear();
        dictLowerTab = -1;
        dictLowerSize = -1;
        dictLowerDirty = true;
        dictSizeSignature = "";
    }

    @Override
    public void onDestroy() {
        if (dictRecycler != null) dictRecycler.removeCallbacks(dictFilterRunnable);
        super.onDestroy();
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

    public DictionaryController(SettingsHost host, SettingsDependencies deps, SettingsPalette palette,
            SettingsUiKit ui) {
        super(host, deps, palette, ui);
    }

    @Override
    public Screen[] screens() {
        return new Screen[]{Screen.DICTIONARY};
    }

    @Override
    public LinearLayout build(Screen screen) {
        return buildDictionary();
    }
}
