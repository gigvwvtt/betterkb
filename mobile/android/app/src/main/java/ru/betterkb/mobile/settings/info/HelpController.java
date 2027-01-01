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

/** Settings feature controller for HelpController. */
public final class HelpController extends SettingsFeature {
    private final Map<String, Boolean> helpOpen = new HashMap<>();

    private LinearLayout buildHelp() {
        LinearLayout page = standardPage(R.string.variant_final_help_title, 0);
        int[] questions = {R.string.variant_final_help_q1, R.string.variant_final_help_q2,
                R.string.variant_final_help_q3, R.string.variant_final_help_q4,
                R.string.variant_final_help_q5, R.string.variant_final_help_q6,
                R.string.variant_final_help_q7};
        int[] answers = {R.string.variant_final_help_a1, R.string.variant_final_help_a2,
                R.string.variant_final_help_a3, R.string.variant_final_help_a4,
                R.string.variant_final_help_a5, R.string.variant_final_help_a6,
                R.string.variant_final_help_a7};
        for (int i = 0; i < questions.length; i++) {
            final String key = "q" + i;
            MaterialCardView card = ui.card();
            card.setClickable(true);
            card.setFocusable(true);
            card.setRippleColor(ColorStateList.valueOf(palette.withAlpha(palette.ink, 0x16)));
            LinearLayout col = ui.column();
            col.setPadding(dp(14f), dp(10f), dp(14f), dp(10f));
            LinearLayout head = ui.row();
            head.setMinimumHeight(dp(44f));
            head.addView(ui.heading(getString(questions[i]), 14.5f, palette.ink),
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            final ImageView chev = iconView(R.drawable.variant_final_ic_chevron, 20, palette.muted);
            head.addView(chev);
            col.addView(head);
            final TextView answer = ui.body(getString(answers[i]), 13f, palette.muted);
            answer.setLineSpacing(0f, 1.18f);
            LinearLayout.LayoutParams answerLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            answerLp.topMargin = dp(6f);
            boolean open = Boolean.TRUE.equals(helpOpen.get(key));
            answer.setVisibility(open ? View.VISIBLE : View.GONE);
            if (!open) {
                ViewGroup.LayoutParams ansLp = answerLp;
                ansLp.height = 0;
                answer.setLayoutParams(ansLp);
                answer.setAlpha(0f);
            }
            chev.setRotation(open ? 90f : 0f);
            col.addView(answer, answerLp);
            card.addView(col, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            card.setOnClickListener(v -> {
                boolean nowOpen = !Boolean.TRUE.equals(helpOpen.get(key));
                helpOpen.put(key, nowOpen);
                trace("help.toggle", "key=" + key + " open=" + nowOpen);
                chev.animate().rotation(nowOpen ? 90f : 0f)
                        .setDuration(ANIM_FAST_MS).start();
                animateViewVisibility(answer, nowOpen, true, ANIM_EXPAND_MS);
            });
            addCard(content, card, i == 0 ? 6f : 8f);
        }
        addSection(content, getString(R.string.variant_final_help_links_title));
        MaterialCardView links = ui.card();
        LinearLayout list = ui.column();
        list.setPadding(0, dp(4f), 0, dp(4f));
        addHomeRow(list, R.string.variant_final_help_link_typing,
                R.string.variant_final_task_typing_sub, null, true,
                v -> navigate(Screen.TEXT, null));
        ui.addDivider(list, 16f);
        addHomeRow(list, R.string.variant_final_help_link_appearance,
                R.string.variant_final_task_appearance_sub, null, true,
                v -> navigate(Screen.APPEARANCE, null));
        ui.addDivider(list, 16f);
        addHomeRow(list, R.string.variant_final_help_link_about,
                R.string.variant_final_task_about_sub, null, true,
                v -> navigate(Screen.ABOUT, null));
        links.addView(list, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(content, links, 0f);
        return page;
    }

    public HelpController(SettingsHost host, SettingsDependencies deps, SettingsPalette palette,
            SettingsUiKit ui) {
        super(host, deps, palette, ui);
    }

    @Override
    public Screen[] screens() {
        return new Screen[]{Screen.HELP};
    }

    @Override
    public LinearLayout build(Screen screen) {
        return buildHelp();
    }
}
