package ru.betterkb.mobile.settings.developer;

import android.content.res.ColorStateList;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.card.MaterialCardView;

import ru.betterkb.mobile.BetterKbService;
import ru.betterkb.mobile.BuildConfig;
import ru.betterkb.mobile.R;
import ru.betterkb.mobile.engine.DataProfile;
import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.engine.EngineHolder;
import ru.betterkb.mobile.settings.AutocorrectFeatureSettings;
import ru.betterkb.mobile.settings.ui.SegmentControl;
import ru.betterkb.mobile.settings.ui.SettingsSection;

/** Debug-only diagnostics share card and sheet opener. */
public final class DeveloperShareSection extends SettingsSection {
    public DeveloperShareSection(ru.betterkb.mobile.settings.ui.SettingsFeature owner) {
        super(owner);
    }

    void buildCard(LinearLayout content) {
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
    }

    void openShareSheet() {
        if (!BuildConfig.DEBUG) return;
        if (engine == null || !engine.isOpen()) return;
        if (isFinishing() || isDestroyed()) return;
        if (activeSheet() != null) {
            try {
                activeSheet().dismiss();
            } catch (Throwable ignored) {
            }
            setActiveSheet(null);
        }
        try {
            BottomSheetDialog sheet = share.open(activity, engine, palette);
            setActiveSheet(sheet);
            if (sheet == null) {
                trace("share.open_failed", "reason=null");
                toast(getString(R.string.variant_final_share_open_failed));
            }
        } catch (Throwable t) {
            setActiveSheet(null);
            trace("share.open_failed", "reason=exception");
            toast(getString(R.string.variant_final_share_open_failed));
        }
    }
}
