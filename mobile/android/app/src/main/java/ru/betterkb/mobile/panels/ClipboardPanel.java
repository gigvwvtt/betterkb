package ru.betterkb.mobile.panels;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

import ru.betterkb.mobile.R;
import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.logging.DebugLog;
import ru.betterkb.mobile.logging.DebugMetrics;
import ru.betterkb.mobile.theme.ThemeRoles;
import ru.betterkb.mobile.ui.KeyboardCanvas;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** In-place clipboard card list with paste, clear, pin and swipe-to-delete. */
public final class ClipboardPanel {
    private final PanelHost host;
    private final List<RectF> cardRects = new ArrayList<>();
    private int cardCount = 0;
    private final List<RectF> pinRects = new ArrayList<>();
    private int pinCount = 0;
    private final List<Integer> cardEntries = new ArrayList<>();
    private final RectF pasteRect = new RectF();
    private final RectF clearRect = new RectF();
    private final Date clipDate = new Date();
    private final SimpleDateFormat clipTimeFormat =
            new SimpleDateFormat("dd.MM HH:mm", Locale.getDefault());
    private float scrollY = 0f;
    private final PanelTouchState touch = new PanelTouchState();

    private static void setEntry(List<Integer> list, int index, int value) {
        if (index < list.size()) list.set(index, value);
        else list.add(value);
    }

    public ClipboardPanel(PanelHost host) {
        this.host = host;
    }

    private Engine engine() {
        return host.engine();
    }

