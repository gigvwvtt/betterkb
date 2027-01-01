package ru.betterkb.mobile.settings.variant;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.media.AudioManager;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import ru.betterkb.mobile.BetterKbService;
import ru.betterkb.mobile.BuildConfig;
import ru.betterkb.mobile.R;
import ru.betterkb.mobile.engine.DataProfile;
import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.engine.EngineHolder;
import ru.betterkb.mobile.logging.DebugLog;
import ru.betterkb.mobile.logging.DebugMetrics;
import ru.betterkb.mobile.settings.HapticSettings;
import ru.betterkb.mobile.settings.LicenseCatalog;
import ru.betterkb.mobile.settings.QuickActionsPrefs;
import ru.betterkb.mobile.ui.UiDialogs;

/** Secondary screens for variant C: sound, language, dictionary, quick actions, help, about, licenses, debug. */
final class VariantCOtherScreens {
    private VariantCOtherScreens() {}

    private static final class Page {
        LinearLayout root;
        LinearLayout content;
    }

    private static Page page(SettingsVariantCActivity a, int kickerRes, int titleRes,
            int subtitleRes) {
        Page page = new Page();
        page.root = a.ui.column();
        page.root.setBackgroundColor(VariantCPalette.PAPER);
        String subtitle = subtitleRes == 0 ? null : a.getString(subtitleRes);
        page.root.addView(a.screenHeader(a.getString(kickerRes), a.getString(titleRes),
                subtitle));
        ScrollView scroll = new ScrollView(a);
        scroll.setFillViewport(true);
        scroll.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        scroll.setClipToPadding(false);
        page.content = a.ui.column();
        page.content.setPadding(a.ui.dp(16f), a.ui.dp(4f), a.ui.dp(16f), a.ui.dp(28f));
        scroll.addView(page.content, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        page.root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        a.activeScroll = scroll;
        return page;
    }

    private static MaterialCardView card(SettingsVariantCActivity a, int paddingDp) {
        MaterialCardView card = a.ui.outlinedCard(VariantCPalette.CARD,
                VariantCPalette.LINE, 20f);
        LinearLayout box = a.ui.column();
        box.setPadding(a.ui.dp(paddingDp), a.ui.dp(paddingDp),
                a.ui.dp(paddingDp), a.ui.dp(paddingDp));
        card.addView(box);
        return card;
    }

    private static LinearLayout cardBox(MaterialCardView card) {
        return (LinearLayout) card.getChildAt(0);
    }

    private static void addSectionTitle(SettingsVariantCActivity a, LinearLayout parent,
            int textRes) {
        TextView view = a.ui.sectionLabel(a.getString(textRes).toUpperCase(
                Locale.forLanguageTag("ru")));
        view.setPadding(a.ui.dp(2f), a.ui.dp(18f), 0, a.ui.dp(6f));
        parent.addView(view);
    }

    private static void styleSeekBar(SettingsVariantCActivity a, SeekBar seekBar) {
        seekBar.setProgressTintList(VariantCPalette.color(VariantCPalette.CORAL));
        seekBar.setThumbTintList(VariantCPalette.color(VariantCPalette.CORAL));
        seekBar.setProgressBackgroundTintList(VariantCPalette.color(VariantCPalette.LINE));
        seekBar.setPadding(0, 0, 0, 0);
    }

    private static void compactButton(MaterialButton button, SettingsVariantCActivity a) {
        button.setTextSize(12.5f);
        button.setPadding(a.ui.dp(8f), a.ui.dp(10f), a.ui.dp(8f), a.ui.dp(10f));
    }

    // ------------------------------------------------------------------ sound

    static View buildSound(SettingsVariantCActivity a) {
        final Engine engine = a.engine;
        final android.content.SharedPreferences prefs = a.prefs;
        Page p = page(a, R.string.variant_c_sound_kicker, R.string.variant_c_sound_title,
                R.string.variant_c_sound_subtitle);
        final VariantCWidgets ui = a.ui;

        TextView testSection = ui.sectionLabel(a.getString(R.string.variant_c_sound_test_section));
        testSection.setPadding(ui.dp(2f), ui.dp(6f), 0, ui.dp(6f));
        p.content.addView(testSection);
        MaterialCardView testCard = card(a, 14);
        LinearLayout testBox = cardBox(testCard);
        testBox.addView(ui.text(a.getString(R.string.variant_c_sound_test_title), 15f,
                VariantCPalette.INK, 2));
        TextView testDesc = ui.body(a.getString(R.string.variant_c_sound_test_desc));
        testDesc.setPadding(0, ui.dp(4f), 0, ui.dp(10f));
        testBox.addView(testDesc);
        final TextView testStatus = ui.text("", 12.5f, VariantCPalette.TEAL, 1);
        testStatus.setPadding(0, ui.dp(8f), 0, 0);
        testStatus.setVisibility(View.GONE);

        LinearLayout testRow = ui.row();
        MaterialButton keyTest = ui.primaryButton(a.getString(R.string.variant_c_sound_test_button));
        compactButton(keyTest, a);
        MaterialButton tickTest = ui.secondaryButton(
                a.getString(R.string.variant_c_sound_test_tick_button));
        compactButton(tickTest, a);
        testRow.addView(keyTest, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams gap = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        gap.leftMargin = ui.dp(8f);
        testRow.addView(tickTest, gap);
        testBox.addView(testRow);
        testBox.addView(testStatus);
        p.content.addView(testCard);

        keyTest.setOnClickListener(v -> {
            boolean sound = prefs.getBoolean("sound", true);
            boolean vibrate = prefs.getBoolean("vibrate", true);
            if (!sound && !vibrate) {
                a.toast(a.getString(R.string.variant_c_sound_test_off));
                return;
            }
            if (sound) {
                AudioManager audio = (AudioManager) a.getSystemService(Context.AUDIO_SERVICE);
                if (audio != null) {
                    int volume = Math.max(0, Math.min(100, prefs.getInt("sound_volume", 60)));
                    audio.playSoundEffect(AudioManager.FX_KEY_CLICK, volume / 100f);
                }
            }
            if (vibrate) vibrate(a, 20L);
            testStatus.setVisibility(View.VISIBLE);
            testStatus.setText(a.getString(R.string.variant_c_sound_test_done,
                    a.getString(sound ? R.string.variant_c_on : R.string.variant_c_off),
                    a.getString(vibrate ? R.string.variant_c_on : R.string.variant_c_off)));
            a.track("variant.c.sound.test",
                    "ev=variant.c.sound.test sound=" + sound + " vibrate=" + vibrate);
        });
        tickTest.setOnClickListener(v -> {
            boolean ticks = engine.flag("flag_haptic_ticks");
            if (!ticks) {
                a.toast(a.getString(R.string.variant_c_sound_tick_off_toast));
                return;
            }
            if (!prefs.getBoolean("vibrate", true)) {
                a.toast(a.getString(R.string.variant_c_sound_vibrate_off_toast));
                return;
            }
            int configured = HapticSettings.clampDuration(prefs.getInt(
                    HapticSettings.DURATION_KEY, HapticSettings.DEFAULT_DURATION_MS));
            int ms = HapticSettings.tickDuration(configured,
                    HapticSettings.TICK_GESTURE_NOMINAL_MS);
            vibrate(a, ms);
            testStatus.setVisibility(View.VISIBLE);
            testStatus.setText(a.getString(R.string.variant_c_sound_tick_done, ms));
            a.track("variant.c.sound.tick_test", "ev=variant.c.sound.tick_test duration_ms=" + ms);
        });

        addSectionTitle(a, p.content, R.string.variant_c_sound_volume_section);
        MaterialCardView controls = card(a, 14);
        LinearLayout controlsBox = cardBox(controls);

        View soundRow = ui.toggleRow(a.getString(R.string.variant_c_sound_toggle_sound),
                a.getString(R.string.variant_c_sound_toggle_sound_desc),
                prefs.getBoolean("sound", true), true, checked -> {
                    prefs.edit().putBoolean("sound", checked).apply();
                    a.settingsChanged();
                    a.track("variant.c.sound.toggle", "ev=variant.c.sound.toggle key=sound value="
                            + checked);
                });
        controlsBox.addView(soundRow);

        LinearLayout volumeBox = ui.column();
        volumeBox.setPadding(0, ui.dp(8f), 0, ui.dp(8f));
        LinearLayout volumeHead = ui.row();
        volumeHead.addView(ui.text(a.getString(R.string.variant_c_sound_volume), 14.5f,
                VariantCPalette.INK, 1), new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final int initialVolume = Math.max(0, Math.min(100, prefs.getInt("sound_volume", 60)));
        final TextView volumeValue = ui.text(
                a.getString(R.string.variant_c_sound_volume_value, initialVolume),
                12.5f, VariantCPalette.CORAL_DARK, 2);
        volumeHead.addView(volumeValue);
        volumeBox.addView(volumeHead);
        SeekBar volumeSeek = new SeekBar(a);
        styleSeekBar(a, volumeSeek);
        volumeSeek.setMax(100);
        volumeSeek.setProgress(initialVolume);
        volumeSeek.setContentDescription(a.getString(R.string.variant_c_sound_volume_desc));
        volumeSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int value, boolean fromUser) {
                if (!fromUser) return;
                int clamped = Math.max(0, Math.min(100, value));
                prefs.edit().putInt("sound_volume", clamped).apply();
                volumeValue.setText(a.getString(R.string.variant_c_sound_volume_value, clamped));
                a.settingsChanged();
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {
                a.track("variant.c.sound.volume",
                        "ev=variant.c.sound.volume value=" + seekBar.getProgress());
            }
        });
        volumeBox.addView(volumeSeek);
        controlsBox.addView(volumeBox);
        controlsBox.addView(ui.divider());

        View vibrateRow = ui.toggleRow(a.getString(R.string.variant_c_sound_toggle_vibrate),
                a.getString(R.string.variant_c_sound_toggle_vibrate_desc),
                prefs.getBoolean("vibrate", true), false, checked -> {
                    prefs.edit().putBoolean("vibrate", checked).apply();
                    a.settingsChanged();
                    a.track("variant.c.sound.toggle", "ev=variant.c.sound.toggle key=vibrate value="
                            + checked);
                });
        controlsBox.addView(vibrateRow);
        p.content.addView(controls);

        addSectionTitle(a, p.content, R.string.variant_c_sound_ticks_section);
        MaterialCardView ticksCard = card(a, 14);
        LinearLayout ticksBox = cardBox(ticksCard);
        final boolean ticksOn = engine.flag("flag_haptic_ticks");

        LinearLayout durationBox = ui.column();
        durationBox.setPadding(0, ui.dp(8f), 0, ui.dp(6f));
        durationBox.setVisibility(ticksOn ? View.VISIBLE : View.GONE);
        LinearLayout durationHead = ui.row();
        durationHead.addView(ui.text(a.getString(R.string.variant_c_sound_duration), 14.5f,
                VariantCPalette.INK, 1), new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final int initialDuration = HapticSettings.clampDuration(prefs.getInt(
                HapticSettings.DURATION_KEY, HapticSettings.DEFAULT_DURATION_MS));
        final TextView durationValue = ui.text(
                a.getString(R.string.variant_c_sound_duration_value, initialDuration),
                12.5f, VariantCPalette.CORAL_DARK, 2);
        durationHead.addView(durationValue);
        durationBox.addView(durationHead);
        SeekBar durationSeek = new SeekBar(a);
        styleSeekBar(a, durationSeek);
        durationSeek.setMax(HapticSettings.MAX_DURATION_MS - 1);
        durationSeek.setProgress(initialDuration - 1);
        durationSeek.setContentDescription(a.getString(R.string.variant_c_sound_duration_desc));
        durationSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (!fromUser) return;
                int ms = HapticSettings.clampDuration(progress + 1);
                prefs.edit().putInt(HapticSettings.DURATION_KEY, ms).apply();
                durationValue.setText(a.getString(
                        R.string.variant_c_sound_duration_value, ms));
                a.settingsChanged();
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {
                int ms = HapticSettings.clampDuration(seekBar.getProgress() + 1);
                a.track("variant.c.sound.duration",
                        "ev=variant.c.sound.duration duration_ms=" + ms);
            }
        });
        durationBox.addView(durationSeek);
        TextView durationDesc = ui.text(a.getString(R.string.variant_c_sound_duration_desc),
                11.5f, VariantCPalette.MUTED, 0);
        durationBox.addView(durationDesc);

        View ticksRow = ui.toggleRow(a.getString(R.string.variant_c_sound_toggle_ticks),
                a.getString(R.string.variant_c_sound_toggle_ticks_desc),
                ticksOn, true, checked -> {
                    boolean ok = engine.setSetting("flag_haptic_ticks", checked);
                    if (!ok) {
                        a.toast(a.getString(R.string.variant_c_toggle_failed,
                                a.getString(R.string.variant_c_sound_toggle_ticks)));
                        a.refreshCurrentScreen();
                        return;
                    }
                    engine.flushState();
                    a.settingsChanged();
                    durationBox.setVisibility(checked ? View.VISIBLE : View.GONE);
                    a.track("variant.c.sound.toggle",
                            "ev=variant.c.sound.toggle key=haptic_ticks value=" + checked);
                });
        ticksBox.addView(ticksRow);
        ticksBox.addView(durationBox);
        p.content.addView(ticksCard);
        return p.root;
    }

