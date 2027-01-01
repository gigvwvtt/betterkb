package ru.betterkb.mobile.settings.info;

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

/** Settings feature controller for AboutController. */
public final class AboutController extends SettingsFeature {
    private LinearLayout buildAbout() {
        LinearLayout page = standardPage(R.string.variant_final_about_title, 0);
        MaterialCardView intro = ui.card();
        LinearLayout col = ui.column();
        col.setPadding(dp(16f), dp(16f), dp(16f), dp(16f));
        LinearLayout brandRow = ui.row();
        FrameLayout logo = new FrameLayout(ctx);
        logo.setBackground(ui.rounded(palette.accent, 14f));
        TextView logoText = ui.heading("bk", 17f, palette.onAccent);
        logo.addView(logoText, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER));
        brandRow.addView(logo, new LinearLayout.LayoutParams(dp(44f), dp(44f)));
        LinearLayout.LayoutParams brandLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        brandLp.leftMargin = dp(10f);
        brandRow.addView(ui.heading("betterkb", 21f, palette.ink), brandLp);
        col.addView(brandRow);
        TextView introText = ui.body(getString(R.string.variant_final_about_intro), 13.5f,
                palette.muted);
        introText.setLineSpacing(0f, 1.18f);
        LinearLayout.LayoutParams introLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        introLp.topMargin = dp(12f);
        col.addView(introText, introLp);
        intro.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, intro, 6f);

        addSection(content, getString(R.string.variant_final_about_title));
        MaterialCardView facts = ui.card();
        LinearLayout factsCol = ui.column();
        factsCol.setPadding(0, dp(4f), 0, dp(4f));
        String lang = "en".equalsIgnoreCase(engine.lang())
                ? getString(R.string.variant_final_lang_en) : getString(R.string.variant_final_lang_ru);
        addFactRow(factsCol, R.string.variant_final_about_fact_version, BuildConfig.VERSION_NAME);
        ui.addDivider(factsCol, 16f);
        addFactRow(factsCol, R.string.variant_final_about_fact_language, lang);
        ui.addDivider(factsCol, 16f);
        addFactRow(factsCol, R.string.variant_final_about_fact_themes,
                String.valueOf(engine.themes().size()));
        ui.addDivider(factsCol, 16f);
        addFactRow(factsCol, R.string.variant_final_about_fact_licenses,
                String.valueOf(LicenseCatalog.allDocuments().size()));
        facts.addView(factsCol, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, facts, 0f);

        addSection(content, getString(R.string.variant_final_about_section_features));
        MaterialCardView features = ui.card();
        LinearLayout featCol = ui.column();
        featCol.setPadding(0, dp(4f), 0, dp(4f));
        addFeatureRow(featCol, R.string.variant_final_about_feature_local,
                R.string.variant_final_about_feature_local_sub);
        ui.addDivider(featCol, 16f);
        addFeatureRow(featCol, R.string.variant_final_about_feature_open,
                R.string.variant_final_about_feature_open_sub);
        ui.addDivider(featCol, 16f);
        addFeatureRow(featCol, R.string.variant_final_about_feature_offline,
                R.string.variant_final_about_feature_offline_sub);
        features.addView(featCol, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, features, 0f);

        MaterialButton licenses = ui.button(getString(R.string.variant_final_about_open_licenses),
                SettingsUiKit.BUTTON_PRIMARY);
        licenses.setOnClickListener(v -> {
            trace("about.licenses.open", "");
            navigate(Screen.LICENSES, null);
        });
        LinearLayout.LayoutParams licLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(50f));
        licLp.topMargin = dp(18f);
        content.addView(licenses, licLp);
        MaterialButton help = ui.button(getString(R.string.variant_final_about_open_help),
                SettingsUiKit.BUTTON_OUTLINED);
        help.setOnClickListener(v -> navigate(Screen.HELP, null));
        LinearLayout.LayoutParams helpLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(50f));
        helpLp.topMargin = dp(10f);
        content.addView(help, helpLp);
        return page;
    }

    private void addFactRow(LinearLayout parent, int labelRes, String value) {
        LinearLayout row = ui.row();
        row.setMinimumHeight(dp(52f));
        row.setPadding(dp(16f), dp(10f), dp(16f), dp(10f));
        row.addView(ui.body(getString(labelRes), 14f, palette.muted),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(ui.heading(value, 14f, palette.ink));
        parent.addView(row);
    }

    private void addFeatureRow(LinearLayout parent, int titleRes, int subRes) {
        LinearLayout col = ui.column();
        col.setPadding(dp(16f), dp(10f), dp(16f), dp(10f));
        col.addView(ui.heading(getString(titleRes), 14.5f, palette.ink));
        TextView sub = ui.body(getString(subRes), 12.5f, palette.muted);
        sub.setLineSpacing(0f, 1.15f);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = dp(2f);
        col.addView(sub, subLp);
        parent.addView(col);
    }

    public AboutController(SettingsHost host, SettingsDependencies deps, SettingsPalette palette,
            SettingsUiKit ui) {
        super(host, deps, palette, ui);
    }

    @Override
    public Screen[] screens() {
        return new Screen[]{Screen.ABOUT};
    }

    @Override
    public LinearLayout build(Screen screen) {
        return buildAbout();
    }
}
