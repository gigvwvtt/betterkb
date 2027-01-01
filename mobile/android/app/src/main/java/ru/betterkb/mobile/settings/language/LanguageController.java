package ru.betterkb.mobile.settings.language;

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

/** Settings feature controller for LanguageController. */
public final class LanguageController extends SettingsFeature {
    private TextView languageInfoView;

    private final List<LanguageOption> languageOptions = new ArrayList<>();

    private RecyclerView languageRecycler;

    private LanguageAdapter languageAdapter;

    private static final class LanguageOption {
        final String code;
        final String title;
        final String subtitle;

        LanguageOption(String code, String title, String subtitle) {
            this.code = code;
            this.title = title;
            this.subtitle = subtitle;
        }
    }

    private final class LanguageAdapter extends RecyclerView.Adapter<LanguageHolder> {
        @NonNull
        @Override
        public LanguageHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            LinearLayout wrapper = ui.column();
            wrapper.setLayoutParams(new RecyclerView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            LinearLayout row = ui.row();
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinimumHeight(dp(68f));
            row.setPadding(dp(16f), dp(12f), dp(10f), dp(12f));
            row.setBackground(ui.rowRipple());
            row.setClickable(true);
            row.setFocusable(true);
            LinearLayout texts = ui.column();
            texts.setLayoutParams(new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView title = ui.heading("", 15.5f, palette.ink);
            TextView sub = ui.body("", 12f, palette.muted);
            LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            subLp.topMargin = dp(2f);
            texts.addView(title);
            texts.addView(sub, subLp);
            row.addView(texts);
            FrameLayout radioBox = new FrameLayout(ctx);
            MaterialRadioButton radio = new MaterialRadioButton(ctx);
            radio.setClickable(false);
            radio.setFocusable(false);
            radio.setGravity(Gravity.CENTER);
            radio.setButtonTintList(new ColorStateList(
                    new int[][]{{android.R.attr.state_checked}, {}},
                    new int[]{palette.accent, palette.lineStrong}));
            radio.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            radioBox.addView(radio, new FrameLayout.LayoutParams(dp(48f), dp(48f), Gravity.CENTER));
            row.addView(radioBox, new LinearLayout.LayoutParams(dp(48f), dp(48f)));
            wrapper.addView(row, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            View divider = ui.divider();
            LinearLayout.LayoutParams divLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(1f));
            divLp.leftMargin = dp(16f);
            wrapper.addView(divider, divLp);
            return new LanguageHolder(wrapper, row, title, sub, radio, divider);
        }

        @Override
        public void onBindViewHolder(@NonNull LanguageHolder holder, int position) {
            final LanguageOption option = languageOptions.get(position);
            holder.title.setText(option.title);
            holder.sub.setText(option.subtitle);
            String current = engine.lang() == null ? "ru" : engine.lang().toLowerCase(Locale.ROOT);
            holder.radio.setChecked(option.code.equals(current));
            holder.row.setContentDescription(option.title + ", " + option.subtitle);
            holder.row.setOnClickListener(v -> selectLanguage(option.code));
            holder.divider.setVisibility(position < languageOptions.size() - 1
                    ? View.VISIBLE : View.GONE);
        }

        @Override
        public int getItemCount() {
            return languageOptions.size();
        }
    }

    private static final class LanguageHolder extends RecyclerView.ViewHolder {
        final LinearLayout row;
        final TextView title;
        final TextView sub;
        final MaterialRadioButton radio;
        final View divider;

        LanguageHolder(LinearLayout wrapper, LinearLayout row, TextView title, TextView sub,
                MaterialRadioButton radio, View divider) {
            super(wrapper);
            this.row = row;
            this.title = title;
            this.sub = sub;
            this.radio = radio;
            this.divider = divider;
        }
    }

    private void ensureLanguageOptions() {
        languageOptions.clear();
        addLanguageOption("ru", getString(R.string.variant_final_lang_ru),
                getString(R.string.variant_final_lang_ru_sub));
        addLanguageOption("en", getString(R.string.variant_final_lang_en),
                getString(R.string.variant_final_lang_en_sub));
        String current = engine.lang() == null ? "ru" : engine.lang().toLowerCase(Locale.ROOT);
        boolean found = false;
        for (LanguageOption option : languageOptions) {
            if (option.code.equals(current)) {
                found = true;
                break;
            }
        }
        if (!found) {
            addLanguageOption(current, current.toUpperCase(Locale.ROOT),
                    getString(R.string.variant_final_lang_current_sub));
        }
    }

    private void addLanguageOption(String code, String title, String subtitle) {
        for (LanguageOption option : languageOptions) {
            if (option.code.equals(code)) return;
        }
        languageOptions.add(new LanguageOption(code, title, subtitle));
    }

