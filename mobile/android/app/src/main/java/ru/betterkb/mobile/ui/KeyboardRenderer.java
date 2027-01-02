package ru.betterkb.mobile.ui;

import android.graphics.Canvas;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.input.SwipeTrace;
import ru.betterkb.mobile.logging.DebugLog;
import ru.betterkb.mobile.logging.DebugMetrics;
import ru.betterkb.mobile.panels.PanelMode;
import ru.betterkb.mobile.theme.ThemeRoles;

/**
 * Draws the keyboard scene from the view's current state and owns reusable
 * paths plus transient feedback timing. No state is mutated during a frame
 * except the cached dock path and trace path.
 */
final class KeyboardRenderer {
    private static final String TAG = DebugLog.PERF_TAG;

    private final KeyboardView view;
    private final KeyboardCanvas kit;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private String feedbackText = "";
    private long feedbackUntil = 0L;
    private final Runnable clearFeedback;
    private Path dockPath;
    private final RectF dockRect = new RectF();
    private final float[] dockRadii = new float[8];
    private float dockPathWidth = -1f;
    private float dockPathHeight = -1f;
    private String dockPathSide = "";
    private final Path tracePath = new Path();

    private static void logPerf(String message) {
        DebugLog.d(TAG, message);
    }

    private static long elapsedMs(long startNanos) {
        return (System.nanoTime() - startNanos) / 1_000_000L;
    }

    KeyboardRenderer(KeyboardView view) {
        this.view = view;
        this.kit = view.canvas();
        this.clearFeedback = () -> {
            feedbackText = "";
            view.onFeedbackEnded();
            view.invalidate();
        };
    }

    boolean hasVisibleFeedback(long nowMs) {
        return !feedbackText.isEmpty() && nowMs < feedbackUntil;
    }

    void showFeedback(String text) {
        if (text == null || text.isEmpty()) return;
        feedbackText = text;
        feedbackUntil = SystemClock.uptimeMillis() + 1200L;
        handler.removeCallbacks(clearFeedback);
        handler.postDelayed(clearFeedback, 1200L);
        view.invalidate();
    }

