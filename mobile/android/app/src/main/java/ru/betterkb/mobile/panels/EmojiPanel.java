package ru.betterkb.mobile.panels;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;

import ru.betterkb.mobile.R;
import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.theme.ThemeRoles;
import ru.betterkb.mobile.ui.KeyboardCanvas;

import java.util.ArrayList;
import java.util.List;

/** In-place emoji category grid, split search, ribbon search and compact query keyboard. */
public final class EmojiPanel {
    private final PanelHost host;
    private EmojiCatalog catalog;
    private final List<String> items = new ArrayList<>();
    private int category = 0;
    private int page = 0;
    private boolean searchActive = false;
    private String query = "";
    private int searchLang = 0;
    private final List<RectF> gridRects = new ArrayList<>();
    private final List<String> gridTexts = new ArrayList<>();
    private final List<RectF> tabRects = new ArrayList<>();
    private final List<RectF> miniRects = new ArrayList<>();
    private final List<String> miniLabels = new ArrayList<>();
    private final List<RectF> ribbonRects = new ArrayList<>();
    private final List<String> ribbonTexts = new ArrayList<>();
    private final RectF searchRect = new RectF();
    private final PanelTouchState touch = new PanelTouchState();

    public EmojiPanel(PanelHost host) {
        this.host = host;
    }

    private KeyboardCanvas kit() {
        return host.canvas();
    }

    private Engine engine() {
        return host.engine();
    }

    private boolean ready() {
        Engine e = engine();
        return e != null && e.isOpen();
    }

    public void warmCatalog() {
        if (catalog == null) catalog = EmojiCatalog.load(host.context());
    }

    private boolean splitEnabled() {
        return ready() && engine().flag("flag_emoji_search_split");
    }

    private boolean rowEnabled() {
        return ready() && engine().flag("flag_emoji_search_row") && !splitEnabled();
    }

    public boolean searchAvailable() {
        return splitEnabled() || rowEnabled();
    }

    public boolean isSearchRowMode() {
        return host.panelMode() == PanelMode.EMOJI && searchActive && rowEnabled();
    }

    public void onReloadFromState() {
        if (host.panelMode() == PanelMode.EMOJI && !searchAvailable()) searchActive = false;
        refreshItems();
    }

    public void onModeChanged() {
        searchActive = false;
        query = "";
        page = 0;
        searchLang = "en".equals(engine() != null ? engine().lang() : "ru") ? 1 : 0;
        touch.reset();
        searchRect.setEmpty();
        if (host.panelMode() == PanelMode.EMOJI) {
            warmCatalog();
            refreshItems();
        }
    }

    public void toggleSearch() {
        if (host.panelMode() != PanelMode.EMOJI || !searchAvailable()) return;
        searchActive = !searchActive;
        query = "";
        page = 0;
        if (searchActive) {
            searchLang = "en".equals(engine().lang()) ? 1 : 0;
        }
        refreshItems();
        host.requestLayout();
        host.invalidate();
    }

    private void refreshItems() {
        if (host.panelMode() != PanelMode.EMOJI) return;
        warmCatalog();
        items.clear();
        if (searchActive) {
            if (!query.trim().isEmpty()) {
                items.addAll(catalog.search(engine(), query, 240));
            }
        } else {
            items.addAll(catalog.category(category));
        }
        int per = perPage();
        int pages = Math.max(1, (items.size() + per - 1) / per);
        if (page >= pages) page = pages - 1;
        if (page < 0) page = 0;
    }

    private int perPage() {
        if (isSearchRowMode()) return 8;
        if (host.panelMode() == PanelMode.EMOJI && searchActive && splitEnabled()) return 12;
        return 18;
    }

    private int pageCount() {
        int per = perPage();
        return Math.max(1, (items.size() + per - 1) / per);
    }