    private static void vibrate(SettingsVariantCActivity a, long ms) {
        try {
            Vibrator vibrator = null;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                VibratorManager manager = (VibratorManager) a.getSystemService(
                        Context.VIBRATOR_MANAGER_SERVICE);
                if (manager != null) vibrator = manager.getDefaultVibrator();
            } else {
                vibrator = (Vibrator) a.getSystemService(Context.VIBRATOR_SERVICE);
            }
            if (vibrator != null && vibrator.hasVibrator()) {
                vibrator.vibrate(VibrationEffect.createOneShot(
                        Math.max(1L, ms), VibrationEffect.DEFAULT_AMPLITUDE));
            }
        } catch (RuntimeException ignored) {
        }
    }

    // --------------------------------------------------------------- language

    static View buildLanguage(SettingsVariantCActivity a) {
        final Engine engine = a.engine;
        final android.content.SharedPreferences prefs = a.prefs;
        final VariantCWidgets ui = a.ui;
        Page p = page(a, R.string.variant_c_language_kicker,
                R.string.variant_c_language_title, R.string.variant_c_language_subtitle);

        addSectionTitle(a, p.content, R.string.variant_c_language_section);
        MaterialCardView languageCard = card(a, 14);
        LinearLayout languageBox = cardBox(languageCard);
        TextView languageDesc = ui.body(a.getString(R.string.variant_c_lang_switch_desc));
        languageDesc.setPadding(0, 0, 0, ui.dp(8f));
        languageBox.addView(languageDesc);
        String currentLang = "en".equalsIgnoreCase(engine.lang()) ? "en" : "ru";
        VariantCSegmented langSeg = new VariantCSegmented(a,
                new String[]{a.getString(R.string.variant_c_lang_ru),
                        a.getString(R.string.variant_c_lang_en)},
                new String[]{"ru", "en"}, currentLang, value -> {
                    boolean ok = engine.setLanguage(value);
                    if (!ok) {
                        a.toast(a.getString(R.string.variant_c_toggle_failed,
                                a.getString(R.string.variant_c_language_title)));
                        a.refreshCurrentScreen();
                        return;
                    }
                    prefs.edit().putString("language", value).apply();
                    engine.flushState();
                    a.settingsChanged();
                    a.track("variant.c.language.change",
                            "ev=variant.c.language.change lang=" + value);
                });
        languageBox.addView(langSeg);
        p.content.addView(languageCard);

        addSectionTitle(a, p.content, R.string.variant_c_layout_section);
        MaterialCardView layoutCard = card(a, 14);
        LinearLayout layoutBox = cardBox(layoutCard);

        View phoneticRow = ui.toggleRow(a.getString(R.string.variant_c_phonetic),
                a.getString(R.string.variant_c_phonetic_desc),
                engine.phonetic(), true, checked -> {
                    boolean ok = engine.setPhonetic(checked);
                    if (!ok) {
                        a.toast(a.getString(R.string.variant_c_toggle_failed,
                                a.getString(R.string.variant_c_phonetic)));
                        a.refreshCurrentScreen();
                        return;
                    }
                    engine.flushState();
                    a.settingsChanged();
                    a.track("variant.c.phonetic.change",
                            "ev=variant.c.phonetic.change value=" + checked);
                });
        layoutBox.addView(phoneticRow);

        LinearLayout spaceBox = ui.column();
        spaceBox.setPadding(0, ui.dp(8f), 0, ui.dp(10f));
        spaceBox.addView(ui.text(a.getString(R.string.variant_c_space_label), 14.5f,
                VariantCPalette.INK, 1));
        TextView spaceDesc = ui.body(a.getString(R.string.variant_c_space_label_desc));
        spaceDesc.setPadding(0, ui.dp(2f), 0, ui.dp(6f));
        spaceBox.addView(spaceDesc);
        String currentSpace = prefs.getString("space_label", "layout");
        if (!"app".equals(currentSpace) && !"off".equals(currentSpace)) currentSpace = "layout";
        spaceBox.addView(new VariantCSegmented(a,
                new String[]{a.getString(R.string.variant_c_space_layout),
                        a.getString(R.string.variant_c_space_app),
                        a.getString(R.string.variant_c_space_off)},
                new String[]{"layout", "app", "off"}, currentSpace, value -> {
                    prefs.edit().putString("space_label", value).apply();
                    a.settingsChanged();
                    a.track("variant.c.space_label.change",
                            "ev=variant.c.space_label.change value=" + value);
                }));
        layoutBox.addView(spaceBox);
        layoutBox.addView(ui.divider());

        LinearLayout oneHandBox = ui.column();
        oneHandBox.setPadding(0, ui.dp(10f), 0, ui.dp(4f));
        oneHandBox.addView(ui.text(a.getString(R.string.variant_c_onehand), 14.5f,
                VariantCPalette.INK, 1));
        TextView oneDesc = ui.body(a.getString(R.string.variant_c_onehand_desc));
        oneDesc.setPadding(0, ui.dp(2f), 0, ui.dp(6f));
        oneHandBox.addView(oneDesc);
        String currentSide = prefs.getString("one_handed_side", "off");
        if (!"left".equals(currentSide) && !"right".equals(currentSide)) currentSide = "off";
        oneHandBox.addView(new VariantCSegmented(a,
                new String[]{a.getString(R.string.variant_c_onehand_full),
                        a.getString(R.string.variant_c_onehand_left),
                        a.getString(R.string.variant_c_onehand_right)},
                new String[]{"off", "left", "right"}, currentSide, value -> {
                    prefs.edit().putString("one_handed_side", value).apply();
                    a.settingsChanged();
                    a.track("variant.c.one_handed.change",
                            "ev=variant.c.one_handed.change side=" + value);
                }));
        layoutBox.addView(oneHandBox);
        p.content.addView(layoutCard);
        return p.root;
    }

    // ------------------------------------------------------------- dictionary

    static View buildDictionary(SettingsVariantCActivity a) {
        final Engine engine = a.engine;
        final VariantCWidgets ui = a.ui;
        Page p = page(a, R.string.variant_c_dictionary_kicker,
                R.string.variant_c_dictionary_title, R.string.variant_c_dictionary_subtitle);

        MaterialCardView statsCard = ui.outlinedCard(VariantCPalette.CARD,
                VariantCPalette.LINE, 20f);
        LinearLayout statsRow = ui.row();
        statsRow.setPadding(ui.dp(8f), ui.dp(10f), ui.dp(8f), ui.dp(10f));
        addStat(statsRow, a, engine.userWords().size(), R.string.variant_c_dict_users);
        addStat(statsRow, a, engine.blockedWords().size(), R.string.variant_c_dict_blocked);
        addStat(statsRow, a, engine.learnedWords().size(), R.string.variant_c_dict_learned);
        statsCard.addView(statsRow);
        p.content.addView(statsCard);

        MaterialCardView inputCard = ui.outlinedCard(VariantCPalette.CARD,
                VariantCPalette.LINE, 20f);
        LinearLayout inputBox = ui.column();
        inputBox.setPadding(ui.dp(14f), ui.dp(14f), ui.dp(14f), ui.dp(14f));
        EditText input = ui.field(a.getString(R.string.variant_c_dict_add_hint),
                a.getString(R.string.variant_c_dict_input_cd));
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        inputBox.addView(input);

        LinearLayout row1 = ui.row();
        MaterialButton add = ui.primaryButton(a.getString(R.string.variant_c_dict_add));
        compactButton(add, a);
        MaterialButton remove = ui.secondaryButton(a.getString(R.string.variant_c_dict_remove));
        compactButton(remove, a);
        row1.addView(add, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams gap = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        gap.leftMargin = ui.dp(8f);
        row1.addView(remove, gap);
        inputBox.addView(row1, topMargin(ui, ui.dp(8f)));

        LinearLayout row2 = ui.row();
        MaterialButton block = ui.secondaryButton(a.getString(R.string.variant_c_dict_block));
        compactButton(block, a);
        MaterialButton unblock = ui.secondaryButton(
                a.getString(R.string.variant_c_dict_unblock));
        compactButton(unblock, a);
        row2.addView(block, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams gap2 = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        gap2.leftMargin = ui.dp(8f);
        row2.addView(unblock, gap2);
        inputBox.addView(row2, topMargin(ui, ui.dp(8f)));

        add.setOnClickListener(v -> dictionaryAction(a, input, "add"));
        remove.setOnClickListener(v -> dictionaryAction(a, input, "remove"));
        block.setOnClickListener(v -> dictionaryAction(a, input, "block"));
        unblock.setOnClickListener(v -> dictionaryAction(a, input, "unblock"));
        inputCard.addView(inputBox);
        p.content.addView(inputCard, topMargin(ui, ui.dp(10f)));

        MaterialButton full = ui.secondaryButton(
                a.getString(R.string.variant_c_dict_open_full));
        full.setContentDescription(a.getString(R.string.variant_c_dict_open_full) + ", "
                + a.getString(R.string.variant_c_dict_open_full_summary));
        full.setOnClickListener(v -> {
            a.track("variant.c.dictionary.full_editor", "ev=variant.c.dictionary full_editor=true");
            UiDialogs.showDictionary(a, null);
        });
        p.content.addView(full, topMargin(ui, ui.dp(10f)));

        addSectionTitle(a, p.content, R.string.variant_c_dict_users_section);
        List<String> users = engine.userWords();
        if (users.isEmpty()) {
            TextView empty = ui.body(a.getString(R.string.variant_c_dict_empty_users));
            empty.setPadding(ui.dp(2f), ui.dp(4f), 0, ui.dp(4f));
            p.content.addView(empty);
        } else {
            MaterialCardView list = ui.outlinedCard(VariantCPalette.CARD,
                    VariantCPalette.LINE, 20f);
            LinearLayout listBox = ui.column();
            listBox.setPadding(ui.dp(12f), 0, ui.dp(8f), 0);
            int limit = Math.min(60, users.size());
            for (int i = 0; i < limit; i++) {
                if (i > 0) listBox.addView(ui.divider());
                addWordRow(a, listBox, users.get(i), false);
            }
            if (users.size() > limit) {
                TextView more = ui.body(a.getString(R.string.variant_c_dict_more,
                        users.size() - limit));
                more.setPadding(ui.dp(4f), ui.dp(8f), 0, ui.dp(8f));
                listBox.addView(more);
            }
            list.addView(listBox);
            p.content.addView(list);
        }

        addSectionTitle(a, p.content, R.string.variant_c_dict_blocked_section);
        List<String> blocked = engine.blockedWords();
        if (blocked.isEmpty()) {
            TextView empty = ui.body(a.getString(R.string.variant_c_dict_empty_blocked));
            empty.setPadding(ui.dp(2f), ui.dp(4f), 0, ui.dp(4f));
            p.content.addView(empty);
        } else {
            MaterialCardView list = ui.outlinedCard(VariantCPalette.CARD,
                    VariantCPalette.LINE, 20f);
            LinearLayout listBox = ui.column();
            listBox.setPadding(ui.dp(12f), 0, ui.dp(8f), 0);
            int limit = Math.min(60, blocked.size());
            for (int i = 0; i < limit; i++) {
                if (i > 0) listBox.addView(ui.divider());
                addWordRow(a, listBox, blocked.get(i), true);
            }
            if (blocked.size() > limit) {
                TextView more = ui.body(a.getString(R.string.variant_c_dict_more,
                        blocked.size() - limit));
                more.setPadding(ui.dp(4f), ui.dp(8f), 0, ui.dp(8f));
                listBox.addView(more);
            }
            list.addView(listBox);
            p.content.addView(list);
        }
        return p.root;
    }

    private static LinearLayout.LayoutParams topMargin(VariantCWidgets ui, int margin) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = margin;
        return lp;
    }

    private static void addStat(LinearLayout row, SettingsVariantCActivity a, int value,
            int labelRes) {
        LinearLayout box = a.ui.column();
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setPadding(0, a.ui.dp(4f), 0, a.ui.dp(4f));
        TextView number = a.ui.text(String.valueOf(value), 22f, VariantCPalette.INK, 2);
        number.setGravity(Gravity.CENTER);
        box.addView(number);
        TextView label = a.ui.text(a.getString(labelRes), 11f, VariantCPalette.MUTED, 0);
        label.setGravity(Gravity.CENTER);
        label.setPadding(0, a.ui.dp(2f), 0, 0);
        box.addView(label);
        row.addView(box, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    }

    private static void addWordRow(SettingsVariantCActivity a, LinearLayout parent,
            String word, boolean blocked) {
        final Engine engine = a.engine;
        VariantCWidgets ui = a.ui;
        LinearLayout row = ui.row();
        row.setMinimumHeight(ui.dp(52f));
        TextView label = ui.text(word, 14.5f, VariantCPalette.INK, 0);
        label.setSingleLine(true);
        label.setEllipsize(android.text.TextUtils.TruncateAt.END);
        label.setPadding(ui.dp(2f), 0, ui.dp(6f), 0);
        row.addView(label, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (blocked) {
            TextView action = wordAction(a, a.getString(R.string.variant_c_dict_row_unblock),
                    a.getString(R.string.variant_c_dict_cd_unblock, word));
            action.setOnClickListener(v -> {
                boolean ok = engine.unblockWord(word);
                finishDictionaryAction(a, "unblock", word, ok,
                        R.string.variant_c_dict_unblocked_done);
            });
            row.addView(action);
        } else {
            TextView block = wordAction(a, a.getString(R.string.variant_c_dict_row_block),
                    a.getString(R.string.variant_c_dict_cd_block, word));
            block.setOnClickListener(v -> {
                boolean ok = engine.blockWord(word);
                finishDictionaryAction(a, "block", word, ok,
                        R.string.variant_c_dict_blocked_done);
            });
            row.addView(block);
            TextView remove = wordAction(a, a.getString(R.string.variant_c_dict_row_remove),
                    a.getString(R.string.variant_c_dict_cd_remove, word));
            remove.setOnClickListener(v -> {
                boolean ok = engine.removeWord(word);
                finishDictionaryAction(a, "remove", word, ok,
                        R.string.variant_c_dict_removed);
            });
            row.addView(remove);
        }
        parent.addView(row);
    }

    private static TextView wordAction(SettingsVariantCActivity a, String label, String cd) {
        TextView action = a.ui.text(label, 12f, VariantCPalette.CORAL_DARK, 1);
        action.setGravity(Gravity.CENTER);
        action.setSingleLine(true);
        action.setMinHeight(a.ui.dp(48f));
        action.setMinWidth(a.ui.dp(48f));
        action.setPadding(a.ui.dp(8f), 0, a.ui.dp(8f), 0);
        action.setClickable(true);
        action.setFocusable(true);
        action.setContentDescription(cd);
        action.setBackground(VariantCPalette.ripple(a,
                new android.graphics.drawable.GradientDrawable(), 0x1F1F1B16));
        return action;
    }

    private static void dictionaryAction(SettingsVariantCActivity a, EditText input,
            String action) {
        String word = input.getText() == null ? "" : input.getText().toString().trim();
        if (word.isEmpty()) {
            a.toast(a.getString(R.string.variant_c_dict_empty_word));
            return;
        }
        Engine engine = a.engine;
        boolean ok;
        int doneRes;
        switch (action) {
            case "remove":
                ok = engine.removeWord(word);
                doneRes = R.string.variant_c_dict_removed;
                break;
            case "block":
                ok = engine.blockWord(word);
                doneRes = R.string.variant_c_dict_blocked_done;
                break;
            case "unblock":
                ok = engine.unblockWord(word);
                doneRes = R.string.variant_c_dict_unblocked_done;
                break;
            default:
                ok = engine.addWord(word);
                doneRes = R.string.variant_c_dict_added;
                break;
        }
        finishDictionaryAction(a, action, word, ok, doneRes);
    }

    private static void finishDictionaryAction(SettingsVariantCActivity a, String action,
            String word, boolean ok, int doneRes) {
        if (ok) {
            a.engine.flushState();
            a.settingsChanged();
            a.track("variant.c.dictionary.action",
                    "ev=variant.c.dictionary.action action=" + action + " ok=true len="
                            + (word == null ? 0 : word.length()));
            a.toast(a.getString(doneRes, word));
        } else {
            a.track("variant.c.dictionary.action",
                    "ev=variant.c.dictionary.action action=" + action + " ok=false len="
                            + (word == null ? 0 : word.length()));
            a.toast(a.getString(R.string.variant_c_toggle_failed, word));
        }
        a.refreshCurrentScreen();
    }

    // ----------------------------------------------------------- quick actions

    static View buildQuickActions(SettingsVariantCActivity a) {
        final VariantCWidgets ui = a.ui;
        Page p = page(a, R.string.variant_c_quick_kicker,
                R.string.variant_c_quick_title, R.string.variant_c_quick_subtitle);

        TextView hint = ui.body(a.getString(R.string.variant_c_quick_hint));
        hint.setPadding(ui.dp(2f), ui.dp(2f), ui.dp(2f), ui.dp(10f));
        p.content.addView(hint);

        List<String> saved = QuickActionsPrefs.load(a);
        final Set<String> enabled = new LinkedHashSet<>(saved);
        final List<String> order = new ArrayList<>(saved);
        for (String action : QuickActionsPrefs.ACTIONS) {
            if (!order.contains(action)) order.add(action);
        }
        final LinearLayout listBox = ui.column();
        listBox.setPadding(ui.dp(10f), 0, ui.dp(8f), 0);
        final Runnable[] refresh = new Runnable[1];
        refresh[0] = () -> {
            listBox.removeAllViews();
            for (int i = 0; i < order.size(); i++) {
                final int index = i;
                final String action = order.get(i);
                if (i > 0) listBox.addView(ui.divider());
                LinearLayout row = new LinearLayout(a);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setMinimumHeight(ui.dp(64f));
                row.setPadding(0, ui.dp(4f), 0, ui.dp(4f));
                LinearLayout labels = ui.column();
                final String actionName = actionLabel(a, action);
                TextView titleView = ui.text(actionName, 14.5f,
                        VariantCPalette.INK, 1);
                labels.addView(titleView);
                TextView desc = ui.text(actionDesc(a, action), 11.5f,
                        VariantCPalette.MUTED, 0);
                desc.setMaxLines(2);
                desc.setEllipsize(android.text.TextUtils.TruncateAt.END);
                desc.setPadding(0, ui.dp(1f), ui.dp(4f), 0);
                labels.addView(desc);
                row.addView(labels, new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                com.google.android.material.switchmaterial.SwitchMaterial toggle =
                        new com.google.android.material.switchmaterial.SwitchMaterial(a);
                toggle.setChecked(enabled.contains(action));
                toggle.setContentDescription(actionName);
                toggle.setOnCheckedChangeListener((buttonView, checked) -> {
                    if (checked) enabled.add(action);
                    else enabled.remove(action);
                    saveQuickActions(a, order, enabled);
                });
                row.addView(toggle);

                FrameLayout48 up = new FrameLayout48(a,
                        R.drawable.variant_c_ic_arrow_up,
                        a.getString(R.string.variant_c_quick_cd_up, actionName),
                        index > 0, v -> {
                            if (index <= 0) return;
                            String item = order.remove(index);
                            order.add(index - 1, item);
                            saveQuickActions(a, order, enabled);
                            refresh[0].run();
                        });
                row.addView(up.view);
                FrameLayout48 down = new FrameLayout48(a,
                        R.drawable.variant_c_ic_arrow_down,
                        a.getString(R.string.variant_c_quick_cd_down, actionName),
                        index < order.size() - 1, v -> {
                            if (index >= order.size() - 1) return;
                            String item = order.remove(index);
                            order.add(index + 1, item);
                            saveQuickActions(a, order, enabled);
                            refresh[0].run();
                        });
                row.addView(down.view);
                listBox.addView(row);
            }
        };
        refresh[0].run();
        MaterialCardView card = ui.outlinedCard(VariantCPalette.CARD,
                VariantCPalette.LINE, 20f);
        card.addView(listBox);
        p.content.addView(card);
        return p.root;
    }

    private static final class FrameLayout48 {
        final android.widget.FrameLayout view;

        FrameLayout48(SettingsVariantCActivity a, int iconRes, String description,
                boolean enabled, View.OnClickListener click) {
            view = new android.widget.FrameLayout(a);
            view.setLayoutParams(new LinearLayout.LayoutParams(a.ui.dp(48f), a.ui.dp(48f)));
            view.setContentDescription(description);
            view.setClickable(enabled);
            view.setFocusable(enabled);
            view.setEnabled(enabled);
            view.setAlpha(enabled ? 1f : 0.3f);
            view.setBackground(VariantCPalette.ripple(a,
                    VariantCPalette.circle(a, VariantCPalette.SOFT_BG), 0x331F1B16));
            ImageView icon = new ImageView(a);
            icon.setImageResource(iconRes);
            icon.setImageTintList(VariantCPalette.color(VariantCPalette.INK));
            icon.setLayoutParams(new android.widget.FrameLayout.LayoutParams(
                    a.ui.dp(20f), a.ui.dp(20f), Gravity.CENTER));
            view.addView(icon);
            view.setOnClickListener(click);
        }
    }

    private static String actionLabel(SettingsVariantCActivity a, String action) {
        switch (action) {
            case "clipboard": return a.getString(R.string.variant_c_action_clipboard);
            case "editor": return a.getString(R.string.variant_c_action_editor);
            case "launcher": return a.getString(R.string.variant_c_action_launcher);
            case "themes": return a.getString(R.string.variant_c_action_themes);
            case "settings":
            default: return a.getString(R.string.variant_c_action_settings);
        }
    }

    private static String actionDesc(SettingsVariantCActivity a, String action) {
        switch (action) {
            case "clipboard": return a.getString(R.string.variant_c_action_clipboard_desc);
            case "editor": return a.getString(R.string.variant_c_action_editor_desc);
            case "launcher": return a.getString(R.string.variant_c_action_launcher_desc);
            case "themes": return a.getString(R.string.variant_c_action_themes_desc);
            case "settings":
            default: return a.getString(R.string.variant_c_action_settings_desc);
        }
    }

    private static void saveQuickActions(SettingsVariantCActivity a, List<String> order,
            Set<String> enabled) {
        List<String> saved = new ArrayList<>();
        for (String item : order) {
            if (enabled.contains(item)) saved.add(item);
        }
        QuickActionsPrefs.save(a, saved);
        a.settingsChanged();
        a.track("variant.c.quick_actions", "ev=variant.c.quick_actions order="
                + QuickActionsPrefs.serialize(order) + " enabled=" + saved.size());
    }

    // ------------------------------------------------------------------ help

    static View buildHelp(SettingsVariantCActivity a) {
        final VariantCWidgets ui = a.ui;
        Page p = page(a, R.string.variant_c_help_kicker,
                R.string.variant_c_help_title, R.string.variant_c_help_subtitle);
        MaterialCardView intro = ui.outlinedCard(VariantCPalette.CARD,
                VariantCPalette.LINE, 20f);
        TextView introText = ui.body(a.getString(R.string.variant_c_help_intro));
        introText.setPadding(ui.dp(14f), ui.dp(14f), ui.dp(14f), ui.dp(14f));
        intro.addView(introText);
        p.content.addView(intro);

        addFaq(p.content, a, R.string.variant_c_faq_q_enable,
                R.string.variant_c_faq_a_enable, R.string.variant_c_faq_act_enable,
                View -> showPicker(a));
        addFaq(p.content, a, R.string.variant_c_faq_q_look,
                R.string.variant_c_faq_a_look, R.string.variant_c_faq_act_look,
                View -> a.openScreen(SettingsVariantCActivity.Screen.APPEARANCE, true));
        addFaq(p.content, a, R.string.variant_c_faq_q_modes,
                R.string.variant_c_faq_a_modes, R.string.variant_c_faq_act_modes,
                View -> {
                    a.tuningAdvanced = false;
                    a.openScreen(SettingsVariantCActivity.Screen.TUNING, true);
                });
        addFaq(p.content, a, R.string.variant_c_faq_q_demo,
                R.string.variant_c_faq_a_demo, R.string.variant_c_faq_act_modes,
                View -> {
                    a.tuningAdvanced = true;
                    a.openScreenWithAnchor(SettingsVariantCActivity.Screen.TUNING,
                            true, "", true);
                });
        addFaq(p.content, a, R.string.variant_c_faq_q_sound,
                R.string.variant_c_faq_a_sound, R.string.variant_c_faq_act_sound,
                View -> a.openScreen(SettingsVariantCActivity.Screen.SOUND, true));
        addFaq(p.content, a, R.string.variant_c_faq_q_dict,
                R.string.variant_c_faq_a_dict, R.string.variant_c_faq_act_dict,
                View -> a.openScreen(SettingsVariantCActivity.Screen.DICTIONARY, true));
        addFaq(p.content, a, R.string.variant_c_faq_q_logs,
                R.string.variant_c_faq_a_logs, R.string.variant_c_faq_act_logs,
                View -> a.openScreenWithAnchor(SettingsVariantCActivity.Screen.DEVELOPER,
                        true, "logs", false));
        addFaq(p.content, a, R.string.variant_c_faq_q_reset,
                R.string.variant_c_faq_a_reset, R.string.variant_c_faq_act_modes,
                View -> a.openScreenWithAnchor(SettingsVariantCActivity.Screen.TUNING,
                        true, "reset", true));
        return p.root;
    }

    private static void showPicker(SettingsVariantCActivity a) {
        try {
            InputMethodManager imm = (InputMethodManager) a.getSystemService(
                    Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.showInputMethodPicker();
                return;
            }
        } catch (RuntimeException ignored) {
        }
        a.toast(a.getString(R.string.variant_c_picker_missing));
    }

    private interface ViewAction {
        void run(View source);
    }

    private static void addFaq(LinearLayout parent, SettingsVariantCActivity a,
            int questionRes, int answerRes, int actionRes, ViewAction action) {
        VariantCWidgets ui = a.ui;
        MaterialCardView card = ui.outlinedCard(VariantCPalette.CARD,
                VariantCPalette.LINE, 18f);
        LinearLayout box = ui.column();
        LinearLayout header = new LinearLayout(a);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setMinimumHeight(ui.dp(54f));
        header.setPadding(ui.dp(14f), ui.dp(10f), ui.dp(12f), ui.dp(10f));
        header.setClickable(true);
        header.setFocusable(true);
        header.setBackground(VariantCPalette.ripple(a,
                new android.graphics.drawable.GradientDrawable(), 0x1F1F1B16));
        TextView question = ui.text(a.getString(questionRes), 14f,
                VariantCPalette.INK, 1);
        header.addView(question, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        ImageView chevron = new ImageView(a);
        chevron.setImageResource(R.drawable.variant_c_ic_chevron);
        chevron.setImageTintList(VariantCPalette.color(VariantCPalette.MUTED));
        header.addView(chevron, new LinearLayout.LayoutParams(
                ui.dp(18f), ui.dp(18f)));
        box.addView(header);

        LinearLayout answerBox = ui.column();
        answerBox.setPadding(ui.dp(14f), 0, ui.dp(14f), ui.dp(14f));
        answerBox.setVisibility(View.GONE);
        TextView answer = ui.body(a.getString(answerRes));
        answerBox.addView(answer);
        MaterialButton open = ui.secondaryButton(a.getString(actionRes));
        open.setTextSize(13f);
        open.setOnClickListener(v -> action.run(v));
        LinearLayout.LayoutParams btnLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        btnLp.topMargin = ui.dp(10f);
        answerBox.addView(open, btnLp);
        box.addView(answerBox);
        final boolean[] openState = {false};
        header.setOnClickListener(v -> {
            openState[0] = !openState[0];
            answerBox.setVisibility(openState[0] ? View.VISIBLE : View.GONE);
            chevron.setRotation(openState[0] ? 90f : 0f);
            a.track("variant.c.faq.toggle", "ev=variant.c.faq.toggle q=" + questionRes
                    + " open=" + openState[0]);
        });
        card.addView(box);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = ui.dp(8f);
        parent.addView(card, lp);
    }

    // ----------------------------------------------------------------- about

    static View buildAbout(SettingsVariantCActivity a) {
        final VariantCWidgets ui = a.ui;
        Page p = page(a, R.string.variant_c_about_kicker,
                R.string.variant_c_about_title, R.string.variant_c_about_subtitle);

        MaterialCardView brand = ui.card(VariantCPalette.INK_CARD, 24f);
        LinearLayout brandBox = ui.column();
        brandBox.setPadding(ui.dp(16f), ui.dp(16f), ui.dp(16f), ui.dp(16f));
        LinearLayout brandRow = ui.row();
        TextView logo = ui.text("bk", 20f, VariantCPalette.CREAM, 2);
        logo.setGravity(Gravity.CENTER);
        logo.setBackground(VariantCPalette.round(a, VariantCPalette.CORAL, 14f));
        brandRow.addView(logo, new LinearLayout.LayoutParams(ui.dp(48f), ui.dp(48f)));
        LinearLayout brandLabels = ui.column();
        brandLabels.setPadding(ui.dp(12f), 0, 0, 0);
        brandLabels.addView(ui.text("betterkb", 23f, VariantCPalette.CREAM, 2));
        TextView tagline = ui.text(a.getString(R.string.variant_c_about_card_tagline),
                12f, VariantCPalette.INK_SOFT, 0);
        tagline.setPadding(0, ui.dp(2f), 0, 0);
        brandLabels.addView(tagline);
        brandRow.addView(brandLabels, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        brandBox.addView(brandRow);
        brand.addView(brandBox);
        p.content.addView(brand);

        addSectionTitle(a, p.content, R.string.variant_c_section_about_facts);
        MaterialCardView facts = ui.outlinedCard(VariantCPalette.CARD,
                VariantCPalette.LINE, 20f);
        LinearLayout factsBox = ui.column();
        factsBox.setPadding(ui.dp(14f), 0, ui.dp(14f), 0);
        addFactRow(a, factsBox, R.string.variant_c_about_version_row,
                a.getString(R.string.variant_c_about_version_value,
                        BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE), true);
        addFactRow(a, factsBox, R.string.variant_c_about_engine_row,
                a.getString(R.string.variant_c_about_engine_value), true);
        addFactRow(a, factsBox, R.string.variant_c_about_data_row,
                a.getString(R.string.variant_c_about_data_value), true);
        addFactRow(a, factsBox, R.string.variant_c_about_fonts_row,
                a.getString(R.string.variant_c_about_fonts_value), true);
        addFactRow(a, factsBox, R.string.variant_c_about_license_row,
                a.getString(R.string.variant_c_about_license_value), false);
        facts.addView(factsBox);
        p.content.addView(facts);

        MaterialButton licenses = ui.primaryButton(
                a.getString(R.string.variant_c_about_licenses_button));
        licenses.setOnClickListener(v -> a.openScreen(
                SettingsVariantCActivity.Screen.LICENSES, true));
        LinearLayout.LayoutParams licLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        licLp.topMargin = ui.dp(16f);
        p.content.addView(licenses, licLp);

        MaterialButton help = ui.secondaryButton(
                a.getString(R.string.variant_c_about_help_button));
        help.setOnClickListener(v -> a.openScreen(SettingsVariantCActivity.Screen.HELP, true));
        LinearLayout.LayoutParams helpLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        helpLp.topMargin = ui.dp(8f);
        p.content.addView(help, helpLp);
        return p.root;
    }

    private static void addFactRow(SettingsVariantCActivity a, LinearLayout parent,
            int labelRes, String value, boolean divider) {
        VariantCWidgets ui = a.ui;
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(ui.dp(52f));
        row.setPadding(0, ui.dp(8f), 0, ui.dp(8f));
        TextView label = ui.text(a.getString(labelRes), 13f, VariantCPalette.MUTED, 0);
        row.addView(label, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView val = ui.text(value, 13f, VariantCPalette.INK, 1);
        val.setGravity(Gravity.END);
        val.setMaxLines(3);
        row.addView(val, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.4f));
        parent.addView(row);
        if (divider) parent.addView(ui.divider());
    }

    // -------------------------------------------------------------- licenses

    static View buildLicenses(SettingsVariantCActivity a) {
        final VariantCWidgets ui = a.ui;
        Page p = page(a, R.string.variant_c_licenses_kicker,
                R.string.variant_c_licenses_title, R.string.variant_c_licenses_subtitle);
        TextView intro = ui.body(a.getString(R.string.variant_c_licenses_intro));
        intro.setPadding(ui.dp(2f), 0, ui.dp(2f), ui.dp(8f));
        p.content.addView(intro);

        for (LicenseCatalog.Section section : LicenseCatalog.sections()) {
            addSectionTitle(a, p.content, 0, sectionTitleRes(section.id));
            MaterialCardView card = ui.outlinedCard(VariantCPalette.CARD,
                    VariantCPalette.LINE, 18f);
            LinearLayout box = ui.column();
            box.setPadding(ui.dp(14f), 0, ui.dp(10f), 0);
            for (int i = 0; i < section.documents.size(); i++) {
                LicenseCatalog.Document doc = section.documents.get(i);
                if (i > 0) box.addView(ui.divider());
                LinearLayout row = new LinearLayout(a);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setMinimumHeight(ui.dp(56f));
                row.setPadding(0, ui.dp(8f), 0, ui.dp(8f));
                row.setClickable(true);
                row.setFocusable(true);
                row.setContentDescription(a.getString(R.string.variant_c_license_cd,
                        doc.title));
                row.setBackground(VariantCPalette.ripple(a,
                        new android.graphics.drawable.GradientDrawable(), 0x1F1F1B16));
                row.setOnClickListener(v -> {
                    a.licenseDocTitle = doc.title;
                    a.licenseDocAsset = doc.assetPath;
                    a.track("variant.c.license.open",
                            "ev=variant.c.license.open asset=" + doc.assetPath);
                    a.openScreen(SettingsVariantCActivity.Screen.LICENSE_DOC, true);
                });
                LinearLayout labels = ui.column();
                labels.addView(ui.text(doc.title, 13.5f, VariantCPalette.INK, 1));
                if (doc.detail != null && !doc.detail.isEmpty()) {
                    TextView detail = ui.text(doc.detail, 11.5f,
                            VariantCPalette.MUTED, 0);
                    detail.setPadding(0, ui.dp(1f), 0, 0);
                    labels.addView(detail);
                }
                row.addView(labels, new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                ImageView chevron = new ImageView(a);
                chevron.setImageResource(R.drawable.variant_c_ic_chevron);
                chevron.setImageTintList(VariantCPalette.color(VariantCPalette.MUTED));
                row.addView(chevron, new LinearLayout.LayoutParams(
                        ui.dp(18f), ui.dp(18f)));
                box.addView(row);
            }
            card.addView(box);
            p.content.addView(card);
        }
        return p.root;
    }

    private static int sectionTitleRes(String id) {
        switch (id) {
            case "public": return R.string.variant_c_licenses_section_public;
            case "q6": return R.string.variant_c_licenses_section_q6;
            case "morphology": return R.string.variant_c_licenses_section_morphology;
            case "themes": return R.string.variant_c_licenses_section_themes;
            case "fonts": return R.string.variant_c_licenses_section_fonts;
            case "icons": return R.string.variant_c_licenses_section_icons;
            default: return R.string.variant_c_licenses_title;
        }
    }

    private static void addSectionTitle(SettingsVariantCActivity a, LinearLayout parent,
            int unused, int textRes) {
        addSectionTitle(a, parent, textRes);
    }

    static View buildLicenseDoc(SettingsVariantCActivity a) {
        final VariantCWidgets ui = a.ui;
        Page p = new Page();
        p.root = ui.column();
        p.root.setBackgroundColor(VariantCPalette.PAPER);
        p.root.addView(a.screenHeader(a.getString(R.string.variant_c_licenses_doc_kicker),
                a.licenseDocTitle, a.licenseDocAsset));
        ScrollView scroll = new ScrollView(a);
        scroll.setFillViewport(true);
        scroll.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        scroll.setClipToPadding(false);
        LinearLayout content = ui.column();
        content.setPadding(ui.dp(16f), ui.dp(4f), ui.dp(16f), ui.dp(28f));
        MaterialCardView card = ui.outlinedCard(VariantCPalette.CARD,
                VariantCPalette.LINE, 20f);
        final TextView body = ui.text(a.getString(R.string.variant_c_license_loading),
                12.5f, VariantCPalette.INK, 0);
        body.setLineSpacing(ui.dp(3f), 1.1f);
        body.setTextIsSelectable(true);
        body.setPadding(ui.dp(16f), ui.dp(16f), ui.dp(16f), ui.dp(16f));
        card.addView(body);
        content.addView(card);
        scroll.addView(content, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        p.root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        a.activeScroll = scroll;
        final String asset = a.licenseDocAsset;
        new Thread(() -> {
            String text = readAsset(a, asset);
            a.runOnUiThread(() -> {
                if (a.isFinishing() || a.isDestroyed()) return;
                body.setText(text != null ? text
                        : a.getString(R.string.variant_c_license_missing));
            });
        }, "betterkb-variant-c-license").start();
        return p.root;
    }

    private static String readAsset(SettingsVariantCActivity a, String asset) {
        if (asset == null || asset.isEmpty()) return null;
        try (InputStream in = a.getAssets().open(asset);
                BufferedReader reader = new BufferedReader(
                        new InputStreamReader(in, StandardCharsets.UTF_8))) {
            StringBuilder out = new StringBuilder();
            char[] buf = new char[4096];
            int n;
            while ((n = reader.read(buf)) >= 0) {
                out.append(buf, 0, n);
            }
            return out.toString();
        } catch (IOException ex) {
            if (DebugLog.isEnabled()) {
                DebugLog.w(SettingsVariantCActivity.TAG, "ev=variant.c.license.error asset="
                        + asset + " reason=" + ex.getClass().getSimpleName());
            }
            return null;
        }
    }

    // ------------------------------------------------------------- developer

    static View buildDeveloper(SettingsVariantCActivity a) {
        final VariantCWidgets ui = a.ui;
        Page p = page(a, R.string.variant_c_dev_kicker,
                R.string.variant_c_dev_title, R.string.variant_c_dev_subtitle);

        addSectionTitle(a, p.content, R.string.variant_c_dev_profile_section);
        MaterialCardView profileCard = ui.outlinedCard(VariantCPalette.CARD,
                VariantCPalette.LINE, 20f);
        profileCard.setTag("profile");
        LinearLayout profileBox = ui.column();
        profileBox.setPadding(ui.dp(14f), ui.dp(14f), ui.dp(14f), ui.dp(14f));
        profileBox.addView(ui.text(a.getString(R.string.variant_c_dev_profile_title), 15f,
                VariantCPalette.INK, 2));
        TextView profileDesc = ui.body(a.getString(R.string.variant_c_dev_profile_desc));
        profileDesc.setPadding(0, ui.dp(4f), 0, ui.dp(8f));
        profileBox.addView(profileDesc);

        DataProfile.Resolution res = EngineHolder.activeResolution(a);
        String requested = DataProfile.persistedRequested(a);
        addStatusLine(profileBox, a, a.getString(R.string.variant_c_dev_profile_active,
                profileName(a, res.active)), VariantCPalette.INK, 1);
        addStatusLine(profileBox, a, a.getString(R.string.variant_c_dev_profile_requested,
                profileName(a, res.requested)), VariantCPalette.MUTED, 0);
        addStatusLine(profileBox, a, a.getString(R.string.variant_c_dev_profile_source,
                sourceName(a, res.source)), VariantCPalette.MUTED, 0);
        if (res.fallback) {
            addStatusLine(profileBox, a, a.getString(R.string.variant_c_dev_profile_fallback,
                    profileName(a, res.requested)), VariantCPalette.CORAL_DARK, 1);
            addStatusLine(profileBox, a, a.getString(R.string.variant_c_dev_profile_reason,
                    reasonName(a, res.reason, res.detail)), VariantCPalette.MUTED, 0);
        }
        TextView switchNote = ui.body(a.getString(R.string.variant_c_dev_profile_switch_note));
        switchNote.setPadding(0, ui.dp(6f), 0, ui.dp(10f));
        profileBox.addView(switchNote);

        LinearLayout profileButtons = ui.row();
        boolean publicSelected = DataProfile.PUBLIC.equals(res.active);
        MaterialButton publicBtn = publicSelected
                ? ui.primaryButton(a.getString(R.string.variant_c_dev_profile_public))
                : ui.secondaryButton(a.getString(R.string.variant_c_dev_profile_public));
        MaterialButton privateBtn = !publicSelected
                ? ui.primaryButton(a.getString(R.string.variant_c_dev_profile_private))
                : ui.secondaryButton(a.getString(R.string.variant_c_dev_profile_private));
        compactButton(publicBtn, a);
        compactButton(privateBtn, a);
        publicBtn.setOnClickListener(v -> switchProfile(a, DataProfile.PUBLIC, requested));
        privateBtn.setOnClickListener(v -> switchProfile(a, DataProfile.PRIVATE, requested));
        profileButtons.addView(publicBtn, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams gap = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        gap.leftMargin = ui.dp(8f);
        profileButtons.addView(privateBtn, gap);
        profileBox.addView(profileButtons);
        profileCard.addView(profileBox);
        p.content.addView(profileCard);

        addSectionTitle(a, p.content, R.string.variant_c_dev_diag_section);
        MaterialCardView diagCard = ui.outlinedCard(VariantCPalette.CARD,
                VariantCPalette.LINE, 20f);
        LinearLayout diagBox = ui.column();
        diagBox.setPadding(ui.dp(14f), ui.dp(8f), ui.dp(14f), ui.dp(8f));
        diagBox.addView(ui.text(a.getString(R.string.variant_c_dev_diag_title), 15f,
                VariantCPalette.INK, 2));
        addFactRow(a, diagBox, R.string.variant_c_dev_debug_logs,
                a.getString(DebugLog.isEnabled()
                        ? R.string.variant_c_dev_enabled : R.string.variant_c_dev_disabled), true);
        addFactRow(a, diagBox, R.string.variant_c_dev_metrics,
                a.getString(R.string.variant_c_dev_metrics_value, DebugMetrics.size()), true);
        boolean engineOpen = a.engine != null && a.engine.isOpen();
        addFactRow(a, diagBox, R.string.variant_c_dev_engine,
                a.getString(engineOpen ? R.string.variant_c_dev_engine_open
                        : R.string.variant_c_dev_engine_closed), true);
        int words = a.engine == null ? 0 : a.engine.userWords().size();
        int blocked = a.engine == null ? 0 : a.engine.blockedWords().size();
        addFactRow(a, diagBox, R.string.variant_c_dev_words,
                a.getString(R.string.variant_c_dev_words_value, words, blocked), true);
        addFactRow(a, diagBox, R.string.variant_c_dev_version,
                BuildConfig.VERSION_NAME + " (" + BuildConfig.VERSION_CODE + ")", false);
        diagCard.addView(diagBox);
        p.content.addView(diagCard, topMargin(ui, ui.dp(10f)));

        MaterialCardView shareCard = ui.outlinedCard(VariantCPalette.CARD,
                VariantCPalette.LINE, 20f);
        shareCard.setTag("logs");
        LinearLayout shareBox = ui.column();
        shareBox.setPadding(ui.dp(14f), ui.dp(14f), ui.dp(14f), ui.dp(14f));
        shareBox.addView(ui.text(a.getString(R.string.variant_c_dev_share_title), 15f,
                VariantCPalette.INK, 2));
        TextView shareDesc = ui.body(a.getString(R.string.variant_c_dev_share_desc));
        shareDesc.setPadding(0, ui.dp(4f), 0, ui.dp(10f));
        shareBox.addView(shareDesc);
        MaterialButton shareButton = ui.primaryButton(
                a.getString(R.string.variant_c_dev_share_button));
        shareButton.setOnClickListener(v -> {
            if (a.engine == null || !a.engine.isOpen()) {
                a.toast(a.getString(R.string.variant_c_engine_error));
                return;
            }
            VariantCLogShareDialog.show(a, a.engine);
        });
        shareBox.addView(shareButton, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        shareCard.addView(shareBox);
        p.content.addView(shareCard, topMargin(ui, ui.dp(10f)));
        return p.root;
    }

    private static void addStatusLine(LinearLayout parent, SettingsVariantCActivity a,
            String text, int color, int style) {
        TextView view = a.ui.text(text, 12.5f, color, style);
        view.setPadding(0, a.ui.dp(2f), 0, 0);
        parent.addView(view);
    }

    private static String profileName(SettingsVariantCActivity a, String profile) {
        return DataProfile.PRIVATE.equals(profile)
                ? a.getString(R.string.variant_c_dev_profile_private)
                : a.getString(R.string.variant_c_dev_profile_public);
    }

    private static String sourceName(SettingsVariantCActivity a, String source) {
        if (source == null) return "-";
        switch (source) {
            case DataProfile.SOURCE_PREF: return a.getString(R.string.variant_c_dev_source_pref);
            case DataProfile.SOURCE_INTENT: return a.getString(R.string.variant_c_dev_source_intent);
            case DataProfile.SOURCE_ENV: return a.getString(R.string.variant_c_dev_source_env);
            case DataProfile.SOURCE_RELEASE: return a.getString(R.string.variant_c_dev_source_release);
            default: return a.getString(R.string.variant_c_dev_source_default);
        }
    }

    private static String reasonName(SettingsVariantCActivity a, String reason, String detail) {
        String base;
        if (reason == null) base = a.getString(R.string.variant_c_dev_reason_ok);
        else switch (reason) {
            case DataProfile.REASON_PRIVATE_DIR_MISSING:
                base = a.getString(R.string.variant_c_dev_reason_private_dir_missing);
                break;
            case DataProfile.REASON_PRIVATE_INCOMPLETE:
                base = a.getString(R.string.variant_c_dev_reason_private_incomplete);
                break;
            case DataProfile.REASON_ENGINE_OPEN_FAILED:
                base = a.getString(R.string.variant_c_dev_reason_engine_open_failed);
                break;
            case DataProfile.REASON_INVALID_REQUESTED:
                base = a.getString(R.string.variant_c_dev_reason_invalid_requested);
                break;
            default:
                base = reason;
                break;
        }
        if (detail != null && !detail.isEmpty()) return base + " (" + detail + ")";
        return base;
    }

    private static void switchProfile(SettingsVariantCActivity a, String requested,
            String currentRequested) {
        if (requested.equals(currentRequested)) {
            a.toast(a.getString(R.string.variant_c_dev_profile_same));
            return;
        }
        DataProfile.Resolution target = EngineHolder.switchProfile(a, requested);
        a.track("variant.c.profile.switch", "ev=variant.c.profile.switch requested="
                + requested + " active=" + target.active + " source=" + target.source
                + " fallback=" + target.fallback + " reason=" + target.reason);
        BetterKbService.notifyProfileChanged();
        a.toast(a.getString(R.string.variant_c_dev_profile_switched,
                profileName(a, target.active)));
        a.releaseActiveKeyboard();
        a.engine = null;
        a.recreate();
    }
}
