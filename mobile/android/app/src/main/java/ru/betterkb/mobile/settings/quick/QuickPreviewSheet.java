package ru.betterkb.mobile.settings.quick;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;

import java.util.List;
import java.util.function.Function;

import ru.betterkb.mobile.R;
import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.panels.SnippetsModel;
import ru.betterkb.mobile.settings.core.EngineGateway;
import ru.betterkb.mobile.settings.theme.SettingsPalette;
import ru.betterkb.mobile.settings.ui.MiniKeyboardPreview;
import ru.betterkb.mobile.settings.ui.SettingsUiKit;
import ru.betterkb.mobile.theme.ThemeRoles;

/** Bottom-sheet preview for one quick action, kept separate from drag/list state. */
final class QuickPreviewSheet {
    private QuickPreviewSheet() {
    }

    static BottomSheetDialog create(Context ctx, SettingsUiKit kit, SettingsPalette p,
            EngineGateway engine, List<Engine.Theme> themes,
            Function<Engine.Theme, String> themeName, String action) {
        BottomSheetDialog dialog = new BottomSheetDialog(ctx);
        LinearLayout sheet = kit.column();
        sheet.setPadding(kit.dp(20f), kit.dp(8f), kit.dp(20f), kit.dp(24f));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(p.card);
        float corner = kit.dp(28f);
        bg.setCornerRadii(new float[]{corner, corner, corner, corner, 0f, 0f, 0f, 0f});
        sheet.setBackground(bg);
        View handle = new View(ctx);
        LinearLayout.LayoutParams handleLp = new LinearLayout.LayoutParams(
                kit.dp(38f), kit.dp(5f));
        handleLp.gravity = Gravity.CENTER_HORIZONTAL;
        handleLp.bottomMargin = kit.dp(14f);
        handle.setLayoutParams(handleLp);
        handle.setBackground(kit.rounded(p.lineStrong, 999f));
        sheet.addView(handle);

        LinearLayout head = kit.row();
        FrameLayout iconBox = new FrameLayout(ctx);
        iconBox.setBackground(kit.rounded(p.accentSoft, 14f));
        ImageView icon = icon(ctx, QuickActionsPresentation.iconRes(action), 24, p.accentText);
        iconBox.addView(icon, new FrameLayout.LayoutParams(kit.dp(24f), kit.dp(24f),
                Gravity.CENTER));
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(
                kit.dp(46f), kit.dp(46f));
        iconLp.rightMargin = kit.dp(12f);
        head.addView(iconBox, iconLp);
        LinearLayout headTexts = kit.column();
        headTexts.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        headTexts.addView(kit.heading(ctx.getString(
                QuickActionsPresentation.labelRes(action)), 20f, p.ink));
        headTexts.addView(kit.body(ctx.getString(
                QuickActionsPresentation.subRes(action)), 13f, p.muted));
        head.addView(headTexts);
        sheet.addView(head);

        TextView note = kit.label(ctx.getString(R.string.variant_final_quick_preview_note),
                10.5f, p.muted);
        LinearLayout.LayoutParams noteLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        noteLp.topMargin = kit.dp(12f);
        noteLp.bottomMargin = kit.dp(8f);
        sheet.addView(note, noteLp);

        MaterialCardView panel = kit.card(p.cardSoft, p.line, 18f);
        LinearLayout panelContent = kit.column();
        panelContent.setPadding(kit.dp(14f), kit.dp(12f), kit.dp(14f), kit.dp(12f));
        panelContent.addView(kit.label(ctx.getString(
                R.string.variant_final_quick_preview_panel_title), 10.5f, p.muted));
        buildQuickPreviewPanel(panelContent, action, kit, p, ctx, engine, themes, themeName);
        panel.addView(panelContent, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams panelLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        panelLp.bottomMargin = kit.dp(16f);
        sheet.addView(panel, panelLp);

        MaterialButton close = kit.button(
                ctx.getString(R.string.variant_final_quick_preview_close),
                SettingsUiKit.BUTTON_PRIMARY);
        close.setMinimumHeight(kit.dp(46f));
        close.setOnClickListener(v -> dialog.dismiss());
        sheet.addView(close, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, kit.dp(46f)));

        ScrollView scroll = new ScrollView(ctx);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.addView(sheet);
        dialog.setContentView(scroll);
        dialog.setOnShowListener(d -> {
            View sheetView = dialog.findViewById(
                    com.google.android.material.R.id.design_bottom_sheet);
            if (sheetView != null) sheetView.setBackgroundColor(Color.TRANSPARENT);
            SettingsUiKit.styleBottomSheetWindow(dialog, p);
        });
        return dialog;
    }