    private void chooseEmoji(String emoji) {
        if (emoji == null || emoji.isEmpty() || !ready()) return;
        if (engine().insertText(emoji)) {
            host.hapticGestureTick();
            host.feedback();
            host.afterChange();
        }
    }

    public void handleSearchRowKey(int keyIndex) {
        Engine e = engine();
        if (!ready() || keyIndex < 0 || keyIndex >= e.layout().keys.size()) return;
        Engine.Key key = e.layout().keys.get(keyIndex);
        if (key.kind == 13) {
            host.setPanelMode(PanelMode.LETTERS);
            return;
        }
        if (key.kind == 6) {
            handleSearchKey("⌫");
            return;
        }
        if (key.kind == 5) {
            handleSearchKey("space");
            return;
        }
        if (key.kind == 2 || key.kind == 3 || key.kind == 4 || key.kind == 15 || key.kind == 17) {
            return;
        }
        handleSearchKey(key.label);
    }

    public void handleSearchKey(String label) {
        if (label == null) return;
        if ("⌫".equals(label)) {
            if (query.isEmpty()) {
                toggleSearch();
                return;
            }
            int n = query.offsetByCodePoints(0, query.codePointCount(0, query.length()) - 1);
            query = query.substring(0, n);
            page = 0;
            refreshItems();
            host.invalidate();
            return;
        }
        if ("RU".equals(label) || "EN".equals(label)) {
            searchLang = "RU".equals(label) ? 0 : 1;
            host.invalidate();
            return;
        }
        if ("space".equals(label)) {
            if (query.length() < 32 && !query.endsWith(" ")) query += " ";
            page = 0;
            refreshItems();
            host.invalidate();
            return;
        }
        if (label.length() == 1) {
            char c = label.charAt(0);
            if (Character.isLetterOrDigit(c)) {
                if (query.length() < 32) {
                    query += Character.toLowerCase(c);
                    page = 0;
                    refreshItems();
                    host.invalidate();
                }
            }
        }
    }

    public void beginFrame() {
        searchRect.setEmpty();
    }

    public void drawStrip(Canvas canvas, float width, Engine.Theme theme,
                          int surface, boolean darkSurface) {
        beginFrame();
        KeyboardCanvas kit = kit();
        if (!searchAvailable()) return;
        float margin = 6f * kit.density;
        RectF pill = new RectF(margin, 4f * kit.density, width - margin,
                host.stripHeight() - 4f * kit.density);
        searchRect.set(pill);
        int bg = PanelColors.buttonBg(theme, surface, darkSurface);
        kit.fill.setColor(bg);
        canvas.drawRoundRect(pill, pill.height() / 2f, pill.height() / 2f, kit.fill);
        int fg = KeyboardCanvas.readableOn(bg, theme.buttonFg, theme);
        kit.textPaint.setTypeface(kit.keyFont);
        kit.textPaint.setTextSize(13.5f * kit.density);
        kit.textPaint.setTextAlign(Paint.Align.LEFT);
        kit.textPaint.setColor(searchActive ? fg : ThemeRoles.candidateColor(
                theme.suggestionFg, theme.keyFg, surface, darkSurface));
        String label = searchActive
                ? (query.isEmpty() ? host.context().getString(R.string.emoji_search_hint) : query)
                : host.context().getString(R.string.emoji_search_hint);
        kit.drawCenteredLeft(canvas, label, pill.left + 14f * kit.density,
                pill.centerY(), kit.textPaint);
        if (searchActive) {
            float tw = kit.textPaint.measureText(label);
            float cx = pill.left + 14f * kit.density + tw + 2f * kit.density;
            kit.textPaint.setColor(ThemeRoles.candidateColor(
                    theme.selectedFg, theme.keyFg, surface, darkSurface));
            canvas.drawRect(cx, pill.top + 6f * kit.density, cx + 1.5f * kit.density,
                    pill.bottom - 6f * kit.density, kit.textPaint);
        }
    }

