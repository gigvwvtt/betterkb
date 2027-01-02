package ru.betterkb.mobile.panels;

import android.graphics.Canvas;

import ru.betterkb.mobile.BuildConfig;
import ru.betterkb.mobile.engine.Engine;
import ru.betterkb.mobile.settings.FeaturePolicy;

import java.util.ArrayList;
import java.util.List;

/** Emoji panel state, search and touch handling; rendering lives in {@link EmojiPanelRenderer}. */
public final class EmojiPanel {
    private final PanelHost host;
    private final EmojiPanelRenderer renderer;
    private final EmojiQuery queryState = new EmojiQuery();
    private EmojiCatalog catalog;
    private final List<String> items = new ArrayList<>();
    private int category = 0;
    private int page = 0;
    private boolean searchActive = false;
    private final PanelTouchState touch = new PanelTouchState();

    public EmojiPanel(PanelHost host) {
        this.host = host;
        this.renderer = new EmojiPanelRenderer(host, this);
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

    private String searchMode() {
        return ready() ? FeaturePolicy.emojiSearchMode(engine().settings(), BuildConfig.DEBUG)
                : FeaturePolicy.EMOJI_SEARCH_OFF;
    }

    private boolean splitEnabled() {
        return FeaturePolicy.EMOJI_SEARCH_SPLIT.equals(searchMode());
    }

    private boolean rowEnabled() {
        return FeaturePolicy.EMOJI_SEARCH_ROW.equals(searchMode());
    }

    boolean splitSearchActive() {
        return searchActive && splitEnabled();
    }

    boolean searchActive() {
        return searchActive;
    }

    String queryText() {
        return queryState.text();
    }

    int queryLanguage() {
        return queryState.language();
    }

    List<String> items() {
        return items;
    }

    int page() {
        return page;
    }

    int category() {
        return category;
    }

    int categoryCount() {
        warmCatalog();
        return catalog == null ? 1 : Math.max(1, catalog.categoryCount());
    }

    public boolean searchAvailable() {
        return splitEnabled() || rowEnabled();
    }

    public boolean isSearchRowMode() {
        return host.panelMode() == PanelMode.EMOJI && searchActive && rowEnabled();
    }

    public void onReloadFromState() {
        renderer.resetHint();
        if (host.panelMode() == PanelMode.EMOJI && !searchAvailable()) searchActive = false;
        refreshItems();
    }

    public void onModeChanged() {
        searchActive = false;
        page = 0;
        String lang = engine() != null ? engine().lang() : "ru";
        queryState.reset("en".equals(lang) ? EmojiQuery.LANG_EN : EmojiQuery.LANG_RU);
        touch.reset();
        renderer.beginFrame();
        if (host.panelMode() == PanelMode.EMOJI) {
            warmCatalog();
            refreshItems();
        }
    }

    public void toggleSearch() {
        if (host.panelMode() != PanelMode.EMOJI || !searchAvailable()) return;
        searchActive = !searchActive;
        page = 0;
        int language = queryState.language();
        if (searchActive) {
            language = "en".equals(engine().lang())
                    ? EmojiQuery.LANG_EN : EmojiQuery.LANG_RU;
        }
        queryState.reset(language);
        refreshItems();
        host.requestLayout();
        host.invalidate();
    }

    private void refreshItems() {
        if (host.panelMode() != PanelMode.EMOJI) return;
        warmCatalog();
        items.clear();
        if (searchActive) {
            String query = queryState.text();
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

    int pageCount() {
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
            if (queryState.isEmpty()) {
                toggleSearch();
                return;
            }
            queryState.backspace();
            page = 0;
            refreshItems();
            host.invalidate();
            return;
        }
        if ("RU".equals(label) || "EN".equals(label)) {
            queryState.setLanguage("RU".equals(label)
                    ? EmojiQuery.LANG_RU : EmojiQuery.LANG_EN);
            host.invalidate();
            return;
        }
        if ("space".equals(label)) {
            if (queryState.appendSpace()) {
                page = 0;
                refreshItems();
                host.invalidate();
            }
            return;
        }
        if (label.length() == 1) {
            if (queryState.appendChar(label.charAt(0))) {
                page = 0;
                refreshItems();
                host.invalidate();
            }
        }
    }

    public void beginFrame() {
        renderer.beginFrame();
    }

    public void drawStrip(Canvas canvas, float width, Engine.Theme theme,
                          int surface, boolean darkSurface, float alpha) {
        renderer.drawStrip(canvas, width, theme, surface, darkSurface, alpha);
    }

    public void drawContent(Canvas canvas, float width, Engine.Theme theme,
                            int surface, boolean darkSurface) {
        warmCatalog();
        renderer.drawContent(canvas, width, theme, surface, darkSurface);
    }

    public void drawRibbon(Canvas canvas, float width, Engine.Theme theme,
                           int surface, boolean darkSurface) {
        renderer.drawRibbon(canvas, width, theme, surface, darkSurface);
    }

    public float ribbonHeight() {
        return renderer.ribbonHeight();
    }

    // ------------------------------------------------------------------ touch

    public boolean beginStripTouch(float x, float y) {
        if (searchAvailable() && renderer.searchContains(x, y)) {
            toggleSearch();
        }
        return true;
    }

    public boolean beginRibbonTouch(float x, float y) {
        touch.begin(x, y, 0f);
        touch.kind = 20;
        int index = renderer.hitRibbon(x, y);
        if (index >= 0) touch.index = index;
        if (touch.index >= 0) {
            String text = renderer.ribbonText(touch.index);
            if (text != null && host.touchExplorationEnabled()) host.announce(text);
            host.feedback();
        }
        host.invalidate();
        return true;
    }

    public boolean beginTouch(float x, float y) {
        touch.begin(x, y, 0f);
        if (host.panelMode() == PanelMode.EMOJI) {
            int index = renderer.hitTab(x, y);
            if (index >= 0) {
                touch.kind = 1;
                touch.index = index;
            }
            if (touch.kind == 0) {
                index = renderer.hitGrid(x, y);
                if (index >= 0) {
                    touch.kind = 2;
                    touch.index = index;
                }
            }
            if (touch.kind == 0) {
                index = renderer.hitMini(x, y);
                if (index >= 0) {
                    touch.kind = 3;
                    touch.index = index;
                }
            }
        }
        if (touch.kind == 2 && touch.index >= 0) {
            String text = renderer.gridText(touch.index);
            if (text != null && host.touchExplorationEnabled()) host.announce(text);
        }
        if (touch.kind == 3 && touch.index >= 0) {
            String label = renderer.miniLabel(touch.index);
            if (label != null && host.touchExplorationEnabled()) host.announce(label);
        }
        if (touch.kind != 0) host.feedback();
        host.invalidate();
        return true;
    }

    public boolean hasPanelTouch() {
        return touch.kind != 0;
    }

    public boolean moveTouch(float x, float y) {
        touch.updateDrag(x, y, Math.max(host.touchSlop(), 8f * host.canvas().density));
        return true;
    }

    public boolean finishTouch(float x, float y) {
        int kind = touch.kind;
        int index = touch.index;
        float dx = touch.dragDx;
        float dy = touch.dragDy;
        boolean moved = touch.moved;
        touch.reset();
        float density = host.canvas().density;
        if (kind == 20) {
            if (moved && Math.abs(dx) > Math.abs(dy) && Math.abs(dx) > 32f * density) {
                int pages = pageCount();
                if (dx < 0f && page + 1 < pages) page++;
                else if (dx > 0f && page > 0) page--;
                host.invalidate();
                return true;
            }
            if (!moved && index >= 0) {
                chooseEmoji(renderer.ribbonText(index));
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
                    if (Math.abs(dy) > Math.abs(dx) && Math.abs(dy) > 24f * density) {
                        int pages = pageCount();
                        if (dy < 0f && page + 1 < pages) page++;
                        else if (dy > 0f && page > 0) page--;
                    } else if (Math.abs(dx) > Math.abs(dy) && Math.abs(dx) > 40f * density) {
                        int cats = categoryCount();
                        category = (category + (dx < 0f ? 1 : cats - 1)) % cats;
                        page = 0;
                        refreshItems();
                    }
                } else if (index >= 0) {
                    chooseEmoji(renderer.gridText(index));
                }
            } else if (kind == 3 && !moved && index >= 0) {
                handleSearchKey(renderer.miniLabel(index));
            }
        }
        host.invalidate();
        return true;
    }

    public void resetTouch() {
        touch.reset();
    }
}
