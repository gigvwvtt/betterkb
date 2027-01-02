package ru.betterkb.mobile.panels;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

import ru.betterkb.mobile.R;
import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.settings.QuickActionsPrefs;
import ru.betterkb.mobile.theme.ThemeRoles;
import ru.betterkb.mobile.ui.KeyboardCanvas;
import ru.betterkb.mobile.ui.KeyboardIcons;

import java.util.ArrayList;
import java.util.List;

/** Hold-and-slide quick action bar shown above the keyboard while the magic key is held. */
public final class QuickActionsPanel {
    private final PanelHost host;
    private final List<String> ids = new ArrayList<>();
    private final List<RectF> rects = new ArrayList<>();
    private int rectCount = 0;
    private boolean active = false;
    private int selected = -1;

    public QuickActionsPanel(PanelHost host) {
        this.host = host;
    }

    public void load(Context context) {
        ids.clear();
        ids.addAll(QuickActionsPrefs.load(context));
    }

    public boolean isEmpty() {
        return ids.isEmpty();
    }

    public boolean active() {
        return active;
    }

    public int selected() {
        return selected;
    }

    public void open() {
        active = true;
        selected = -1;
    }

    public void setSelected(int index) {
        selected = index;
    }

    public void reset() {
        active = false;
        selected = -1;
    }

    public String idAt(int index) {
        return index >= 0 && index < ids.size() ? ids.get(index) : null;
    }

    private void buildRects(float width) {
        int n = ids.size();
        rectCount = 0;
        if (n <= 0) return;
        KeyboardCanvas kit = host.canvas();
        float density = kit.density;
        float itemH = QuickActionsLayout.CARD_HEIGHT_DP * density;
        float bottom = host.bottomRowTop() - 8f * density;
        float top = bottom - itemH;
        float itemW = QuickActionsLayout.cardWidth(width, density, n);
        for (int i = 0; i < n; i++) {
            float left = QuickActionsLayout.cardLeft(i, width, density, n);
            KeyboardCanvas.pooledRect(rects, i, left, top, left + itemW, bottom);
            rectCount++;
        }
    }

    public int hit(float x, float y, float contentWidth) {
        buildRects(contentWidth);
        for (int i = 0; i < rectCount; i++) {
            if (rects.get(i).contains(x, y)) return i;
        }
        return -1;
    }

    public void draw(Canvas canvas, float width, float height, Engine.Theme theme,
                     int surface, boolean darkSurface) {
        KeyboardCanvas kit = host.canvas();
        buildRects(width);
        int n = ids.size();
        if (n <= 0) return;
        kit.fill.setShader(null);
        kit.fill.setColor(0xB8000000);
        canvas.drawRect(0, host.stripHeight(), width, height, kit.fill);
        float radius = 14f * kit.density;
        float density = kit.density;
        float labelSize = QuickActionsLayout.labelSizePx(density);
        float labelOffset = kit.centerOffset(kit.keyFont, labelSize);
        for (int i = 0; i < n; i++) {
            if (i >= rectCount) break;
            RectF r = rects.get(i);
            String id = ids.get(i);
            boolean isSelected = i == selected;
            int bg = KeyboardCanvas.solidOrFallback(
                    isSelected ? theme.actionBg : theme.buttonBg,
                    isSelected ? ThemeRoles.keycapFallback(surface, theme.keyFg, darkSurface)
                            : ThemeRoles.buttonFallback(surface, theme.keyFg, darkSurface), surface);
            kit.fill.setColor(bg);
            canvas.drawRoundRect(r, radius, radius, kit.fill);
            int fg = KeyboardCanvas.readableOn(
                    bg, isSelected ? theme.actionFg : theme.buttonFg, theme);
            float cx = r.centerX();
            float iconCy = QuickActionsLayout.iconCenterY(r.top, r.height(), density);
            kit.drawIcon(canvas, icon(id), cx, iconCy,
                    QuickActionsLayout.iconSizePx(density), fg);
            kit.textPaint.setTypeface(kit.keyFont);
            kit.textPaint.setFakeBoldText(false);
            kit.textPaint.setTextSize(labelSize);
            kit.textPaint.setTextAlign(Paint.Align.CENTER);
            kit.textPaint.setColor(fg);
            String label = host.context().getString(labelRes(id));
            String fitted = ClipboardPanelState.ellipsize(label,
                    QuickActionsLayout.labelMaxWidth(r.width(), density),
                    kit.textPaint.measureText("\u2026"), kit.textPaint::measureText);
            float labelCy = QuickActionsLayout.labelCenterY(r.top, r.height(), density);
            canvas.save();
            canvas.clipRect(r.left + 4f * density, r.top, r.right - 4f * density, r.bottom);
            kit.drawCentered(canvas, fitted, cx, labelCy, kit.textPaint, labelOffset);
            canvas.restore();
        }
        kit.textPaint.setAlpha(255);
    }

    private static KeyboardIcons icon(String id) {
        switch (id) {
            case "clipboard": return KeyboardIcons.CLIPBOARD;
            case "editor": return KeyboardIcons.EDITOR;
            case "launcher": return KeyboardIcons.LAUNCHER;
            case "themes": return KeyboardIcons.THEMES;
            case "snippets": return KeyboardIcons.CLIPBOARD;
            case "settings": return KeyboardIcons.SETTINGS;
            default: return null;
        }
    }

    private static int labelRes(String id) {
        switch (id) {
            case "clipboard": return R.string.action_clipboard;
            case "editor": return R.string.action_editor;
            case "launcher": return R.string.action_launcher;
            case "themes": return R.string.action_themes;
            case "snippets": return R.string.action_snippets;
            case "settings":
            default: return R.string.action_settings;
        }
    }
}