    public void drawContent(Canvas canvas, float width, Engine.Theme theme,
                            int surface, boolean darkSurface) {
        gridRects.clear();
        gridTexts.clear();
        tabRects.clear();
        miniRects.clear();
        miniLabels.clear();
        ribbonRects.clear();
        ribbonTexts.clear();
        warmCatalog();
        KeyboardCanvas kit = kit();
        boolean split = searchActive && splitEnabled();
        float stripH = host.stripHeight();
        if (split) {
            float gridTop = stripH + 4f * kit.density;
            float panelBottom = host.bottomRowTop() - 4f * kit.density;
            float gridBottom = gridTop + (panelBottom - gridTop) * 0.46f;
            int cols = 6;
            int per = 12;
            int gridRows = 2;
            float cellW = (width - 12f * kit.density) / cols;
            float cellH = (gridBottom - gridTop) / gridRows;
            int start = page * per;
            int color = KeyboardCanvas.readableOn(
                    PanelColors.keyBg(theme, surface, darkSurface), theme.keyFg, theme);
            kit.textPaint.setTypeface(Typeface.DEFAULT);
            kit.textPaint.setTextAlign(Paint.Align.CENTER);
            kit.textPaint.setTextSize(22f * kit.density);
            kit.textPaint.setColor(color);
            for (int i = 0; i < per && start + i < items.size(); i++) {
                int col = i % cols;
                int row = i / cols;
                float l = 6f * kit.density + col * cellW;
                RectF r = new RectF(l, gridTop + row * cellH, l + cellW,
                        gridTop + (row + 1) * cellH);
                gridRects.add(new RectF(r));
                String emoji = items.get(start + i);
                gridTexts.add(emoji);
                kit.drawCentered(canvas, emoji, r.centerX(), r.centerY(), kit.textPaint);
            }
            drawPageDots(canvas, width, theme, surface, darkSurface, gridBottom - 3f * kit.density);
            // compact query keyboard
            float keysTop = gridBottom + 6f * kit.density;
            float keysBottom = panelBottom;
            int rowsCount = 4;
            float rowH = (keysBottom - keysTop) / rowsCount;
            String[] letterRows = searchLang == 0
                    ? new String[]{"йцукенгшщзх", "фывапролджэ", "ячсмитьбю"}
                    : new String[]{"qwertyuiop", "asdfghjkl", "zxcvbnm"};
            int kbBg = PanelColors.keyBg(theme, surface, darkSurface);
            int btnBg = PanelColors.buttonBg(theme, surface, darkSurface);
            int kbFg = KeyboardCanvas.readableOn(kbBg, theme.keyFg, theme);
            int btnFg = KeyboardCanvas.readableOn(btnBg, theme.buttonFg, theme);
            for (int row = 0; row < 3; row++) {
                String chars = letterRows[row];
                int n = chars.length();
                float cw = (width - 4f * kit.density) / n;
                for (int i = 0; i < n; i++) {
                    String ch = chars.substring(i, i + 1);
                    float l = 2f * kit.density + i * cw;
                    RectF r = new RectF(l + 1f * kit.density,
                            keysTop + row * rowH + 1.5f * kit.density,
                            l + cw - 1f * kit.density,
                            keysTop + (row + 1) * rowH - 1.5f * kit.density);
                    miniRects.add(new RectF(r));
                    miniLabels.add(ch);
                    kit.fill.setColor(kbBg);
                    canvas.drawRoundRect(r, 6f * kit.density, 6f * kit.density, kit.fill);
                    kit.textPaint.setTypeface(kit.keyFont);
                    kit.textPaint.setTextSize(16f * kit.density);
                    kit.textPaint.setTextAlign(Paint.Align.CENTER);
                    kit.textPaint.setColor(kbFg);
                    kit.drawCentered(canvas, ch, r.centerX(), r.centerY(), kit.textPaint);
                }
            }
            // bottom query row: [lang] [space] [backspace]
            float[] weights = {0.20f, 0.55f, 0.25f};
            String[] labels = {searchLang == 0 ? "RU" : "EN", "space", "⌫"};
            float x = 2f * kit.density;
            float avail = width - 4f * kit.density;
            for (int i = 0; i < 3; i++) {
                float w = avail * weights[i];
                RectF r = new RectF(x + 1f * kit.density,
                        keysTop + 3 * rowH + 1.5f * kit.density,
                        x + w - 1f * kit.density,
                        keysTop + 4 * rowH - 1.5f * kit.density);
                miniRects.add(new RectF(r));
                miniLabels.add(labels[i]);
                boolean last = i == 2;
                kit.fill.setColor(last ? btnBg : kbBg);
                canvas.drawRoundRect(r, 6f * kit.density, 6f * kit.density, kit.fill);
                kit.textPaint.setTypeface(last ? kit.iconFont : kit.keyFont);
                kit.textPaint.setTextSize(last ? 18f * kit.density : 13f * kit.density);
                kit.textPaint.setTextAlign(Paint.Align.CENTER);
                kit.textPaint.setColor(last ? btnFg : kbFg);
                kit.drawCentered(canvas, labels[i], r.centerX(), r.centerY(), kit.textPaint);
                x += w;
            }
            kit.textPaint.setAlpha(255);
            return;
        }
        // categories + grid
        float tabsTop = stripH + 4f * kit.density;
        float tabH = 28f * kit.density;
        float tabsBottom = tabsTop + tabH;
        int catCount = Math.max(1, catalog.categoryCount());
        float tabGap = 3f * kit.density;
        float tabW = (width - 12f * kit.density - tabGap * (catCount - 1)) / catCount;
        int accent = PanelColors.accentBg(theme, surface, darkSurface);
        int btnBg = PanelColors.buttonBg(theme, surface, darkSurface);
        int accentFg = KeyboardCanvas.readableOn(accent, theme.actionFg, theme);
        int btnFg = KeyboardCanvas.readableOn(btnBg, theme.buttonFg, theme);
        for (int i = 0; i < catCount; i++) {
            float l = 6f * kit.density + i * (tabW + tabGap);
            RectF r = new RectF(l, tabsTop, l + tabW, tabsBottom);
            tabRects.add(new RectF(r));
            boolean sel = i == category && !searchActive;
            kit.fill.setColor(sel ? accent : btnBg);
            canvas.drawRoundRect(r, tabH / 2f, tabH / 2f, kit.fill);
            kit.textPaint.setTypeface(Typeface.DEFAULT);
            kit.textPaint.setTextSize(15f * kit.density);
            kit.textPaint.setTextAlign(Paint.Align.CENTER);
            kit.textPaint.setColor(sel ? accentFg : btnFg);
            String icon = i < EmojiCatalog.CATEGORY_ICONS.length
                    ? EmojiCatalog.CATEGORY_ICONS[i] : "•";
            kit.drawCentered(canvas, icon, r.centerX(), r.centerY(), kit.textPaint);
        }
        float gridTop = tabsBottom + 6f * kit.density;
        float gridBottom = host.bottomRowTop() - 4f * kit.density;
        int cols = 6;
        int rows = 3;
        int per = 18;
        float cellW = width / cols;
        float cellH = (gridBottom - gridTop) / rows;
        int start = page * per;
        int fg = KeyboardCanvas.readableOn(
                PanelColors.keyBg(theme, surface, darkSurface), theme.keyFg, theme);
        kit.textPaint.setTypeface(Typeface.DEFAULT);
        kit.textPaint.setTextAlign(Paint.Align.CENTER);
        kit.textPaint.setTextSize(24f * kit.density);
        kit.textPaint.setColor(fg);
        for (int i = 0; i < per && start + i < items.size(); i++) {
            int col = i % cols;
            int row = i / cols;
            float l = col * cellW;
            RectF r = new RectF(l, gridTop + row * cellH, l + cellW,
                    gridTop + (row + 1) * cellH);
            gridRects.add(new RectF(r));
            String emoji = items.get(start + i);
            gridTexts.add(emoji);
            kit.drawCentered(canvas, emoji, r.centerX(), r.centerY(), kit.textPaint);
        }
        drawPageDots(canvas, width, theme, surface, darkSurface, gridBottom - 2f * kit.density);
        kit.textPaint.setAlpha(255);
    }

