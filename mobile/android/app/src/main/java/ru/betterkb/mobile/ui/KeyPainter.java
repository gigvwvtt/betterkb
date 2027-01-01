package ru.betterkb.mobile.ui;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;

import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.input.PunctuationCycle;
import ru.betterkb.mobile.theme.ThemeRoles;

import java.util.List;

/** Draws key caps, labels, hover preview and the accent hold panel. */
final class KeyPainter {
    private final KeyboardCanvas kit;
    private final RectF accentCell = new RectF();
    private final Rect labelBounds = new Rect();
    private final Rect hintBounds = new Rect();
    private final Rect referenceBounds = new Rect();
    private boolean paintStyleValid = false;
    private Typeface paintTypeface;
    private float paintTextSize = -1f;
    private Paint.Align paintAlign = Paint.Align.LEFT;
    private int paintColor = 0;
    private boolean paintFakeBold = false;

    private Engine.Theme paletteTheme;
    private ThemeRoles.Metrics paletteMetrics;
    private int paletteSurface;
    private boolean paletteDark;

    private int palLetterBg;
    private int palLetterBgPressed;
    private int palButtonBg;
    private int palButtonBgPressed;
    private int palShiftOnBg;
    private int palShiftOnBgPressed;
    private int palEnterBg;
    private int palEnterBgPressed;
    private int palSpaceBg;
    private int palSpaceBgPressed;

    private int palLetterFg;
    private int palLetterFgPressed;
    private int palButtonFg;
    private int palButtonFgPressed;
    private int palShiftOnFg;
    private int palShiftOnFgPressed;
    private int palEnterFg;
    private int palEnterFgPressed;
    private int palSpaceFg;
    private int palSpaceFgPressed;
    private int palKeyOnSurface;
    private int palButtonOnSurface;
    private int palActionOnSurface;
    private int palSpaceOnSurface;
    private int palHintOnLetter;
    private int palHintOnLetterPressed;
    private int palHintOnSurface;

    KeyPainter(KeyboardCanvas kit) {
        this.kit = kit;
    }

