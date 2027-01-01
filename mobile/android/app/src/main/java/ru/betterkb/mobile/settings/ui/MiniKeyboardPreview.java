package ru.betterkb.mobile.settings.ui;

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
public final class MiniKeyboardPreview extends View {
    private static final float[] ROW3_WEIGHTS = {1.25f, 1f, 1f, 1f, 1f, 1f, 1f, 1f, 1.25f};
    private static final float[] ROW4_WEIGHTS = {1.25f, 1f, 4.2f, 1.25f};

    private Engine.Theme theme;
    private final Engine.Theme fallbackTheme = new Engine.Theme();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final float density;
    private final boolean showLabels;
    private final int[] row3Colors = new int[9];
    private final int[] row4Colors = new int[4];
    private int surface;
    private int keyBg;
    private int keyFg;
    private int buttonBg;
    private int spaceBg;
    private int actionBg;
    private int actionFg;
    private String colorSignature = "";
    private Shader gradientShader;
    private int shaderWidth;
    private int shaderHeight;

    public MiniKeyboardPreview(Context context, Engine.Theme theme, boolean showLabels) {
        super(context);
        this.theme = theme;
        this.showLabels = showLabels;
        this.density = context.getResources().getDisplayMetrics().density;
        setWillNotDraw(false);
    }

    public void setTheme(Engine.Theme next) {
        this.theme = next;
        colorSignature = "";
        gradientShader = null;
        invalidate();
    }

    private void ensureColors(Engine.Theme t) {
        String signature = t.dark + ":" + t.companionIsDark + ":" + t.bg1 + ":" + t.bg2 + ":"
                + t.keyBg + ":" + t.keyFg + ":" + t.buttonBg + ":" + t.spaceBg + ":"
                + t.actionBg + ":" + t.actionFg;
        if (signature.equals(colorSignature)) return;
        colorSignature = signature;
        gradientShader = null;
        boolean dark = ThemeRoles.isDarkSurface(t.bg1, t.dark, t.companionIsDark);
        surface = ThemeRoles.surfaceColor(t.bg1, t.bg2, dark);
        keyFg = ThemeRoles.readable(surface, t.keyFg, ThemeRoles.contrastInk(surface));
        keyBg = ThemeRoles.resolvedFill(t.keyBg, surface,
                ThemeRoles.keycapFallback(surface, t.keyFg, dark));
        buttonBg = ThemeRoles.resolvedFill(t.buttonBg, surface,
                ThemeRoles.buttonFallback(surface, t.keyFg, dark));
        spaceBg = ThemeRoles.resolvedFill(t.spaceBg, surface,
                ThemeRoles.spaceFallback(surface, t.keyFg, dark));
        actionBg = ThemeRoles.resolvedFill(t.actionBg, surface,
                ThemeRoles.keycapFallback(surface, t.keyFg, dark));
        actionFg = ThemeRoles.readable(actionBg, t.actionFg,
                ThemeRoles.contrastInk(actionBg));
        row3Colors[0] = buttonBg;
        row3Colors[8] = buttonBg;
        for (int i = 1; i < 8; i++) row3Colors[i] = keyBg;
        row4Colors[0] = buttonBg;
        row4Colors[1] = buttonBg;
        row4Colors[2] = spaceBg;
        row4Colors[3] = actionBg;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int width = getWidth();
        int height = getHeight();
        if (width <= 0 || height <= 0) return;
        Engine.Theme t = theme == null ? fallbackTheme : theme;
        ensureColors(t);
        float radius = 16f * density;
        paint.setShader(null);
        paint.setColor(surface);
        rect.set(0, 0, width, height);
        canvas.drawRoundRect(rect, radius, radius, paint);
        if (t.bg2 != t.bg1 && t.bg2 != 0) {
            if (gradientShader == null || shaderWidth != width || shaderHeight != height) {
                gradientShader = new LinearGradient(0, 0, width, height, t.bg1, t.bg2,
                        Shader.TileMode.CLAMP);
                shaderWidth = width;
                shaderHeight = height;
            }
            paint.setShader(gradientShader);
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

        for (int row = 0; row < rows; row++) {
            float top = padTop + row * (rowH + rowGap);
            if (row == 0) {
                drawKeys(canvas, padX, top, usableW, rowH, gap, keyRadius, 10, keyBg);
            } else if (row == 1) {
                drawKeys(canvas, padX + 7f * density, top, usableW - 14f * density,
                        rowH, gap, keyRadius, 9, keyBg);
            } else if (row == 2) {
                drawWeighted(canvas, padX, top, usableW, rowH, gap, keyRadius,
                        ROW3_WEIGHTS, row3Colors);
            } else {
                drawWeighted(canvas, padX, top, usableW, rowH, gap, keyRadius,
                        ROW4_WEIGHTS, row4Colors);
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
