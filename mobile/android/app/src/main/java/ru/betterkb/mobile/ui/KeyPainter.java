package ru.betterkb.mobile.ui;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;

import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.input.PunctuationCycle;
import ru.betterkb.mobile.theme.ThemeRoles;

import java.util.List;

/** Draws key caps, labels, hover preview and the accent hold panel. */
final class KeyPainter {
    private static final String ICON_SHIFT_OFF = "\ue606";
    private static final String ICON_SHIFT_ON = "\ue605";
    private static final String ICON_ENTER = "\ue607";
    private static final String ICON_BACKSPACE = "\ue609";
    private static final String ICON_NUMBERS = "\ue60a";
    private static final String ICON_EMOJI = "\ue60b";
    private static final String ICON_LETTERS = "\ue602";
    private static final String ICON_SYMBOLS = "\ue601";
    private static final String ICON_MIC = "\ue61d";

    private final KeyboardCanvas kit;

    KeyPainter(KeyboardCanvas kit) {
        this.kit = kit;
    }

    void drawKeys(Canvas canvas, Engine engine, Engine.Layout layout, Engine.Theme theme,
                  ThemeRoles.Metrics metrics, int surface, boolean darkSurface,
                  boolean lettersPanel, boolean showLetterKeys,
                  int pressedKeyIndex, int accentKeyIndex, boolean accentActive,
                  boolean magicActive, float keysTop, float scaleX, float scaleY,
                  float radiusPx, float insetX, float insetY, int keyShadow,
                  PunctuationCycle punctuation, String spaceLabelMode) {
        float density = kit.density;
        for (int i = 0; i < layout.keys.size(); i++) {
            Engine.Key key = layout.keys.get(i);
            if (!lettersPanel && !showLetterKeys && key.y < 400f) continue;
            float kx = key.x * scaleX;
            float ky = keysTop + key.y * scaleY;
            float kw = key.w * scaleX;
            float kh = key.h * scaleY;
            float ix = Math.min(insetX, kw * 0.18f);
            float iy = Math.min(insetY, kh * 0.18f);
            RectF rect = kit.rect;
            rect.set(kx - kw / 2f + ix, ky - kh / 2f + iy,
                    kx + kw / 2f - ix, ky + kh / 2f - iy);
            boolean pressed = i == pressedKeyIndex || (i == accentKeyIndex && accentActive)
                    || (key.kind == 13 && magicActive);
            boolean drawCap;
            if (key.kind == 5) {
                drawCap = !theme.prefersNoSpaceShape || pressed;
            } else if (key.kind == 1) {
                drawCap = metrics.letterKeycaps || pressed;
            } else {
                drawCap = metrics.buttonKeycaps || pressed;
            }
            int bg = drawCap ? keyBackground(engine, key, theme, pressed, surface, darkSurface)
                    : surface;
            if (drawCap) {
                if (metrics.shadowHeightDp > 0f && !metrics.outline) {
                    float sh = metrics.shadowHeightDp * density;
                    kit.fill.setColor(keyShadow);
                    canvas.drawRoundRect(rect.left, rect.top + sh, rect.right, rect.bottom + sh,
                            radiusPx, radiusPx, kit.fill);
                }
                kit.fill.setColor(bg);
                canvas.drawRoundRect(rect, radiusPx, radiusPx, kit.fill);
                if (metrics.outline) {
                    kit.strokePaint.setColor(ThemeRoles.outlineColor(
                            theme.keyFg, theme.hoverFg, bg, darkSurface));
                    kit.strokePaint.setStrokeWidth(1f * density);
                    canvas.drawRoundRect(rect, radiusPx, radiusPx, kit.strokePaint);
                }
            }
            drawLabel(canvas, engine, key, rect, theme, bg, false, darkSurface,
                    punctuation, spaceLabelMode);
        }
    }

    void drawPreview(Canvas canvas, Engine engine, Engine.Key key,
                     Engine.Theme theme, float scaleX, float scaleY, float kbTop,
                     float width, boolean boxedKeys, PunctuationCycle punctuation,
                     String spaceLabelMode) {
        if (key.kind == 5) return;
        kit.ensureTheme(theme, boxedKeys);
        ThemeRoles.Metrics metrics = kit.metrics();
        boolean darkSurface = kit.darkSurface();
        float density = kit.density;
        float kx = key.x * scaleX;
        float ky = kbTop + key.y * scaleY;
        float popW = Math.max(42f * density, key.w * scaleX * 0.9f);
        float popH = 74f * density;
        float left = Math.max(4f * density, Math.min(width - popW - 4f * density, kx - popW / 2f));
        float top = ky - key.h * scaleY / 2f - popH - 4f * density;
        if (top < kbTop + 2f * density) top = kbTop + 2f * density;
        RectF rect = kit.rect;
        rect.set(left, top, left + popW, top + popH);
        int bg = ThemeRoles.hoverPopupBg(theme.hoverBg, theme.buttonBg, theme.bg1, darkSurface);
        float r = Math.max(1f, metrics.hoverRadiusDp) * density;
        int shadow = ThemeRoles.keyShadowColor(darkSurface);
        kit.fill.setShader(null);
        kit.fill.setColor(shadow);
        canvas.drawRoundRect(left, top + 2.5f * density, left + popW, top + popH + 2.5f * density,
                r, r, kit.fill);
        kit.fill.setColor(ThemeRoles.withAlpha(shadow, 0x55));
        canvas.drawRoundRect(left + 0.5f * density, top + 1.25f * density,
                left + popW + 0.5f * density, top + popH + 1.25f * density, r, r, kit.fill);
        kit.fill.setColor(bg);
        canvas.drawRoundRect(rect, r, r, kit.fill);
        drawLabel(canvas, engine, key, rect, theme, bg, true, darkSurface,
                punctuation, spaceLabelMode);
    }

