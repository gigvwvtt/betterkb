package ru.betterkb.mobile.panels;

import android.app.Activity;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;

import ru.betterkb.mobile.R;
import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.logging.DebugLog;
import ru.betterkb.mobile.logging.DebugMetrics;
import ru.betterkb.mobile.theme.ThemeRoles;
import ru.betterkb.mobile.ui.KeyboardCanvas;
import ru.betterkb.mobile.ui.SystemClipboard;

/** In-place editor panel with history, clipboard and cursor action groups. */
public final class EditorPanel {
    private static final int KIND_ACTION = 1;
    private static final int KIND_CLOSE = 2;
    private static final String[] ICONS = {
            "↶", "↷",
            "✂", "⧉", "📋", "▣",
            "◀", "▶", "⏮", "⏭", "|◀", "▶|"
    };

    private final PanelHost host;
    private final EditorPanelLayout layout = new EditorPanelLayout();
    private final PanelTouchState touch = new PanelTouchState();
    private final RectF buttonRect = new RectF();

    public EditorPanel(PanelHost host) {
        this.host = host;
    }

    public void onModeChanged() {
        touch.reset();
    }

    public void resetTouch() {
        touch.reset();
    }

    public boolean hasPanelTouch() {
        return touch.kind != 0;
    }

    public void drawContent(Canvas canvas, float width, Engine.Theme theme,
                            int surface, boolean darkSurface) {
        KeyboardCanvas kit = host.canvas();
        float density = kit.density;
        float margin = 6f * density;
        float top = host.stripHeight() + 4f * density;
        float bottom = host.bottomRowTop() - 4f * density;
        String closeLabel = host.context().getString(R.string.dialog_close);
        kit.textPaint.setTypeface(kit.keyFont);
        kit.textPaint.setFakeBoldText(false);
        kit.textPaint.setTextSize(10f * density);
        float closeWidth = kit.textPaint.measureText(closeLabel) + 18f * density;
        layout.compute(width, top, bottom, density, closeWidth);

        int headerFg = KeyboardCanvas.readableOn(surface, theme.keyFg, theme);
        int groupFg = ThemeRoles.candidateColor(
                theme.suggestionFg, theme.keyFg, surface, darkSurface);
        int btnBg = PanelColors.buttonBg(theme, surface, darkSurface);
        int btnFg = KeyboardCanvas.readableOn(btnBg, theme.buttonFg, theme);
        int accentBg = PanelColors.accentBg(theme, surface, darkSurface);
        int accentFg = KeyboardCanvas.readableOn(accentBg, theme.actionFg, theme);

        float titleSize = Math.min(13f * density,
                Math.max(8f * density, layout.headerHeight() * 0.5f));
        kit.textPaint.setTypeface(kit.boldFont);
        kit.textPaint.setFakeBoldText(kit.syntheticBold);
        kit.textPaint.setTextSize(titleSize);
        kit.textPaint.setTextAlign(Paint.Align.LEFT);
        kit.textPaint.setColor(headerFg);
        kit.drawCenteredLeft(canvas, host.context().getString(R.string.editor_title),
                margin, (layout.headerTop() + layout.headerBottom()) / 2f,
                kit.textPaint, kit.centerOffset(kit.boldFont, titleSize));

        buttonRect.set(layout.closeLeft(), layout.closeTop(),
                layout.closeRight(), layout.closeBottom());
        boolean closePressed = touch.kind == KIND_CLOSE;
        int closeBg = closePressed ? btnBg : accentBg;
        int closeFg = closePressed ? btnFg : accentFg;
        kit.fill.setColor(closeBg);
        float closeRadius = Math.max(0f, buttonRect.height() / 2f);
        canvas.drawRoundRect(buttonRect, closeRadius, closeRadius, kit.fill);
        float closeSize = Math.min(10f * density,
                Math.max(5f * density, layout.closeBottom() - layout.closeTop() - 4f * density));
        kit.textPaint.setTypeface(kit.keyFont);
        kit.textPaint.setFakeBoldText(false);
        kit.textPaint.setTextSize(closeSize);
        kit.textPaint.setTextAlign(Paint.Align.CENTER);
        kit.textPaint.setColor(closeFg);
        kit.drawCentered(canvas, closeLabel, layout.closeCenterX(),
                layout.closeCenterY(), kit.textPaint,
                kit.centerOffset(kit.keyFont, closeSize));

        for (int g = 0; g < EditorPanelLayout.GROUP_COUNT_TOTAL; g++) {
            float groupSize = layout.groupLabelSize(g);
            if (groupSize <= 0f) continue;
            kit.textPaint.setTypeface(kit.keyFont);
            kit.textPaint.setFakeBoldText(false);
            kit.textPaint.setTextSize(groupSize);
            kit.textPaint.setTextAlign(Paint.Align.LEFT);
            kit.textPaint.setColor(groupFg);
            kit.drawCenteredLeft(canvas, groupLabel(g), layout.labelLeft(),
                    layout.rowCenterY(g), kit.textPaint,
                    kit.centerOffset(kit.keyFont, groupSize));
        }

        for (int i = 0; i < EditorPanelLayout.ACTION_COUNT; i++) {
            int group = EditorPanelLayout.groupForAction(i);
            buttonRect.set(layout.actionLeft(i), layout.actionTop(i),
                    layout.actionRight(i), layout.actionBottom(i));
            boolean pressed = touch.kind == KIND_ACTION && touch.index == i;
            int bg = pressed ? accentBg : btnBg;
            int fg = pressed ? accentFg : btnFg;
            kit.fill.setColor(bg);
            float radius = Math.min(10f * density, buttonRect.height() / 2f);
            canvas.drawRoundRect(buttonRect, radius, radius, kit.fill);

            float iconSize = layout.iconSize(group);
            if (iconSize > 0f) {
                kit.textPaint.setTypeface(Typeface.DEFAULT);
                kit.textPaint.setFakeBoldText(false);
                kit.textPaint.setTextSize(iconSize);
                kit.textPaint.setTextAlign(Paint.Align.CENTER);
                kit.textPaint.setColor(fg);
                kit.drawCentered(canvas, ICONS[i], buttonRect.centerX(),
                        layout.iconCenterY(group), kit.textPaint,
                        kit.centerOffset(Typeface.DEFAULT, iconSize));
            }

            float labelSize = layout.labelSize(group);
            if (labelSize > 0f) {
                String label = actionLabel(i);
                kit.textPaint.setTypeface(kit.keyFont);
                kit.textPaint.setFakeBoldText(false);
                kit.textPaint.setTextSize(labelSize);
                float fittedSize = fitLabelSize(kit.textPaint, label,
                        Math.max(0f, buttonRect.width() - 4f * density), labelSize, density);
                kit.textPaint.setTextSize(fittedSize);
                kit.textPaint.setTextAlign(Paint.Align.CENTER);
                kit.textPaint.setColor(fg);
                canvas.save();
                canvas.clipRect(buttonRect.left + 2f * density, buttonRect.top,
                        buttonRect.right - 2f * density, buttonRect.bottom);
                kit.drawCentered(canvas, label, buttonRect.centerX(),
                        layout.labelCenterY(group), kit.textPaint,
                        kit.centerOffset(kit.keyFont, fittedSize));
                canvas.restore();
            }
        }
        kit.textPaint.setAlpha(255);
    }

