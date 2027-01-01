package ru.betterkb.mobile.settings.home;

import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.android.material.card.MaterialCardView;

import java.util.Locale;

import ru.betterkb.mobile.BuildConfig;
import ru.betterkb.mobile.R;
import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.settings.HapticSettings;
import ru.betterkb.mobile.settings.QuickActionsPrefs;
import ru.betterkb.mobile.settings.core.Screen;
import ru.betterkb.mobile.settings.ui.MiniKeyboardPreview;
import ru.betterkb.mobile.settings.ui.SettingsPalette;
import ru.betterkb.mobile.settings.ui.SettingsSection;
import ru.betterkb.mobile.settings.ui.SettingsUiKit;
import ru.betterkb.mobile.theme.ThemeResolver;
import ru.betterkb.mobile.theme.ThemeRoles;
import ru.betterkb.mobile.ui.KeySurfaceStyle;
import ru.betterkb.mobile.ui.KeyboardSize;
/** Primary home tiles, look/typing/sound summaries and card backgrounds. */
public final class HomeTilesSection extends SettingsSection {
    public HomeTilesSection(ru.betterkb.mobile.settings.ui.SettingsFeature owner) {
        super(owner);
    }

    private void addPrimaryTiles(LinearLayout parent) {
        Engine.Theme theme = engine.theme();
        boolean dark = palette.dark;
        int lookSeed = palette.teal;
        int lookFill = ThemeRoles.blendColor(palette.card, lookSeed, dark ? 0.20f : 0.13f);
        int lookBorder = ThemeRoles.blendColor(lookFill, lookSeed, dark ? 0.42f : 0.30f);
        int lookInk = SettingsPalette.readableColor(lookFill, palette.ink, palette.ink, 7.0);
        int lookMuted = SettingsPalette.readableColor(lookFill, palette.muted, palette.ink, 4.5);
        int lookAccent = SettingsPalette.readableColor(lookFill, lookSeed, palette.ink, 4.5);

        int typingSeed = dark ? 0xFFE0A080 : 0xFFB56245;
        int typingFill = ThemeRoles.blendColor(palette.card, typingSeed, dark ? 0.20f : 0.13f);
        int typingBorder = ThemeRoles.blendColor(typingFill, typingSeed, dark ? 0.42f : 0.30f);
        int typingInk = SettingsPalette.readableColor(typingFill, palette.ink, palette.ink, 7.0);
        int typingMuted = SettingsPalette.readableColor(typingFill, palette.muted, palette.ink, 4.5);
        int typingAccent = SettingsPalette.readableColor(typingFill, typingSeed, palette.ink, 4.5);

        int soundSeed = dark ? 0xFF9BB6FF : 0xFF4F73C7;
        int soundFill = ThemeRoles.blendColor(palette.card, soundSeed, dark ? 0.20f : 0.13f);
        int soundBorder = ThemeRoles.blendColor(soundFill, soundSeed, dark ? 0.42f : 0.30f);
        int soundInk = SettingsPalette.readableColor(soundFill, palette.ink, palette.ink, 7.0);
        int soundMuted = SettingsPalette.readableColor(soundFill, palette.muted, palette.ink, 4.5);
        int soundAccent = SettingsPalette.readableColor(soundFill, soundSeed, palette.ink, 4.5);

        String stored = selectedStoredTheme();
        String themeName = ThemeResolver.isSystem(stored)
                ? getString(R.string.variant_final_theme_system) : displayThemeName(theme);
        int sizeIdx = sizeBucket(KeyboardSize.normalize(prefs.getString("keyboard_size", "M")));
        boolean transparent = prefs.getBoolean(KeySurfaceStyle.PREFS_KEY, false);
        String lookSummary = getString(R.string.variant_final_home_look_summary,
                themeName == null ? "" : themeName,
                getString(sizeShortRes(sizeIdx)),
                transparent ? getString(R.string.variant_final_home_look_transparent) : "");

        LinearLayout lookTile = ui.row();
        lookTile.setGravity(Gravity.CENTER_VERTICAL);
        lookTile.setBackground(homeCardBackground(lookFill, lookBorder, 22f));
        lookTile.setPadding(dp(14f), dp(14f), dp(12f), dp(17f));
        lookTile.setClickable(true);
        lookTile.setFocusable(true);
        lookTile.setOnClickListener(v -> navigate(Screen.APPEARANCE, null));
        LinearLayout lookCopy = ui.column();
        lookCopy.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        lookCopy.addView(ui.label(getString(R.string.variant_final_home_tile_look_tag), 9.5f,
                lookAccent));
        TextView lookTitle = ui.heading(getString(R.string.variant_final_home_tile_look_title),
                19f, lookInk);
        lookTitle.setMaxLines(2);
        LinearLayout.LayoutParams lookTitleLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lookTitleLp.topMargin = dp(6f);
        lookCopy.addView(lookTitle, lookTitleLp);
        TextView lookSummaryView = ui.body(lookSummary, 12f, lookMuted);
        lookSummaryView.setMaxLines(3);
        lookSummaryView.setLineSpacing(0f, 1.15f);
        LinearLayout.LayoutParams lookSummaryLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lookSummaryLp.topMargin = dp(5f);
        lookCopy.addView(lookSummaryView, lookSummaryLp);
        LinearLayout lookGo = ui.row();
        lookGo.setGravity(Gravity.CENTER_VERTICAL);
        lookGo.addView(ui.text(getString(R.string.variant_final_home_tile_look_go), 11.5f,
                lookInk, ui.bold()));
        TextView lookArrow = ui.heading("→", 12.5f, lookInk);
        LinearLayout.LayoutParams arrowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        arrowLp.leftMargin = dp(5f);
        lookGo.addView(lookArrow, arrowLp);
        LinearLayout.LayoutParams lookGoLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lookGoLp.topMargin = dp(12f);
        lookCopy.addView(lookGo, lookGoLp);
        lookTile.addView(lookCopy);

        FrameLayout miniFrame = new FrameLayout(ctx);
        miniFrame.setBackground(ui.roundedStroke(themeSurfaceColor(theme), palette.line,
                1f, 14f));
        MiniKeyboardPreview mini = new MiniKeyboardPreview(ctx, theme, false);
        FrameLayout.LayoutParams miniInnerLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        miniInnerLp.setMargins(dp(6f), dp(6f), dp(6f), dp(8f));
        miniFrame.addView(mini, miniInnerLp);
        LinearLayout.LayoutParams miniLp = new LinearLayout.LayoutParams(dp(106f), dp(78f));
        miniLp.leftMargin = dp(6f);
        lookTile.addView(miniFrame, miniLp);
        lookTile.setContentDescription(getString(R.string.variant_final_home_tile_look_title)
                + ", " + lookSummary);
        LinearLayout.LayoutParams lookLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lookLp.topMargin = dp(14f);
        parent.addView(lookTile, lookLp);

        LinearLayout tileRow = ui.row();
        tileRow.setBaselineAligned(false);
        LinearLayout.LayoutParams tileRowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tileRowLp.topMargin = dp(10f);
        parent.addView(tileRow, tileRowLp);

        LinearLayout typingTile = ui.column();
        typingTile.setBackground(homeCardBackground(typingFill, typingBorder, 20f));
        typingTile.setPadding(dp(12f), dp(12f), dp(12f), dp(15f));
        typingTile.setMinimumHeight(dp(196f));
        typingTile.setClickable(true);
        typingTile.setFocusable(true);
        typingTile.setOnClickListener(v -> navigate(Screen.TEXT, null));
        typingTile.addView(ui.label(getString(R.string.variant_final_home_tile_typing_tag), 9.5f,
                typingAccent));
        TextView typingTitle = ui.heading(
                getString(R.string.variant_final_home_tile_typing_title), 17f, typingInk);
        typingTitle.setMaxLines(2);
        LinearLayout.LayoutParams typingTitleLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        typingTitleLp.topMargin = dp(8f);
        typingTile.addView(typingTitle, typingTitleLp);
        TextView sample = ui.body(
                getString(R.string.variant_final_home_tile_typing_sample), 11.5f, typingMuted);
        sample.setMaxLines(3);
        sample.setLineSpacing(0f, 1.15f);
        sample.setPadding(dp(8f), dp(7f), dp(8f), dp(7f));
        sample.setBackground(ui.roundedStroke(palette.card, typingBorder, 1f, 12f));
        LinearLayout.LayoutParams sampleLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sampleLp.topMargin = dp(10f);
        typingTile.addView(sample, sampleLp);
        TextView profileLine = ui.body(typingSummary(), 11.5f, typingMuted);
        profileLine.setMaxLines(1);
        profileLine.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams profileLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        profileLp.topMargin = dp(8f);
        typingTile.addView(profileLine, profileLp);
        LinearLayout typingGo = ui.row();
        typingGo.setGravity(Gravity.CENTER_VERTICAL);
        TextView typingGoText = ui.text(getString(R.string.variant_final_home_tile_typing_go),
                11.5f, typingInk, ui.bold());
        typingGoText.setMaxLines(2);
        typingGoText.setLineSpacing(0f, 1.05f);
        typingGo.addView(typingGoText, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView typingArrow = ui.heading("→", 12.5f, typingInk);
        LinearLayout.LayoutParams typingArrowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        typingArrowLp.leftMargin = dp(5f);
        typingGo.addView(typingArrow, typingArrowLp);
        LinearLayout.LayoutParams typingGoLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        typingGoLp.topMargin = dp(10f);
        typingTile.addView(typingGo, typingGoLp);
        typingTile.setContentDescription(getString(R.string.variant_final_home_tile_typing_title)
                + ", " + typingSummary());
        LinearLayout.LayoutParams leftTileLp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        leftTileLp.rightMargin = dp(5f);
        tileRow.addView(typingTile, leftTileLp);

        boolean soundOn = prefs.getBoolean("sound", true);
        boolean vibrateOn = prefs.getBoolean("vibrate", true);
        int volume = Math.max(0, Math.min(100,
                Math.round(prefs.getInt("sound_volume", 60) / 5f) * 5));
        boolean hapticOn = flag("flag_haptic_ticks");
        int hapticDuration = HapticSettings.clampDuration(prefs.getInt(
                HapticSettings.DURATION_KEY, HapticSettings.DEFAULT_DURATION_MS));
        LinearLayout soundTile = ui.column();
        soundTile.setBackground(homeCardBackground(soundFill, soundBorder, 20f));
        soundTile.setPadding(dp(12f), dp(12f), dp(12f), dp(15f));
        soundTile.setMinimumHeight(dp(196f));
        soundTile.setClickable(true);
        soundTile.setFocusable(true);
        soundTile.setOnClickListener(v -> navigate(Screen.SOUND, null));
        soundTile.addView(ui.label(getString(R.string.variant_final_home_tile_sound_tag), 9.5f,
                soundAccent));
        TextView soundTitle = ui.heading(
                getString(R.string.variant_final_home_tile_sound_title), 17f, soundInk);
        soundTitle.setMaxLines(2);
        LinearLayout.LayoutParams soundTitleLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        soundTitleLp.topMargin = dp(8f);
        soundTile.addView(soundTitle, soundTitleLp);
        LinearLayout eq = ui.row();
        eq.setGravity(Gravity.BOTTOM);
        eq.setMinimumHeight(dp(34f));
        float[] barBase = {0.5f, 0.72f, 0.95f, 0.62f, 0.82f, 1f, 0.56f, 0.78f, 0.9f,
                0.66f, 0.8f, 0.52f};
        for (float base : barBase) {
            View bar = new View(ctx);
            int h = Math.max(8, Math.round(base * (soundOn ? Math.max(18, volume) / 100f
                    : 0.22f) * 32f));
            LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(
                    dp(4f), dp(h));
            barLp.rightMargin = dp(2f);
            bar.setBackground(ui.rounded(soundOn ? soundAccent
                    : palette.withAlpha(soundAccent, 0x55), 2f));
            eq.addView(bar, barLp);
        }
        LinearLayout.LayoutParams eqLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        eqLp.topMargin = dp(10f);
        soundTile.addView(eq, eqLp);
        String soundSummary = homeSoundSummary(soundOn, vibrateOn, volume, hapticOn,
                hapticDuration);
        TextView soundSummaryView = ui.body(soundSummary, 11f, soundMuted);
        soundSummaryView.setMaxLines(2);
        LinearLayout.LayoutParams soundSummaryLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        soundSummaryLp.topMargin = dp(8f);
        soundTile.addView(soundSummaryView, soundSummaryLp);
        LinearLayout soundGo = ui.row();
        soundGo.setGravity(Gravity.CENTER_VERTICAL);
        TextView soundGoText = ui.text(getString(R.string.variant_final_home_tile_sound_go),
                11.5f, soundInk, ui.bold());
        soundGoText.setMaxLines(2);
        soundGoText.setLineSpacing(0f, 1.05f);
        soundGo.addView(soundGoText, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView soundArrow = ui.heading("→", 12.5f, soundInk);
        LinearLayout.LayoutParams soundArrowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        soundArrowLp.leftMargin = dp(5f);
        soundGo.addView(soundArrow, soundArrowLp);
        LinearLayout.LayoutParams soundGoLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        soundGoLp.topMargin = dp(10f);
        soundTile.addView(soundGo, soundGoLp);
        soundTile.setContentDescription(getString(R.string.variant_final_home_tile_sound_title)
                + ", " + soundSummary);
        LinearLayout.LayoutParams rightTileLp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        rightTileLp.leftMargin = dp(5f);
        tileRow.addView(soundTile, rightTileLp);
    }

    private Drawable homeCardBackground(int fill, int border, float radiusDp) {
        GradientDrawable face = new GradientDrawable();
        face.setColor(fill);
        face.setCornerRadius(dp(radiusDp));
        face.setStroke(dp(1.2f), border);
        GradientDrawable shadow = new GradientDrawable();
        shadow.setColor(palette.dark ? 0x66000000 : palette.withAlpha(palette.ink, 0x24));
        shadow.setCornerRadius(dp(radiusDp));
        LayerDrawable layers = new LayerDrawable(new Drawable[]{shadow, face});
        int shift = dp(3f);
        layers.setLayerInset(0, 0, shift, 0, 0);
        layers.setLayerInset(1, 0, 0, 0, shift);
        return ui.ripple(layers, palette.withAlpha(palette.ink, 0x16));
    }

    private int sizeBucket(String key) {
        String k = KeyboardSize.normalize(key);
        if ("XXS".equals(k) || "XS".equals(k) || "S".equals(k)) return 0;
        if ("M".equals(k) || "M+".equals(k)) return 1;
        if ("L".equals(k)) return 2;
        return 3;
    }

    private int sizeShortRes(int bucket) {
        if (bucket <= 0) return R.string.variant_final_size_short_compact;
        if (bucket == 1) return R.string.variant_final_size_short_normal;
        if (bucket == 2) return R.string.variant_final_size_short_tall;
        return R.string.variant_final_size_short_xl;
    }

    private String homeSoundSummary(boolean soundOn, boolean vibrateOn, int volume,
            boolean hapticOn, int hapticDuration) {
        if (!soundOn && !vibrateOn) return getString(R.string.variant_final_home_sound_off);
        String vib = vibrateOn
                ? (hapticOn ? getString(R.string.variant_final_home_sound_haptic, hapticDuration)
                : getString(R.string.variant_final_home_sound_vib_on))
                : getString(R.string.variant_final_home_sound_no_vib);
        if (!soundOn) return getString(R.string.variant_final_home_sound_no_sound, vib);
        return getString(R.string.variant_final_home_sound_full, volume, vib);
    }

    private String typingSummary() {
        String preset = combinedPresetId();
        if (preset == null) return getString(R.string.variant_final_pill_preset_custom);
        return presetName(preset);
    }

    private String appearanceSummary() {
        String stored = selectedStoredTheme();
        if (ThemeResolver.isSystem(stored)) return getString(R.string.variant_final_pill_system);
        return shortThemeName(stored, engine.theme());
    }

    private String soundSummary() {
        boolean sound = prefs.getBoolean("sound", true);
        boolean vibrate = prefs.getBoolean("vibrate", true);
        int volume = Math.max(0, Math.min(100,
                Math.round(prefs.getInt("sound_volume", 60) / 5f) * 5));
        if (!sound && !vibrate) return getString(R.string.variant_final_pill_sound_off);
        if (!sound) return getString(R.string.variant_final_pill_vibrate_only);
        if (vibrate) return getString(R.string.variant_final_pill_sound_on, volume);
        return getString(R.string.variant_final_pill_volume, volume);
    }
}
