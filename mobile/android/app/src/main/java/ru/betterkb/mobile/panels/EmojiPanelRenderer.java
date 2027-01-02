package ru.betterkb.mobile.panels;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;

import ru.betterkb.mobile.R;
import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.theme.ThemeRoles;
import ru.betterkb.mobile.ui.KeyboardCanvas;
import ru.betterkb.mobile.ui.KeyboardIcons;

import java.util.ArrayList;
import java.util.List;

/**
 * Draws the emoji panel and owns its reusable geometry pools. Geometry is kept
 * here so touch handling can hit-test the same rects without re-layout.
 */
final class EmojiPanelRenderer {
    private final PanelHost host;
    private final EmojiPanel panel;
    private final List<RectF> gridRects = new ArrayList<>();
    private final List<String> gridTexts = new ArrayList<>();
    private final List<RectF> tabRects = new ArrayList<>();
    private final List<RectF> miniRects = new ArrayList<>();
    private final List<String> miniLabels = new ArrayList<>();
    private final List<RectF> ribbonRects = new ArrayList<>();
    private final List<String> ribbonTexts = new ArrayList<>();
    private final RectF searchRect = new RectF();
    private int gridCount = 0;
    private int tabCount = 0;
    private int miniCount = 0;
    private int ribbonCount = 0;
    private String searchHint = "";
    private Engine.Theme paletteTheme;
    private int paletteSurface;
    private boolean paletteDark;
    private int palAccentBg;
    private int palButtonBg;
    private int palKeyBg;
    private int palAccentFg;
    private int palButtonFg;
    private int palKeyFg;
    private int palSelectedFg;
    private int palSuggestionFg;
    private static final String LABEL_RU = "RU";
    private static final String LABEL_EN = "EN";
    private static final String LABEL_SPACE = "space";
    private static final String LABEL_BACKSPACE = "\u232b";
    private static final String ROW_RU_0 = "йцукенгшщзх";
    private static final String ROW_RU_1 = "фывапролджэ";
    private static final String ROW_RU_2 = "ячсмитьбю";
    private static final String ROW_EN_0 = "qwertyuiop";
    private static final String ROW_EN_1 = "asdfghjkl";
    private static final String ROW_EN_2 = "zxcvbnm";
    private static final String[][] RU_CHARS = splitRows(ROW_RU_0, ROW_RU_1, ROW_RU_2);
    private static final String[][] EN_CHARS = splitRows(ROW_EN_0, ROW_EN_1, ROW_EN_2);
    private static final float[] BOTTOM_WEIGHTS = {0.20f, 0.55f, 0.25f};

    private static String[][] splitRows(String... rows) {
        String[][] out = new String[rows.length][];
        for (int r = 0; r < rows.length; r++) {
            String row = rows[r];
            out[r] = new String[row.length()];
            for (int i = 0; i < row.length(); i++) {
                out[r][i] = row.substring(i, i + 1);
            }
        }
        return out;
    }

    private static void setText(List<String> list, int index, String value) {
        if (index < list.size()) list.set(index, value);
        else list.add(value);
    }

    EmojiPanelRenderer(PanelHost host, EmojiPanel panel) {
        this.host = host;
        this.panel = panel;
    }

    private KeyboardCanvas kit() {
        return host.canvas();
    }

    void resetHint() {
        searchHint = "";
    }

    void beginFrame() {
        searchRect.setEmpty();
    }

    boolean searchContains(float x, float y) {
        return searchRect.contains(x, y);
    }

    int hitTab(float x, float y) {
        for (int i = 0; i < tabCount; i++) {
            if (tabRects.get(i).contains(x, y)) return i;
        }
        return -1;
    }

    int hitGrid(float x, float y) {
        for (int i = 0; i < gridCount; i++) {
            if (gridRects.get(i).contains(x, y)) return i;
        }
        return -1;
    }

    int hitMini(float x, float y) {
        for (int i = 0; i < miniCount; i++) {
            if (miniRects.get(i).contains(x, y)) return i;
        }
        return -1;
    }