    private static float fitLabelSize(Paint paint, String label, float maxWidth,
                                      float baseSize, float density) {
        float minSize = Math.max(4f * density, baseSize * 0.65f);
        float size = baseSize;
        while (size > minSize) {
            paint.setTextSize(size);
            if (paint.measureText(label) <= maxWidth) break;
            size = Math.max(minSize, size - 0.25f * density);
        }
        return size;
    }

    public boolean beginTouch(float x, float y) {
        touch.begin(x, y, 0f);
        if (host.panelMode() == PanelMode.EDITOR) {
            if (layout.closeContains(x, y)) {
                touch.kind = KIND_CLOSE;
            } else {
                int index = layout.actionAt(x, y);
                if (index >= 0) {
                    touch.kind = KIND_ACTION;
                    touch.index = index;
                }
            }
        }
        if (touch.kind != 0) host.feedback();
        host.invalidate();
        return true;
    }

    public boolean moveTouch(float x, float y) {
        touch.updateDrag(x, y, Math.max(host.touchSlop(), 8f * host.canvas().density));
        return true;
    }

    public boolean finishTouch(float x, float y) {
        int kind = touch.kind;
        int index = touch.index;
        boolean moved = touch.moved;
        touch.reset();
        if (host.panelMode() == PanelMode.EDITOR && !moved) {
            if (kind == KIND_CLOSE && layout.closeContains(x, y)) {
                closePanel();
            } else if (kind == KIND_ACTION && layout.actionAt(x, y) == index) {
                runAction(index);
            }
        }
        host.invalidate();
        return true;
    }

