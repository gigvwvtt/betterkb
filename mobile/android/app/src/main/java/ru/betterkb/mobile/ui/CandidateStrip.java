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
    private static final int CANDIDATE_EASE_PERCENT = 65;

    private final View view;
    private final RectF[] candidateRects = {new RectF(), new RectF(), new RectF()};
    private final String[] candidateTexts = new String[3];
    private int candidateRectCount = 0;
    private final RectF contextFixRect = new RectF();
    private final RectF drawRect = new RectF();
    private final List<String> animCandidates = new ArrayList<>();
    private final List<String> prevCandidates = new ArrayList<>();
    private String animFixOld = "";
    private String animFixNew = "";
    private String animFixLabel = "";
    private String prevFixLabel = "";
    private long candidateAnimStart = 0L;
    private long fixAnimStart = 0L;
    private Engine.Theme colorTheme;
    private int colorSurface;
    private boolean colorDark;
    private int selectedColor;
    private int suggestionColor;

    CandidateStrip(View view) {
        this.view = view;
        long now = SystemClock.uptimeMillis();
        candidateAnimStart = now - CANDIDATE_ANIM_MS;
        fixAnimStart = now - CANDIDATE_ANIM_MS;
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
        boolean candidatesChanged = !sameTexts(candidates, animCandidates);
        boolean fixChanged = !animFixOld.equals(fixOld) || !animFixNew.equals(fixNew);
        if (candidatesChanged) {
            prevCandidates.clear();
            prevCandidates.addAll(animCandidates);
            animCandidates.clear();
            animCandidates.addAll(candidates);
            candidateAnimStart = now;
        }
        if (fixChanged) {
            prevFixLabel = animFixLabel;
            animFixOld = fixOld;
            animFixNew = fixNew;
            animFixLabel = hasFix ? fixOld + " → " + fixNew : "";
            fixAnimStart = now;
        }
        float alpha = clampAlpha(stripAlpha);
        float candidateT = StripEasing.progress(now - candidateAnimStart, CANDIDATE_ANIM_MS);
        float fixT = StripEasing.progress(now - fixAnimStart, CANDIDATE_ANIM_MS);
        if (candidateT < 1f || fixT < 1f) view.postInvalidateOnAnimation();
        float candidateEase = StripEasing.easeOut(candidateT, CANDIDATE_EASE_PERCENT);
        float fixEase = StripEasing.easeOut(fixT, CANDIDATE_EASE_PERCENT);
        boolean oldFixActive = fixT < 1f && !prevFixLabel.isEmpty();
        boolean oldCandidatesActive = candidateT < 1f && !prevCandidates.isEmpty();
        if (candidates.isEmpty() && !oldCandidatesActive && !hasFix && !oldFixActive) {
            kit.textPaint.setAlpha(255);
            return;
        }
        if (colorTheme != theme || colorSurface != surface || colorDark != darkSurface) {
            colorTheme = theme;
            colorSurface = surface;
            colorDark = darkSurface;
            selectedColor = ThemeRoles.candidateColor(
                    theme.selectedFg, theme.keyFg, surface, darkSurface);
            suggestionColor = ThemeRoles.candidateColor(
                    theme.suggestionFg, theme.keyFg, surface, darkSurface);
        }
        float density = kit.density;
        float margin = 6f * density;
        float gap = 3f * density;
        float slotW = (width - margin * 2f - gap * 2f) / 3f;
        if (oldCandidatesActive) {
            drawCandidateSlots(canvas, kit, prevCandidates, top, bottom, margin, gap, slotW,
                    density, alpha * (1f - candidateEase), false);
        }
        if (!candidates.isEmpty()) {
            drawCandidateSlots(canvas, kit, candidates, top, bottom, margin, gap, slotW,
                    density, alpha * candidateEase, true);
        }
        if (oldFixActive) {
            drawFix(canvas, kit, prevFixLabel, alpha * (1f - fixEase), density, top, bottom,
                    radiusPx, theme, surface, darkSurface, false);
        }
        if (hasFix) {
            float newFixAlpha = fixT < 1f ? alpha * fixEase : alpha;
            drawFix(canvas, kit, animFixLabel, newFixAlpha, density, top, bottom,
                    radiusPx, theme, surface, darkSurface, true);
        }
        kit.textPaint.setAlpha(255);
        kit.textPaint.setFakeBoldText(false);
    }

    private static boolean sameTexts(List<String> a, List<String> b) {
        if (a.size() != b.size()) return false;
        for (int i = 0; i < a.size(); i++) {
            if (!a.get(i).equals(b.get(i))) return false;
        }
        return true;
    }

    private void drawCandidateSlots(Canvas canvas, KeyboardCanvas kit, List<String> list,
                                    float top, float bottom, float margin, float gap,
                                    float slotW, float density, float alpha,
                                    boolean recordRects) {
        int textAlpha = Math.round(255f * clampAlpha(alpha));
        if (textAlpha <= 0 && !recordRects) return;
        for (int i = 0; i < 3; i++) {
            String text;
            if (i == 0) {
                text = list.size() > 1 ? list.get(list.size() - 1) : "";
            } else if (i == 1) {
                text = list.isEmpty() ? "" : list.get(0);
            } else {
                text = list.size() > 1 ? list.get(1) : "";
            }
            if (text == null || text.isEmpty()) continue;
            float leftX = margin + i * (slotW + gap);
            RectF r = drawRect;
            r.set(leftX, top, leftX + slotW, bottom);
            if (recordRects) {
                int slot = candidateRectCount++;
                candidateRects[slot].set(r);
                candidateTexts[slot] = text;
            }
            if (textAlpha <= 0) continue;
            android.graphics.Typeface typeface = i == 1 ? kit.boldFont : kit.keyFont;
            float textSize = 17f * density;
            kit.textPaint.setTypeface(typeface);
            kit.textPaint.setFakeBoldText(i == 1 && kit.syntheticBold);
            kit.textPaint.setTextSize(textSize);
            kit.textPaint.setTextAlign(android.graphics.Paint.Align.CENTER);
            kit.textPaint.setColor(i == 1 ? selectedColor : suggestionColor);
            kit.textPaint.setAlpha(textAlpha);
            canvas.save();
            canvas.clipRect(r.left + 4f * density, r.top, r.right - 4f * density, r.bottom);
            kit.drawCentered(canvas, text, r.centerX(), r.centerY(), kit.textPaint,
                    kit.centerOffset(typeface, textSize));
            canvas.restore();
        }
    }

    private void drawFix(Canvas canvas, KeyboardCanvas kit, String label, float alpha,
                         float density, float top, float bottom, float radiusPx,
                         Engine.Theme theme, int surface, boolean darkSurface,
                         boolean recordRect) {
        int textAlpha = Math.round(255f * clampAlpha(alpha));
        if (textAlpha <= 0) return;
        float fixSize = 14f * density;
        kit.textPaint.setTypeface(kit.keyFont);
        kit.textPaint.setFakeBoldText(false);
        kit.textPaint.setTextSize(fixSize);
        kit.textPaint.setTextAlign(android.graphics.Paint.Align.LEFT);
        float fixOffset = kit.centerOffset(kit.keyFont, fixSize);
        float tw = kit.textPaint.measureText(label);
        float cw = Math.min(tw + 20f * density, 180f * density);
        RectF r = recordRect ? contextFixRect : drawRect;
        r.set(6f * density, top + 2f * density, 6f * density + cw, bottom - 2f * density);
        int pill = KeyboardCanvas.solidOrFallback(theme.actionBg,
                ThemeRoles.keycapFallback(surface, theme.keyFg, darkSurface), surface);
        kit.fill.setColor(ThemeRoles.withAlpha(pill, textAlpha));
        canvas.drawRoundRect(r, radiusPx, radiusPx, kit.fill);
        kit.textPaint.setColor(KeyboardCanvas.readableOn(pill, theme.actionFg, theme));
        kit.textPaint.setAlpha(textAlpha);
        canvas.save();
        canvas.clipRect(r.left + 6f * density, r.top, r.right - 6f * density, r.bottom);
        kit.drawCenteredLeft(canvas, label, r.left + 10f * density, r.centerY(),
                kit.textPaint, fixOffset);
        canvas.restore();
        kit.textPaint.setAlpha(255);
    }
}
