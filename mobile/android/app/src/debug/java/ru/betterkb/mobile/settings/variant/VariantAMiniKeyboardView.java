package ru.betterkb.mobile.settings.variant;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;

import java.util.List;

import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.theme.ThemeRoles;

/** Lightweight themed keyboard thumbnail / compact language preview. */
final class VariantAMiniKeyboardView extends View {
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Paint.FontMetrics metrics = new Paint.FontMetrics();

    private Engine.Theme theme = new Engine.Theme();
    private Engine.Theme splitLeft;
    private Engine.Theme splitRight;
    private Engine.Layout layout;
    private boolean drawLabels;
    private String spaceLabelMode = "layout";
    private String lang = "ru";
    private String oneHandedSide = "off";

    VariantAMiniKeyboardView(Context context) {
        super(context);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        text.setTypeface(VariantAUi.typeface(context, VariantAUi.WEIGHT_BOLD));
        text.setTextAlign(Paint.Align.CENTER);
        text.setSubpixelText(true);
        stroke.setStyle(Paint.Style.STROKE);
    }

    void setTheme(Engine.Theme value) {
        theme = value == null ? new Engine.Theme() : value;
        invalidate();
    }

    void setSplitThemes(Engine.Theme left, Engine.Theme right) {
        splitLeft = left;
        splitRight = right;
        invalidate();
    }

    void setLayout(Engine.Layout value) {
        layout = value;
        invalidate();
    }

    void setDrawLabels(boolean value) {
        drawLabels = value;
        invalidate();
    }

    void setSpaceLabelMode(String value) {
        spaceLabelMode = value == null ? "layout" : value;
        invalidate();
    }

    void setLang(String value) {
        lang = value == null ? "ru" : value;
        invalidate();
    }

    void setOneHandedSide(String value) {
        oneHandedSide = "left".equals(value) || "right".equals(value) ? value : "off";
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;
        float radius = VariantAUi.dpF(getContext(), 10f);
        float[] radii = {radius, radius, radius, radius, radius, radius, radius, radius};
        if (splitLeft != null && splitRight != null) {
            canvas.save();
            android.graphics.Path clip = new android.graphics.Path();
            clip.addRoundRect(new RectF(0, 0, w, h), radii, android.graphics.Path.Direction.CW);
            canvas.clipPath(clip);
            canvas.save();
            canvas.clipRect(0, 0, w / 2f, h);
            drawKeyboard(canvas, splitLeft, w, h);
            canvas.restore();
            canvas.save();
            canvas.clipRect(w / 2f, 0, w, h);
            drawKeyboard(canvas, splitRight, w, h);
            canvas.restore();
            canvas.restore();
            return;
        }
        canvas.save();
        android.graphics.Path clip = new android.graphics.Path();
        clip.addRoundRect(new RectF(0, 0, w, h), radii, android.graphics.Path.Direction.CW);
        canvas.clipPath(clip);
        drawKeyboard(canvas, theme, w, h);
        canvas.restore();
    }