    private void closePanel() {
        if (DebugLog.isEnabled()) {
            DebugMetrics.increment("editor.close");
            DebugLog.i("betterkb.panel", "ev=editor.close mode=letters");
        }
        host.setPanelMode(PanelMode.LETTERS);
    }

    private void runAction(int index) {
        Engine engine = host.engine();
        if (engine == null || index < 0 || index >= EditorPanelLayout.ACTION_COUNT) return;
        String action = EditorPanelLayout.ACTIONS[index];
        boolean ok = false;
        switch (action) {
            case "undo":
                ok = engine.undo();
                break;
            case "redo":
                ok = engine.redo();
                break;
            case "copy":
                ok = engine.copy();
                if (ok) SystemClipboard.setSystemClipboard(host.context(), engine.systemClipboard());
                break;
            case "cut":
                ok = engine.cut();
                if (ok) SystemClipboard.setSystemClipboard(host.context(), engine.systemClipboard());
                if (host.context() instanceof Activity) {
                    host.rememberClip(engine.systemClipboard());
                }
                break;
            case "paste": {
                String clip = SystemClipboard.systemClipboardText(host.context());
                if (!clip.isEmpty()) {
                    engine.setClipboardText(clip);
                    ok = engine.paste();
                }
                break;
            }
            case "selectall":
                ok = engine.selectAll();
                break;
            default:
                ok = engine.cursor(action);
                if (ok) host.hapticCursorTick();
                break;
        }
        if (DebugLog.isEnabled()) {
            DebugMetrics.increment("editor.action." + action);
            if (ok) DebugMetrics.increment("editor.action.ok");
            DebugLog.i("betterkb.panel", "ev=editor.action action=" + action
                    + " ok=" + ok);
        }
        host.afterChange();
    }

    private String groupLabel(int group) {
        switch (group) {
            case 0: return host.context().getString(R.string.editor_group_history);
            case 1: return host.context().getString(R.string.editor_group_clipboard);
            default: return host.context().getString(R.string.editor_group_cursor);
        }
    }

    private String actionLabel(int index) {
        switch (index) {
            case 0: return host.context().getString(R.string.editor_undo);
            case 1: return host.context().getString(R.string.editor_redo);
            case 2: return host.context().getString(R.string.editor_cut);
            case 3: return host.context().getString(R.string.editor_copy);
            case 4: return host.context().getString(R.string.editor_paste);
            case 5: return host.context().getString(R.string.editor_select_all);
            case 6: return host.context().getString(R.string.editor_cursor_left);
            case 7: return host.context().getString(R.string.editor_cursor_right);
            case 8: return host.context().getString(R.string.editor_cursor_word_left);
            case 9: return host.context().getString(R.string.editor_cursor_word_right);
            case 10: return host.context().getString(R.string.editor_cursor_home);
            default: return host.context().getString(R.string.editor_cursor_end);
        }
    }
}
