package ru.betterkb.mobile.settings.dictionary;

import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;

import ru.betterkb.mobile.settings.core.Screen;
import ru.betterkb.mobile.settings.core.SettingsDependencies;
import ru.betterkb.mobile.settings.core.SettingsHost;
import ru.betterkb.mobile.settings.theme.SettingsPalette;
import ru.betterkb.mobile.settings.ui.SettingsFeature;
import ru.betterkb.mobile.settings.ui.SettingsUiKit;

/** Settings feature controller for user dictionary, blocked and learned words. */
public final class DictionaryController extends SettingsFeature {
    private final DictionaryTabsSection tabs;
    private final DictionaryListSection list;
    private final DictionarySwipeSection swipe;
    private final DictionaryWordsSection words;
    private final DictionaryPrivatePackSection privatePack;

    public DictionaryController(SettingsHost host, SettingsDependencies deps,
            SettingsPalette palette, SettingsUiKit ui) {
        super(host, deps, palette, ui);
        tabs = new DictionaryTabsSection(this);
        list = new DictionaryListSection(this, tabs);
        tabs.setList(list);
        swipe = new DictionarySwipeSection(this, list, tabs);
        tabs.setSwipe(swipe);
        list.setSwipe(swipe);
        words = new DictionaryWordsSection(this, tabs, list);
        list.setWords(words);
        privatePack = new DictionaryPrivatePackSection(this);
    }

    @Override
    public void attach(SettingsPalette palette, SettingsUiKit ui) {
        super.attach(palette, ui);
        tabs.attach(palette, ui);
        list.attach(palette, ui);
        swipe.attach(palette, ui);
        words.attach(palette, ui);
        privatePack.attach(palette, ui);
    }

    public void onPrivatePackPicked(Uri uri) {
        privatePack.onPicked(uri);
    }

    public void onPrivatePackCancelled() {
        privatePack.onCancelled();
    }

    public void saveScrollPosition() {
        if (currentScreen() == Screen.DICTIONARY && list.dictRecycler != null
                && list.dictRecycler.getLayoutManager()
                        instanceof androidx.recyclerview.widget.LinearLayoutManager) {
            tabs.dictScrollPosition =
                    ((androidx.recyclerview.widget.LinearLayoutManager)
                            list.dictRecycler.getLayoutManager())
                            .findFirstVisibleItemPosition();
            if (tabs.dictScrollPosition < 0) tabs.dictScrollPosition = 0;
        }
    }

    @Override
    public void onWindowFocus() {
        tabs.onWindowFocus();
    }

    @Override
    public void onRenderCleanup() {
        swipe.cancel();
        tabs.cleanup();
        list.clearViews();
        super.onRenderCleanup();
    }

    @Override
    public void onDestroy() {
        privatePack.destroy();
        tabs.onDestroy();
        super.onDestroy();
    }

    public void restoreState(Bundle state) {
        tabs.restoreState(state);
    }

    public void saveState(Bundle out) {
        tabs.saveState(out);
    }

    @Override
    public Screen[] screens() {
        return new Screen[]{Screen.DICTIONARY, Screen.PRIVATE_PACK};
    }

    @Override
    public LinearLayout build(Screen screen) {
        if (screen == Screen.PRIVATE_PACK) return privatePack.build();
        return list.buildDictionary();
    }
}