    private void drawKeyboard(Canvas canvas, Engine.Theme t, int w, int h) {
        if (t == null) t = new Engine.Theme();
        boolean dark = ThemeRoles.isDarkSurface(t.bg1, t.dark, t.companionIsDark);
        int surface = ThemeRoles.surfaceColor(t.bg1, t.bg2, dark);
        int keyBg = ThemeRoles.resolvedFill(t.keyBg, surface,
                ThemeRoles.keycapFallback(surface, t.keyFg, dark));
        int buttonBg = ThemeRoles.resolvedFill(t.buttonBg, surface,
                ThemeRoles.buttonFallback(surface, t.keyFg, dark));
        int spaceBg = ThemeRoles.resolvedFill(t.spaceBg, surface,
                ThemeRoles.spaceFallback(surface, t.keyFg, dark));
        int actionBg = ThemeRoles.resolvedFill(t.actionBg, surface,
                ThemeRoles.keycapFallback(surface, t.keyFg, dark));

        fill.setColor(surface);
        canvas.drawRect(0, 0, w, h, fill);

        float pad = VariantAUi.dpF(getContext(), drawLabels ? 6f : 5f);
        float contentW = w - pad * 2f;
        float contentH = h - pad * 2f;
        float left = pad;
        if ("left".equals(oneHandedSide) || "right".equals(oneHandedSide)) {
            float dockW = contentW * 0.78f;
            left = "right".equals(oneHandedSide) ? pad + contentW - dockW : pad;
            contentW = dockW;
        }

        Engine.Layout l = layout;
        if (l == null || l.keys.isEmpty() || l.width <= 0f || l.height <= 0f) {
            drawFallback(canvas, w, h, keyBg, actionBg, spaceBg, pad);
            return;
        }
        float sx = contentW / l.width;
        float sy = contentH / l.height;
        float baseText = VariantAUi.dpF(getContext(), 11f);
        List<Engine.Key> keys = l.keys;
        for (int i = 0; i < keys.size(); i++) {
            Engine.Key k = keys.get(i);
            if (k == null || k.w <= 0f || k.h <= 0f) continue;
            float cx = left + k.x * sx;
            float cy = pad + k.y * sy;
            float kw = k.w * sx;
            float kh = k.h * sy;
            float insetX = Math.min(VariantAUi.dpF(getContext(), 2.2f), kw * 0.11f);
            float insetY = Math.min(VariantAUi.dpF(getContext(), 2.4f), kh * 0.13f);
            rect.set(cx - kw / 2f + insetX, cy - kh / 2f + insetY,
                    cx + kw / 2f - insetX, cy + kh / 2f - insetY);
            if (rect.width() <= 1f || rect.height() <= 1f) continue;
            int bg;
            int preferredFg;
            if (k.kind == 5) {
                bg = spaceBg;
                preferredFg = t.spaceFg;
            } else if (k.kind == 3 || k.kind == 17 || k.kind == 13 || k.kind == 2) {
                bg = actionBg;
                preferredFg = t.actionFg;
            } else if (k.kind == 1) {
                bg = keyBg;
                preferredFg = t.keyFg;
            } else {
                bg = buttonBg;
                preferredFg = t.buttonFg;
            }
            fill.setStyle(Paint.Style.FILL);
            fill.setColor(bg);
            float kr = Math.min(rect.height() * 0.26f, VariantAUi.dpF(getContext(), 5f));
            canvas.drawRoundRect(rect, kr, kr, fill);
            if (!drawLabels) continue;
            String label = keyLabel(k);
            if (label == null || label.isEmpty()) continue;
            int fg = ThemeRoles.readable(bg, preferredFg, ThemeRoles.contrastInk(bg));
            text.setColor(fg);
            text.setTextSize(baseText);
            float maxWidth = Math.max(1f, rect.width() * 0.86f);
            float measured = text.measureText(label);
            if (measured > maxWidth && measured > 0f) {
                text.setTextSize(Math.max(1f, baseText * maxWidth / measured));
            }
            if (text.getTextSize() < 2f) continue;
            text.getFontMetrics(metrics);
            float baseline = rect.centerY() - (metrics.ascent + metrics.descent) / 2f;
            canvas.drawText(label, Math.round(rect.centerX() * 2f) / 2f,
                    Math.round(baseline * 2f) / 2f, text);
        }
    }

    private String keyLabel(Engine.Key k) {
        switch (k.kind) {
            case 1:
                return k.labelLower != null && !k.labelLower.isEmpty()
                        ? k.labelLower : k.label;
            case 2:
                return "⇧";
            case 3:
                return "↵";
            case 5:
                if ("off".equals(spaceLabelMode)) return "";
                if ("app".equals(spaceLabelMode)) return "betterkb";
                return "ru".equals(lang) ? "RU" : "EN";
            case 6:
                return "⌫";
            case 15:
                return "?123";
            case 13:
                return "☺";
            default:
                if (k.label != null && k.label.length() > 5) return k.label.substring(0, 5);
                return k.label;
        }
    }

    private void drawFallback(Canvas canvas, int w, int h, int keyBg, int actionBg,
                              int spaceBg, float pad) {
        fill.setStyle(Paint.Style.FILL);
        float gap = VariantAUi.dpF(getContext(), 2f);
        float contentW = w - pad * 2f;
        float rowH = (h - pad * 2f - gap * 3f) / 4f;
        for (int row = 0; row < 4; row++) {
            int count = row == 3 ? 5 : (row == 0 ? 11 : (row == 1 ? 10 : 9));
            float ky = pad + row * (rowH + gap);
            for (int col = 0; col < count; col++) {
                float kw = (contentW - gap * (count - 1)) / count;
                float kx = pad + col * (kw + gap);
                int color = keyBg;
                if (row == 3 && (col == 2 || col == 3)) color = spaceBg;
                if (row == 3 && col == 4) color = actionBg;
                fill.setColor(color);
                float kr = Math.min(rowH * 0.26f, VariantAUi.dpF(getContext(), 4f));
                canvas.drawRoundRect(new RectF(kx, ky, kx + kw, ky + rowH), kr, kr, fill);
            }
        }
    }
}
