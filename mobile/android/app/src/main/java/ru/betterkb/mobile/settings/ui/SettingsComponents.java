package ru.betterkb.mobile.settings.ui;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.widget.NestedScrollView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.card.MaterialCardView;

import ru.betterkb.mobile.R;
import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.settings.TuningSettings;
import ru.betterkb.mobile.settings.home.SearchMatcher;
import ru.betterkb.mobile.settings.theme.SettingsPalette;

/** Shared page scaffold, card and toggle builders used by feature controllers. */
final class SettingsComponents {
    private final SettingsFeature f;

    SettingsComponents(SettingsFeature feature) {
        this.f = feature;
    }

    private int dp(float value) {
        return f.dp(value);
    }

    private String getString(int res) {
        return f.getString(res);
    }
    LinearLayout newPage() {
        LinearLayout page = f.ui.column();
        page.setBackgroundColor(f.palette.bg);
        page.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return page;
    }

    LinearLayout standardPage(int titleRes, int subtitleRes) {
        LinearLayout page = newPage();
        MaterialToolbar bar = f.ui.toolbar(f.getString(titleRes),
                subtitleRes == 0 ? null : f.getString(subtitleRes), true, v -> f.goBack());
        f.toolbar = bar;
        page.addView(bar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(64f)));
        NestedScrollView scroll = new NestedScrollView(f.ctx);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(f.palette.bg);
        scroll.setClipToPadding(false);
        LinearLayout inner = f.ui.column();
        inner.setPadding(dp(16f), dp(4f), dp(16f), dp(28f));
        scroll.addView(inner, new NestedScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        page.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        f.scrollView = scroll;
        f.content = inner;
        return page;
    }

    void addSection(LinearLayout parent, String title) {
        TextView label = f.ui.label(title, 12.5f, f.palette.muted);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(20f);
        lp.bottomMargin = dp(8f);
        parent.addView(label, lp);
    }

    void addCard(LinearLayout parent, View card, float topMarginDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(topMarginDp);
        parent.addView(card, lp);
    }

    ImageView iconView(int res, int sizeDp, int tint) {
        ImageView image = new ImageView(f.ctx);
        image.setImageResource(res);
        image.setImageTintList(android.content.res.ColorStateList.valueOf(tint));
        image.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        image.setLayoutParams(new LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp)));
        image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return image;
    }

    FrameLayout circleIcon(int iconRes, int sizeDp, int bg, int tint) {
        FrameLayout frame = new FrameLayout(f.ctx);
        frame.setBackground(f.ui.rounded(bg, sizeDp / 2f));
        ImageView icon = new ImageView(f.ctx);
        icon.setImageResource(iconRes);
        icon.setImageTintList(android.content.res.ColorStateList.valueOf(tint));
        icon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        int iconSize = Math.round(sizeDp * 0.52f);
        FrameLayout.LayoutParams iconLp = new FrameLayout.LayoutParams(
                dp(iconSize), dp(iconSize), android.view.Gravity.CENTER);
        frame.addView(icon, iconLp);
        return frame;
    }

    void addHomeRow(LinearLayout parent, int titleRes, int subRes, String summary,
            boolean chevron, View.OnClickListener listener) {
        LinearLayout row = f.ui.row();
        row.setMinimumHeight(dp(64f));
        row.setPadding(dp(16f), dp(10f), dp(12f), dp(10f));
        row.setBackground(f.ui.rowRipple());
        row.setClickable(true);
        row.setFocusable(true);
        LinearLayout texts = f.ui.column();
        texts.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        texts.addView(f.ui.heading(f.getString(titleRes), 15f, f.palette.ink));
        texts.addView(f.ui.body(f.getString(subRes), 12.5f, f.palette.muted));
        row.addView(texts);
        if (summary != null && !summary.isEmpty()) {
            TextView value = f.ui.body(summary, 12.5f, f.palette.muted);
            value.setSingleLine(true);
            value.setEllipsize(android.text.TextUtils.TruncateAt.END);
            value.setMaxWidth(dp(120f));
            LinearLayout.LayoutParams valueLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            valueLp.leftMargin = dp(8f);
            row.addView(value, valueLp);
        }
        if (chevron) {
            ImageView chev = iconView(R.drawable.variant_final_ic_chevron, 20, f.palette.muted);
            LinearLayout.LayoutParams chevLp = new LinearLayout.LayoutParams(dp(20f), dp(20f));
            chevLp.leftMargin = dp(4f);
            row.addView(chev, chevLp);
        }
        row.setContentDescription(f.getString(titleRes) + ", " + f.getString(subRes));
        row.setOnClickListener(listener);
        parent.addView(row);
    }

    String combinedPresetId() {
        String boolPreset = TuningSettings.detectPreset(f.engine.settings());
        String calibrationPreset = f.engine.tuningPreset();
        if (boolPreset != null && boolPreset.equals(calibrationPreset)) return boolPreset;
        return null;
    }

    String presetName(String id) {
        if (TuningSettings.PRESET_STRICT.equals(id)) return f.getString(R.string.variant_final_preset_strict);
        if (TuningSettings.PRESET_RELAXED.equals(id)) return f.getString(R.string.variant_final_preset_relaxed);
        return f.getString(R.string.variant_final_preset_balanced);
    }

    CharSequence highlight(String text, String query, int baseColor, int accentColor) {
        if (text == null) return "";
        int[] range = SearchMatcher.range(text, query);
        if (range == null) return text;
        android.text.SpannableString span = new android.text.SpannableString(text);
        span.setSpan(new android.text.style.ForegroundColorSpan(accentColor), range[0], range[1],
                android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        span.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD),
                range[0], range[1], android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return span;
    }

    void addEngineSwitch(LinearLayout parent, String key, int titleRes, int subRes,
            boolean refreshExample, boolean refreshTuner, boolean anchorIt) {
        boolean checked = "incognito".equals(key) ? f.engine.incognito() : f.flag(key);
        LinearLayout row = f.ui.switchRow(f.getString(titleRes), f.getString(subRes), checked, on -> {
            boolean ok = "incognito".equals(key) ? f.engine.setIncognito(on)
                    : f.engine.setSetting(key, on);
            if (!ok) {
                f.trace("toggle.failed", "key=" + key);
                f.toast(f.getString(R.string.variant_final_toggle_failed, f.getString(titleRes)));
                return false;
            }
            f.engine.flushState();
            f.logSetting(key, String.valueOf(on));
            f.notifyService();
            if ("incognito".equals(key)) {
                f.toast(f.getString(on ? R.string.variant_final_incognito_on
                        : R.string.variant_final_incognito_off));
            }
            f.onEngineSwitchChanged(key, on, refreshTuner);
            return true;
        });
        if (anchorIt) f.anchor("toggle:" + key, row);
        parent.addView(row);
    }

}
