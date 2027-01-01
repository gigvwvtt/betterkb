package ru.betterkb.mobile.settings.variant;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.theme.ThemeRoles;

/** Small canvas preview of a real keyboard theme palette. */
final class VariantCThemePreview extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private int surface = 0xFFF8FAFC;
    private int keyBg = 0xFFE3EFEF;
    private int actionBg = 0xFF0F766E;

    VariantCThemePreview(Context context) {
        super(context);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    void setTheme(Engine.Theme theme) {
        if (theme == null) return;
        boolean dark = ThemeRoles.isDarkSurface(theme.bg1, theme.dark, theme.companionIsDark);
        surface = ThemeRoles.surfaceColor(theme.bg1, theme.bg2, dark);
        keyBg = ThemeRoles.keycapColor(theme.keyBg, surface, theme.keyFg, dark);
        actionBg = ThemeRoles.accentColor(theme.actionBg, surface, theme.keyFg, dark);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        if (w <= 0f || h <= 0f) return;
        float density = getResources().getDisplayMetrics().density;
        float radius = 10f * density;
        paint.setColor(surface);
        rect.set(0, 0, w, h);
        canvas.drawRoundRect(rect, radius, radius, paint);

        float pad = 7f * density;
        float gap = 2f * density;
        float rowH = 7f * density;
        int rows = 3;
        float top = pad;
        float availW = w - pad * 2f;
        for (int r = 0; r < rows; r++) {
            int cols = r == 0 ? 8 : (r == 1 ? 9 : 7);
            float keyW = (availW - gap * (cols - 1)) / cols;
            float y = top + r * (rowH + gap);
            for (int c = 0; c < cols; c++) {
                float x = pad + c * (keyW + gap);
                drawKey(canvas, x, y, keyW, rowH, keyBg, 2f * density);
            }
        }
        float bottomY = top + rows * (rowH + gap);
        float bottomH = Math.max(rowH, h - pad - bottomY);
        float smallW = (availW - gap * 3f) / 5f;
        drawKey(canvas, pad, bottomY, smallW, bottomH, keyBg, 2f * density);
        drawKey(canvas, pad + smallW + gap, bottomY,
                smallW, bottomH, keyBg, 2f * density);
        float spaceW = availW - smallW * 3f - gap * 3f;
        drawKey(canvas, pad + (smallW + gap) * 2f, bottomY,
                spaceW, bottomH, keyBg, 2f * density);
        drawKey(canvas, pad + availW - smallW, bottomY,
                smallW, bottomH, actionBg, 2f * density);
    }

    private void drawKey(Canvas canvas, float x, float y, float w, float h,
            int color, float radius) {
        paint.setColor(color);
        rect.set(x, y, x + w, y + h);
        canvas.drawRoundRect(rect, radius, radius, paint);
    }
}
