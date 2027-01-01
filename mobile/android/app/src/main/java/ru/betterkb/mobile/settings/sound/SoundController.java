package ru.betterkb.mobile.settings.sound;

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

/** Settings feature controller for SoundController. */
public final class SoundController extends SettingsFeature {
    private LinearLayout buildSound() {
        LinearLayout page = standardPage(R.string.variant_final_sound_title, 0);
        addSection(content, getString(R.string.variant_final_sound_section));
        MaterialCardView soundCard = ui.card();
        LinearLayout soundCol = ui.column();
        soundCol.setPadding(0, dp(4f), 0, dp(10f));
        boolean soundOn = prefs.getBoolean("sound", true);
        final Slider[] volumeRef = new Slider[1];
        soundCol.addView(ui.switchRow(getString(R.string.variant_final_sound_enabled),
                getString(R.string.variant_final_sound_enabled_sub), soundOn, on -> {
                    prefs.edit().putBoolean("sound", on).apply();
                    Slider slider = volumeRef[0];
                    if (slider != null) {
                        slider.setEnabled(on);
                        slider.setAlpha(on ? 1f : 0.45f);
                    }
                    logSetting("sound", String.valueOf(on));
                    notifyService();
                    return true;
                }));
        ui.addDivider(soundCol, 16f);
        int volume = Math.max(0, Math.min(100,
                Math.round(prefs.getInt("sound_volume", 60) / 5f) * 5));
        LinearLayout volumeBox = ui.column();
        volumeBox.setPadding(dp(16f), dp(10f), dp(16f), dp(8f));
        LinearLayout volumeHead = ui.row();
        volumeHead.addView(ui.heading(getString(R.string.variant_final_sound_volume), 15.5f,
                palette.ink), new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final TextView volumePill = ui.pill(getString(R.string.variant_final_sound_volume_value,
                volume), palette.cardSoft, palette.ink);
        volumeHead.addView(volumePill);
        volumeBox.addView(volumeHead);
        final Slider volumeSlider = ui.slider(0f, 100f, 5f, (float) volume);
        volumeSlider.setEnabled(soundOn);
        volumeSlider.setAlpha(soundOn ? 1f : 0.45f);
        volumeSlider.setContentDescription(getString(R.string.variant_final_sound_volume));
        volumeSlider.addOnChangeListener((slider, value, fromUser) -> {
            if (!fromUser) return;
            int v = Math.max(0, Math.min(100, Math.round(value)));
            volumePill.setText(getString(R.string.variant_final_sound_volume_value, v));
            prefs.edit().putInt("sound_volume", v).apply();
            notifyService();
        });
        volumeSlider.addOnSliderTouchListener(new Slider.OnSliderTouchListener() {
            @Override public void onStartTrackingTouch(@NonNull Slider s) {}
            @Override public void onStopTrackingTouch(@NonNull Slider s) {
                trace("sound.volume", "value=" + prefs.getInt("sound_volume", 60));
            }
        });
        volumeRef[0] = volumeSlider;
        volumeBox.addView(volumeSlider);
        soundCol.addView(volumeBox);
        anchor("slider:volume", volumeBox);
        soundCard.addView(soundCol, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, soundCard, 0f);
        anchor("toggle:sound", soundCard);

        addSection(content, getString(R.string.variant_final_vibration_section));
        MaterialCardView vibrateCard = ui.card();
        LinearLayout vibrateCol = ui.column();
        vibrateCol.setPadding(0, dp(4f), 0, dp(10f));
        boolean vibrateOn = prefs.getBoolean("vibrate", true);
        vibrateCol.addView(ui.switchRow(getString(R.string.variant_final_vibrate_enabled),
                getString(R.string.variant_final_vibrate_enabled_sub), vibrateOn, on -> {
                    prefs.edit().putBoolean("vibrate", on).apply();
                    logSetting("vibrate", String.valueOf(on));
                    notifyService();
                    return true;
                }));
        ui.addDivider(vibrateCol, 16f);
        final LinearLayout[] durationBoxRef = new LinearLayout[1];
        boolean ticksOn = flag("flag_haptic_ticks");
        LinearLayout ticksRow = ui.switchRow(getString(R.string.variant_final_haptic_ticks),
                getString(R.string.variant_final_haptic_ticks_sub), ticksOn, on -> {
                    if (!engine.setSetting("flag_haptic_ticks", on)) return false;
                    engine.flushState();
                    logSetting("haptic_ticks", String.valueOf(on));
                    notifyService();
                    if (durationBoxRef[0] != null) {
                        durationBoxRef[0].setVisibility(on ? View.VISIBLE : View.GONE);
                    }
                    return true;
                });
        vibrateCol.addView(ticksRow);
        anchor("toggle:haptic_ticks", ticksRow);
        ui.addDivider(vibrateCol, 16f);
        int duration = HapticSettings.clampDuration(prefs.getInt(
                HapticSettings.DURATION_KEY, HapticSettings.DEFAULT_DURATION_MS));
        LinearLayout durationBox = ui.column();
        durationBox.setPadding(dp(16f), dp(10f), dp(16f), dp(8f));
        durationBox.setVisibility(ticksOn ? View.VISIBLE : View.GONE);
        LinearLayout durationHead = ui.row();
        durationHead.addView(ui.heading(getString(R.string.variant_final_haptic_duration), 15.5f,
                palette.ink), new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final TextView durationPill = ui.pill(getString(
                R.string.variant_final_haptic_duration_value, duration), palette.cardSoft,
                palette.ink);
        durationHead.addView(durationPill);
        durationBox.addView(durationHead);
        final Slider durationSlider = ui.slider(HapticSettings.MIN_DURATION_MS,
                HapticSettings.MAX_DURATION_MS, 1f, duration);
        durationSlider.setLabelFormatter(v -> getString(
                R.string.variant_final_haptic_duration_value, Math.round(v)));
        durationSlider.setContentDescription(getString(R.string.variant_final_haptic_duration));
        durationSlider.addOnChangeListener((slider, value, fromUser) -> {
            if (!fromUser) return;
            int v = HapticSettings.clampDuration(Math.round(value));
            durationPill.setText(getString(R.string.variant_final_haptic_duration_value, v));
            prefs.edit().putInt(HapticSettings.DURATION_KEY, v).apply();
            notifyService();
        });
        durationSlider.addOnSliderTouchListener(new Slider.OnSliderTouchListener() {
            @Override public void onStartTrackingTouch(@NonNull Slider s) {}
            @Override public void onStopTrackingTouch(@NonNull Slider s) {
                trace("haptic.duration", "value=" + prefs.getInt(
                        HapticSettings.DURATION_KEY, HapticSettings.DEFAULT_DURATION_MS));
            }
        });
        durationBox.addView(durationSlider);
        vibrateCol.addView(durationBox);
        durationBoxRef[0] = durationBox;
        vibrateCard.addView(vibrateCol, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, vibrateCard, 0f);
        anchor("toggle:vibrate", vibrateCard);
        anchor("slider:haptic_duration", durationBox);

        addSection(content, getString(R.string.variant_final_sound_test_section));
        MaterialCardView testCard = ui.card();
        LinearLayout testCol = ui.column();
        testCol.setPadding(dp(16f), dp(14f), dp(16f), dp(14f));
        testCol.addView(ui.heading(getString(R.string.variant_final_sound_test_title), 16f,
                palette.ink));
        TextView testSub = ui.body(getString(R.string.variant_final_sound_test_sub), 12.5f,
                palette.muted);
        LinearLayout.LayoutParams testSubLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        testSubLp.topMargin = dp(3f);
        testCol.addView(testSub, testSubLp);
        final TextView testResult = ui.body(getString(R.string.variant_final_sound_test_idle),
                13f, palette.muted);
        testResult.setPadding(dp(12f), dp(10f), dp(12f), dp(10f));
        testResult.setBackground(ui.rounded(palette.cardSoft, 12f));
        LinearLayout.LayoutParams resultLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        resultLp.topMargin = dp(10f);
        testCol.addView(testResult, resultLp);
        MaterialButton testButton = ui.button(getString(R.string.variant_final_sound_test_button),
                SettingsUiKit.BUTTON_PRIMARY);
        LinearLayout.LayoutParams testBtnLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(48f));
        testBtnLp.topMargin = dp(10f);
        testButton.setOnClickListener(v -> runFeedbackTest(testResult));
        testCol.addView(testButton, testBtnLp);
        testCard.addView(testCol, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, testCard, 0f);
        anchor("sound:test", testCard);
        return page;
    }

    private void runFeedbackTest(TextView resultView) {
        if (resultView == null) return;
        boolean soundOn = prefs.getBoolean("sound", true);
        boolean vibrateOn = prefs.getBoolean("vibrate", true);
        int volume = Math.max(0, Math.min(100, prefs.getInt("sound_volume", 60)));
        int ms = HapticSettings.clampDuration(prefs.getInt(HapticSettings.DURATION_KEY,
                HapticSettings.DEFAULT_DURATION_MS));
        if (!soundOn && !vibrateOn) {
            resultView.setText(R.string.variant_final_sound_test_off);
            resultView.setTextColor(palette.muted);
            toast(getString(R.string.variant_final_sound_test_off));
            trace("sound.test", "result=off sound_on=false vibrate_on=false reason=toggles_off");
            return;
        }
        String soundStatus = getString(R.string.variant_final_sound_test_sound_off);
        String soundReason = "disabled";
        boolean soundStarted = false;
        int streamVolume = -1;
        if (soundOn) {
            prefs.edit().putInt("sound_volume", volume).apply();
            streamVolume = this.audio.streamVolume();
            if (volume <= 0) {
                soundStatus = getString(R.string.variant_final_sound_test_sound_on, 0);
                soundReason = "volume_zero";
            } else {
                boolean started = audio.playPcmBeep(volume);
                if (!started) started = audio.playToneFallback(volume);
                if (started) {
                    soundStarted = true;
                    soundReason = streamVolume == 0 ? "stream_muted" : "played";
                    soundStatus = streamVolume == 0
                            ? getString(R.string.variant_final_sound_test_sound_muted, volume)
                            : getString(R.string.variant_final_sound_test_sound_on, volume);
                } else {
                    soundReason = "failed";
                    soundStatus = getString(R.string.variant_final_sound_test_sound_failed);
                }
            }
        }
        String vibStatus = getString(R.string.variant_final_sound_test_vib_off);
        boolean vibrated = false;
        int vibrateMs = 0;
        if (vibrateOn) {
            vibrateMs = flag("flag_haptic_ticks") ? Math.max(15, ms) : Math.max(35, ms);
            vibrated = audio.vibrate(vibrateMs);
            if (vibrated) {
                vibStatus = getString(R.string.variant_final_sound_test_vib_on, vibrateMs);
            } else {
                vibStatus = getString(R.string.variant_final_sound_test_vib_failed);
            }
        }
        String result = getString(R.string.variant_final_sound_test_result, soundStatus, vibStatus);
        resultView.setText(result);
        resultView.setTextColor(soundStarted || vibrated ? palette.ink : palette.muted);
        toast(getString(R.string.variant_final_sound_test_toast, soundStatus, vibStatus));
        trace("sound.test", "sound_on=" + soundOn + " vibrate_on=" + vibrateOn
                + " ms=" + ms + " volume=" + volume + " stream_volume=" + streamVolume
                + " sound_started=" + soundStarted + " sound_reason=" + soundReason
                + " vibrated=" + vibrated + " vibrate_ms=" + vibrateMs);
    }

    @Override
    public void onStop() {
        audio.release();
    }

    @Override
    public void onDestroy() {
        audio.release();
        super.onDestroy();
    }

    public SoundController(SettingsHost host, SettingsDependencies deps, SettingsPalette palette,
            SettingsUiKit ui) {
        super(host, deps, palette, ui);
    }

    @Override
    public Screen[] screens() {
        return new Screen[]{Screen.SOUND};
    }

    @Override
    public LinearLayout build(Screen screen) {
        return buildSound();
    }
}
