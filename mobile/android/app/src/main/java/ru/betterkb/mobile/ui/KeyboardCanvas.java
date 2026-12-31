package ru.betterkb.mobile.ui;

import android.content.Context;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;

import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.theme.ThemeRoles;

import java.util.List;

/**
 * Reusable paints, fonts, rect pools and theme cache shared by the keyboard
 * view, painters and panel controllers. One instance lives per view to avoid
 * per-frame allocations.
 */
public final class KeyboardCanvas {
    public final float density;
    public final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    public final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    public final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    public final Paint tracePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    public final RectF rect = new RectF();
    private final Paint.FontMetrics fontMetrics = new Paint.FontMetrics();
    public Typeface keyFont;
    public Typeface boldFont;
    public Typeface iconFont;
    private String currentFontFile;

    private Engine.Theme cachedTheme;
    private boolean cachedBoxed;
    private ThemeRoles.Family cachedFamily;
    private ThemeRoles.Metrics cachedMetrics;
    private boolean cachedDarkSurface;
    private int cachedSurface;
    private Shader cachedGradient;
    private float cachedGradientW;
    private float cachedGradientH;
    private int cachedGradientSurface;
    private int cachedGradientStop2;
    private int cachedGradientStop3;
    private float cachedGradientTop;

    public KeyboardCanvas(Context context) {
        density = context.getResources().getDisplayMetrics().density;
        strokePaint.setStyle(Paint.Style.STROKE);
        tracePaint.setStyle(Paint.Style.STROKE);
        tracePaint.setStrokeCap(Paint.Cap.ROUND);
        tracePaint.setStrokeJoin(Paint.Join.ROUND);
        tracePaint.setStrokeWidth(4f * density);
        iconFont = loadFont(context, "data/fonts/flicon.ttf", Typeface.DEFAULT);
        boldFont = loadFont(context, "data/fonts/Gilroy-Bold.otf", Typeface.DEFAULT_BOLD);
        reloadFont(context);
    }

    public void reloadFont(Context context) {
        String wanted = context.getSharedPreferences("betterkb_ui", Context.MODE_PRIVATE)
                .getString("keyboard_font", "Gilroy-Medium.ttf");
        if (keyFont == null || !wanted.equals(currentFontFile)) {
            currentFontFile = wanted;
            keyFont = loadFont(context, "data/fonts/" + wanted,
                    Typeface.create("sans-serif-medium", Typeface.NORMAL));
        }
    }

    private static Typeface loadFont(Context context, String path, Typeface fallback) {
        try {
            return Typeface.createFromAsset(context.getAssets(), path);
        } catch (Exception e) {
            return fallback;
        }
    }

    public void ensureTheme(Engine.Theme theme, boolean boxedKeys) {
        if (theme == cachedTheme && boxedKeys == cachedBoxed) return;
        cachedTheme = theme;
        cachedBoxed = boxedKeys;
        cachedFamily = ThemeRoles.family(theme.style, theme.extra);
        cachedMetrics = ThemeRoles.metrics(cachedFamily, boxedKeys);
        cachedDarkSurface = ThemeRoles.isDarkSurface(theme.bg1, theme.dark, theme.companionIsDark);
        cachedSurface = ThemeRoles.surfaceColor(theme.bg1, theme.bg2, cachedDarkSurface);
    }

    public ThemeRoles.Metrics metrics() {
        return cachedMetrics;
    }

    public boolean darkSurface() {
        return cachedDarkSurface;
    }

    public int surface() {
        return cachedSurface;
    }

    /** Returns the cached theme gradient shader, or null when the surface is flat. */
    public Shader backgroundGradient(Engine.Theme theme, float width, float height,
                                     float kbTop, int surface) {
        int stop2 = ThemeRoles.gradientStop(theme.bg2, surface, surface);
        int stop3 = ThemeRoles.gradientStop(theme.bg3, stop2, stop2);
        ThemeRoles.Metrics metrics = cachedMetrics;
        if (metrics == null) {
            ensureTheme(theme, false);
            metrics = cachedMetrics;
        }
        if (!ThemeRoles.shouldDrawGradient(metrics.gradient, surface, stop2, stop3)) {
            return null;
        }
        if (cachedGradient == null || cachedGradientW != width || cachedGradientH != height
                || cachedGradientSurface != surface || cachedGradientStop2 != stop2
                || cachedGradientStop3 != stop3 || cachedGradientTop != kbTop) {
            cachedGradient = new LinearGradient(0, kbTop, 0, height,
                    new int[]{surface, stop2, stop3}, new float[]{0f, 0.55f, 1f},
                    Shader.TileMode.CLAMP);
            cachedGradientW = width;
            cachedGradientH = height;
            cachedGradientSurface = surface;
            cachedGradientStop2 = stop2;
            cachedGradientStop3 = stop3;
            cachedGradientTop = kbTop;
        }
        return cachedGradient;
    }

    public static int readableOn(int bg, int preferred, Engine.Theme theme) {
        boolean darkSurface = ThemeRoles.isDarkSurface(theme.bg1, theme.dark, theme.companionIsDark);
        int surface = ThemeRoles.surfaceColor(theme.bg1, theme.bg2, darkSurface);
        int solid = (bg >>> 24) == 0 ? surface : ThemeRoles.compositeOver(bg, surface);
        return ThemeRoles.readable(solid, preferred);
    }

    public static int solidOrFallback(int color, int fallback, int surface) {
        if ((color >>> 24) == 0) return fallback;
        return ThemeRoles.compositeOver(color, surface);
    }

    public static RectF pooledRect(List<RectF> pool, int index,
                                   float left, float top, float right, float bottom) {
        RectF r;
        if (index < pool.size()) {
            r = pool.get(index);
        } else {
            r = new RectF();
            pool.add(r);
        }
        r.set(left, top, right, bottom);
        return r;
    }

    public void drawCentered(android.graphics.Canvas canvas, String s,
                             float cx, float cy, Paint p) {
        p.getFontMetrics(fontMetrics);
        float baseline = cy - (fontMetrics.ascent + fontMetrics.descent) / 2f;
        canvas.drawText(s, cx, baseline, p);
    }

    public void drawCenteredLeft(android.graphics.Canvas canvas, String s,
                                 float left, float cy, Paint p) {
        p.getFontMetrics(fontMetrics);
        float baseline = cy - (fontMetrics.ascent + fontMetrics.descent) / 2f;
        canvas.drawText(s, left, baseline, p);
    }
}
