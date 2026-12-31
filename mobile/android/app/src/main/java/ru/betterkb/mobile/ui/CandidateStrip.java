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
    private final List<RectF> candidateRects = new ArrayList<>();
    private int candidateRectCount = 0;
    private final List<String> candidateTexts = new ArrayList<>();
    private final RectF contextFixRect = new RectF();
    private final List<String> animCandidates = new ArrayList<>();
    private String animFixOld = "";
    private String animFixNew = "";
    private long candidateAnimStart = 0L;

    CandidateStrip(View view) {
        this.view = view;
    }

    void beginFrame() {
        candidateRectCount = 0;
        candidateRects.clear();
        candidateTexts.clear();
        contextFixRect.setEmpty();
    }

    int candidateAt(float x, float y) {
        for (int i = 0; i < candidateRectCount; i++) {
            if (candidateRects.get(i).contains(x, y)) return i;
        }
        return -1;
    }

    int count() {
        return candidateRectCount;
    }

    String candidateText(int index) {
        return index >= 0 && index < candidateTexts.size() ? candidateTexts.get(index) : "";
    }

    boolean contextFixContains(float x, float y) {
        return contextFixRect.contains(x, y);
    }

    void drawFeedback(Canvas canvas, KeyboardCanvas kit, float width, String feedbackText,
                      Engine.Theme theme, int surface, boolean darkSurface, float centerY) {
        kit.textPaint.setTypeface(kit.keyFont);
        kit.textPaint.setTextSize(15f * kit.density);
        kit.textPaint.setTextAlign(android.graphics.Paint.Align.CENTER);
        kit.textPaint.setColor(ThemeRoles.candidateColor(
                theme.selectedFg, theme.keyFg, surface, darkSurface));
        kit.drawCentered(canvas, feedbackText, width / 2f, centerY, kit.textPaint);
    }

    void draw(Canvas canvas, KeyboardCanvas kit, float width, Engine engine,
              Engine.Theme theme, int surface, boolean darkSurface,
              float top, float bottom, float radiusPx) {
        List<String> candidates = engine.text().isEmpty()
                ? Collections.emptyList() : new ArrayList<>(engine.candidates());
        boolean hasFix = engine.hasContextFix();
        String fixOld = hasFix ? engine.contextFixOld() : "";
        String fixNew = hasFix ? engine.contextFixNew() : "";
        long now = SystemClock.uptimeMillis();
        if (!animFixOld.equals(fixOld) || !animFixNew.equals(fixNew)
                || !animCandidates.equals(candidates)) {
            animCandidates.clear();
            animCandidates.addAll(candidates);
            animFixOld = fixOld;
            animFixNew = fixNew;
            candidateAnimStart = now;
        }
        float animT = Math.min(1f, (now - candidateAnimStart) / (float) CANDIDATE_ANIM_MS);
        if (animT < 1f) view.postInvalidateOnAnimation();
        int animAlpha = Math.round(0.45f * 255f + 0.55f * 255f * animT);
        int selectedColor = ThemeRoles.candidateColor(
                theme.selectedFg, theme.keyFg, surface, darkSurface);
        int suggestionColor = ThemeRoles.candidateColor(
                theme.suggestionFg, theme.keyFg, surface, darkSurface);
        String left = candidates.size() > 1 ? candidates.get(candidates.size() - 1) : "";
        String center = candidates.isEmpty() ? "" : candidates.get(0);
        String right = candidates.size() > 1 ? candidates.get(1) : "";
        String[] slots = {left, center, right};
        float density = kit.density;
        float margin = 6f * density;
        float gap = 3f * density;
        float slotW = (width - margin * 2f - gap * 2f) / 3f;
        candidateRects.clear();
        for (int i = 0; i < 3; i++) {
            String text = slots[i];
            if (text == null || text.isEmpty()) continue;
            float leftX = margin + i * (slotW + gap);
            RectF r = new RectF(leftX, top, leftX + slotW, bottom);
            candidateRects.add(r);
            candidateTexts.add(text);
            kit.textPaint.setTypeface(i == 1 ? kit.boldFont : kit.keyFont);
            kit.textPaint.setTextSize(17f * density);
            kit.textPaint.setTextAlign(android.graphics.Paint.Align.CENTER);
            kit.textPaint.setColor(i == 1 ? selectedColor : suggestionColor);
            kit.textPaint.setAlpha(animAlpha);
            canvas.save();
            canvas.clipRect(r.left + 4f * density, r.top, r.right - 4f * density, r.bottom);
            kit.drawCentered(canvas, text, r.centerX(), r.centerY(), kit.textPaint);
            canvas.restore();
        }
        candidateRectCount = candidateRects.size();
        if (hasFix) {
            String fixLabel = engine.contextFixOld() + " → " + engine.contextFixNew();
            kit.textPaint.setTypeface(kit.keyFont);
            kit.textPaint.setTextSize(14f * density);
            kit.textPaint.setTextAlign(android.graphics.Paint.Align.LEFT);
            float tw = kit.textPaint.measureText(fixLabel);
            float cw = Math.min(tw + 20f * density, 180f * density);
            RectF r = new RectF(6f * density, top + 2f * density,
                    6f * density + cw, bottom - 2f * density);
            contextFixRect.set(r);
            int pill = KeyboardCanvas.solidOrFallback(theme.actionBg,
                    ThemeRoles.keycapFallback(surface, theme.keyFg, darkSurface), surface);
            kit.fill.setColor(pill);
            canvas.drawRoundRect(r, radiusPx, radiusPx, kit.fill);
            kit.textPaint.setColor(KeyboardCanvas.readableOn(pill, theme.actionFg, theme));
            kit.textPaint.setAlpha(animAlpha);
            canvas.save();
            canvas.clipRect(r.left + 6f * density, r.top, r.right - 6f * density, r.bottom);
            kit.drawCenteredLeft(canvas, fixLabel, r.left + 10f * density, r.centerY(), kit.textPaint);
            canvas.restore();
        }
        kit.textPaint.setAlpha(255);
    }
}
