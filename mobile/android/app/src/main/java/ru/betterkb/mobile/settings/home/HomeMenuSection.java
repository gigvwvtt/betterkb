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
/** Secondary home menu, footer links and summary text rules. */
public final class HomeMenuSection extends SettingsSection {
    public HomeMenuSection(ru.betterkb.mobile.settings.ui.SettingsFeature owner) {
        super(owner);
    }

    private void addSecondaryMenu(LinearLayout parent) {
        LinearLayout section = ui.row();
        section.setGravity(Gravity.CENTER_VERTICAL);
        section.addView(ui.label(getString(R.string.variant_final_home_section_what), 11.5f,
                palette.muted), new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        section.addView(ui.body(getString(R.string.variant_final_home_section_count), 11.5f,
                palette.muted));
        LinearLayout.LayoutParams sectionLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sectionLp.topMargin = dp(18f);
        sectionLp.bottomMargin = dp(8f);
        parent.addView(section, sectionLp);

        LinearLayout menu = ui.column();
        menu.setBackground(ui.roundedStroke(palette.card, palette.line, 1f, 20f));
        menu.setPadding(dp(4f), dp(2f), dp(4f), dp(2f));
        parent.addView(menu, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        int langSeed = palette.dark ? 0xFFDDA0B7 : 0xFFC96B8E;
        int dictSeed = palette.dark ? 0xFFC2D28A : 0xFF7F9048;
        int gestureSeed = palette.dark ? 0xFFD9B183 : 0xFFA97845;
        int quickSeed = palette.dark ? 0xFF9BB6FF : 0xFF4F73C7;
        addFinalMenuRow(menu, R.drawable.variant_final_ic_globe, langSeed,
                getString(R.string.variant_final_home_lang_title), homeLanguageSummary(),
                true, v -> navigate(Screen.LANGUAGE, null));
        addFinalMenuRow(menu, R.drawable.variant_final_ic_book, dictSeed,
                getString(R.string.variant_final_home_dict_title),
                getString(R.string.variant_final_home_dict_summary,
                        engine.userWords().size(), engine.blockedWords().size()),
                true, v -> navigate(Screen.DICTIONARY, null));
        addFinalMenuRow(menu, R.drawable.variant_final_ic_bolt, gestureSeed,
                getString(R.string.variant_final_home_gestures_title),
                getString(R.string.variant_final_home_gestures_summary,
                        getString(flag("swipe_typing") ? R.string.variant_final_pill_on
                                : R.string.variant_final_pill_off)),
                true, v -> navigate(Screen.GESTURES, null));
        addFinalMenuRow(menu, R.drawable.variant_final_ic_bolt, quickSeed,
                getString(R.string.variant_final_home_quick_title), homeQuickSummary(),
                false, v -> navigate(Screen.QUICK, null));

        LinearLayout links = ui.row();
        links.setGravity(Gravity.CENTER);
        links.addView(homeFooterLink(getString(R.string.variant_final_home_help),
                v -> navigate(Screen.HELP, null)));
        TextView dot = ui.body("·", 13f, palette.muted);
        dot.setPadding(dp(3f), 0, dp(3f), 0);
        links.addView(dot);
        links.addView(homeFooterLink(getString(R.string.variant_final_home_about),
                v -> navigate(Screen.ABOUT, null)));
        LinearLayout.LayoutParams linksLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        linksLp.topMargin = dp(8f);
        parent.addView(links, linksLp);

        if (BuildConfig.DEBUG) {
            LinearLayout dev = ui.row();
            dev.setGravity(Gravity.CENTER_VERTICAL);
            dev.setMinimumHeight(dp(60f));
            dev.setPadding(dp(12f), dp(10f), dp(12f), dp(10f));
            dev.setBackground(ui.ripple(ui.dashed(palette.cardSoft, palette.lineStrong, 18f),
                    palette.withAlpha(palette.ink, 0x16)));
            dev.setClickable(true);
            dev.setFocusable(true);
            dev.setOnClickListener(v -> navigate(Screen.DEVELOPER, null));
            ImageView devIcon = iconView(R.drawable.variant_final_ic_terminal, 20, palette.muted);
            LinearLayout.LayoutParams devIconLp = new LinearLayout.LayoutParams(dp(20f), dp(20f));
            devIconLp.rightMargin = dp(10f);
            dev.addView(devIcon, devIconLp);
            LinearLayout devCopy = ui.column();
            devCopy.setLayoutParams(new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            devCopy.addView(ui.heading(getString(R.string.variant_final_home_dev), 14f,
                    palette.ink));
            devCopy.addView(ui.body(getString(R.string.variant_final_home_dev_sub), 11.5f,
                    palette.muted));
            dev.addView(devCopy);
            dev.addView(ui.pill(getString(R.string.variant_final_home_dev_badge),
                    palette.amberSoft, palette.amber));
            dev.addView(iconView(R.drawable.variant_final_ic_chevron, 18, palette.muted));
            LinearLayout.LayoutParams devLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            devLp.topMargin = dp(14f);
            parent.addView(dev, devLp);
        }
    }

    private LinearLayout addFinalMenuRow(LinearLayout parent, int iconRes, int seed,
            String title, String sub, boolean divider, View.OnClickListener click) {
        LinearLayout row = ui.row();
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(64f));
        row.setPadding(dp(10f), dp(10f), dp(10f), dp(10f));
        row.setClickable(true);
        row.setFocusable(true);
        row.setBackground(ui.rowRipple());
        row.setOnClickListener(click);
        int fill = ThemeRoles.blendColor(palette.card, seed, palette.dark ? 0.22f : 0.14f);
        int accent = SettingsPalette.readableColor(fill, seed, palette.ink, 4.5);
        FrameLayout iconBox = new FrameLayout(ctx);
        iconBox.setBackground(ui.rounded(fill, 12f));
        ImageView icon = iconView(iconRes, 20, accent);
        FrameLayout.LayoutParams innerLp = new FrameLayout.LayoutParams(dp(20f), dp(20f),
                Gravity.CENTER);
        iconBox.addView(icon, innerLp);
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(dp(40f), dp(40f));
        iconLp.rightMargin = dp(12f);
        row.addView(iconBox, iconLp);
        LinearLayout copy = ui.column();
        copy.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        copy.addView(ui.heading(title, 15f, palette.ink));
        TextView subView = ui.body(sub, 11.5f, palette.muted);
        subView.setLineSpacing(0f, 1.15f);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = dp(2f);
        copy.addView(subView, subLp);
        row.addView(copy);
        row.addView(iconView(R.drawable.variant_final_ic_chevron, 18, palette.muted));
        row.setContentDescription(title + ", " + sub);
        parent.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        if (divider) {
            View line = new View(ctx);
            line.setBackgroundColor(palette.line);
            LinearLayout.LayoutParams lineLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(1f));
            lineLp.leftMargin = dp(62f);
            parent.addView(line, lineLp);
        }
        return row;
    }

    private TextView homeFooterLink(String text, View.OnClickListener click) {
        TextView tv = ui.text(text, 13f, palette.muted, ui.medium());
        tv.setMinHeight(dp(48f));
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(8f), dp(10f), dp(8f), dp(10f));
        tv.setClickable(true);
        tv.setFocusable(true);
        tv.setBackground(ui.rowRipple());
        tv.setOnClickListener(click);
        return tv;
    }

    private String homeQuickSummary() {
        int n = QuickActionsPrefs.load(ctx).size();
        if (n <= 0) return getString(R.string.variant_final_home_quick_zero);
        int mod100 = n % 100;
        int mod10 = mod100 % 10;
        int res;
        if (mod100 > 10 && mod100 < 20) res = R.string.variant_final_home_quick_many;
        else if (mod10 == 1) res = R.string.variant_final_home_quick_one;
        else if (mod10 >= 2 && mod10 <= 4) res = R.string.variant_final_home_quick_few;
        else res = R.string.variant_final_home_quick_many;
        return getString(res, n);
    }

    private String homeLanguageSummary() {
        boolean ru = !"en".equalsIgnoreCase(engine.lang());
        String first = getString(ru ? R.string.variant_final_home_lang_ru
                : R.string.variant_final_home_lang_en);
        String second = getString(ru ? R.string.variant_final_home_lang_en
                : R.string.variant_final_home_lang_ru);
        String phon = getString(engine.phonetic() ? R.string.variant_final_home_phonetic_on
                : R.string.variant_final_home_phonetic_off);
        return getString(R.string.variant_final_home_lang_summary, first, second, phon);
    }
}