    private void ensurePalette(Engine.Theme theme, ThemeRoles.Metrics metrics,
                               int surface, boolean darkSurface) {
        if (paletteTheme == theme && paletteMetrics == metrics
                && paletteSurface == surface && paletteDark == darkSurface) {
            return;
        }
        paletteTheme = theme;
        paletteMetrics = metrics;
        paletteSurface = surface;
        paletteDark = darkSurface;
        int keycapFallback = ThemeRoles.keycapFallback(surface, theme.keyFg, darkSurface);
        int buttonFallback = ThemeRoles.buttonFallback(surface, theme.keyFg, darkSurface);
        int spaceFallback = ThemeRoles.spaceFallback(surface, theme.keyFg, darkSurface);
        int actionButton = KeyboardCanvas.solidOrFallback(
                theme.actionBg, buttonFallback, surface);
        int actionKeycap = KeyboardCanvas.solidOrFallback(
                theme.actionBg, keycapFallback, surface);
        palLetterBg = KeyboardCanvas.solidOrFallback(theme.keyBg, keycapFallback, surface);
        palButtonBg = KeyboardCanvas.solidOrFallback(theme.buttonBg, buttonFallback, surface);
        palSpaceBg = KeyboardCanvas.solidOrFallback(theme.spaceBg, spaceFallback, surface);
        palShiftOnBg = actionButton;
        palEnterBg = actionKeycap;
        palLetterBgPressed = ThemeRoles.pressedBg(
                palLetterBg, theme.hoverBg, theme.actionBg, surface);
        palButtonBgPressed = ThemeRoles.pressedBg(
                palButtonBg, theme.hoverBg, theme.actionBg, surface);
        palShiftOnBgPressed = ThemeRoles.pressedBg(
                actionButton, theme.hoverBg, theme.actionBg, surface);
        palEnterBgPressed = ThemeRoles.pressedBg(
                actionKeycap, theme.hoverBg, theme.actionBg, surface);
        palSpaceBgPressed = ThemeRoles.pressedBg(
                palSpaceBg, theme.hoverBg, theme.actionBg, surface);

        palLetterFg = labelColor(palLetterBg, theme.keyFg, theme, darkSurface);
        palLetterFgPressed = labelColor(palLetterBgPressed, theme.keyFg, theme, darkSurface);
        palButtonFg = labelColor(palButtonBg, theme.buttonFg, theme, darkSurface);
        palButtonFgPressed = labelColor(palButtonBgPressed, theme.buttonFg, theme, darkSurface);
        palShiftOnFg = labelColor(palShiftOnBg, theme.actionFg, theme, darkSurface);
        palShiftOnFgPressed = labelColor(
                palShiftOnBgPressed, theme.actionFg, theme, darkSurface);
        palEnterFg = labelColor(palEnterBg, theme.actionFg, theme, darkSurface);
        palEnterFgPressed = labelColor(palEnterBgPressed, theme.actionFg, theme, darkSurface);
        palSpaceFg = labelColor(palSpaceBg, theme.spaceFg, theme, darkSurface);
        palSpaceFgPressed = labelColor(palSpaceBgPressed, theme.spaceFg, theme, darkSurface);
        palKeyOnSurface = labelColor(surface, theme.keyFg, theme, darkSurface);
        palButtonOnSurface = labelColor(surface, theme.buttonFg, theme, darkSurface);
        palActionOnSurface = labelColor(surface, theme.actionFg, theme, darkSurface);
        palSpaceOnSurface = labelColor(surface, theme.spaceFg, theme, darkSurface);
        int hintColor = ThemeRoles.hintColor(theme.keyFg, theme.suggestionFg);
        palHintOnLetter = KeyboardCanvas.readableOn(palLetterBg, hintColor, theme);
        palHintOnLetterPressed = KeyboardCanvas.readableOn(
                palLetterBgPressed, hintColor, theme);
        palHintOnSurface = KeyboardCanvas.readableOn(surface, hintColor, theme);
    }

    private static int labelColor(int bg, int preferred, Engine.Theme theme,
                                  boolean darkSurface) {
        if ((preferred >>> 24) == 0) {
            preferred = theme.keyFg;
        }
        return KeyboardCanvas.readableOn(bg, preferred, theme);
    }

    private void resetPaintStyle() {
        paintStyleValid = false;
    }

    private void applyTextStyle(Typeface typeface, float size, Paint.Align align, int color) {
        Paint paint = kit.textPaint;
        boolean fakeBold = kit.syntheticBold && typeface == kit.boldFont;
        if (!paintStyleValid) {
            paint.setTypeface(typeface);
            paint.setFakeBoldText(fakeBold);
            paint.setTextSize(size);
            paint.setTextAlign(align);
            paint.setColor(color);
            paintStyleValid = true;
        } else {
            if (paintTypeface != typeface) {
                paint.setTypeface(typeface);
            }
            if (paintFakeBold != fakeBold) {
                paint.setFakeBoldText(fakeBold);
            }
            if (paintTextSize != size) {
                paint.setTextSize(size);
            }
            if (paintAlign != align) {
                paint.setTextAlign(align);
            }
            if (paintColor != color) {
                paint.setColor(color);
            }
        }
        paintTypeface = typeface;
        paintFakeBold = fakeBold;
        paintTextSize = size;
        paintAlign = align;
        paintColor = color;
    }

    private static int preferredColor(Engine engine, Engine.Key key, Engine.Theme theme) {
        return preferredKeyColor(key.kind, engine.shiftActive(), theme);
    }

    static int preferredKeyColor(int kind, boolean shiftActive, Engine.Theme theme) {
        switch (kind) {
            case 1: return theme.keyFg;
            case 2: return shiftActive ? theme.actionFg : theme.buttonFg;
            case 3: return theme.actionFg;
            case 5: return theme.spaceFg;
            default: return theme.buttonFg;
        }
    }