    void draw(Canvas canvas) {
        int viewWidth = view.getWidth();
        int height = view.getHeight();
        if (viewWidth == 0 || height == 0) return;
        long drawStart = System.nanoTime();
        if (!view.isReady()) {
            kit.fill.setShader(null);
            kit.fill.setColor(0xFF141E30);
            canvas.drawRect(0, 0, viewWidth, height, kit.fill);
            return;
        }
        final float width = view.contentWidth();
        if (width <= 0f) return;
        final float offsetLeft = view.contentLeft();
        final String dockSide = view.oneHandedSide();
        final boolean docked = !"off".equals(dockSide);
        final boolean translated = offsetLeft != 0f;
        if (translated) {
            canvas.save();
            canvas.translate(offsetLeft, 0f);
        }

        Engine engine = view.engine();
        Engine.Layout layout = engine.layout();
        Engine.Theme theme = engine.theme();
        kit.ensureTheme(theme, view.boxedKeys());
        ThemeRoles.Metrics metrics = kit.metrics();
        boolean darkSurface = kit.darkSurface();
        int surface = kit.surface();
        float scaleX = KeyboardGeometry.xScale(width, layout.width);
        float scaleY = KeyboardGeometry.yScale(width, view.sizeScale());
        float kbTop = view.stripHeight();
        PanelMode panelMode = view.panelMode();
        KeyboardTouchRouter router = view.router();

        Path dockPath = docked ? oneHandedDockPath(width, height, dockSide) : null;

        // Background: theme gradient (bg1 -> bg2 -> bg3) or flat kit.fill.
        if (dockPath != null) {
            canvas.save();
            canvas.clipPath(dockPath);
        }
        kit.fill.setColor(surface);
        canvas.drawRect(0, 0, width, height, kit.fill);
        Shader gradient = kit.backgroundGradient(theme, width, height, kbTop, surface);
        if (gradient != null) {
            kit.fill.setShader(gradient);
            canvas.drawRect(0, kbTop, width, height, kit.fill);
            kit.fill.setShader(null);
        }
        if (dockPath != null) canvas.restore();

        if (panelMode == PanelMode.LETTERS) {
            drawToolbarAndCandidates(canvas, width, theme, metrics, surface, darkSurface);
        } else {
            drawPanelStrip(canvas, width, theme, metrics, surface, darkSurface);
            if (panelMode == PanelMode.EMOJI && view.isEmojiSearchRowMode()) {
                drawEmojiRibbon(canvas, width, theme, metrics, surface, darkSurface);
            } else {
                drawPanelContent(canvas, width, theme, metrics, surface, darkSurface);
            }
        }

        float keysTop = kbTop + view.keyTopOffset();
        float radiusPx = metrics.radiusDp * kit.density;
        float insetX = metrics.insetXDp * kit.density;
        float insetY = metrics.insetYDp * kit.density;
        int keyShadow = ThemeRoles.keyShadowColor(darkSurface);
        view.keyPainter().drawKeys(canvas, engine, layout, theme, metrics, surface, darkSurface,
                panelMode == PanelMode.LETTERS, view.panelShowsLetterKeys(),
                router.pressedKeyIndex(), router.accentKeyIndex(), router.accentActive(),
                panelMode == PanelMode.EMOJI && !view.quickActions().active(),
                keysTop, scaleX, scaleY, radiusPx, insetX, insetY, keyShadow,
                view.punctuation(), view.spaceLabelMode(), view.keyTextSize(),
                view.transparentKeys(), view.keyHintsEnabled());

        SwipeTrace trace = router.swipeTrace();
        if (router.isSwiping() && trace.size() > 1) {
            int tracePreferred = (theme.swipe >>> 24) != 0 ? theme.swipe
                    : (theme.selectedFg >>> 24) != 0 ? theme.selectedFg : theme.keyFg;
            int traceColor = ThemeRoles.readable(surface, tracePreferred, theme.keyFg);
            kit.tracePaint.setColor(traceColor);
            Path path = tracePath;
            path.reset();
            for (int i = 0; i < trace.size(); i++) {
                float px = trace.x(i) * scaleX;
                float py = keysTop + trace.y(i) * scaleY;
                if (i == 0) path.moveTo(px, py);
                else path.lineTo(px, py);
            }
            canvas.drawPath(path, kit.tracePaint);
        }
        int pressedKey = router.pressedKeyIndex();
        if (pressedKey >= 0 && pressedKey < layout.keys.size() && !router.accentActive()) {
            view.keyPainter().drawPreview(canvas, engine, layout.keys.get(pressedKey), theme,
                    scaleX, scaleY, keysTop, width, view.boxedKeys(),
                    view.punctuation(), view.spaceLabelMode(), view.keyTextSize(),
                    view.keyHintsEnabled());
        }
        if (router.accentActive() && !router.accentOptions().isEmpty()) {
            view.keyPainter().drawAccentPopup(canvas, theme, router.accentRect(),
                    router.accentOptions(), router.pressedAccent(), router.accentCols(),
                    view.boxedKeys(), view.keyTextSize());
        }
        if (view.quickActions().active()) {
            view.quickActions().draw(canvas, width, height, theme, surface, darkSurface);
        }
        if (dockPath != null) {
            drawOneHandedDockEdge(canvas, dockPath, theme, surface, darkSurface);
        }
        if (translated) canvas.restore();
        long drawMs = elapsedMs(drawStart);
        if (DebugLog.isEnabled()) {
            DebugMetrics.increment("ui.draw.frames");
            DebugMetrics.observe("ui.draw_ms", drawMs);
            if (drawMs >= 8) logPerf("draw " + viewWidth + "x" + height + " " + drawMs + "ms");
        }
    }

    private Path oneHandedDockPath(float width, float height, String side) {
        if (dockPath == null) dockPath = new Path();
        if (dockPathWidth == width && dockPathHeight == height && dockPathSide.equals(side)) {
            return dockPath;
        }
        float r = 14f * kit.density;
        float[] radii = dockRadii;
        if ("right".equals(side)) {
            radii[0] = r; radii[1] = r;
            radii[2] = 0f; radii[3] = 0f;
            radii[4] = 0f; radii[5] = 0f;
            radii[6] = 0f; radii[7] = 0f;
        } else {
            radii[0] = 0f; radii[1] = 0f;
            radii[2] = r; radii[3] = r;
            radii[4] = 0f; radii[5] = 0f;
            radii[6] = 0f; radii[7] = 0f;
        }
        dockRect.set(0f, 0f, width, height);
        dockPath.reset();
        dockPath.addRoundRect(dockRect, radii, Path.Direction.CW);
        dockPathWidth = width;
        dockPathHeight = height;
        dockPathSide = side;
        return dockPath;
    }

