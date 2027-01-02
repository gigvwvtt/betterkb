package ru.betterkb.mobile.panels;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

import ru.betterkb.mobile.R;
import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.logging.DebugLog;
import ru.betterkb.mobile.logging.DebugMetrics;
import ru.betterkb.mobile.theme.ThemeRoles;
import ru.betterkb.mobile.ui.KeyboardCanvas;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * In-place prototype panel for reusable snippets. It reuses existing pinned
 * clipboard entries; a dedicated snippet store and editor remain future work.
 */
public final class SnippetsPanel {
    private final PanelHost host;
    private final List<RectF> cardRects = new ArrayList<>();
    private final List<Integer> cardEntries = new ArrayList<>();
    private int cardCount = 0;
    private final RectF closeRect = new RectF();
    private float scrollY = 0f;
    private final PanelTouchState touch = new PanelTouchState();

    private static void setEntry(List<Integer> list, int index, int value) {
        if (index < list.size()) list.set(index, value);
        else list.add(value);
    }

    public SnippetsPanel(PanelHost host) {
        this.host = host;
    }

    public void onModeChanged() {
        scrollY = 0f;
        touch.reset();
        closeRect.setEmpty();
    }

    public void resetTouch() {
        touch.reset();
    }

    public boolean hasPanelTouch() {
        return touch.kind != 0;
    }

    public void drawContent(Canvas canvas, float width, Engine.Theme theme,
                            int surface, boolean darkSurface) {
        cardCount = 0;
        closeRect.setEmpty();
        KeyboardCanvas kit = host.canvas();
        float density = kit.density;
        Engine engine = host.engine();
        float margin = 6f * density;
        float top = host.stripHeight() + 4f * density;
        float bottom = host.bottomRowTop() - 4f * density;
        float headerH = 28f * density;
        int accent = PanelColors.accentBg(theme, surface, darkSurface);
        int cardBg = PanelColors.keyBg(theme, surface, darkSurface);
        int btnBg = PanelColors.buttonBg(theme, surface, darkSurface);
        int headerFg = KeyboardCanvas.readableOn(surface, theme.keyFg, theme);
        int fg = KeyboardCanvas.readableOn(cardBg, theme.keyFg, theme);
        int emptyFg = ThemeRoles.candidateColor(
                theme.suggestionFg, theme.keyFg, surface, darkSurface);
        int btnFg = KeyboardCanvas.readableOn(btnBg, theme.buttonFg, theme);
        kit.textPaint.setTypeface(kit.boldFont);
        kit.textPaint.setFakeBoldText(kit.syntheticBold);
        kit.textPaint.setTextSize(14f * density);
        kit.textPaint.setTextAlign(Paint.Align.LEFT);
        kit.textPaint.setColor(headerFg);
        kit.drawCenteredLeft(canvas, host.context().getString(R.string.snippets_title),
                margin, top + headerH / 2f, kit.textPaint);
        float btnH = headerH - 4f * density;
        float closeW = kit.textPaint.measureText(
                host.context().getString(R.string.dialog_close)) + 18f * density;
        float right = width - margin;
        closeRect.set(right - closeW, top + 2f * density, right, top + 2f * density + btnH);
        kit.fill.setShader(null);
        kit.fill.setColor(btnBg);
        canvas.drawRoundRect(closeRect, btnH / 2f, btnH / 2f, kit.fill);
        kit.textPaint.setTypeface(kit.keyFont);
        kit.textPaint.setFakeBoldText(false);
        kit.textPaint.setTextSize(9.5f * density);
        kit.textPaint.setTextAlign(Paint.Align.CENTER);
        kit.textPaint.setColor(btnFg);
        kit.drawCentered(canvas, host.context().getString(R.string.dialog_close),
                closeRect.centerX(), closeRect.centerY(), kit.textPaint);

        float listTop = top + headerH + 4f * density;
        List<Engine.ClipboardEntry> pinned = engine == null
                ? Collections.emptyList()
                : SnippetsModel.pinned(engine.clipboardEntries());
        float cardH = 52f * density;
        float gap = 4f * density;
        float contentH = pinned.size() * (cardH + gap);
        float visibleH = bottom - listTop;
        float maxScroll = Math.max(0f, contentH - visibleH);
        if (scrollY > maxScroll) scrollY = maxScroll;
        if (scrollY < 0f) scrollY = 0f;
        if (pinned.isEmpty()) {
            kit.textPaint.setTypeface(kit.keyFont);
            kit.textPaint.setFakeBoldText(false);
            kit.textPaint.setTextSize(13f * density);
            kit.textPaint.setTextAlign(Paint.Align.CENTER);
            kit.textPaint.setColor(emptyFg);
            kit.drawCentered(canvas, host.context().getString(R.string.snippets_empty),
                    width / 2f, (listTop + bottom) / 2f, kit.textPaint);
            kit.textPaint.setAlpha(255);
            return;
        }
        canvas.save();
        canvas.clipRect(0f, listTop, width, bottom);
        float y = listTop - scrollY;
        for (int i = 0; i < pinned.size(); i++) {
            Engine.ClipboardEntry entry = pinned.get(i);
            float cardBottom = y + cardH;
            if (cardBottom >= listTop && y <= bottom) {
                RectF card = KeyboardCanvas.pooledRect(cardRects, cardCount,
                        margin, y, width - margin, cardBottom);
                setEntry(cardEntries, cardCount, i);
                cardCount++;
                kit.fill.setColor(cardBg);
                canvas.drawRoundRect(card, 10f * density, 10f * density, kit.fill);
                kit.strokePaint.setColor(accent);
                kit.strokePaint.setStrokeWidth(1.5f * density);
                canvas.drawRoundRect(card, 10f * density, 10f * density, kit.strokePaint);
                float textLeft = card.left + 10f * density;
                kit.textPaint.setTypeface(kit.keyFont);
                kit.textPaint.setFakeBoldText(false);
                kit.textPaint.setTextSize(13.5f * density);
                kit.textPaint.setTextAlign(Paint.Align.LEFT);
                kit.textPaint.setColor(fg);
                canvas.save();
                canvas.clipRect(textLeft, card.top + 2f * density,
                        card.right - 6f * density, card.bottom - 2f * density);
                kit.drawCenteredLeft(canvas, SnippetsModel.cardTitle(entry.text),
                        textLeft, card.centerY(), kit.textPaint);
                canvas.restore();
            }
            y += cardH + gap;
        }
        canvas.restore();
        kit.textPaint.setAlpha(255);
    }