    void drawKeys(Canvas canvas, Engine engine, Engine.Layout layout, Engine.Theme theme,
                  ThemeRoles.Metrics metrics, int surface, boolean darkSurface,
                  boolean lettersPanel, boolean showLetterKeys,
                  int pressedKeyIndex, int accentKeyIndex, boolean accentActive,
                  boolean magicActive, float keysTop, float scaleX, float scaleY,
                  float radiusPx, float insetX, float insetY, int keyShadow,
                  PunctuationCycle punctuation, String spaceLabelMode,
                  String keyTextSize, boolean transparentKeys, boolean keyHintsEnabled) {
        float density = kit.density;
        ensurePalette(theme, metrics, surface, darkSurface);
        resetPaintStyle();
        boolean shiftOn = engine.shiftActive();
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
            int surfaceStyle = KeySurfaceStyle.resolve(key.kind, pressed,
                    theme.prefersNoSpaceShape, metrics, transparentKeys);
            boolean drawCap = KeySurfaceStyle.has(surfaceStyle, KeySurfaceStyle.DRAW_CAP);
            boolean drawHighlight = KeySurfaceStyle.has(
                    surfaceStyle, KeySurfaceStyle.PRESSED_HIGHLIGHT);
            boolean drawShadow = KeySurfaceStyle.has(surfaceStyle, KeySurfaceStyle.DRAW_SHADOW);
            boolean drawOutline = KeySurfaceStyle.has(surfaceStyle, KeySurfaceStyle.DRAW_OUTLINE);
            boolean useOnSurface = KeySurfaceStyle.has(
                    surfaceStyle, KeySurfaceStyle.ON_SURFACE_LABEL);
            int bg;
            int fg;
            int hintFg;
            if (key.kind == 1) {
                if (!useOnSurface) {
                    bg = pressed ? palLetterBgPressed : palLetterBg;
                    fg = pressed ? palLetterFgPressed : palLetterFg;
                    hintFg = pressed ? palHintOnLetterPressed : palHintOnLetter;
                } else {
                    bg = surface;
                    fg = palKeyOnSurface;
                    hintFg = palHintOnSurface;
                }
            } else if (key.kind == 5) {
                if (!useOnSurface) {
                    bg = pressed ? palSpaceBgPressed : palSpaceBg;
                    fg = pressed ? palSpaceFgPressed : palSpaceFg;
                } else {
                    bg = surface;
                    fg = palSpaceOnSurface;
                }
                hintFg = 0;
            } else if (key.kind == 2) {
                if (!useOnSurface) {
                    if (shiftOn) {
                        bg = pressed ? palShiftOnBgPressed : palShiftOnBg;
                        fg = pressed ? palShiftOnFgPressed : palShiftOnFg;
                    } else {
                        bg = pressed ? palButtonBgPressed : palButtonBg;
                        fg = pressed ? palButtonFgPressed : palButtonFg;
                    }
                } else {
                    bg = surface;
                    fg = shiftOn ? palActionOnSurface : palButtonOnSurface;
                }
                hintFg = 0;
            } else if (key.kind == 3) {
                if (!useOnSurface) {
                    bg = pressed ? palEnterBgPressed : palEnterBg;
                    fg = pressed ? palEnterFgPressed : palEnterFg;
                } else {
                    bg = surface;
                    fg = palActionOnSurface;
                }
                hintFg = 0;
            } else {
                if (!useOnSurface) {
                    bg = pressed ? palButtonBgPressed : palButtonBg;
                    fg = pressed ? palButtonFgPressed : palButtonFg;
                } else {
                    bg = surface;
                    fg = palButtonOnSurface;
                }
                hintFg = 0;
            }
            if (drawCap) {
                if (drawShadow) {
                    float sh = metrics.shadowHeightDp * density;
                    kit.fill.setColor(keyShadow);
                    canvas.drawRoundRect(rect.left, rect.top + sh, rect.right, rect.bottom + sh,
                            radiusPx, radiusPx, kit.fill);
                }
                kit.fill.setColor(bg);
                canvas.drawRoundRect(rect, radiusPx, radiusPx, kit.fill);
                if (drawOutline) {
                    kit.strokePaint.setColor(ThemeRoles.outlineColor(
                            theme.keyFg, theme.hoverFg, bg, darkSurface));
                    kit.strokePaint.setStrokeWidth(1f * density);
                    canvas.drawRoundRect(rect, radiusPx, radiusPx, kit.strokePaint);
                }
            } else if (drawHighlight) {
                kit.fill.setColor(bg);
                canvas.drawRoundRect(rect, radiusPx, radiusPx, kit.fill);
            }
            drawLabel(canvas, engine, key, rect, theme, fg, hintFg, shiftOn,
                    punctuation, spaceLabelMode, keyTextSize, keyHintsEnabled);
        }
    }

    void drawPreview(Canvas canvas, Engine engine, Engine.Key key,
                     Engine.Theme theme, float scaleX, float scaleY, float kbTop,
                     float width, boolean boxedKeys, PunctuationCycle punctuation,
                     String spaceLabelMode, String keyTextSize, boolean keyHintsEnabled) {
        if (key.kind == 5) return;
        kit.ensureTheme(theme, boxedKeys);
        resetPaintStyle();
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
        if (metrics.outline) {
            kit.strokePaint.setColor(ThemeRoles.outlineColor(
                    theme.keyFg, theme.hoverFg, bg, darkSurface));
            kit.strokePaint.setStrokeWidth(1f * density);
            canvas.drawRoundRect(rect, r, r, kit.strokePaint);
        }
        int preferred = preferredColor(engine, key, theme);
        if ((theme.hoverFg >>> 24) != 0) preferred = theme.hoverFg;
        int fg = labelColor(bg, preferred, theme, darkSurface);
        int hintFg = key.kind == 1
                ? KeyboardCanvas.readableOn(bg,
                        ThemeRoles.hintColor(theme.keyFg, theme.suggestionFg), theme)
                : 0;
        drawLabel(canvas, engine, key, rect, theme, fg, hintFg, engine.shiftActive(),
                punctuation, spaceLabelMode, keyTextSize, keyHintsEnabled);
    }

    void drawAccentPopup(Canvas canvas, Engine.Theme theme, RectF accentRect,
                         List<String> options, int pressedAccent, int accentCols,
                         boolean boxedKeys, String keyTextSize) {
        int n = options.size();
        int cols = Math.max(1, Math.min(accentCols, n));
        int rows = (n + cols - 1) / cols;
        float cw = accentRect.width() / cols;
        float ch = accentRect.height() / rows;
        kit.ensureTheme(theme, boxedKeys);
        resetPaintStyle();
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
        boolean adaptive = KeyboardTextSize.isAdaptive(keyTextSize);
        float accentTextSize = KeyboardTextSize.accentSizePx(keyTextSize, density, ch);
        for (int i = 0; i < n; i++) {
            int row = i / cols;
            int col = i % cols;
            RectF cell = accentCell;
            cell.set(accentRect.left + col * cw, accentRect.top + row * ch,
                    accentRect.left + (col + 1) * cw, accentRect.top + (row + 1) * ch);
            if (i == pressedAccent) {
                kit.fill.setColor(selectedBg);
                canvas.drawRoundRect(cell, r, r, kit.fill);
            }
            int color = i == pressedAccent ? selectedFg : panelFg;
            String option = options.get(i);
            float size = accentTextSize;
            applyTextStyle(kit.keyFont, size, Paint.Align.LEFT, color);
            if (!adaptive) {
                float maxWidth = Math.max(1f, cw - 4f * density);
                float measured = kit.textPaint.measureText(option);
                float fitted = KeyboardTextSize.clampWidth(size, measured, maxWidth);
                if (fitted != size) {
                    size = fitted;
                    applyTextStyle(kit.keyFont, size, Paint.Align.LEFT, color);
                }
            }
            applyTextStyle(kit.keyFont, size, Paint.Align.LEFT, color);
            if (!option.isEmpty()) {
                kit.textPaint.getTextBounds(option, 0, option.length(), labelBounds);
                float originX = cell.centerX()
                        + KeyLabelLayout.centeredOriginOffset(
                        labelBounds.left, labelBounds.right);
                float baselineY = cell.centerY()
                        + stableBaselineOffset(option, labelBounds);
                canvas.drawText(option, originX, baselineY, kit.textPaint);
            }
        }
    }

    private float stableBaselineOffset(String text, Rect inkBounds) {
        String reference = KeyLabelLayout.referenceGlyph(
                KeyLabelLayout.verticalClass(text));
        float referenceTop = inkBounds.top;
        float referenceBottom = inkBounds.bottom;
        if (reference != null) {
            kit.textPaint.getTextBounds(reference, 0, reference.length(),
                    referenceBounds);
            if (referenceBounds.bottom > referenceBounds.top) {
                referenceTop = referenceBounds.top;
                referenceBottom = referenceBounds.bottom;
            }
        }
        return KeyLabelLayout.baselineOffset(text, referenceTop, referenceBottom,
                inkBounds.top, inkBounds.bottom);
    }

    private void drawLabel(Canvas canvas, Engine engine, Engine.Key key, RectF r,
                           Engine.Theme theme, int fg, int hintFg, boolean shift,
                           PunctuationCycle punctuation, String spaceLabelMode,
                           String keyTextSize, boolean keyHintsEnabled) {
        String label = key.label;
        String shown = "";
        float density = kit.density;
        float size = 22f * density;
        Typeface tf = kit.keyFont;
        KeyboardIcons icon = null;
        float iconSize = 24f * density;
        boolean adaptive = KeyboardTextSize.isAdaptive(keyTextSize);
        float rectHeight = r.height();
        switch (key.kind) {
            case 1: // Letter
                shown = shift ? key.labelUpper : key.labelLower;
                size = KeyboardTextSize.letterSizePx(keyTextSize, density, rectHeight);
                break;
            case 2: // Shift
                icon = shift ? KeyboardIcons.SHIFT_ON : KeyboardIcons.SHIFT_OFF;
                iconSize = Math.min(24f * density, r.height() * 0.62f);
                break;
            case 3: // Enter
                icon = KeyboardIcons.ENTER;
                iconSize = Math.min(24f * density, r.height() * 0.62f);
                break;
            case 5: // Space
                if ("off".equals(spaceLabelMode)) {
                    shown = "";
                } else if ("app".equals(spaceLabelMode)) {
                    shown = "betterkb";
                } else {
                    shown = "ru".equals(engine.lang()) ? "RU" : "EN";
                }
                size = KeyboardTextSize.spaceSizePx(keyTextSize, density, rectHeight);
                tf = kit.boldFont;
                break;
            case 6: // Delete
                icon = KeyboardIcons.BACKSPACE;
                iconSize = Math.min(24f * density, r.height() * 0.62f);
                break;
            case 15: // Numbers
                icon = KeyboardIcons.NUMBERS;
                iconSize = Math.min(24f * density, r.height() * 0.62f);
                break;
            case 13: // Magic / emoji key
                icon = KeyboardIcons.EMOJI;
                iconSize = Math.min(24f * density, r.height() * 0.62f);
                break;
            case 14: // Punctuation (period cycles through signs on flick)
                shown = punctuation.isPeriodKey(label) ? punctuation.current() : label;
                size = KeyboardTextSize.punctuationSizePx(keyTextSize, density, rectHeight);
                tf = kit.keyFont;
                break;
            case 17: // Action
                if ("ABC".equals(label)) {
                    icon = KeyboardIcons.LETTERS;
                } else if ("symbols".equals(label)) {
                    icon = KeyboardIcons.SYMBOLS;
                } else if ("mic".equals(label)) {
                    icon = KeyboardIcons.MIC;
                } else {
                    shown = label;
                    tf = kit.boldFont;
                    size = KeyboardTextSize.actionTextSizePx(
                            keyTextSize, density, rectHeight);
                }
                if (icon != null) iconSize = Math.min(24f * density, r.height() * 0.62f);
                break;
            default:
                shown = label;
                size = KeyboardTextSize.defaultSizePx(
                        keyTextSize, density, key.w, rectHeight);
                tf = kit.keyFont;
                break;
        }
        boolean hasLabelBox = false;
        float labelLeft = 0f;
        float labelTop = 0f;
        float labelRight = 0f;
        float labelBottom = 0f;
        if (icon != null) {
            kit.drawIcon(canvas, icon, r.centerX(), r.centerY(), iconSize, fg);
        } else {
            if (!adaptive && !shown.isEmpty()) {
                applyTextStyle(tf, size, Paint.Align.LEFT, fg);
                float measured = kit.textPaint.measureText(shown);
                float maxWidth = Math.max(1f, r.width() - 4f * density);
                float fitted = KeyboardTextSize.clampWidth(size, measured, maxWidth);
                if (fitted != size) size = fitted;
            }
            applyTextStyle(tf, size, Paint.Align.LEFT, fg);
            if (!shown.isEmpty()) {
                kit.textPaint.getTextBounds(shown, 0, shown.length(), labelBounds);
                float originX = r.centerX()
                        + KeyLabelLayout.centeredOriginOffset(
                        labelBounds.left, labelBounds.right);
                float baselineY = r.centerY()
                        + stableBaselineOffset(shown, labelBounds);
                canvas.drawText(shown, originX, baselineY, kit.textPaint);
                labelLeft = originX + labelBounds.left;
                labelTop = baselineY + labelBounds.top;
                labelRight = originX + labelBounds.right;
                labelBottom = baselineY + labelBounds.bottom;
                hasLabelBox = true;
            }
        }
        if (key.kind == 1 && KeyHints.shouldDraw(keyHintsEnabled, key.hint)
                && hasLabelBox) {
            float hintSize = KeyboardTextSize.hintSizePx(keyTextSize, density, rectHeight);
            hintSize = KeyLabelLayout.fitHintSizePx(
                    hintSize, r.width(), rectHeight, density);
            if (hintSize > 0f) {
                applyTextStyle(kit.keyFont, hintSize, Paint.Align.LEFT, hintFg);
                float measured = kit.textPaint.measureText(key.hint);
                float maxWidth = KeyLabelLayout.hintMaxWidthPx(r.width());
                float fitted = KeyboardTextSize.clampWidth(hintSize, measured, maxWidth);
                if (fitted < KeyLabelLayout.HINT_MIN_SIZE_DP * density) {
                    hintSize = 0f;
                } else if (fitted != hintSize) {
                    hintSize = fitted;
                    applyTextStyle(kit.keyFont, hintSize, Paint.Align.LEFT, hintFg);
                }
                if (hintSize > 0f) {
                    kit.textPaint.getTextBounds(key.hint, 0, key.hint.length(), hintBounds);
                    float padding = KeyLabelLayout.HINT_PADDING_DP * density;
                    float gap = KeyLabelLayout.HINT_GAP_DP * density;
                    float hintOriginX = r.right - padding - hintBounds.right;
                    float hintBaseline = r.top + padding - hintBounds.top;
                    float hintLeft = hintOriginX + hintBounds.left;
                    float hintTop = hintBaseline + hintBounds.top;
                    float hintRight = hintOriginX + hintBounds.right;
                    float hintBottom = hintBaseline + hintBounds.bottom;
                    if (KeyLabelLayout.hintFits(r.left, r.top, r.right, r.bottom,
                            labelLeft, labelTop, labelRight, labelBottom,
                            hintLeft, hintTop, hintRight, hintBottom, padding, gap)) {
                        canvas.drawText(key.hint, hintOriginX, hintBaseline, kit.textPaint);
                    }
                }
            }
        }
    }
}
