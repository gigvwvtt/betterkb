package ru.betterkb.mobile.panels;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

import ru.betterkb.mobile.R;
import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.logging.DebugLog;
import ru.betterkb.mobile.logging.DebugMetrics;
import ru.betterkb.mobile.theme.ThemePickerModel;
import ru.betterkb.mobile.theme.ThemeResolver;
import ru.betterkb.mobile.ui.KeyboardCanvas;

import java.util.ArrayList;
import java.util.List;

/**
 * In-place two-column theme picker opened by the Themes quick action. It
 * replaces blind cycling with an explicit list of engine themes plus System.
 */
public final class ThemePickerPanel {
    private final PanelHost host;
    private final List<Engine.Theme> choices = new ArrayList<>();
    private final List<RectF> cardRects = new ArrayList<>();
    private final List<Integer> cardEntries = new ArrayList<>();
    private int cardCount = 0;
    private final RectF closeRect = new RectF();
    private float scrollY = 0f;
    private float listTopCache = 0f;
    private float listBottomCache = 0f;
    private boolean choicesLoaded = false;
    private final PanelTouchState touch = new PanelTouchState();

    private static void setEntry(List<Integer> list, int index, int value) {
        if (index < list.size()) list.set(index, value);
        else list.add(value);
    }

    public ThemePickerPanel(PanelHost host) {
        this.host = host;
    }

    private void refreshChoices() {
        Engine engine = host.engine();
        choices.clear();
        choices.addAll(ThemePickerModel.choices(engine == null ? null : engine.themes(),
                host.context().getString(R.string.variant_final_theme_system)));
        choicesLoaded = true;
    }

    private String storedPref() {
        return host.context().getSharedPreferences("betterkb_ui", Context.MODE_PRIVATE)
                .getString("theme", "");
    }

    private String engineKey() {
        Engine engine = host.engine();
        return engine == null || engine.theme() == null || engine.theme().key == null
                ? "" : engine.theme().key;
    }

    private boolean nightMode() {
        return ThemeResolver.isNightMode(
                host.context().getResources().getConfiguration().uiMode);
    }

    public void onModeChanged() {
        scrollY = 0f;
        touch.reset();
        closeRect.setEmpty();
        listTopCache = 0f;
        listBottomCache = 0f;
        choicesLoaded = false;
        if (host.panelMode() == PanelMode.THEMES) {
            refreshChoices();
            if (DebugLog.isEnabled()) {
                String selected = ThemePickerModel.selectedKey(storedPref(), engineKey());
                DebugMetrics.increment("theme.picker.open");
                DebugLog.i("betterkb.panel", "ev=theme.picker.open themes=" + choices.size()
                        + " selected=" + selected + " night=" + nightMode());
            }
        }
    }

    public void resetTouch() {
        touch.reset();
    }

    public boolean hasPanelTouch() {
        return touch.kind != 0;
    }

    private String displayName(Engine.Theme choice) {
        Context context = host.context();
        String key = choice == null || choice.key == null ? "" : choice.key;
        if (ThemeResolver.isSystem(key)) {
            return context.getString(R.string.variant_final_theme_system);
        }
        if ("fresh".equals(key)) return context.getString(R.string.variant_final_theme_fresh);
        if ("graphite".equals(key)) return context.getString(R.string.variant_final_theme_graphite);
        if ("amoled".equals(key)) return context.getString(R.string.variant_final_theme_amoled);
        if (choice.name != null && !choice.name.isEmpty()) return choice.name;
        return key;
    }

    private String fitLabel(KeyboardCanvas kit, String label, float maxWidth) {
        if (label == null || label.isEmpty() || maxWidth <= 0f) return "";
        if (kit.textPaint.measureText(label) <= maxWidth) return label;
        String ellipsis = "\u2026";
        float ellipsisWidth = kit.textPaint.measureText(ellipsis);
        int end = label.length();
        while (end > 0 && kit.textPaint.measureText(label, 0, end) + ellipsisWidth > maxWidth) {
            end--;
        }
        return label.substring(0, end) + ellipsis;
    }