    public void onModeChanged() {
        scrollY = 0f;
        touch.reset();
        pasteRect.setEmpty();
        clearRect.setEmpty();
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
        pinCount = 0;
        pasteRect.setEmpty();
        clearRect.setEmpty();
        KeyboardCanvas kit = host.canvas();
        Engine engine = engine();
        float density = kit.density;
        float margin = 6f * density;
        float top = host.stripHeight() + 4f * density;
        float bottom = host.bottomRowTop() - 4f * density;
        boolean pro = true;
        float headerH = 28f * density;
        int accent = PanelColors.accentBg(theme, surface, darkSurface);
        int btnBg = PanelColors.buttonBg(theme, surface, darkSurface);
        int cardBg = PanelColors.keyBg(theme, surface, darkSurface);
        int headerFg = KeyboardCanvas.readableOn(surface, theme.keyFg, theme);
        int fg = KeyboardCanvas.readableOn(cardBg, theme.keyFg, theme);
        int metaFg = ThemeRoles.candidateColor(
                theme.suggestionFg, theme.keyFg, cardBg, darkSurface);
        int emptyFg = ThemeRoles.candidateColor(
                theme.suggestionFg, theme.keyFg, surface, darkSurface);
        int btnFg = KeyboardCanvas.readableOn(btnBg, theme.buttonFg, theme);
        int accentFg = KeyboardCanvas.readableOn(accent, theme.actionFg, theme);
        // header title + buttons
        kit.textPaint.setTypeface(kit.boldFont);
        kit.textPaint.setFakeBoldText(kit.syntheticBold);
        kit.textPaint.setTextSize(14f * density);
        kit.textPaint.setTextAlign(Paint.Align.LEFT);
        kit.textPaint.setColor(headerFg);
        kit.drawCenteredLeft(canvas, host.context().getString(R.string.clipboard_title),
                margin, top + headerH / 2f, kit.textPaint);
        float btnH = headerH - 4f * density;
        float clearW = kit.textPaint.measureText(
                host.context().getString(R.string.clipboard_clear)) + 18f * density;
        float pasteW = kit.textPaint.measureText(
                host.context().getString(R.string.clipboard_paste_system)) + 16f * density;
        float right = width - margin;
        clearRect.set(right - clearW, top + 2f * density, right, top + 2f * density + btnH);
        pasteRect.set(clearRect.left - 4f * density - pasteW, clearRect.top,
                clearRect.left - 4f * density, clearRect.bottom);
        kit.fill.setColor(btnBg);
        canvas.drawRoundRect(pasteRect, btnH / 2f, btnH / 2f, kit.fill);
        canvas.drawRoundRect(clearRect, btnH / 2f, btnH / 2f, kit.fill);
        kit.textPaint.setTypeface(kit.keyFont);
        kit.textPaint.setFakeBoldText(false);
        kit.textPaint.setTextSize(9.5f * density);
        kit.textPaint.setTextAlign(Paint.Align.CENTER);
        kit.textPaint.setColor(btnFg);
        kit.drawCentered(canvas, host.context().getString(R.string.clipboard_paste_system),
                pasteRect.centerX(), pasteRect.centerY(), kit.textPaint);
        kit.drawCentered(canvas, host.context().getString(R.string.clipboard_clear),
                clearRect.centerX(), clearRect.centerY(), kit.textPaint);
        // list
        float listTop = top + headerH + 4f * density;
        List<Engine.ClipboardEntry> entries = engine.clipboardEntries();
        boolean showHint = ClipboardPanelState.showsSwipeHint(pro, entries.size());
        float listBottom = ClipboardPanelState.listBottom(bottom, showHint, density);
        float cardH = 52f * density;
        float gap = 4f * density;
        float contentH = entries.size() * (cardH + gap);
        float visibleH = listBottom - listTop;
        float maxScroll = Math.max(0f, contentH - visibleH);
        if (scrollY > maxScroll) scrollY = maxScroll;
        if (scrollY < 0f) scrollY = 0f;
        if (entries.isEmpty()) {
            kit.textPaint.setTypeface(kit.keyFont);
        kit.textPaint.setFakeBoldText(false);
            kit.textPaint.setTextSize(13f * density);
            kit.textPaint.setTextAlign(Paint.Align.CENTER);
            kit.textPaint.setColor(emptyFg);
            kit.drawCentered(canvas, host.context().getString(R.string.clipboard_empty),
                    width / 2f, (listTop + listBottom) / 2f, kit.textPaint);
            return;
        }
        String pinnedMarker = pro
                ? host.context().getString(R.string.clipboard_pinned_marker) : "";
        canvas.save();
        canvas.clipRect(0f, listTop, width, listBottom);
        float y = listTop - scrollY;
        for (int i = 0; i < entries.size(); i++) {
            Engine.ClipboardEntry entry = entries.get(i);
            float cardBottom = y + cardH;
            if (cardBottom >= listTop && y <= listBottom) {
                RectF card = KeyboardCanvas.pooledRect(cardRects, cardCount,
                        margin, y, width - margin, cardBottom);
                setEntry(cardEntries, cardCount, i);
                cardCount++;
                kit.fill.setColor(cardBg);
                canvas.drawRoundRect(card, 10f * density, 10f * density, kit.fill);
                if (pro && entry.pinned) {
                    kit.strokePaint.setColor(accent);
                    kit.strokePaint.setStrokeWidth(1.5f * density);
                    canvas.drawRoundRect(card, 10f * density, 10f * density, kit.strokePaint);
                }
                float textLeft = card.left + 10f * density;
                float pinW = 42f * density;
                RectF pin = KeyboardCanvas.pooledRect(pinRects, pinCount,
                        card.right - pinW - 4f * density,
                        card.top + 4f * density, card.right - 4f * density,
                        card.bottom - 4f * density);
                pinCount++;
                float titleCy = pro ? card.top + cardH * 0.36f : card.centerY();
                kit.textPaint.setTypeface(kit.keyFont);
        kit.textPaint.setFakeBoldText(false);
                kit.textPaint.setTextSize(13.5f * density);
                kit.textPaint.setTextAlign(Paint.Align.LEFT);
                kit.textPaint.setColor(fg);
                String shown = ClipboardPanelState.cardTitle(
                        entry.text, pro, entry.pinned, pinnedMarker);
                float textRight = Math.max(textLeft,
                        ClipboardPanelState.cardTextRight(pin.left, density));
                String fitted = ClipboardPanelState.ellipsize(shown,
                        textRight - textLeft, kit.textPaint.measureText("\u2026"),
                        kit.textPaint::measureText);
                canvas.save();
                canvas.clipRect(textLeft, card.top + 2f * density,
                        textRight, card.bottom - 2f * density);
                kit.drawCenteredLeft(canvas, fitted, textLeft, titleCy, kit.textPaint);
                canvas.restore();
                if (pro) {
                    String meta = formatClipTime(entry.time);
                    if (!meta.isEmpty()) {
                        kit.textPaint.setTextSize(9.5f * density);
                        kit.textPaint.setColor(metaFg);
                        canvas.save();
                        canvas.clipRect(textLeft, card.top + 2f * density,
                                textRight, card.bottom - 2f * density);
                        kit.drawCenteredLeft(canvas, meta, textLeft,
                                card.top + cardH * 0.70f, kit.textPaint);
                        canvas.restore();
                    }
                    kit.fill.setColor(entry.pinned ? accent : btnBg);
                    canvas.drawRoundRect(pin, pin.height() / 2f, pin.height() / 2f, kit.fill);
                    kit.textPaint.setTypeface(kit.keyFont);
        kit.textPaint.setFakeBoldText(false);
                    kit.textPaint.setTextSize(9.5f * density);
                    kit.textPaint.setTextAlign(Paint.Align.CENTER);
                    kit.textPaint.setColor(entry.pinned ? accentFg : btnFg);
                    kit.drawCentered(canvas, host.context().getString(entry.pinned
                                    ? R.string.clipboard_unpin : R.string.clipboard_pin),
                            pin.centerX(), pin.centerY(), kit.textPaint);
                }
            }
            y += cardH + gap;
        }
        canvas.restore();
        if (showHint) {
            kit.textPaint.setTypeface(kit.keyFont);
            kit.textPaint.setFakeBoldText(false);
            kit.textPaint.setTextSize(9f * density);
            kit.textPaint.setTextAlign(Paint.Align.CENTER);
            kit.textPaint.setColor(emptyFg);
            kit.drawCentered(canvas, host.context().getString(R.string.clipboard_swipe_hint),
                    width / 2f, ClipboardPanelState.hintCenterY(bottom, true, density),
                    kit.textPaint);
        }
        kit.textPaint.setAlpha(255);
    }

