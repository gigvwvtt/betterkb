package ru.betterkb.mobile.settings.developer;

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

/** Settings feature controller for DeveloperController. */
public final class DeveloperController extends SettingsFeature {
    private DataProfile.Resolution lastProfileSwitchResolution;

    private String lastProfileSwitchRequested = "";

    private String lastProfileSwitchSummary;

    private long profileSwitchStartNanos;

    private LinearLayout buildDeveloper() {
        LinearLayout page = standardPage(R.string.variant_final_dev_title_long, 0);
        LinearLayout intro = ui.column();
        intro.setPadding(dp(16f), dp(14f), dp(16f), dp(14f));
        intro.setBackground(ui.dashed(palette.cardSoft, palette.lineStrong, 18f));
        TextView introText = ui.body(getString(R.string.variant_final_dev_intro), 13f, palette.muted);
        introText.setLineSpacing(0f, 1.18f);
        intro.addView(introText);
        addCard(content, intro, 6f);

        addSection(content, getString(R.string.variant_final_dev_profile_section));
        String requested = DataProfile.persistedRequested(ctx);
        int profileIndex = DataProfile.PRIVATE.equals(requested) ? 1 : 0;
        SegmentControl profileSegment = ui.segment(new String[]{
                getString(R.string.variant_final_dev_profile_public),
                getString(R.string.variant_final_dev_profile_private)}, profileIndex,
                index -> switchProfile(index == 1 ? DataProfile.PRIVATE : DataProfile.PUBLIC));
        content.addView(profileSegment, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        anchor("profile", profileSegment);

        DataProfile.Resolution resolution = EngineHolder.activeResolution(ctx);
        MaterialCardView descCard = ui.card(palette.cardSoft, palette.line, 18f);
        LinearLayout descCol = ui.column();
        descCol.setPadding(dp(16f), dp(14f), dp(16f), dp(14f));
        descCol.addView(ui.body(getString(resolution.isPrivate()
                ? R.string.variant_final_dev_profile_private_desc
                : R.string.variant_final_dev_profile_public_desc), 13f, palette.ink));
        TextView status = ui.body(profileSummary(resolution), 12f, palette.muted);
        LinearLayout.LayoutParams statusLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        statusLp.topMargin = dp(6f);
        descCol.addView(status, statusLp);
        descCard.addView(descCol, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, descCard, 10f);

        if (lastProfileSwitchSummary != null && !lastProfileSwitchSummary.isEmpty()) {
            MaterialCardView resultCard = ui.card(palette.tealSoft, palette.line, 18f);
            LinearLayout resultCol = ui.column();
            resultCol.setPadding(dp(16f), dp(14f), dp(16f), dp(14f));
            resultCol.addView(ui.label(getString(R.string.variant_final_profile_switch_title),
                    11.5f, palette.teal));
            TextView resultText = ui.body(lastProfileSwitchSummary, 13f, palette.ink);
            resultText.setLineSpacing(0f, 1.18f);
            LinearLayout.LayoutParams resultLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            resultLp.topMargin = dp(6f);
            resultCol.addView(resultText, resultLp);
            resultCard.addView(resultCol, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            addCard(content, resultCard, 10f);
            anchor("profile_result", resultCard);
        }

        addDeveloperAutocorrectSection(content);

        addSection(content, getString(R.string.variant_final_dev_diagnostics_section));
        MaterialCardView share = ui.clickableCard(palette.inverseBg, palette.line, 20f,
                v -> openShareSheet());
        share.setRippleColor(ColorStateList.valueOf(
                palette.withAlpha(palette.inverseInk, 0x22)));
        LinearLayout shareRow = ui.row();
        shareRow.setPadding(dp(14f), dp(14f), dp(12f), dp(14f));
        shareRow.setMinimumHeight(dp(72f));
        FrameLayout shareIcon = new FrameLayout(ctx);
        shareIcon.setBackground(ui.circle(palette.inverseAccent, 0, 0));
        ImageView upload = new ImageView(ctx);
        upload.setImageResource(R.drawable.variant_final_ic_upload);
        upload.setImageTintList(ColorStateList.valueOf(palette.inverseBg));
        upload.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        shareIcon.addView(upload, new FrameLayout.LayoutParams(dp(21f), dp(21f), Gravity.CENTER));
        shareRow.addView(shareIcon, new LinearLayout.LayoutParams(dp(42f), dp(42f)));
        LinearLayout shareTexts = ui.column();
        LinearLayout.LayoutParams shareTextLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        shareTextLp.leftMargin = dp(12f);
        shareRow.addView(shareTexts, shareTextLp);
        shareTexts.addView(ui.heading(getString(R.string.variant_final_dev_share_title), 15.5f,
                palette.inverseInk));
        shareTexts.addView(ui.body(getString(R.string.variant_final_dev_share_sub), 12f,
                palette.inverseMuted));
        shareRow.addView(iconView(R.drawable.variant_final_ic_chevron, 20, palette.inverseInk));
        share.addView(shareRow, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, share, 0f);
        anchor("share_logs", share);

        return page;
    }

    private int featureTitleRes(String key) {
        if (AutocorrectFeatureSettings.FEATURE_DEEP_SCAN.equals(key)) {
            return R.string.variant_final_dev_autocorrect_feature_deep_scan;
        }
        if (AutocorrectFeatureSettings.FEATURE_KNOWN_WEAK_KEPT.equals(key)) {
            return R.string.variant_final_dev_autocorrect_feature_known_weak_kept;
        }
        if (AutocorrectFeatureSettings.FEATURE_VERB_GUARD.equals(key)) {
            return R.string.variant_final_dev_autocorrect_feature_verb_guard;
        }
        return R.string.variant_final_dev_autocorrect_feature_ru_yo_fold;
    }

    private int featureDescRes(String key) {
        if (AutocorrectFeatureSettings.FEATURE_DEEP_SCAN.equals(key)) {
            return R.string.variant_final_dev_autocorrect_feature_deep_scan_sub;
        }
        if (AutocorrectFeatureSettings.FEATURE_KNOWN_WEAK_KEPT.equals(key)) {
            return R.string.variant_final_dev_autocorrect_feature_known_weak_kept_sub;
        }
        if (AutocorrectFeatureSettings.FEATURE_VERB_GUARD.equals(key)) {
            return R.string.variant_final_dev_autocorrect_feature_verb_guard_sub;
        }
        return R.string.variant_final_dev_autocorrect_feature_ru_yo_fold_sub;
    }

    private int featureProfileIndex(String profile) {
        if (AutocorrectFeatureSettings.PROFILE_LEGACY.equals(profile)) return 0;
        if (AutocorrectFeatureSettings.PROFILE_SAFE.equals(profile)) return 1;
        if (AutocorrectFeatureSettings.PROFILE_BALANCED.equals(profile)) return 2;
        return 3;
    }

    private void addDeveloperAutocorrectSection(LinearLayout parent) {
        if (!BuildConfig.DEBUG || engine == null || !engine.isOpen()) return;
        addSection(parent, getString(R.string.variant_final_dev_autocorrect_section));
        TextView note = ui.body(getString(R.string.variant_final_dev_autocorrect_note),
                12.5f, palette.muted);
        note.setLineSpacing(0f, 1.16f);
        parent.addView(note);
        String current = engine.autocorrectFeatureProfile();
        String[] ids = {
                AutocorrectFeatureSettings.PROFILE_LEGACY,
                AutocorrectFeatureSettings.PROFILE_SAFE,
                AutocorrectFeatureSettings.PROFILE_BALANCED,
                AutocorrectFeatureSettings.PROFILE_CUSTOM
        };
        String[] labels = {
                getString(R.string.variant_final_dev_autocorrect_profile_legacy),
                getString(R.string.variant_final_dev_autocorrect_profile_safe),
                getString(R.string.variant_final_dev_autocorrect_profile_balanced),
                getString(R.string.variant_final_dev_autocorrect_profile_custom)
        };
        SegmentControl segment = ui.segment(labels, featureProfileIndex(current),
                index -> {
                    if (index >= 0 && index < 3) {
                        applyDeveloperAutocorrectProfile(ids[index]);
                    } else {
                        toast(getString(R.string.variant_final_dev_autocorrect_custom_hint));
                    }
                });
        parent.addView(segment, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        MaterialCardView card = ui.card();
        LinearLayout list = ui.column();
        list.setPadding(0, dp(4f), 0, dp(4f));
        String[] features = {
                AutocorrectFeatureSettings.FEATURE_DEEP_SCAN,
                AutocorrectFeatureSettings.FEATURE_KNOWN_WEAK_KEPT,
                AutocorrectFeatureSettings.FEATURE_VERB_GUARD,
                AutocorrectFeatureSettings.FEATURE_RU_YO_FOLD
        };
        for (int i = 0; i < features.length; i++) {
            final String key = features[i];
            if (i > 0) ui.addDivider(list, 16f);
            list.addView(ui.switchRow(getString(featureTitleRes(key)),
                    getString(featureDescRes(key)),
                    engine.autocorrectFeatureEnabled(key),
                    on -> toggleDeveloperAutocorrectFeature(key, on)));
        }
        card.addView(list, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(parent, card, 0f);
    }

    private void applyDeveloperAutocorrectProfile(String profile) {
        if (!BuildConfig.DEBUG || engine == null || !engine.isOpen()) return;
        boolean ok = engine.applyAutocorrectProfile(profile);
        if (ok) engine.flushState();
        trace("autocorrect.profile", "id=" + profile + " ok=" + ok
                + " active=" + engine.autocorrectFeatureProfile());
        toast(getString(ok ? R.string.variant_final_dev_autocorrect_profile_applied
                : R.string.variant_final_dev_autocorrect_profile_failed, profile));
        if (!ok) return;
        notifyService();
        saveScroll();
        render();
    }

    private boolean toggleDeveloperAutocorrectFeature(String key, boolean on) {
        if (!BuildConfig.DEBUG || engine == null || !engine.isOpen()) return false;
        boolean ok = engine.setAutocorrectFeature(key, on);
        trace("autocorrect.feature", "feature=" + key + " enabled=" + on + " ok=" + ok);
        if (!ok) {
            toast(getString(R.string.variant_final_dev_autocorrect_feature_failed, key));
            return false;
        }
        engine.flushState();
        notifyService();
        saveScroll();
        render();
        return true;
    }

    private void openShareSheet() {
        if (!BuildConfig.DEBUG) return;
        if (engine == null || !engine.isOpen()) return;
        if (isFinishing() || isDestroyed()) return;
        if (activeSheet != null) {
            try {
                activeSheet.dismiss();
            } catch (Throwable ignored) {
            }
            activeSheet = null;
        }
        try {
            activeSheet = share.open(activity, engine, palette);
            if (activeSheet == null) {
                trace("share.open_failed", "reason=null");
                toast(getString(R.string.variant_final_share_open_failed));
            }
        } catch (Throwable t) {
            activeSheet = null;
            trace("share.open_failed", "reason=exception");
            toast(getString(R.string.variant_final_share_open_failed));
        }
    }

    private String profileLabel(String profile) {
        if (DataProfile.PRIVATE.equals(profile)) {
            return getString(R.string.variant_final_dev_profile_private_label);
        }
        return getString(R.string.variant_final_dev_profile_public_label);
    }

    private String sourceLabel(String source) {
        if (DataProfile.SOURCE_PREF.equals(source)) {
            return getString(R.string.variant_final_dev_source_pref);
        }
        if (DataProfile.SOURCE_DEFAULT.equals(source)) {
            return getString(R.string.variant_final_dev_source_default);
        }
        if (DataProfile.SOURCE_INTENT.equals(source)) {
            return getString(R.string.variant_final_dev_source_intent);
        }
        if (DataProfile.SOURCE_ENV.equals(source)) {
            return getString(R.string.variant_final_dev_source_env);
        }
        if (DataProfile.SOURCE_RELEASE.equals(source)) {
            return getString(R.string.variant_final_dev_source_release);
        }
        return source == null ? "" : source;
    }

    private String profileSummary(DataProfile.Resolution res) {
        if (res == null) return "";
        if (res.fallback) {
            String reason = res.detail == null || res.detail.isEmpty()
                    ? res.reason : res.reason + " " + res.detail;
            return getString(R.string.variant_final_dev_profile_fallback,
                    profileLabel(res.active), profileLabel(res.requested), reason);
        }
        return getString(R.string.variant_final_dev_profile_status,
                profileLabel(res.active), sourceLabel(res.source));
    }

    private String profileSwitchSummary(DataProfile.Resolution res, Engine e) {
        if (res == null || e == null) return "";
        String base = getString(R.string.variant_final_profile_switch_summary,
                profileLabel(res.active), e.userWords().size());
        if (res.fallback) {
            String reason = res.detail == null || res.detail.isEmpty()
                    ? res.reason : res.reason + " " + res.detail;
            base += "\n" + getString(R.string.variant_final_dev_profile_fallback,
                    profileLabel(res.active), profileLabel(res.requested), reason);
        }
        return base;
    }

    private void switchProfile(String requested) {
        if (!BuildConfig.DEBUG) return;
        if (isProfileSwitching() || isFinishing() || isDestroyed()) return;
        DataProfile.Resolution current = EngineHolder.activeResolution(ctx);
        String persisted = DataProfile.persistedRequested(ctx);
        if (requested.equals(current.active) && requested.equals(persisted)) {
            trace("profile.same", "requested=" + requested);
            toast(getString(R.string.variant_final_dev_profile_same));
            return;
        }
        saveScroll();
        releaseKeyboard();
        clearEngine();
        lastProfileSwitchSummary = null;
        lastProfileSwitchResolution = null;
        lastProfileSwitchRequested = requested;
        showProfileSwitchOverlay(requested);
        profileSwitchStartNanos = telemetry.startNanos();
        DataProfile.Resolution target;
        try {
            target = EngineHolder.switchProfile(ctx, requested);
        } catch (Throwable t) {
            setProfileSwitching(false);
            dismissBlockingOverlay(false);
            trace("profile.switch_failed", "requested=" + requested + " reason=exception");
            toast(getString(R.string.variant_final_profile_switch_failed,
                    profileLabel(requested)));
            render();
            return;
        }
        BetterKbService.notifyProfileChanged();
        trace("profile.switch", "requested=" + requested + " active=" + target.active
                + " fallback=" + target.fallback);
        EngineHolder.whenReady(ctx, e -> {
            dismissBlockingOverlay(false);
            setProfileSwitching(false);
            if (isFinishing() || isDestroyed()) return;
            if (e != null && e.isOpen()) {
                bindEngine(e);
                setEngineFailed(false);
                syncStoredTheme();
                lastProfileSwitchResolution = target;
                lastProfileSwitchSummary = profileSwitchSummary(target, e);
                telemetry.timed("profile.ready", "requested=" + requested
                        + " active=" + target.active + " fallback=" + target.fallback
                        + " words=" + e.userWords().size(), profileSwitchStartNanos);
                render();
            } else {
                clearEngine();
                setEngineFailed(true);
                resetNavigationToHome();
                lastProfileSwitchSummary = null;
                lastProfileSwitchResolution = null;
                telemetry.timed("profile.failed", "requested=" + requested
                        + " active=" + target.active + " reason=engine_load",
                        profileSwitchStartNanos);
                toast(getString(R.string.variant_final_profile_switch_failed,
                        profileLabel(requested)));
                render();
            }
        });
    }

    @Override
    public void onDestroy() {
        dismissActiveSheet();
        super.onDestroy();
    }

    public DeveloperController(SettingsHost host, SettingsDependencies deps, SettingsPalette palette,
            SettingsUiKit ui) {
        super(host, deps, palette, ui);
    }

    @Override
    public Screen[] screens() {
        return new Screen[]{Screen.DEVELOPER};
    }

    @Override
    public LinearLayout build(Screen screen) {
        return buildDeveloper();
    }
}