    void drawAccentPopup(Canvas canvas, Engine.Theme theme, RectF accentRect,
                         List<String> options, int pressedAccent, int accentCols,
                         boolean boxedKeys) {
        int n = options.size();
        int cols = Math.max(1, Math.min(accentCols, n));
        int rows = (n + cols - 1) / cols;
        float cw = accentRect.width() / cols;
        float ch = accentRect.height() / rows;
        kit.ensureTheme(theme, boxedKeys);
        ThemeRoles.Metrics metrics = kit.metrics();
        boolean darkSurface = kit.darkSurface();
        float density = kit.density;
        int panelBg = ThemeRoles.hoverPanelBg(theme.hoverBg, theme.buttonBg, theme.bg1, darkSurface);
        int panelFg = ThemeRoles.hoverPanelFg(theme.hoverFg, theme.keyFg, panelBg, darkSurface);
        int selectedBg = ThemeRoles.hoverSelectedBg(panelBg, theme.hoverBg, theme.hoverFg,
                theme.actionBg, theme.bg1, darkSurface);
        int selectedFg = ThemeRoles.hoverSelectedFg(selectedBg, theme.hoverBg, theme.hoverFg,
                theme.actionFg, darkSurface);
        float r = Math.max(3f, metrics.hoverRadiusDp) * density;
        int shadow = ThemeRoles.keyShadowColor(darkSurface);
        kit.fill.setShader(null);
        kit.fill.setColor(shadow);
        canvas.drawRoundRect(accentRect.left, accentRect.top + 2f * density,
                accentRect.right, accentRect.bottom + 2f * density, r, r, kit.fill);
        kit.fill.setColor(ThemeRoles.withAlpha(shadow, 0x55));
        canvas.drawRoundRect(accentRect.left + 0.5f * density, accentRect.top + 1f * density,
                accentRect.right + 0.5f * density, accentRect.bottom + 1f * density, r, r, kit.fill);
        kit.fill.setColor(panelBg);
        canvas.drawRoundRect(accentRect, r, r, kit.fill);
        kit.strokePaint.setColor(ThemeRoles.outlineColor(
                theme.keyFg, theme.hoverFg, panelBg, darkSurface));
        kit.strokePaint.setStrokeWidth(1f * density);
        canvas.drawRoundRect(accentRect, r, r, kit.strokePaint);
        kit.textPaint.setTypeface(kit.keyFont);
        kit.textPaint.setTextSize(21f * density);
        kit.textPaint.setTextAlign(Paint.Align.CENTER);
        for (int i = 0; i < n; i++) {
            int row = i / cols;
            int col = i % cols;
            RectF cell = new RectF(accentRect.left + col * cw, accentRect.top + row * ch,
                    accentRect.left + (col + 1) * cw, accentRect.top + (row + 1) * ch);
            if (i == pressedAccent) {
                kit.fill.setColor(selectedBg);
                canvas.drawRoundRect(cell, r, r, kit.fill);
            }
            kit.textPaint.setColor(i == pressedAccent ? selectedFg : panelFg);
            kit.drawCentered(canvas, options.get(i), cell.centerX(), cell.centerY(), kit.textPaint);
        }
    }

    private int keyBackground(Engine engine, Engine.Key key, Engine.Theme theme, boolean pressed,
                              int surface, boolean darkSurface) {
        int bg;
        switch (key.kind) {
            case 1: // Letter
                bg = KeyboardCanvas.solidOrFallback(theme.keyBg,
                        ThemeRoles.keycapFallback(surface, theme.keyFg, darkSurface), surface);
                break;
            case 2: // Shift
                bg = KeyboardCanvas.solidOrFallback(
                        engine.shiftActive() ? theme.actionBg : theme.buttonBg,
                        ThemeRoles.buttonFallback(surface, theme.keyFg, darkSurface), surface);
                break;
            case 3: // Enter
                bg = KeyboardCanvas.solidOrFallback(theme.actionBg,
                        ThemeRoles.keycapFallback(surface, theme.keyFg, darkSurface), surface);
                break;
            case 5: // Space
                bg = KeyboardCanvas.solidOrFallback(theme.spaceBg,
                        ThemeRoles.spaceFallback(surface, theme.keyFg, darkSurface), surface);
                break;
            case 6: // Delete
            case 15: // Numbers
            case 17: // Action (ABC/symbols/mic)
            case 13: // Magic comma
            case 14: // Punctuation
            default:
                bg = KeyboardCanvas.solidOrFallback(theme.buttonBg,
                        ThemeRoles.buttonFallback(surface, theme.keyFg, darkSurface), surface);
                break;
        }
        if (pressed) {
            bg = ThemeRoles.pressedBg(bg, theme.hoverBg, theme.actionBg, surface);
        }
        return bg;
    }