    int hitRibbon(float x, float y) {
        for (int i = 0; i < ribbonCount; i++) {
            if (ribbonRects.get(i).contains(x, y)) return i;
        }
        return -1;
    }

    String gridText(int index) {
        return index >= 0 && index < gridCount ? gridTexts.get(index) : null;
    }

    String miniLabel(int index) {
        return index >= 0 && index < miniCount ? miniLabels.get(index) : null;
    }

    String ribbonText(int index) {
        return index >= 0 && index < ribbonCount ? ribbonTexts.get(index) : null;
    }

    private void ensurePalette(Engine.Theme theme, int surface, boolean darkSurface) {
        if (paletteTheme == theme && paletteSurface == surface && paletteDark == darkSurface) {
            return;
        }
        paletteTheme = theme;
        paletteSurface = surface;
        paletteDark = darkSurface;
        palAccentBg = PanelColors.accentBg(theme, surface, darkSurface);
        palButtonBg = PanelColors.buttonBg(theme, surface, darkSurface);
        palKeyBg = PanelColors.keyBg(theme, surface, darkSurface);
        palAccentFg = KeyboardCanvas.readableOn(palAccentBg, theme.actionFg, theme);
        palButtonFg = KeyboardCanvas.readableOn(palButtonBg, theme.buttonFg, theme);
        palKeyFg = KeyboardCanvas.readableOn(palKeyBg, theme.keyFg, theme);
        palSelectedFg = ThemeRoles.candidateColor(
                theme.selectedFg, theme.keyFg, surface, darkSurface);
        palSuggestionFg = ThemeRoles.candidateColor(
                theme.suggestionFg, theme.keyFg, surface, darkSurface);
    }

    void drawStrip(Canvas canvas, float width, Engine.Theme theme,
                   int surface, boolean darkSurface, float alpha) {
        beginFrame();
        KeyboardCanvas kit = kit();
        if (!panel.searchAvailable()) return;
        float clampedAlpha = Math.max(0f, Math.min(1f, alpha));
        ensurePalette(theme, surface, darkSurface);
        float margin = 6f * kit.density;
        RectF pill = searchRect;
        pill.set(margin, 4f * kit.density, width - margin,
                host.stripHeight() - 4f * kit.density);
        kit.fill.setColor(ThemeRoles.withAlpha(palButtonBg, Math.round(255f * clampedAlpha)));
        canvas.drawRoundRect(pill, pill.height() / 2f, pill.height() / 2f, kit.fill);
        float hintSize = 13.5f * kit.density;
        kit.textPaint.setTypeface(kit.keyFont);
        kit.textPaint.setTextSize(hintSize);
        kit.textPaint.setTextAlign(Paint.Align.LEFT);
        kit.textPaint.setColor(panel.searchActive() ? palButtonFg : palSuggestionFg);
        kit.textPaint.setAlpha(Math.round(255f * clampedAlpha));
        float hintOffset = kit.centerOffset(kit.keyFont, hintSize);
        if (searchHint.isEmpty()) {
            searchHint = host.context().getString(R.string.emoji_search_hint);
        }
        String label = panel.searchActive() && !panel.queryText().isEmpty()
                ? panel.queryText() : searchHint;
        kit.drawCenteredLeft(canvas, label, pill.left + 14f * kit.density,
                pill.centerY(), kit.textPaint, hintOffset);
        if (panel.searchActive()) {
            float tw = kit.textPaint.measureText(label);
            float cx = pill.left + 14f * kit.density + tw + 2f * kit.density;
            kit.textPaint.setColor(palSelectedFg);
            canvas.drawRect(cx, pill.top + 6f * kit.density, cx + 1.5f * kit.density,
                    pill.bottom - 6f * kit.density, kit.textPaint);
        }
        kit.textPaint.setAlpha(255);
    }