    private void drawPageDots(Canvas canvas, float width, Engine.Theme theme,
                              int surface, boolean darkSurface, float cy) {
        KeyboardCanvas kit = kit();
        int pages = pageCount();
        if (pages <= 1) return;
        int maxDots = 7;
        int show = Math.min(pages, maxDots);
        float dot = 4f * kit.density;
        float gap = 5f * kit.density;
        float total = show * dot + (show - 1) * gap;
        float x = width / 2f - total / 2f;
        int active = PanelColors.accentBg(theme, surface, darkSurface);
        int idle = ThemeRoles.candidateColor(theme.suggestionFg, theme.keyFg, surface, darkSurface);
        for (int i = 0; i < show; i++) {
            int pageIdx = pages <= maxDots ? i
                    : Math.round(page * (show - 1) / (float) Math.max(1, pages - 1));
            kit.fill.setColor(i == pageIdx ? active : idle);
            canvas.drawCircle(x + i * (dot + gap) + dot / 2f, cy, dot / 2f, kit.fill);
        }
    }

    public void drawRibbon(Canvas canvas, float width, Engine.Theme theme,
                           int surface, boolean darkSurface) {
        ribbonRects.clear();
        ribbonTexts.clear();
        KeyboardCanvas kit = kit();
        float top = host.stripHeight() + 3f * kit.density;
        float bottom = host.stripHeight() + ribbonHeight() - 3f * kit.density;
        int per = 8;
        int start = page * per;
        float cellW = width / per;
        int fg = KeyboardCanvas.readableOn(
                PanelColors.keyBg(theme, surface, darkSurface), theme.keyFg, theme);
        kit.textPaint.setTypeface(Typeface.DEFAULT);
        kit.textPaint.setTextAlign(Paint.Align.CENTER);
        kit.textPaint.setTextSize(21f * kit.density);
        kit.textPaint.setColor(fg);
        for (int i = 0; i < per && start + i < items.size(); i++) {
            float l = i * cellW;
            RectF r = new RectF(l, top, l + cellW, bottom);
            ribbonRects.add(r);
            String emoji = items.get(start + i);
            ribbonTexts.add(emoji);
            kit.drawCentered(canvas, emoji, r.centerX(), r.centerY(), kit.textPaint);
        }
        int pages = pageCount();
        if (pages > 1) {
            int active = PanelColors.accentBg(theme, surface, darkSurface);
            int idle = ThemeRoles.candidateColor(theme.suggestionFg, theme.keyFg, surface, darkSurface);
            float dot = 3.5f * kit.density;
            float total = pages * dot * 2f + (pages - 1) * dot;
            float x = width / 2f - total / 2f;
            for (int i = 0; i < pages; i++) {
                kit.fill.setColor(i == page ? active : idle);
                canvas.drawCircle(x + i * dot * 3f, bottom - dot, dot, kit.fill);
            }
        }
        kit.textPaint.setAlpha(255);
    }