    private static ImageView icon(Context ctx, int res, int sizeDp, int tint) {
        ImageView image = new ImageView(ctx);
        image.setImageResource(res);
        image.setImageTintList(android.content.res.ColorStateList.valueOf(tint));
        image.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        image.setLayoutParams(new LinearLayout.LayoutParams(
                Math.round(sizeDp * ctx.getResources().getDisplayMetrics().density),
                Math.round(sizeDp * ctx.getResources().getDisplayMetrics().density)));
        image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return image;
    }

    private static void buildQuickPreviewPanel(LinearLayout panel, String action,
            SettingsUiKit kit, SettingsPalette p, Context ctx, EngineGateway engine,
            List<Engine.Theme> themes, Function<Engine.Theme, String> themeName) {
        switch (action) {
            case "clipboard": {
                List<Engine.ClipboardEntry> entries = engine.clipboardEntries();
                TextView count = kit.body(ctx.getString(
                        R.string.variant_final_quick_preview_clipboard_count,
                        entries == null ? 0 : entries.size()), 12f, p.muted);
                LinearLayout.LayoutParams countLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                countLp.topMargin = kit.dp(6f);
                panel.addView(count, countLp);
                if (entries == null || entries.isEmpty()) {
                    TextView empty = kit.body(ctx.getString(
                            R.string.variant_final_quick_preview_clipboard_empty), 12.5f, p.ink);
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    lp.topMargin = kit.dp(8f);
                    panel.addView(empty, lp);
                } else {
                    int shown = Math.min(3, entries.size());
                    for (int i = 0; i < shown; i++) {
                        String text = entries.get(i) == null ? "" : entries.get(i).text;
                        text = text.replace('\n', ' ').trim();
                        if (text.length() > 48) text = text.substring(0, 47) + "…";
                        if (text.isEmpty()) text = "…";
                        TextView row = kit.body(text, 12f, p.ink);
                        row.setSingleLine(true);
                        row.setEllipsize(android.text.TextUtils.TruncateAt.END);
                        row.setPadding(kit.dp(10f), kit.dp(8f), kit.dp(10f), kit.dp(8f));
                        row.setBackground(kit.roundedStroke(p.card, p.line, 1f, 10f));
                        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT);
                        lp.topMargin = kit.dp(6f);
                        panel.addView(row, lp);
                    }
                }
                break;
            }
            case "editor": {
                TextView sample = kit.body(ctx.getString(
                        R.string.variant_final_quick_preview_editor_sample), 13f, p.ink);
                sample.setLineSpacing(0f, 1.18f);
                sample.setPadding(kit.dp(12f), kit.dp(10f), kit.dp(12f), kit.dp(10f));
                sample.setBackground(kit.roundedStroke(p.card, p.line, 1f, 12f));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.topMargin = kit.dp(8f);
                panel.addView(sample, lp);
                break;
            }
            case "launcher": {
                LinearLayout tiles = kit.row();
                String[] labels = {"Aa", "B", "C", "D"};
                int[] seeds = {p.teal, p.amber, p.accent, p.warn};
                for (int i = 0; i < labels.length; i++) {
                    int fill = ThemeRoles.blendColor(p.card, seeds[i], p.dark ? 0.24f : 0.14f);
                    TextView tile = kit.heading(labels[i], 14f,
                            SettingsPalette.readableColor(fill, seeds[i], p.ink, 4.5));
                    tile.setGravity(Gravity.CENTER);
                    tile.setBackground(kit.roundedStroke(fill, p.line, 1f, 14f));
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                            0, kit.dp(46f), 1f);
                    if (i > 0) lp.leftMargin = kit.dp(8f);
                    tiles.addView(tile, lp);
                }
                LinearLayout.LayoutParams tilesLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                tilesLp.topMargin = kit.dp(8f);
                panel.addView(tiles, tilesLp);
                TextView note = kit.body(ctx.getString(
                        R.string.variant_final_quick_preview_launcher_note), 11.5f, p.muted);
                LinearLayout.LayoutParams noteLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                noteLp.topMargin = kit.dp(8f);
                panel.addView(note, noteLp);
                break;
            }
            case "themes": {
                LinearLayout row = kit.row();
                List<Engine.Theme> choices = themes;
                Engine.Theme current = engine.theme();
                Engine.Theme second = null;
                for (Engine.Theme t : choices) {
                    if (t == null) continue;
                    if (current != null && t.key != null && t.key.equals(current.key)) continue;
                    second = t;
                    break;
                }
                addThemePreviewMini(ctx, row, current, kit, p, themeName);
                if (second != null) addThemePreviewMini(ctx, row, second, kit, p, themeName);
                LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rowLp.topMargin = kit.dp(8f);
                panel.addView(row, rowLp);
                TextView note = kit.body(ctx.getString(
                        R.string.variant_final_quick_preview_themes_note), 11.5f, p.muted);
                LinearLayout.LayoutParams noteLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                noteLp.topMargin = kit.dp(8f);
                panel.addView(note, noteLp);
                break;
            }
            case "snippets": {
                List<Engine.ClipboardEntry> pinned =
                        SnippetsModel.pinned(engine.clipboardEntries());
                TextView count = kit.body(ctx.getString(
                        R.string.variant_final_quick_preview_snippets_count, pinned.size()),
                        12f, p.muted);
                LinearLayout.LayoutParams countLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                countLp.topMargin = kit.dp(6f);
                panel.addView(count, countLp);
                if (pinned.isEmpty()) {
                    TextView empty = kit.body(ctx.getString(
                            R.string.variant_final_quick_preview_snippets_empty), 12.5f, p.ink);
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT);
                    lp.topMargin = kit.dp(8f);
                    panel.addView(empty, lp);
                } else {
                    int shown = Math.min(3, pinned.size());
                    for (int i = 0; i < shown; i++) {
                        TextView row = kit.body(SnippetsModel.cardTitle(
                                pinned.get(i).text), 12f, p.ink);
                        row.setSingleLine(true);
                        row.setEllipsize(android.text.TextUtils.TruncateAt.END);
                        row.setPadding(kit.dp(10f), kit.dp(8f), kit.dp(10f), kit.dp(8f));
                        row.setBackground(kit.roundedStroke(p.card, p.line, 1f, 10f));
                        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT);
                        lp.topMargin = kit.dp(6f);
                        panel.addView(row, lp);
                    }
                }
                TextView note = kit.body(ctx.getString(
                        R.string.variant_final_quick_preview_snippets_note), 11.5f, p.muted);
                LinearLayout.LayoutParams noteLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                noteLp.topMargin = kit.dp(8f);
                panel.addView(note, noteLp);
                break;
            }
            case "settings":
            default: {
                addQuickSettingsPreviewRow(ctx, panel, R.drawable.variant_final_ic_themes,
                        ctx.getString(R.string.variant_final_home_tile_look_title), kit, p, true);
                addQuickSettingsPreviewRow(ctx, panel, R.drawable.variant_final_ic_editor,
                        ctx.getString(R.string.variant_final_home_tile_typing_title), kit, p, true);
                addQuickSettingsPreviewRow(ctx, panel, R.drawable.variant_final_ic_settings,
                        ctx.getString(R.string.variant_final_home_tile_sound_title), kit, p, false);
                TextView note = kit.body(ctx.getString(
                        R.string.variant_final_quick_preview_settings_note), 11.5f, p.muted);
                LinearLayout.LayoutParams noteLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                noteLp.topMargin = kit.dp(8f);
                panel.addView(note, noteLp);
                break;
            }
        }
    }

    private static void addThemePreviewMini(Context ctx, LinearLayout parent, Engine.Theme theme,
            SettingsUiKit kit, SettingsPalette p, Function<Engine.Theme, String> themeName) {
        if (theme == null) return;
        LinearLayout col = kit.column();
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        if (parent.getChildCount() > 0) lp.leftMargin = kit.dp(8f);
        col.setLayoutParams(lp);
        MiniKeyboardPreview mini = new MiniKeyboardPreview(ctx, theme, false);
        col.addView(mini, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, kit.dp(76f)));
        TextView name = kit.body(themeName.apply(theme), 11f, p.muted);
        name.setSingleLine(true);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams nameLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nameLp.topMargin = kit.dp(4f);
        col.addView(name, nameLp);
        parent.addView(col);
    }

    private static void addQuickSettingsPreviewRow(Context ctx, LinearLayout parent, int iconRes,
            String title, SettingsUiKit kit, SettingsPalette p, boolean divider) {
        LinearLayout row = kit.row();
        row.setMinimumHeight(kit.dp(42f));
        FrameLayout iconBox = new FrameLayout(ctx);
        int fill = ThemeRoles.blendColor(p.card, p.teal, p.dark ? 0.20f : 0.12f);
        iconBox.setBackground(kit.rounded(fill, 10f));
        ImageView icon = icon(ctx, iconRes, 18, SettingsPalette.readableColor(fill,
                p.teal, p.ink, 4.5));
        iconBox.addView(icon, new FrameLayout.LayoutParams(kit.dp(18f), kit.dp(18f),
                Gravity.CENTER));
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(
                kit.dp(34f), kit.dp(34f));
        iconLp.rightMargin = kit.dp(10f);
        row.addView(iconBox, iconLp);
        row.addView(kit.body(title, 13f, p.ink), new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rowLp.topMargin = kit.dp(6f);
        parent.addView(row, rowLp);
        if (divider) {
            View line = new View(ctx);
            line.setBackgroundColor(p.line);
            LinearLayout.LayoutParams lineLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, kit.dp(1f));
            lineLp.topMargin = kit.dp(6f);
            parent.addView(line, lineLp);
        }
    }
}