    private void drawSwatch(Canvas canvas, KeyboardCanvas kit, RectF r, Engine.Theme preview,
                            int surface) {
        float density = kit.density;
        int fallbackBg = preview != null && preview.dark ? 0xFF111827 : 0xFFF8FAFC;
        int fallbackKey = preview != null && preview.dark ? 0xFF202B3D : 0xFFE3EFEF;
        int fallbackButton = preview != null && preview.dark ? 0xFF2C3A50 : 0xFFD7E9E8;
        int bg = KeyboardCanvas.solidOrFallback(
                preview == null ? 0 : preview.bg1, fallbackBg, surface);
        int key = KeyboardCanvas.solidOrFallback(
                preview == null ? 0 : preview.keyBg, fallbackKey, surface);
        int button = KeyboardCanvas.solidOrFallback(
                preview == null ? 0 : preview.buttonBg, fallbackButton, surface);
        int action = KeyboardCanvas.solidOrFallback(
                preview == null ? 0 : preview.actionBg, 0xFF0F766E, surface);
        kit.fill.setShader(null);
        kit.fill.setColor(bg);
        canvas.drawRoundRect(r, 7f * density, 7f * density, kit.fill);
        float left = r.left + 5f * density;
        float right = r.right - 5f * density;
        float gap = 2f * density;
        float keyH = 9f * density;
        float top = r.top + 6f * density;
        float keyW = (right - left - gap) / 2f;
        kit.fill.setColor(key);
        canvas.drawRoundRect(left, top, left + keyW, top + keyH,
                2f * density, 2f * density, kit.fill);
        kit.fill.setColor(button);
        canvas.drawRoundRect(left + keyW + gap, top, right, top + keyH,
                2f * density, 2f * density, kit.fill);
        kit.fill.setColor(action);
        canvas.drawRoundRect(left, top + keyH + gap, right, top + keyH + gap + keyH,
                2f * density, 2f * density, kit.fill);
    }

    public void drawContent(Canvas canvas, float width, Engine.Theme theme,
                            int surface, boolean darkSurface) {
        cardCount = 0;
        closeRect.setEmpty();
        if (!choicesLoaded) refreshChoices();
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
        int btnFg = KeyboardCanvas.readableOn(btnBg, theme.buttonFg, theme);
        int accentFg = KeyboardCanvas.readableOn(accent, theme.actionFg, theme);
        kit.textPaint.setTypeface(kit.boldFont);
        kit.textPaint.setFakeBoldText(kit.syntheticBold);
        kit.textPaint.setTextSize(14f * density);
        kit.textPaint.setTextAlign(Paint.Align.LEFT);
        kit.textPaint.setColor(headerFg);
        kit.drawCenteredLeft(canvas, host.context().getString(R.string.variant_final_quick_themes),
                margin, top + headerH / 2f, kit.textPaint);
        float btnH = headerH - 4f * density;
        float closeW = kit.textPaint.measureText(
                host.context().getString(R.string.dialog_close)) + 18f * density;
        float rightEdge = width - margin;
        closeRect.set(rightEdge - closeW, top + 2f * density,
                rightEdge, top + 2f * density + btnH);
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
        listTopCache = listTop;
        listBottomCache = bottom;
        int n = choices.size();
        float gap = 4f * density;
        float cardW = (width - margin * 2f - gap) / 2f;
        float cardH = 54f * density;
        int rows = (n + 1) / 2;
        float contentH = rows * (cardH + gap) - gap;
        float visibleH = bottom - listTop;
        float maxScroll = Math.max(0f, contentH - visibleH);
        if (scrollY > maxScroll) scrollY = maxScroll;
        if (scrollY < 0f) scrollY = 0f;
        String storedPref = storedPref();
        String engineKey = engineKey();
        boolean night = nightMode();
        List<Engine.Theme> engineThemes = engine == null ? null : engine.themes();
        canvas.save();
        canvas.clipRect(0f, listTop, width, bottom);
        for (int i = 0; i < n; i++) {
            int row = i / 2;
            int col = i % 2;
            float left = margin + col * (cardW + gap);
            float cardTop = listTop + row * (cardH + gap) - scrollY;
            float cardBottom = cardTop + cardH;
            if (cardBottom < listTop || cardTop > bottom) continue;
            RectF card = KeyboardCanvas.pooledRect(cardRects, cardCount,
                    left, cardTop, left + cardW, cardBottom);
            setEntry(cardEntries, cardCount, i);
            cardCount++;
            Engine.Theme choice = choices.get(i);
            boolean selected = ThemePickerModel.isSelected(storedPref, engineKey, choice.key);
            kit.fill.setShader(null);
            kit.fill.setColor(cardBg);
            canvas.drawRoundRect(card, 10f * density, 10f * density, kit.fill);
            if (selected) {
                kit.strokePaint.setColor(accent);
                kit.strokePaint.setStrokeWidth(2f * density);
                canvas.drawRoundRect(card, 10f * density, 10f * density, kit.strokePaint);
            }
            Engine.Theme preview = ThemePickerModel.previewFor(choice, engineThemes,
                    engineKey, night);
            RectF swatch = new RectF(card.left + 7f * density,
                    card.centerY() - 17f * density,
                    card.left + 41f * density, card.centerY() + 17f * density);
            drawSwatch(canvas, kit, swatch, preview, surface);
            float textLeft = swatch.right + 8f * density;
            float textRight = card.right - (selected ? 22f * density : 6f * density);
            kit.textPaint.setTypeface(kit.keyFont);
            kit.textPaint.setFakeBoldText(false);
            kit.textPaint.setTextSize(11.5f * density);
            kit.textPaint.setTextAlign(Paint.Align.LEFT);
            kit.textPaint.setColor(fg);
            String label = fitLabel(kit, displayName(choice), textRight - textLeft);
            canvas.save();
            canvas.clipRect(textLeft, card.top + 2f * density,
                    textRight, card.bottom - 2f * density);
            kit.drawCenteredLeft(canvas, label, textLeft, card.centerY(), kit.textPaint);
            canvas.restore();
            if (selected) {
                float cx = card.right - 12f * density;
                float cy = card.top + 12f * density;
                kit.fill.setShader(null);
                kit.fill.setColor(accent);
                canvas.drawCircle(cx, cy, 8f * density, kit.fill);
                kit.textPaint.setTypeface(kit.keyFont);
                kit.textPaint.setFakeBoldText(true);
                kit.textPaint.setTextSize(10f * density);
                kit.textPaint.setTextAlign(Paint.Align.CENTER);
                kit.textPaint.setColor(accentFg);
                kit.drawCentered(canvas, "\u2713", cx, cy, kit.textPaint);
            }
        }
        canvas.restore();
        kit.textPaint.setAlpha(255);
    }

