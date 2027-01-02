package ru.betterkb.mobile.ui;

import android.graphics.Canvas;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.View;

import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.theme.ThemeRoles;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Draws the three candidate slots, context-fix pill and strip feedback text. */
final class CandidateStrip {
    private static final long CANDIDATE_ANIM_MS = 120L;

    private final View view;
    private final RectF[] candidateRects = {new RectF(), new RectF(), new RectF()};
    private final String[] candidateTexts = new String[3];
    private int candidateRectCount = 0;
    private final RectF contextFixRect = new RectF();
    private final List<String> animCandidates = new ArrayList<>();
    private String animFixOld = "";
    private String animFixNew = "";
    private String animFixLabel = "";
    private long candidateAnimStart = 0L;
    private Engine.Theme colorTheme;
    private int colorSurface;
    private boolean colorDark;
    private int selectedColor;
    private int suggestionColor;

    CandidateStrip(View view) {
        this.view = view;
    }

    void beginFrame() {
        candidateRectCount = 0;
        candidateTexts[0] = null;
        candidateTexts[1] = null;
        candidateTexts[2] = null;
        contextFixRect.setEmpty();
    }

    int candidateAt(float x, float y) {
        for (int i = 0; i < candidateRectCount; i++) {
            if (candidateRects[i].contains(x, y)) return i;
        }
        return -1;
    }

    int count() {
        return candidateRectCount;
    }

    String candidateText(int index) {
        return index >= 0 && index < candidateRectCount && candidateTexts[index] != null
                ? candidateTexts[index] : "";
    }

    boolean contextFixContains(float x, float y) {
        return contextFixRect.contains(x, y);
    }

    void drawFeedback(Canvas canvas, KeyboardCanvas kit, float width, String feedbackText,
                      Engine.Theme theme, int surface, boolean darkSurface, float centerY,
                      float alpha) {
        float size = 15f * kit.density;
        kit.textPaint.setTypeface(kit.keyFont);
        kit.textPaint.setFakeBoldText(false);
        kit.textPaint.setTextSize(size);
        kit.textPaint.setTextAlign(android.graphics.Paint.Align.CENTER);
        kit.textPaint.setColor(ThemeRoles.candidateColor(
                theme.selectedFg, theme.keyFg, surface, darkSurface));
        kit.textPaint.setAlpha(Math.round(255f * clampAlpha(alpha)));
        float offset = kit.centerOffset(kit.keyFont, size);
        kit.drawCentered(canvas, feedbackText, width / 2f, centerY, kit.textPaint, offset);
        kit.textPaint.setAlpha(255);
    }

    private static float clampAlpha(float alpha) {
        return alpha < 0f ? 0f : Math.min(1f, alpha);
    }

