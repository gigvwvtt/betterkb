package ru.betterkb.mobile.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;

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
    private static final int FONT_METRIC_CACHE = 16;
    private final Typeface[] metricTypefaces = new Typeface[FONT_METRIC_CACHE];
    private final float[] metricSizes = new float[FONT_METRIC_CACHE];
    private final float[] metricOffsets = new float[FONT_METRIC_CACHE];
    private final boolean[] metricFakeBold = new boolean[FONT_METRIC_CACHE];
    private int metricCount = 0;
    public Typeface keyFont;
    public Typeface boldFont;
    public boolean syntheticBold;
    private final Context context;
    private final Drawable[] iconCache = new Drawable[KeyboardIcons.values().length * 2];
    private boolean iconFilled;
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
        this.context = context;
        density = context.getResources().getDisplayMetrics().density;
        strokePaint.setStyle(Paint.Style.STROKE);
        tracePaint.setStyle(Paint.Style.STROKE);
        tracePaint.setStrokeCap(Paint.Cap.ROUND);
        tracePaint.setStrokeJoin(Paint.Join.ROUND);
        tracePaint.setStrokeWidth(4f * density);
        reloadIconStyle(context);
        reloadFont(context);
    }

    public void reloadFont(Context context) {
        String raw = context.getSharedPreferences("betterkb_ui", Context.MODE_PRIVATE)
                .getString(KeyboardFonts.PREFS_KEY, KeyboardFonts.DEFAULT_FILE);
        String wanted = KeyboardFonts.normalize(raw);
        if (keyFont == null || !wanted.equals(currentFontFile)) {
            currentFontFile = wanted;
            keyFont = loadFont(context, "data/fonts/" + wanted,
                    Typeface.create("sans-serif-medium", Typeface.NORMAL));
            String boldFile = KeyboardFonts.boldFileFor(wanted);
            if (boldFile != null) {
                syntheticBold = false;
                boldFont = loadFont(context, "data/fonts/" + boldFile, keyFont);
            } else {
                syntheticBold = true;
                boldFont = keyFont;
            }
        }
    }

    public void reloadIconStyle(Context context) {
        String raw = context.getSharedPreferences("betterkb_ui", Context.MODE_PRIVATE)
                .getString(IconStyle.PREFS_KEY, IconStyle.OUTLINE);
        iconFilled = IconStyle.isFilled(raw);
    }

    public boolean iconFilled() {
        return iconFilled;
    }

    /** Draws a tinted Material vector icon centered at (cx, cy). */
    public void drawIcon(Canvas canvas, KeyboardIcons icon, float cx, float cy,
                         float size, int color) {
        if (icon == null || size <= 0f) return;
        int slot = icon.ordinal() * 2 + (iconFilled ? 1 : 0);
        Drawable d = iconCache[slot];
        if (d == null) {
            Drawable loaded = context.getDrawable(icon.res(iconFilled));
            if (loaded == null) return;
            d = loaded.mutate();
            iconCache[slot] = d;
        }
        int half = Math.round(size / 2f);
        int left = Math.round(cx) - half;
        int top = Math.round(cy) - half;
        d.setBounds(left, top, left + Math.round(size), top + Math.round(size));
        d.setTint(color);
        d.draw(canvas);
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
        return ThemeRoles.readable(solid, preferred, theme.keyFg);
    }

    public static int solidOrFallback(int color, int fallback, int surface) {
        return ThemeRoles.resolvedFill(color, surface, fallback);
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

    /**
     * Vertical center-to-baseline offset for the current {@link #textPaint}
     * typeface and text size. Callers apply the style first, then reuse the
     * offset for repeated draws.
     */
    public float centerOffset(Typeface typeface, float size) {
        boolean fakeBold = textPaint.isFakeBoldText();
        for (int i = 0; i < metricCount; i++) {
            if (metricSizes[i] == size && metricTypefaces[i] == typeface
                    && metricFakeBold[i] == fakeBold) {
                return metricOffsets[i];
            }
        }
        textPaint.getFontMetrics(fontMetrics);
        float offset = -(fontMetrics.ascent + fontMetrics.descent) / 2f;
        int slot = metricCount < FONT_METRIC_CACHE ? metricCount++ : FONT_METRIC_CACHE - 1;
        metricTypefaces[slot] = typeface;
        metricSizes[slot] = size;
        metricOffsets[slot] = offset;
        metricFakeBold[slot] = fakeBold;
        return offset;
    }

    public void drawCentered(android.graphics.Canvas canvas, String s,
                             float cx, float cy, Paint p) {
        p.getFontMetrics(fontMetrics);
        float baseline = cy - (fontMetrics.ascent + fontMetrics.descent) / 2f;
        canvas.drawText(s, cx, baseline, p);
    }

    public void drawCentered(android.graphics.Canvas canvas, String s,
                             float cx, float cy, Paint p, float centerOffset) {
        canvas.drawText(s, cx, cy + centerOffset, p);
    }

    public void drawCenteredLeft(android.graphics.Canvas canvas, String s,
                                 float left, float cy, Paint p) {
        p.getFontMetrics(fontMetrics);
        float baseline = cy - (fontMetrics.ascent + fontMetrics.descent) / 2f;
        canvas.drawText(s, left, baseline, p);
    }

    public void drawCenteredLeft(android.graphics.Canvas canvas, String s,
                                 float left, float cy, Paint p, float centerOffset) {
        canvas.drawText(s, left, cy + centerOffset, p);
    }
}
