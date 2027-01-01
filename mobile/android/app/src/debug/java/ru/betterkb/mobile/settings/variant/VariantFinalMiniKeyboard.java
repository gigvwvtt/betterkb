package ru.betterkb.mobile.settings.variant;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

import ru.betterkb.mobile.R;
import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.theme.ThemeRoles;

/** Small unlabeled keycap illustration used on theme cards and the home preview. */
public final class VariantFinalMiniKeyboard extends View {
    private Engine.Theme theme;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final float density;
    private final boolean showLabels;

    public VariantFinalMiniKeyboard(Context context, Engine.Theme theme, boolean showLabels) {
        super(context);
        this.theme = theme;
        this.showLabels = showLabels;
        this.density = context.getResources().getDisplayMetrics().density;
        setWillNotDraw(false);
    }

    public void setTheme(Engine.Theme next) {
        this.theme = next;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int width = getWidth();
        int height = getHeight();
        if (width <= 0 || height <= 0) return;
        Engine.Theme t = theme == null ? new Engine.Theme() : theme;
        boolean dark = ThemeRoles.isDarkSurface(t.bg1, t.dark, t.companionIsDark);
        int surface = ThemeRoles.surfaceColor(t.bg1, t.bg2, dark);
        int keyFg = ThemeRoles.readable(surface, t.keyFg, ThemeRoles.contrastInk(surface));
        int keyBg = ThemeRoles.resolvedFill(t.keyBg, surface,
                ThemeRoles.keycapFallback(surface, t.keyFg, dark));
        int buttonBg = ThemeRoles.resolvedFill(t.buttonBg, surface,
                ThemeRoles.buttonFallback(surface, t.keyFg, dark));
        int spaceBg = ThemeRoles.resolvedFill(t.spaceBg, surface,
                ThemeRoles.spaceFallback(surface, t.keyFg, dark));
        int actionBg = ThemeRoles.resolvedFill(t.actionBg, surface,
                ThemeRoles.keycapFallback(surface, t.keyFg, dark));
        int actionFg = ThemeRoles.readable(actionBg, t.actionFg,
                ThemeRoles.contrastInk(actionBg));

        float radius = 16f * density;
        paint.setShader(null);
        paint.setColor(surface);
        rect.set(0, 0, width, height);
        canvas.drawRoundRect(rect, radius, radius, paint);
        if (t.bg2 != t.bg1 && t.bg2 != 0) {
            paint.setShader(new LinearGradient(0, 0, width, height, t.bg1, t.bg2,
                    Shader.TileMode.CLAMP));
            canvas.drawRoundRect(rect, radius, radius, paint);
            paint.setShader(null);
        }

        float padX = 9f * density;
        float padTop = 8f * density;
        float padBottom = 9f * density;
        float gap = 2.4f * density;
        float rowGap = 2.6f * density;
        int rows = 4;
        float usableH = height - padTop - padBottom - rowGap * (rows - 1);
        float rowH = Math.max(4f * density, usableH / rows);
        float usableW = width - padX * 2f;
        float keyRadius = Math.min(5f * density, rowH * 0.28f);

        int[] row1 = {10};
        int[] row2 = {9};
        int[] row3 = {1, 7, 1};
        int[] row4 = {1, 1, 4, 1};
        float[] row4Weights = {1.25f, 1f, 4.2f, 1.25f};

        for (int row = 0; row < rows; row++) {
            float top = padTop + row * (rowH + rowGap);
            if (row == 0) {
                drawKeys(canvas, padX, top, usableW, rowH, gap, keyRadius, 10, keyBg);
            } else if (row == 1) {
                drawKeys(canvas, padX + 7f * density, top, usableW - 14f * density,
                        rowH, gap, keyRadius, 9, keyBg);
            } else if (row == 2) {
                drawWeighted(canvas, padX, top, usableW, rowH, gap, keyRadius,
                        new float[]{1.25f, 1f, 1f, 1f, 1f, 1f, 1f, 1f, 1.25f},
                        new int[]{buttonBg, keyBg, keyBg, keyBg, keyBg, keyBg, keyBg, keyBg, buttonBg});
            } else {
                drawWeighted(canvas, padX, top, usableW, rowH, gap, keyRadius,
                        row4Weights,
                        new int[]{buttonBg, buttonBg, spaceBg, actionBg});
            }
        }
        if (showLabels) {
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            paint.setTextSize(9f * density);
            float baseline = padTop + 2 * (rowH + rowGap) + rowH * 0.68f;
            paint.setColor(actionFg);
            canvas.drawText("↵", padX + usableW - (usableW - gap * 3) * 0.125f, baseline, paint);
            paint.setColor(keyFg);
            canvas.drawText(getContext().getString(R.string.variant_final_mini_keyboard_lang),
                    padX + usableW * 0.5f,
                    padTop + 3 * (rowH + rowGap) + rowH * 0.68f, paint);
        }
    }

    private void drawKeys(Canvas canvas, float left, float top, float width, float height,
            float gap, float radius, int count, int color) {
        float keyW = (width - gap * (count - 1)) / count;
        paint.setColor(color);
        for (int i = 0; i < count; i++) {
            float x = left + i * (keyW + gap);
            rect.set(x, top, x + keyW, top + height);
            canvas.drawRoundRect(rect, radius, radius, paint);
        }
    }

    private void drawWeighted(Canvas canvas, float left, float top, float width, float height,
            float gap, float radius, float[] weights, int[] colors) {
        float total = 0f;
        for (float w : weights) total += w;
        float usable = width - gap * (weights.length - 1);
        float x = left;
        for (int i = 0; i < weights.length; i++) {
            float keyW = usable * (weights[i] / total);
            paint.setColor(colors[i]);
            rect.set(x, top, x + keyW, top + height);
            canvas.drawRoundRect(rect, radius, radius, paint);
            x += keyW + gap;
        }
    }
}