    private void drawOneHandedDockEdge(Canvas canvas, Path dockPath, Engine.Theme theme,
                                       int surface, boolean darkSurface) {
        int outline = ThemeRoles.outlineColor(theme.keyFg, theme.hoverFg, surface, darkSurface);
        kit.strokePaint.setColor(ThemeRoles.withAlpha(outline, 0x80));
        kit.strokePaint.setStrokeWidth(1f * kit.density);
        canvas.drawPath(dockPath, kit.strokePaint);
    }

    private void drawToolbarAndCandidates(Canvas canvas, float width, Engine.Theme theme,
                                          ThemeRoles.Metrics metrics, int surface, boolean darkSurface) {
        view.candidateStrip().beginFrame();
        float stripHeight = view.stripHeight();
        if (stripHeight <= 0f) {
            kit.textPaint.setAlpha(255);
            return;
        }
        float alpha = view.stripAlpha();
        float offset = view.stripSlideOffset();
        float top = view.toolbarHeight() + 4f * kit.density;
        float bottom = stripHeight - 4f * kit.density;
        float radius = metrics.radiusDp * kit.density;
        canvas.save();
        canvas.clipRect(0f, 0f, width, stripHeight);
        canvas.translate(0f, offset);
        if (!feedbackText.isEmpty() && SystemClock.uptimeMillis() < feedbackUntil) {
            view.candidateStrip().drawFeedback(canvas, kit, width, feedbackText, theme,
                    surface, darkSurface, (top + bottom) / 2f, alpha);
            canvas.restore();
            return;
        }
        if (view.panelMode() != PanelMode.LETTERS) {
            canvas.restore();
            return;
        }
        view.candidateStrip().draw(canvas, kit, width, view.engine(), theme, surface, darkSurface,
                top, bottom, radius, alpha);
        canvas.restore();
    }

    private void drawPanelStrip(Canvas canvas, float width, Engine.Theme theme,
                                ThemeRoles.Metrics metrics, int surface, boolean darkSurface) {
        view.candidateStrip().beginFrame();
        view.emojiPanel().beginFrame();
        float stripHeight = view.stripHeight();
        if (stripHeight <= 0f) {
            kit.textPaint.setAlpha(255);
            return;
        }
        float alpha = view.stripAlpha();
        float offset = view.stripSlideOffset();
        canvas.save();
        canvas.clipRect(0f, 0f, width, stripHeight);
        canvas.translate(0f, offset);
        if (!feedbackText.isEmpty() && SystemClock.uptimeMillis() < feedbackUntil) {
            view.candidateStrip().drawFeedback(canvas, kit, width, feedbackText, theme,
                    surface, darkSurface, stripHeight / 2f, alpha);
            canvas.restore();
            kit.textPaint.setAlpha(255);
            return;
        }
        if (view.panelMode() == PanelMode.EMOJI) {
            view.emojiPanel().drawStrip(canvas, width, theme, surface, darkSurface, alpha);
        }
        canvas.restore();
        kit.textPaint.setAlpha(255);
    }

    private void drawPanelContent(Canvas canvas, float width, Engine.Theme theme,
                                  ThemeRoles.Metrics metrics, int surface, boolean darkSurface) {
        if (view.panelMode() == PanelMode.EMOJI) {
            view.emojiPanel().drawContent(canvas, width, theme, surface, darkSurface);
        } else if (view.panelMode() == PanelMode.CLIPBOARD) {
            view.clipboardPanel().drawContent(canvas, width, theme, surface, darkSurface);
        } else if (view.panelMode() == PanelMode.EDITOR) {
            view.editorPanel().drawContent(canvas, width, theme, surface, darkSurface);
        } else if (view.panelMode() == PanelMode.SNIPPETS) {
            view.snippetsPanel().drawContent(canvas, width, theme, surface, darkSurface);
        } else if (view.panelMode() == PanelMode.THEMES) {
            view.themePickerPanel().drawContent(canvas, width, theme, surface, darkSurface);
        }
    }

    private void drawEmojiRibbon(Canvas canvas, float width, Engine.Theme theme,
                                 ThemeRoles.Metrics metrics, int surface, boolean darkSurface) {
        view.emojiPanel().drawRibbon(canvas, width, theme, surface, darkSurface);
    }
}
