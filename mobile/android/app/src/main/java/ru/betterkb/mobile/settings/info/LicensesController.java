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

/** Settings feature controller for LicensesController. */
public final class LicensesController extends SettingsFeature {
    private String licenseAsset = "";

    private String licenseTitle = "";

    private LinearLayout buildLicenses() {
        LinearLayout page = standardPage(R.string.variant_final_licenses_title, 0);
        TextView intro = ui.body(getString(R.string.variant_final_licenses_intro), 13f,
                palette.muted);
        intro.setLineSpacing(0f, 1.16f);
        LinearLayout.LayoutParams introLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        introLp.topMargin = dp(4f);
        introLp.bottomMargin = dp(4f);
        content.addView(intro, introLp);
        for (LicenseCatalog.Section section : LicenseCatalog.sections()) {
            addSection(content, getString(LicensePresentation.sectionTitleRes(section.id)));
            MaterialCardView card = ui.card();
            LinearLayout list = ui.column();
            list.setPadding(0, dp(4f), 0, dp(4f));
            for (int i = 0; i < section.documents.size(); i++) {
                LicenseCatalog.Document doc = section.documents.get(i);
                if (i > 0) ui.addDivider(list, 16f);
                final String title = LicensePresentation.title(ctx, doc);
                final String detail = LicensePresentation.detail(ctx, doc);
                LinearLayout row = ui.row();
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setMinimumHeight(dp(64f));
                row.setPadding(dp(14f), dp(10f), dp(12f), dp(10f));
                row.setBackground(ui.rowRipple());
                row.setClickable(true);
                row.setFocusable(true);
                LinearLayout copy = ui.column();
                copy.setLayoutParams(new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                copy.addView(ui.heading(title, 14.5f, palette.ink));
                if (!detail.isEmpty()) {
                    TextView detailView = ui.body(detail, 12f, palette.muted);
                    detailView.setLineSpacing(0f, 1.15f);
                    LinearLayout.LayoutParams detailLp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    detailLp.topMargin = dp(2f);
                    copy.addView(detailView, detailLp);
                }
                row.addView(copy);
                row.addView(iconView(R.drawable.variant_final_ic_chevron, 20, palette.muted));
                row.setContentDescription(title + ", " + detail);
                row.setOnClickListener(v -> {
                    licenseAsset = doc.assetPath;
                    licenseTitle = title;
                    trace("license.open", "asset=" + doc.assetPath);
                    navigate(Screen.LICENSE_TEXT, null);
                });
                list.addView(row);
            }
            card.addView(list, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            addCard(content, card, 0f);
        }
        return page;
    }

    private LinearLayout buildLicenseText() {
        LinearLayout page = standardPage(R.string.variant_final_licenses_title, 0);
        String title = licenseTitle == null || licenseTitle.isEmpty()
                ? getString(R.string.variant_final_licenses_title) : licenseTitle;
        if (toolbar != null) toolbar.setTitle(title);
        if (licenseAsset != null && !licenseAsset.isEmpty()) {
            TextView pathView = ui.label(licenseAsset, 10.5f, palette.muted);
            pathView.setPadding(dp(2f), dp(4f), dp(2f), dp(2f));
            content.addView(pathView);
        }
        MaterialCardView card = ui.card();
        LinearLayout col = ui.column();
        col.setPadding(dp(16f), dp(14f), dp(16f), dp(16f));
        long started = telemetry.startNanos();
        String licenseBody = readLicenseAsset(licenseAsset);
        telemetry.timed("license.read", "asset=" + (licenseAsset == null ? "-" : licenseAsset)
                + " chars=" + licenseBody.length(), started);
        TextView body = ui.body(licenseBody, 13f, palette.ink);
        body.setLineSpacing(0f, 1.18f);
        body.setTextIsSelectable(true);
        Linkify.addLinks(body, Linkify.WEB_URLS);
        col.addView(body, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        card.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, card, 8f);
        return page;
    }

    private String readLicenseAsset(String asset) {
        if (asset == null || asset.isEmpty()) {
            return getString(R.string.variant_final_licenses_missing);
        }
        try (InputStream input = getAssets().open(asset);
                BufferedReader reader = new BufferedReader(
                        new InputStreamReader(input, StandardCharsets.UTF_8))) {
            StringBuilder out = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) out.append(line).append('\n');
            return out.toString();
        } catch (Exception ex) {
            trace("license.read_failed", "asset=" + asset);
            return getString(R.string.variant_final_licenses_missing) + "\n" + asset;
        }
    }











    public void restoreState(Bundle state) {
        if (state == null) return;
        licenseAsset = state.getString(STATE_LICENSE_ASSET, "");
        licenseTitle = state.getString(STATE_LICENSE_TITLE, "");
    }

    public void saveState(Bundle out) {
        out.putString(STATE_LICENSE_ASSET, licenseAsset);
        out.putString(STATE_LICENSE_TITLE, licenseTitle);
    }

    public LicensesController(SettingsHost host, SettingsDependencies deps, SettingsPalette palette,
            SettingsUiKit ui) {
        super(host, deps, palette, ui);
    }

    @Override
    public Screen[] screens() {
        return new Screen[]{Screen.LICENSES, Screen.LICENSE_TEXT};
    }

    @Override
    public LinearLayout build(Screen screen) {
        return screen == Screen.LICENSE_TEXT ? buildLicenseText() : buildLicenses();
    }
}