    public boolean beginTouch(float x, float y) {
        touch.begin(x, y, scrollY);
        if (host.panelMode() == PanelMode.THEMES) {
            if (closeRect.contains(x, y)) {
                touch.kind = 1;
            } else if (y >= listTopCache && y <= listBottomCache) {
                touch.kind = 2;
                touch.index = -1;
                for (int i = 0; i < cardCount; i++) {
                    if (cardRects.get(i).contains(x, y)) {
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
        if (touch.kind == 2 && host.panelMode() == PanelMode.THEMES) {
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
        if (host.panelMode() == PanelMode.THEMES) {
            if (kind == 1 && !moved) {
                host.setPanelMode(PanelMode.LETTERS);
                if (DebugLog.isEnabled()) {
                    DebugMetrics.increment("theme.picker.close");
                    DebugLog.i("betterkb.panel", "ev=theme.picker.close reason=close");
                }
            } else if (kind == 2 && !moved && index >= 0 && index < cardCount
                    && engine != null) {
                if (!choicesLoaded) refreshChoices();
                int entryIdx = cardEntries.get(index);
                if (entryIdx >= 0 && entryIdx < choices.size()) {
                    Engine.Theme choice = choices.get(entryIdx);
                    String key = choice.key == null ? "" : choice.key;
                    boolean night = nightMode();
                    boolean ok = host.setTheme(key);
                    String resolved = engine.theme() == null || engine.theme().key == null
                            ? "" : engine.theme().key;
                    String stored = ok ? ThemePickerModel.storedAfterApply(key, resolved) : "";
                    if (DebugLog.isEnabled()) {
                        DebugMetrics.increment("theme.picker.apply");
                        DebugMetrics.increment(ok
                                ? "theme.picker.apply.applied"
                                : "theme.picker.apply.failed");
                        DebugLog.i("betterkb.panel", "ev=theme.picker.apply key=" + key
                                + " result=" + (ok ? "applied" : "failed")
                                + " to=" + resolved + " stored=" + stored
                                + " night=" + night + " themes=" + choices.size());
                    }
                    if (ok) {
                        host.setPanelMode(PanelMode.LETTERS);
                        String label = displayName(choice);
                        if (!label.isEmpty()) host.showFeedback(label);
                    } else {
                        host.showFeedback(host.context().getString(
                                R.string.variant_final_theme_change_failed));
                    }
                }
            }
        }
        host.invalidate();
        return true;
    }
}