    public boolean beginTouch(float x, float y) {
        touch.begin(x, y, scrollY);
        if (host.panelMode() == PanelMode.SNIPPETS) {
            if (closeRect.contains(x, y)) {
                touch.kind = 1;
            } else {
                for (int i = 0; i < cardCount; i++) {
                    if (cardRects.get(i).contains(x, y)) {
                        touch.kind = 2;
                        touch.index = i;
                        break;
                    }
                }
            }
        }
        if (touch.kind != 0) host.feedback();
        host.invalidate();
        return true;
    }

    public boolean moveTouch(float x, float y) {
        KeyboardCanvas kit = host.canvas();
        touch.updateDrag(x, y, Math.max(host.touchSlop(), 8f * kit.density));
        if (touch.kind == 2 && host.panelMode() == PanelMode.SNIPPETS) {
            if (Math.abs(touch.dragDy) > Math.abs(touch.dragDx)) {
                scrollY = touch.startScroll - touch.dragDy;
                host.invalidate();
            }
        }
        return true;
    }

    public boolean finishTouch(float x, float y) {
        int kind = touch.kind;
        int index = touch.index;
        boolean moved = touch.moved;
        touch.reset();
        Engine engine = host.engine();
        if (host.panelMode() == PanelMode.SNIPPETS) {
            if (kind == 1 && !moved) {
                host.setPanelMode(PanelMode.LETTERS);
            } else if (kind == 2 && !moved && index >= 0 && index < cardCount
                    && engine != null) {
                List<Engine.ClipboardEntry> pinned =
                        SnippetsModel.pinned(engine.clipboardEntries());
                int entryIdx = cardEntries.get(index);
                if (entryIdx >= 0 && entryIdx < pinned.size()) {
                    String text = pinned.get(entryIdx).text;
                    if (engine.insertText(text)) {
                        host.setPanelMode(PanelMode.LETTERS);
                        host.hapticGestureTick();
                        host.feedback();
                        host.afterChange();
                        if (DebugLog.isEnabled()) {
                            DebugMetrics.increment("snippets.insert");
                            DebugLog.i("betterkb.panel", "ev=snippets.insert len="
                                    + text.length());
                        }
                    }
                }
            }
        }
        host.invalidate();
        return true;
    }
}