    private void drawLabel(Canvas canvas, Engine engine, Engine.Key key, RectF r,
                           Engine.Theme theme, int bg, boolean hover, boolean darkSurface,
                           PunctuationCycle punctuation, String spaceLabelMode) {
        String label = key.label;
        String shown;
        float density = kit.density;
        float size = 22f * density;
        Typeface tf = kit.keyFont;
        int preferred;
        switch (key.kind) {
            case 1: // Letter
                boolean shift = engine.shiftActive();
                shown = shift ? key.labelUpper : key.labelLower;
                size = Math.min(24f * density, r.height() * 0.50f);
                tf = kit.keyFont;
                preferred = theme.keyFg;
                break;
            case 2: // Shift
                boolean shiftOn = engine.shiftActive();
                shown = shiftOn ? ICON_SHIFT_ON : ICON_SHIFT_OFF;
                size = 22f * density;
                tf = kit.iconFont;
                preferred = shiftOn ? theme.actionFg : theme.buttonFg;
                break;
            case 3: // Enter
                shown = ICON_ENTER;
                size = 22f * density;
                tf = kit.iconFont;
                preferred = theme.buttonFg;
                break;
            case 5: // Space
                if ("off".equals(spaceLabelMode)) {
                    shown = "";
                } else if ("app".equals(spaceLabelMode)) {
                    shown = "betterkb";
                } else {
                    shown = "ru".equals(engine.lang()) ? "RU" : "EN";
                }
                size = 13f * density;
                tf = kit.boldFont;
                preferred = theme.spaceFg;
                break;
            case 6: // Delete
                shown = ICON_BACKSPACE;
                size = 22f * density;
                tf = kit.iconFont;
                preferred = theme.buttonFg;
                break;
            case 15: // Numbers
                shown = ICON_NUMBERS;
                size = 20f * density;
                tf = kit.iconFont;
                preferred = theme.buttonFg;
                break;
            case 13: // Magic / emoji key
                shown = ICON_EMOJI;
                size = 22f * density;
                tf = kit.iconFont;
                preferred = theme.buttonFg;
                break;
            case 14: // Punctuation (period cycles through signs on flick)
                shown = punctuation.isPeriodKey(label) ? punctuation.current() : label;
                size = 22f * density;
                tf = kit.keyFont;
                preferred = theme.buttonFg;
                break;
            case 17: // Action
                if ("ABC".equals(label)) {
                    shown = ICON_LETTERS;
                    tf = kit.iconFont;
                    size = 20f * density;
                } else if ("symbols".equals(label)) {
                    shown = ICON_SYMBOLS;
                    tf = kit.iconFont;
                    size = 20f * density;
                } else if ("mic".equals(label)) {
                    shown = ICON_MIC;
                    tf = kit.iconFont;
                    size = 20f * density;
                } else {
                    shown = label;
                    tf = kit.boldFont;
                    size = 16f * density;
                }
                preferred = theme.buttonFg;
                break;
            default:
                shown = label;
                size = key.w > 60f ? 18f * density : 21f * density;
                tf = kit.keyFont;
                preferred = theme.buttonFg;
                break;
        }
        if (hover && (theme.hoverFg >>> 24) != 0) preferred = theme.hoverFg;
        if ((preferred >>> 24) == 0) {
            preferred = darkSurface ? 0xFFFFFFFF : 0xFF111827;
        }
        kit.textPaint.setTypeface(tf);
        kit.textPaint.setTextSize(size);
        kit.textPaint.setTextAlign(Paint.Align.CENTER);
        kit.textPaint.setColor(KeyboardCanvas.readableOn(bg, preferred, theme));
        kit.drawCentered(canvas, shown, r.centerX(), r.centerY(), kit.textPaint);
        if (key.kind == 1 && key.hint != null && !key.hint.isEmpty()) {
            kit.textPaint.setTypeface(kit.keyFont);
            kit.textPaint.setTextSize(11f * density);
            kit.textPaint.setTextAlign(Paint.Align.RIGHT);
            int hintColor = ThemeRoles.hintColor(theme.keyFg, theme.suggestionFg);
            kit.textPaint.setColor(KeyboardCanvas.readableOn(bg, hintColor, theme));
            canvas.drawText(key.hint, r.right - 5f * density, r.top + 14f * density, kit.textPaint);
        }
    }
}