    public float ribbonHeight() {
        return 36f * kit().density;
    }

    // ------------------------------------------------------------------ touch

    public boolean beginStripTouch(float x, float y) {
        if (searchAvailable() && searchRect.contains(x, y)) {
            toggleSearch();
        }
        return true;
    }

    public boolean beginRibbonTouch(float x, float y) {
        touch.begin(x, y, 0f);
        touch.kind = 20;
        for (int i = 0; i < ribbonRects.size(); i++) {
            if (ribbonRects.get(i).contains(x, y)) {
                touch.index = i;
                break;
            }
        }
        if (touch.index >= 0 && touch.index < ribbonTexts.size()) {
            if (host.touchExplorationEnabled()) host.announce(ribbonTexts.get(touch.index));
            host.feedback();
        }
        host.invalidate();
        return true;
    }

    public boolean beginTouch(float x, float y) {
        touch.begin(x, y, 0f);
        if (host.panelMode() == PanelMode.EMOJI) {
            for (int i = 0; i < tabRects.size(); i++) {
                if (tabRects.get(i).contains(x, y)) {
                    touch.kind = 1;
                    touch.index = i;
                    break;
                }
            }
            if (touch.kind == 0) {
                for (int i = 0; i < gridRects.size(); i++) {
                    if (gridRects.get(i).contains(x, y)) {
                        touch.kind = 2;
                        touch.index = i;
                        break;
                    }
                }
            }
            if (touch.kind == 0) {
                for (int i = 0; i < miniRects.size(); i++) {
                    if (miniRects.get(i).contains(x, y)) {
                        touch.kind = 3;
                        touch.index = i;
                        break;
                    }
                }
            }
        }
        if (touch.kind == 2 && touch.index >= 0 && touch.index < gridTexts.size()) {
            if (host.touchExplorationEnabled()) host.announce(gridTexts.get(touch.index));
        }
        if (touch.kind == 3 && touch.index >= 0 && touch.index < miniLabels.size()) {
            if (host.touchExplorationEnabled()) host.announce(miniLabels.get(touch.index));
        }
        if (touch.kind != 0) host.feedback();
        host.invalidate();
        return true;
    }