    void drawContent(Canvas canvas, float width, Engine.Theme theme,
                     int surface, boolean darkSurface) {
        gridCount = 0;
        tabCount = 0;
        miniCount = 0;
        ribbonCount = 0;
        ensurePalette(theme, surface, darkSurface);
        KeyboardCanvas kit = kit();
        boolean split = panel.splitSearchActive();
        float stripH = host.stripHeight();
        if (split) {
            drawSplitContent(canvas, width, theme, surface, darkSurface, kit, stripH);
            return;
        }
        drawCategoryContent(canvas, width, theme, surface, darkSurface, kit, stripH);
    }

    private void drawSplitContent(Canvas canvas, float width, Engine.Theme theme,
                                  int surface, boolean darkSurface, KeyboardCanvas kit,
                                  float stripH) {
        List<String> items = panel.items();
        int page = panel.page();
        float gridTop = stripH + 4f * kit.density;
        float panelBottom = host.bottomRowTop() - 4f * kit.density;
        float gridBottom = gridTop + (panelBottom - gridTop) * 0.46f;
        int cols = 6;
        int per = 12;
        int gridRows = 2;
        float cellW = (width - 12f * kit.density) / cols;
        float cellH = (gridBottom - gridTop) / gridRows;
        int start = page * per;
        int color = palKeyFg;
        float itemSize = 22f * kit.density;
        kit.textPaint.setTypeface(Typeface.DEFAULT);
        kit.textPaint.setTextAlign(Paint.Align.CENTER);
        kit.textPaint.setTextSize(itemSize);
        kit.textPaint.setColor(color);
        float itemOffset = kit.centerOffset(Typeface.DEFAULT, itemSize);
        for (int i = 0; i < per && start + i < items.size(); i++) {
            int col = i % cols;
            int row = i / cols;
            float l = 6f * kit.density + col * cellW;
            RectF r = KeyboardCanvas.pooledRect(gridRects, gridCount,
                    l, gridTop + row * cellH, l + cellW, gridTop + (row + 1) * cellH);
            setText(gridTexts, gridCount, items.get(start + i));
            gridCount++;
            kit.drawCentered(canvas, items.get(start + i), r.centerX(), r.centerY(),
                    kit.textPaint, itemOffset);
        }
        drawPageDots(canvas, width, theme, surface, darkSurface,
                gridBottom - 3f * kit.density);
        // compact query keyboard
        float keysTop = gridBottom + 6f * kit.density;
        float keysBottom = panelBottom;
        int rowsCount = 4;
        float rowH = (keysBottom - keysTop) / rowsCount;
        String[][] letterRows = panel.queryLanguage() == 0 ? RU_CHARS : EN_CHARS;
        int kbBg = palKeyBg;
        int btnBg = palButtonBg;
        int kbFg = palKeyFg;
        int btnFg = palButtonFg;
        float keyTextSize = 16f * kit.density;
        kit.textPaint.setTypeface(kit.keyFont);
        kit.textPaint.setTextSize(keyTextSize);
        kit.textPaint.setTextAlign(Paint.Align.CENTER);
        kit.textPaint.setColor(kbFg);
        float keyOffset = kit.centerOffset(kit.keyFont, keyTextSize);
        for (int row = 0; row < 3; row++) {
            String[] chars = letterRows[row];
            int n = chars.length;
            float cw = (width - 4f * kit.density) / n;
            for (int i = 0; i < n; i++) {
                String ch = chars[i];
                float l = 2f * kit.density + i * cw;
                RectF r = KeyboardCanvas.pooledRect(miniRects, miniCount,
                        l + 1f * kit.density,
                        keysTop + row * rowH + 1.5f * kit.density,
                        l + cw - 1f * kit.density,
                        keysTop + (row + 1) * rowH - 1.5f * kit.density);
                setText(miniLabels, miniCount, ch);
                miniCount++;
                kit.fill.setColor(kbBg);
                canvas.drawRoundRect(r, 6f * kit.density, 6f * kit.density, kit.fill);
                kit.drawCentered(canvas, ch, r.centerX(), r.centerY(),
                        kit.textPaint, keyOffset);
            }
        }
        // bottom query row: [lang] [space] [backspace]
        float x = 2f * kit.density;
        float avail = width - 4f * kit.density;
        for (int i = 0; i < 3; i++) {
            float w = avail * BOTTOM_WEIGHTS[i];
            RectF r = KeyboardCanvas.pooledRect(miniRects, miniCount,
                    x + 1f * kit.density,
                    keysTop + 3 * rowH + 1.5f * kit.density,
                    x + w - 1f * kit.density,
                    keysTop + 4 * rowH - 1.5f * kit.density);
            String label = i == 0 ? (panel.queryLanguage() == 0 ? LABEL_RU : LABEL_EN)
                    : i == 1 ? LABEL_SPACE : LABEL_BACKSPACE;
            setText(miniLabels, miniCount, label);
            miniCount++;
            boolean last = i == 2;
            kit.fill.setColor(last ? btnBg : kbBg);
            canvas.drawRoundRect(r, 6f * kit.density, 6f * kit.density, kit.fill);
            if (last) {
                kit.drawIcon(canvas, KeyboardIcons.BACKSPACE, r.centerX(), r.centerY(),
                        20f * kit.density, btnFg);
            } else {
                float size = 13f * kit.density;
                kit.textPaint.setTypeface(kit.keyFont);
                kit.textPaint.setTextSize(size);
                kit.textPaint.setTextAlign(Paint.Align.CENTER);
                kit.textPaint.setColor(kbFg);
                kit.drawCentered(canvas, label, r.centerX(), r.centerY(), kit.textPaint,
                        kit.centerOffset(kit.keyFont, size));
            }
            x += w;
        }
        kit.textPaint.setAlpha(255);
    }