    private LinearLayout buildLanguage() {
        LinearLayout page = standardPage(R.string.variant_final_language_title, 0);
        addSection(content, getString(R.string.variant_final_lang_section));
        ensureLanguageOptions();
        MaterialCardView langCard = ui.card();
        languageRecycler = new RecyclerView(ctx);
        languageRecycler.setLayoutManager(new LinearLayoutManager(ctx));
        languageRecycler.setNestedScrollingEnabled(false);
        languageAdapter = new LanguageAdapter();
        languageRecycler.setAdapter(languageAdapter);
        langCard.addView(languageRecycler, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, langCard, 0f);
        anchor("lang:list", langCard);

        MaterialCardView phoneticCard = ui.card();
        LinearLayout phoneticCol = ui.column();
        phoneticCol.setPadding(0, dp(4f), 0, dp(4f));
        phoneticCol.addView(ui.switchRow(getString(R.string.variant_final_phonetic),
                getString(R.string.variant_final_phonetic_sub), engine.phonetic(), on -> {
                    if (!engine.setPhonetic(on)) return false;
                    engine.flushState();
                    logSetting("phonetic", String.valueOf(on));
                    notifyService();
                    updateLanguageInfo();
                    return true;
                }));
        phoneticCard.addView(phoneticCol, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        View phoneticRow = phoneticCol.getChildAt(0);
        anchor("toggle:phonetic", phoneticRow);
        addCard(content, phoneticCard, 10f);

        addSection(content, getString(R.string.variant_final_layout_section));
        languageInfoView = ui.body("", 14f, palette.ink);
        languageInfoView.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        languageInfoView.setBackground(ui.roundedStroke(palette.cardSoft, palette.line,
                1f, 20f));
        languageInfoView.setMinimumHeight(dp(60f));
        languageInfoView.setPadding(dp(16f), dp(14f), dp(16f), dp(14f));
        updateLanguageInfo();
        addCard(content, languageInfoView, 0f);
        TextView layoutHint = ui.body(getString(R.string.variant_final_layout_hint), 12f,
                palette.muted);
        LinearLayout.LayoutParams hintLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hintLp.topMargin = dp(6f);
        content.addView(layoutHint, hintLp);

        String side = prefs.getString("one_handed_side", "off");
        int sideIndex = "left".equals(side) ? 1 : ("right".equals(side) ? 2 : 0);
        MaterialCardView sideCard = ui.card();
        LinearLayout sideCol = ui.column();
        sideCol.setPadding(dp(16f), dp(12f), dp(16f), dp(14f));
        sideCol.addView(ui.heading(getString(R.string.variant_final_one_handed), 15.5f,
                palette.ink));
        sideCol.addView(ui.body(getString(R.string.variant_final_one_handed_sub), 12.5f,
                palette.muted));
        SegmentControl sideSegment = ui.segment(new String[]{
                getString(R.string.variant_final_one_handed_full),
                getString(R.string.variant_final_one_handed_left),
                getString(R.string.variant_final_one_handed_right)}, sideIndex, index -> {
            String value = index == 1 ? "left" : (index == 2 ? "right" : "off");
            prefs.edit().putString("one_handed_side", value).apply();
            notifyService();
            trace("one_handed", "value=" + value);
        });
        LinearLayout.LayoutParams sideSegLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sideSegLp.topMargin = dp(10f);
        sideCol.addView(sideSegment, sideSegLp);
        sideCard.addView(sideCol, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, sideCard, 10f);
        anchor("control:one_handed", sideCard);

        return page;
    }

    private void updateLanguageInfo() {
        if (languageInfoView == null) return;
        String lang = engine.lang() == null ? "ru" : engine.lang().toLowerCase(Locale.ROOT);
        String langLabel = "en".equals(lang) ? getString(R.string.variant_final_lang_en)
                : ("ru".equals(lang) ? getString(R.string.variant_final_lang_ru)
                : lang.toUpperCase(Locale.ROOT));
        languageInfoView.setText(getString(R.string.variant_final_layout_current,
                engine.layoutKey(), langLabel));
    }

    private void selectLanguage(String code) {
        String previous = engine.lang();
        if (!engine.setLanguage(code)) {
            trace("language.select_failed", "code=" + code + " reason=engine_rejected");
            toast(getString(R.string.variant_final_lang_change_failed, code));
            return;
        }
        prefs.edit().putString("language", code).apply();
        engine.flushState();
        logSetting("language", code);
        notifyService();
        updateLanguageInfo();
        if (languageAdapter != null) languageAdapter.notifyDataSetChanged();
        toast(getString(R.string.variant_final_lang_changed, languageTitle(code)));
        if (previous != null && !previous.equals(code)) trace("language.change", "from="
                + previous + " to=" + code);
    }

    private String languageTitle(String code) {
        for (LanguageOption option : languageOptions) {
            if (option.code.equals(code)) return option.title;
        }
        return code == null ? "" : code.toUpperCase(Locale.ROOT);
    }

    @Override
    public void onRenderCleanup() {
        super.onRenderCleanup();
        languageInfoView = null;
        languageRecycler = null;
        languageAdapter = null;
    }

    public LanguageController(SettingsHost host, SettingsDependencies deps, SettingsPalette palette,
            SettingsUiKit ui) {
        super(host, deps, palette, ui);
    }

    @Override
    public Screen[] screens() {
        return new Screen[]{Screen.LANGUAGE};
    }

    @Override
    public LinearLayout build(Screen screen) {
        return buildLanguage();
    }
}