    private String formatClipTime(long timeMs) {
        if (timeMs <= 0L) return "";
        try {
            clipDate.setTime(timeMs);
            return clipTimeFormat.format(clipDate);
        } catch (Exception e) {
            return "";
        }
    }

    public boolean beginTouch(float x, float y) {
        touch.begin(x, y, scrollY);
        if (host.panelMode() == PanelMode.CLIPBOARD) {
            boolean onCard = false;
            boolean onPin = false;
            int cardIndex = -1;
            for (int i = 0; i < cardCount; i++) {
                if (cardRects.get(i).contains(x, y)) {
                    onCard = true;
                    onPin = i < pinCount && pinRects.get(i).contains(x, y);
                    cardIndex = i;
                    break;
                }
            }
            boolean pro = true;
            touch.kind = ClipboardPanelState.touchKind(true, pro,
                    pasteRect.contains(x, y), clearRect.contains(x, y), onCard, onPin);
            if (onCard) touch.index = cardIndex;
        }
        if (touch.kind != 0) host.feedback();
        host.invalidate();
        return true;
    }

    public boolean moveTouch(float x, float y) {
        KeyboardCanvas kit = host.canvas();
        touch.updateDrag(x, y, Math.max(host.touchSlop(), 8f * kit.density));
        if ((touch.kind == ClipboardPanelState.CARD || touch.kind == ClipboardPanelState.PIN)
                && host.panelMode() == PanelMode.CLIPBOARD) {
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
        float dx = touch.dragDx;
        float dy = touch.dragDy;
        boolean moved = touch.moved;
        touch.reset();
        KeyboardCanvas kit = host.canvas();
        Engine engine = engine();
        if (host.panelMode() == PanelMode.CLIPBOARD) {
            List<Engine.ClipboardEntry> entries = engine.clipboardEntries();
            boolean pro = true;
            if (kind == ClipboardPanelState.PASTE && !moved) {
                pasteSystemClipboard();
            } else if (kind == ClipboardPanelState.CLEAR && !moved) {
                int pinned = ClipboardPanelState.pinnedCount(pro, entries);
                if (ClipboardPanelState.clearKeepsPinned(pro)) {
                    engine.clipboardClearUnpinned();
                } else {
                    engine.clipboardClear();
                }
                scrollY = 0f;
                if (pinned > 0) {
                    host.showFeedback(host.context().getString(
                            R.string.clipboard_kept_pinned, pinned));
                }
                if (DebugLog.isEnabled()) {
                    DebugMetrics.increment("clipboard.clear");
                    DebugLog.i("betterkb.panel", "ev=clipboard.clear kept_pinned="
                            + (ClipboardPanelState.clearKeepsPinned(pro) ? pinned : 0));
                }
                host.invalidate();
            } else if ((kind == ClipboardPanelState.CARD || kind == ClipboardPanelState.PIN)
                    && index >= 0 && index < cardCount) {
                int entryIdx = cardEntries.get(index);
                if (entryIdx < 0 || entryIdx >= entries.size()) {
                    host.invalidate();
                    return true;
                }
                Engine.ClipboardEntry entry = entries.get(entryIdx);
                if (kind == ClipboardPanelState.PIN) {
                    if (!moved) {
                        boolean pin = !entry.pinned;
                        if (engine.setClipboardPinned(entry.text, pin)) {
                            String msg = host.context().getString(pin
                                    ? R.string.clipboard_pinned_feedback
                                    : R.string.clipboard_unpinned_feedback);
                            host.showFeedback(msg);
                            if (host.touchExplorationEnabled()) host.announce(msg);
                            if (DebugLog.isEnabled()) {
                                DebugMetrics.increment(pin ? "clipboard.pin" : "clipboard.unpin");
                                DebugLog.i("betterkb.panel", "ev=clipboard.pin pinned=" + pin
                                        + " len=" + entry.text.length());
                            }
                        }
                        host.invalidate();
                    }
                } else {
                    if (moved && dx < -48f * kit.density
                            && Math.abs(dy) < 48f * kit.density) {
                        engine.clipboardDelete(entry.text);
                        host.showFeedback(host.context().getString(R.string.clipboard_deleted));
                        host.invalidate();
                    } else if (!moved) {
                        insertClipText(entry.text);
                    }
                }
            }
        }
        host.invalidate();
        return true;
    }

    private void insertClipText(String text) {
        if (text == null) return;
        if (engine().insertText(text)) {
            host.setPanelMode(PanelMode.LETTERS);
            host.hapticGestureTick();
            host.feedback();
            host.afterChange();
        }
    }

    private void pasteSystemClipboard() {
        try {
            Context context = host.context();
            ClipboardManager cm = (ClipboardManager) context
                    .getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm == null || !cm.hasPrimaryClip()) return;
            ClipData clip = cm.getPrimaryClip();
            if (clip == null || clip.getItemCount() == 0) return;
            CharSequence cs = clip.getItemAt(0).coerceToText(context);
            if (cs == null) return;
            String text = cs.toString();
            if (text.trim().isEmpty()) return;
            Engine engine = engine();
            if (engine.insertText(text)) {
                if (!engine.incognito()) engine.rememberClip(text);
                host.setPanelMode(PanelMode.LETTERS);
                host.hapticGestureTick();
                host.feedback();
                host.afterChange();
            }
        } catch (RuntimeException ex) {
            if (DebugLog.isEnabled()) {
                DebugMetrics.increment("exception.clipboard_paste");
                DebugLog.w("betterkb.panel", "ev=exception.clipboard_paste", ex);
            }
        }
    }
}