    private void drawCategoryContent(Canvas canvas, float width, Engine.Theme theme,
                                     int surface, boolean darkSurface, KeyboardCanvas kit,
                                     float stripH) {
        List<String> items = panel.items();
        int page = panel.page();
        // categories + grid
        float tabsTop = stripH + 4f * kit.density;
        float tabH = 28f * kit.density;
        float tabsBottom = tabsTop + tabH;
        int catCount = panel.categoryCount();
        float tabGap = 3f * kit.density;
        float tabW = (width - 12f * kit.density - tabGap * (catCount - 1)) / catCount;
        int accent = palAccentBg;
        int btnBg = palButtonBg;
        int accentFg = palAccentFg;
        int btnFg = palButtonFg;
        float tabTextSize = 15f * kit.density;
        kit.textPaint.setTypeface(Typeface.DEFAULT);
        kit.textPaint.setTextSize(tabTextSize);
        kit.textPaint.setTextAlign(Paint.Align.CENTER);
        float tabOffset = kit.centerOffset(Typeface.DEFAULT, tabTextSize);
        for (int i = 0; i < catCount; i++) {
            float l = 6f * kit.density + i * (tabW + tabGap);
            RectF r = KeyboardCanvas.pooledRect(tabRects, tabCount,
                    l, tabsTop, l + tabW, tabsBottom);
            tabCount++;
            boolean sel = i == panel.category() && !panel.searchActive();
            kit.fill.setColor(sel ? accent : btnBg);
            canvas.drawRoundRect(r, tabH / 2f, tabH / 2f, kit.fill);
            kit.textPaint.setColor(sel ? accentFg : btnFg);
            String icon = i < EmojiCatalog.CATEGORY_ICONS.length
                    ? EmojiCatalog.CATEGORY_ICONS[i] : "•";
            kit.drawCentered(canvas, icon, r.centerX(), r.centerY(),
                    kit.textPaint, tabOffset);
        }
        float gridTop = tabsBottom + 6f * kit.density;
        float gridBottom = host.bottomRowTop() - 4f * kit.density;
        int cols = 6;
        int rows = 3;
        int per = 18;
        float cellW = width / cols;
        float cellH = (gridBottom - gridTop) / rows;
        int start = page * per;
        int fg = palKeyFg;
        float emojiSize = 24f * kit.density;
        kit.textPaint.setTypeface(Typeface.DEFAULT);
        kit.textPaint.setTextAlign(Paint.Align.CENTER);
        kit.textPaint.setTextSize(emojiSize);
        kit.textPaint.setColor(fg);
        float emojiOffset = kit.centerOffset(Typeface.DEFAULT, emojiSize);
        for (int i = 0; i < per && start + i < items.size(); i++) {
            int col = i % cols;
            int row = i / cols;
            float l = col * cellW;
            RectF r = KeyboardCanvas.pooledRect(gridRects, gridCount,
                    l, gridTop + row * cellH, l + cellW, gridTop + (row + 1) * cellH);
            String emoji = items.get(start + i);
            setText(gridTexts, gridCount, emoji);
            gridCount++;
            kit.drawCentered(canvas, emoji, r.centerX(), r.centerY(),
                    kit.textPaint, emojiOffset);
        }
        drawPageDots(canvas, width, theme, surface, darkSurface, gridBottom - 2f * kit.density);
        kit.textPaint.setAlpha(255);
    }