    void draw(Canvas canvas, KeyboardCanvas kit, float width, Engine engine,
              Engine.Theme theme, int surface, boolean darkSurface,
              float top, float bottom, float radiusPx, float stripAlpha) {
        List<String> candidates = engine.text().isEmpty()
                ? Collections.emptyList() : engine.candidates();
        boolean hasFix = engine.hasContextFix();
        String fixOld = hasFix ? engine.contextFixOld() : "";
        String fixNew = hasFix ? engine.contextFixNew() : "";
        long now = SystemClock.uptimeMillis();
        boolean candidatesChanged = candidates.size() != animCandidates.size();
        if (!candidatesChanged) {
            for (int i = 0; i < candidates.size(); i++) {
                if (!candidates.get(i).equals(animCandidates.get(i))) {
                    candidatesChanged = true;
                    break;
                }
            }
        }
        if (candidatesChanged || !animFixOld.equals(fixOld) || !animFixNew.equals(fixNew)) {
            animCandidates.clear();
            animCandidates.addAll(candidates);
            animFixOld = fixOld;
            animFixNew = fixNew;
            animFixLabel = hasFix ? fixOld + " → " + fixNew : "";
            candidateAnimStart = now;
        }
        float alpha = clampAlpha(stripAlpha);
        float animT = Math.min(1f, (now - candidateAnimStart) / (float) CANDIDATE_ANIM_MS);
        if (candidates.isEmpty() && !hasFix) {
            kit.textPaint.setAlpha(255);
            return;
        }
        if (animT < 1f) view.postInvalidateOnAnimation();
        int animAlpha = Math.round((0.45f + 0.55f * animT) * 255f * alpha);
        if (colorTheme != theme || colorSurface != surface || colorDark != darkSurface) {
            colorTheme = theme;
            colorSurface = surface;
            colorDark = darkSurface;
            selectedColor = ThemeRoles.candidateColor(
                    theme.selectedFg, theme.keyFg, surface, darkSurface);
            suggestionColor = ThemeRoles.candidateColor(
                    theme.suggestionFg, theme.keyFg, surface, darkSurface);
        }
        String left = candidates.size() > 1 ? candidates.get(candidates.size() - 1) : "";
        String center = candidates.isEmpty() ? "" : candidates.get(0);
        String right = candidates.size() > 1 ? candidates.get(1) : "";
        float density = kit.density;
        float margin = 6f * density;
        float gap = 3f * density;
        float slotW = (width - margin * 2f - gap * 2f) / 3f;
        candidateRectCount = 0;
        for (int i = 0; i < 3; i++) {
            String text = i == 0 ? left : i == 1 ? center : right;
            if (text == null || text.isEmpty()) continue;
            float leftX = margin + i * (slotW + gap);
            int slot = candidateRectCount++;
            RectF r = candidateRects[slot];
            candidateTexts[slot] = text;
            r.set(leftX, top, leftX + slotW, bottom);
            android.graphics.Typeface typeface = i == 1 ? kit.boldFont : kit.keyFont;
            float textSize = 17f * density;
            kit.textPaint.setTypeface(typeface);
            kit.textPaint.setFakeBoldText(i == 1 && kit.syntheticBold);
            kit.textPaint.setTextSize(textSize);
            kit.textPaint.setTextAlign(android.graphics.Paint.Align.CENTER);
            kit.textPaint.setColor(i == 1 ? selectedColor : suggestionColor);
            kit.textPaint.setAlpha(animAlpha);
            canvas.save();
            canvas.clipRect(r.left + 4f * density, r.top, r.right - 4f * density, r.bottom);
            kit.drawCentered(canvas, text, r.centerX(), r.centerY(), kit.textPaint,
                    kit.centerOffset(typeface, textSize));
            canvas.restore();
        }
        if (hasFix) {
            String fixLabel = animFixLabel;
            float fixSize = 14f * density;
            kit.textPaint.setTypeface(kit.keyFont);
            kit.textPaint.setFakeBoldText(false);
            kit.textPaint.setTextSize(fixSize);
            kit.textPaint.setTextAlign(android.graphics.Paint.Align.LEFT);
            float fixOffset = kit.centerOffset(kit.keyFont, fixSize);
            float tw = kit.textPaint.measureText(fixLabel);
            float cw = Math.min(tw + 20f * density, 180f * density);
            RectF r = contextFixRect;
            r.set(6f * density, top + 2f * density, 6f * density + cw, bottom - 2f * density);
            int pill = KeyboardCanvas.solidOrFallback(theme.actionBg,
                    ThemeRoles.keycapFallback(surface, theme.keyFg, darkSurface), surface);
            kit.fill.setColor(ThemeRoles.withAlpha(pill, Math.round(255f * alpha)));
            canvas.drawRoundRect(r, radiusPx, radiusPx, kit.fill);
            kit.textPaint.setColor(KeyboardCanvas.readableOn(pill, theme.actionFg, theme));
            kit.textPaint.setAlpha(animAlpha);
            canvas.save();
            canvas.clipRect(r.left + 6f * density, r.top, r.right - 6f * density, r.bottom);
            kit.drawCenteredLeft(canvas, fixLabel, r.left + 10f * density, r.centerY(),
                    kit.textPaint, fixOffset);
            canvas.restore();
        }
        kit.textPaint.setAlpha(255);
        kit.textPaint.setFakeBoldText(false);
    }
}
