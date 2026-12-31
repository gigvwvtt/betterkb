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

import java.util.ArrayList;
import java.util.List;

/** Hold-and-slide quick action bar shown above the keyboard while the magic key is held. */
public final class QuickActionsPanel {
    private static final String ICON_CLIPBOARD = "\ue630";
    private static final String ICON_EDITOR = "\ue632";
    private static final String ICON_LAUNCHER = "\ue63a";
    private static final String ICON_SETTINGS = "\ue621";
    private static final String ICON_THEMES = "\ue90d";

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
        float margin = 6f * kit.density;
        float gap = 4f * kit.density;
        float itemH = 56f * kit.density;
        float bottom = host.bottomRowTop() - 8f * kit.density;
        float top = bottom - itemH;
        float total = width - margin * 2f;
        float itemW = (total - gap * (n - 1)) / n;
        for (int i = 0; i < n; i++) {
            float left = margin + i * (itemW + gap);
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
            float iconCy = r.top + r.height() * 0.38f;
            kit.textPaint.setTypeface(kit.iconFont);
            kit.textPaint.setTextSize(22f * kit.density);
            kit.textPaint.setTextAlign(Paint.Align.CENTER);
            kit.textPaint.setColor(fg);
            kit.drawCentered(canvas, icon(id), cx, iconCy, kit.textPaint);
            kit.textPaint.setTypeface(kit.keyFont);
            kit.textPaint.setTextSize(9.5f * kit.density);
            kit.textPaint.setColor(fg);
            String label = host.context().getString(labelRes(id));
            kit.drawCentered(canvas, label, cx, r.top + r.height() * 0.76f, kit.textPaint);
        }
        kit.textPaint.setAlpha(255);
    }

    private static String icon(String id) {
        switch (id) {
            case "clipboard": return ICON_CLIPBOARD;
            case "editor": return ICON_EDITOR;
            case "launcher": return ICON_LAUNCHER;
            case "themes": return ICON_THEMES;
            case "settings": return ICON_SETTINGS;
            default: return "";
        }
    }

    private static int labelRes(String id) {
        switch (id) {
            case "clipboard": return R.string.action_clipboard;
            case "editor": return R.string.action_editor;
            case "launcher": return R.string.action_launcher;
            case "themes": return R.string.action_themes;
            case "settings":
            default: return R.string.action_settings;
        }
    }
}