    private void drawPageDots(Canvas canvas, float width, Engine.Theme theme,
                              int surface, boolean darkSurface, float cy) {
        KeyboardCanvas kit = kit();
        int pages = panel.pageCount();
        if (pages <= 1) return;
        int maxDots = 7;
        int show = Math.min(pages, maxDots);
        float dot = 4f * kit.density;
        float gap = 5f * kit.density;
        float total = show * dot + (show - 1) * gap;
        float x = width / 2f - total / 2f;
        ensurePalette(theme, surface, darkSurface);
        int active = palAccentBg;
        int idle = palSuggestionFg;
        int page = panel.page();
        for (int i = 0; i < show; i++) {
            int pageIdx = pages <= maxDots ? i
                    : Math.round(page * (show - 1) / (float) Math.max(1, pages - 1));
            kit.fill.setColor(i == pageIdx ? active : idle);
            canvas.drawCircle(x + i * (dot + gap) + dot / 2f, cy, dot / 2f, kit.fill);
        }
    }

    void drawRibbon(Canvas canvas, float width, Engine.Theme theme,
                    int surface, boolean darkSurface) {
        ribbonCount = 0;
        ensurePalette(theme, surface, darkSurface);
        KeyboardCanvas kit = kit();
        List<String> items = panel.items();
        int page = panel.page();
        float top = host.stripHeight() + 3f * kit.density;
        float bottom = host.stripHeight() + ribbonHeight() - 3f * kit.density;
        int per = 8;
        int start = page * per;
        float cellW = width / per;
        int fg = palKeyFg;
        float ribbonTextSize = 21f * kit.density;
        kit.textPaint.setTypeface(Typeface.DEFAULT);
        kit.textPaint.setTextAlign(Paint.Align.CENTER);
        kit.textPaint.setTextSize(ribbonTextSize);
        kit.textPaint.setColor(fg);
        float ribbonOffset = kit.centerOffset(Typeface.DEFAULT, ribbonTextSize);
        for (int i = 0; i < per && start + i < items.size(); i++) {
            float l = i * cellW;
            RectF r = KeyboardCanvas.pooledRect(ribbonRects, ribbonCount,
                    l, top, l + cellW, bottom);
            String emoji = items.get(start + i);
            setText(ribbonTexts, ribbonCount, emoji);
            ribbonCount++;
            kit.drawCentered(canvas, emoji, r.centerX(), r.centerY(),
                    kit.textPaint, ribbonOffset);
        }
        int pages = panel.pageCount();
        if (pages > 1) {
            int active = palAccentBg;
            int idle = palSuggestionFg;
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

    float ribbonHeight() {
        return 36f * kit().density;
    }
}