    public boolean hasPanelTouch() {
        return touch.kind != 0;
    }

    public boolean moveTouch(float x, float y) {
        touch.updateDrag(x, y, Math.max(host.touchSlop(), 8f * kit().density));
        return true;
    }

    public boolean finishTouch(float x, float y) {
        int kind = touch.kind;
        int index = touch.index;
        float dx = touch.dragDx;
        float dy = touch.dragDy;
        boolean moved = touch.moved;
        touch.reset();
        KeyboardCanvas kit = kit();
        if (kind == 20) {
            if (moved && Math.abs(dx) > Math.abs(dy) && Math.abs(dx) > 32f * kit.density) {
                int pages = pageCount();
                if (dx < 0f && page + 1 < pages) page++;
                else if (dx > 0f && page > 0) page--;
                host.invalidate();
                return true;
            }
            if (!moved && index >= 0 && index < ribbonTexts.size()) {
                chooseEmoji(ribbonTexts.get(index));
            }
            host.invalidate();
            return true;
        }
        if (host.panelMode() == PanelMode.EMOJI) {
            if (kind == 1 && index >= 0) {
                category = index;
                page = 0;
                searchActive = false;
                refreshItems();
            } else if (kind == 2) {
                if (moved) {
                    if (Math.abs(dy) > Math.abs(dx) && Math.abs(dy) > 24f * kit.density) {
                        int pages = pageCount();
                        if (dy < 0f && page + 1 < pages) page++;
                        else if (dy > 0f && page > 0) page--;
                    } else if (Math.abs(dx) > Math.abs(dy) && Math.abs(dx) > 40f * kit.density) {
                        int cats = Math.max(1, catalog.categoryCount());
                        category = (category + (dx < 0f ? 1 : cats - 1)) % cats;
                        page = 0;
                        refreshItems();
                    }
                } else if (index >= 0 && index < gridTexts.size()) {
                    chooseEmoji(gridTexts.get(index));
                }
            } else if (kind == 3 && !moved && index >= 0 && index < miniLabels.size()) {
                handleSearchKey(miniLabels.get(index));
            }
        }
        host.invalidate();
        return true;
    }

    public void resetTouch() {
        touch.reset();
    }
}
